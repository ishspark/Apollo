package dev.apollo.region;

import dev.apollo.ApolloConfig;
import dev.apollo.access.RegionNeighborUpdaters;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import net.minecraft.world.phys.AABB;

public final class Regionizer {
	private final ServerLevel level;
	private final ApolloConfig config;
	private final Long2ObjectOpenHashMap<Region> sectionOwners = new Long2ObjectOpenHashMap<>();
	private final Long2ObjectOpenHashMap<Region> regions = new Long2ObjectOpenHashMap<>();
	private final LongSet liveChunks = new LongOpenHashSet();
	private final Set<Entity> pendingEntities = ConcurrentHashMap.newKeySet();
	private final Long2ObjectOpenHashMap<Set<Entity>> pendingEntitiesByChunk = new Long2ObjectOpenHashMap<>();
	private final Set<TickingBlockEntity> pendingBlockEntityTickers = ConcurrentHashMap.newKeySet();
	private final ConcurrentLinkedQueue<TickingBlockEntity> vanillaTickerAdds = new ConcurrentLinkedQueue<>();
	private final LongSet deferredRemovals = new LongOpenHashSet();

	public Regionizer(ServerLevel level, ApolloConfig config) {
		this.level = level;
		this.config = config;
	}

	public ServerLevel level() {
		return this.level;
	}

	public synchronized Region regionAtChunk(int chunkX, int chunkZ) {
		return this.sectionOwners.get(sectionKey(chunkX, chunkZ));
	}

	public synchronized Region regionAt(ChunkPos pos) {
		return regionAtChunk(pos.x(), pos.z());
	}

	public synchronized List<Region> regions() {
		return new ArrayList<>(this.regions.values());
	}

	public synchronized Region regionById(long id) {
		return this.regions.get(id);
	}

	public synchronized int regionCount() {
		return this.regions.size();
	}

	public synchronized void addChunk(int chunkX, int chunkZ) {
		long chunkKey = ChunkPos.pack(chunkX, chunkZ);
		this.deferredRemovals.remove(chunkKey);
		if (!this.liveChunks.add(chunkKey)) {
			return;
		}

		int sectionX = SectionPosKey.sectionCoord(chunkX, this.config.sectionShift);
		int sectionZ = SectionPosKey.sectionCoord(chunkZ, this.config.sectionShift);
		LongSet created = new LongOpenHashSet();
		createSectionNeighborhood(sectionX, sectionZ, created);

		List<Region> nearby = collectNearbyRegions(sectionX, sectionZ);
		Region sectionOwner = this.sectionOwners.get(SectionPosKey.pack(sectionX, sectionZ));
		Region owner;
		if (sectionOwner != null && !sectionOwner.isDead()) {
			owner = sectionOwner;
		} else if (nearby.isEmpty()) {
			owner = createRegion();
		} else {
			owner = pickOwner(nearby);
		}
		for (Region other : nearby) {
			if (other != owner && !other.isDead()) {
				dev.apollo.bootstrap.ApolloKernel.get().astrom().requestMerge(this.level, owner, other, dev.apollo.astrom.MergeRequest.HIGH);
			}
		}

		LongIterator createdIt = created.iterator();
		while (createdIt.hasNext()) {
			long section = createdIt.nextLong();
			Region current = this.sectionOwners.get(section);
			if (current == null || current.isDead()) {
				assignSection(owner, section);
			}
		}

		Region assigned = regionAtChunk(chunkX, chunkZ);
		if (assigned != null && !assigned.isDead()) {
			owner = assigned;
		}
		owner.data().addChunk(chunkKey);
		if (owner.state() == RegionState.TRANSIENT) {
			owner.markReadyFromTransient();
		}
		scheduleIfContinuous(owner);
		retrackChunkEntities(chunkX, chunkZ);
		flushPendingTickersForChunk(chunkX, chunkZ);
	}

	public synchronized void removeChunk(int chunkX, int chunkZ) {
		long chunkKey = ChunkPos.pack(chunkX, chunkZ);
		Region owner = regionAtChunk(chunkX, chunkZ);
		if (owner != null && (owner.isTicking() || owner.state() == RegionState.TRANSIENT)) {
			this.deferredRemovals.add(chunkKey);
			return;
		}
		removeChunkNow(chunkKey);
	}

	public synchronized void flushDeferredRemovals() {
		if (this.deferredRemovals.isEmpty()) {
			return;
		}
		LongIterator iterator = new LongOpenHashSet(this.deferredRemovals).iterator();
		while (iterator.hasNext()) {
			long chunkKey = iterator.nextLong();
			Region owner = regionAtChunk(ChunkPos.unpack(chunkKey).x(), ChunkPos.unpack(chunkKey).z());
			if (owner != null && (owner.isTicking() || owner.state() == RegionState.TRANSIENT)) {
				continue;
			}
			this.deferredRemovals.remove(chunkKey);
			removeChunkNow(chunkKey);
		}
	}

	private void removeChunkNow(long chunkKey) {
		if (!this.liveChunks.remove(chunkKey)) {
			return;
		}
		ChunkPos pos = ChunkPos.unpack(chunkKey);
		Region owner = regionAtChunk(pos.x(), pos.z());
		if (owner == null) {
			return;
		}
		owner.data().removeChunk(chunkKey);
		dropEmptySections(owner);
		dropEmptyRegion(owner);
	}

	public synchronized List<Region> neighbors(Region region) {
		List<Region> nearby = new ArrayList<>();
		if (region == null || region.isDead()) {
			return nearby;
		}
		LongIterator it = new LongOpenHashSet(region.sections()).iterator();
		while (it.hasNext()) {
			long section = it.nextLong();
			int sx = SectionPosKey.x(section);
			int sz = SectionPosKey.z(section);
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					if (dx == 0 && dz == 0) {
						continue;
					}
					Region other = this.sectionOwners.get(SectionPosKey.pack(sx + dx, sz + dz));
					if (other != null && other != region && !other.isDead() && !nearby.contains(other)) {
						nearby.add(other);
					}
				}
			}
		}
		return nearby;
	}

	public synchronized boolean canMerge(Region left, Region right) {
		return left != null && right != null && left != right && !left.isDead() && !right.isDead() && adjacent(left, right);
	}

	public synchronized boolean mergeIfReady(Region left, Region right) {
		if (!canMerge(left, right)) {
			return false;
		}
		if (!left.tryClaim()) {
			return false;
		}
		if (!right.tryClaim()) {
			left.release();
			return false;
		}
		Region into = left.id() <= right.id() ? left : right;
		Region from = into == left ? right : left;
		try {
			if (!left.tryMarkTransient()) {
				return false;
			}
			if (!right.tryMarkTransient()) {
				left.markReadyFromTransient();
				return false;
			}
			mergeInto(from, into);
			into.bumpEpoch();
			into.markReadyFromTransient();
		} finally {
			left.release();
			right.release();
		}
		into.unhold();
		scheduleIfContinuous(into);
		return true;
	}

	public synchronized void collectAdjacentMergeRequests(dev.apollo.astrom.Astrom astrom) {
		List<Region> snapshot = new ArrayList<>(this.regions.values());
		for (Region region : snapshot) {
			if (region.isDead()) {
				continue;
			}
			LongIterator it = new LongOpenHashSet(region.sections()).iterator();
			while (it.hasNext()) {
				long section = it.nextLong();
				int sx = SectionPosKey.x(section);
				int sz = SectionPosKey.z(section);
				for (int dx = -this.config.mergeRadius; dx <= this.config.mergeRadius; dx++) {
					for (int dz = -this.config.mergeRadius; dz <= this.config.mergeRadius; dz++) {
						if (dx == 0 && dz == 0) {
							continue;
						}
						Region other = this.sectionOwners.get(SectionPosKey.pack(sx + dx, sz + dz));
						if (other != null && other != region && !other.isDead()) {
							astrom.requestMerge(this.level, region, other, dev.apollo.astrom.MergeRequest.HIGH);
						}
					}
				}
			}
		}
	}

	public synchronized void splitIfNeeded() {
		List<Region> snapshot = new ArrayList<>(this.regions.values());
		for (Region region : snapshot) {
			if (!region.tryClaim()) {
				// Occupata: se va separata, non deve iniziare un altro tick.
				if (region.sections().size() >= 2 && connectedComponents(region).size() > 1) {
					region.hold();
				}
				continue;
			}
			if (!region.tryMarkTransient()) {
				region.release();
				continue;
			}
			try {
				dropEmptySections(region);
				if (region.sections().size() < 2) {
					continue;
				}
				List<LongSet> components = connectedComponents(region);
				if (components.size() <= 1) {
					continue;
				}
				LongSet keep = components.getFirst();
				LongSet leftover = new LongOpenHashSet(region.sections());
				region.sections().clear();
				region.sections().addAll(keep);
				reassignSections(region);
				List<Region> created = new ArrayList<>();
				created.add(region);
				for (int i = 1; i < components.size(); i++) {
					Region split = createRegion();
					split.data().copyTicksFrom(region.data());
					for (long section : components.get(i)) {
						assignSection(split, section);
					}
					rebuildChunkIndex(split);
					rehomeData(region, split);
					split.bumpEpoch();
					created.add(split);
				}
				reassignBufferSections(leftover, created);
				rebuildChunkIndex(region);
				region.bumpEpoch();
				for (Region createdRegion : created) {
					scheduleIfContinuous(createdRegion);
				}
			} finally {
				region.markReadyFromTransient();
				region.unhold();
				region.release();
				scheduleIfContinuous(region);
			}
		}
	}

	public synchronized void shutdown() {
		for (Region region : this.regions.values()) {
			region.markDead();
		}
		this.regions.clear();
		this.sectionOwners.clear();
		this.liveChunks.clear();
		RegionNeighborUpdaters.clearLevel(this.level);
		this.pendingEntities.clear();
		this.pendingEntitiesByChunk.clear();
		this.pendingBlockEntityTickers.clear();
		this.vanillaTickerAdds.clear();
		this.deferredRemovals.clear();
	}

	public synchronized void trackEntity(Entity entity) {
		Region region = regionAt(entity.chunkPosition());
		if (region != null) {
			removePendingEntity(entity);
			region.data().entities().add(entity);
			return;
		}
		addPendingEntity(entity);
	}

	public synchronized void untrackEntity(Entity entity) {
		removePendingEntity(entity);
		for (Region region : this.regions.values()) {
			region.data().entities().remove(entity);
		}
	}

	public synchronized void moveEntity(Entity entity, ChunkPos from, ChunkPos to) {
		Region previous = regionAt(from);
		Region next = regionAt(to);
		if (previous == next) {
			return;
		}
		if (previous != null) {
			previous.data().entities().remove(entity);
		}
		if (next != null && next.state() == RegionState.READY) {
			removePendingEntity(entity);
			next.data().entities().add(entity);
			return;
		}
		addPendingEntity(entity);
		if (previous != null && next != null) {
			dev.apollo.bootstrap.ApolloKernel.get().astrom().requestMerge(this.level, previous, next, dev.apollo.astrom.MergeRequest.HIGH);
		}
	}

	public synchronized void rescanLoadedEntities() {
		for (Entity entity : this.level.getAllEntities()) {
			trackEntity(entity);
		}
	}

	public synchronized void rescanLoadedBlockEntityTickers() {
		dev.apollo.mixin.accessor.LevelAccessor accessor = (dev.apollo.mixin.accessor.LevelAccessor) this.level;
		for (TickingBlockEntity ticker : accessor.apollo$blockEntityTickers()) {
			if (!ticker.isRemoved()) {
				trackBlockEntityTicker(ticker);
			}
		}
		for (TickingBlockEntity ticker : accessor.apollo$pendingBlockEntityTickers()) {
			if (!ticker.isRemoved()) {
				trackBlockEntityTicker(ticker);
			}
		}
	}

	public synchronized void flushPendingEntities() {
		Iterator<Entity> pending = this.pendingEntities.iterator();
		while (pending.hasNext()) {
			Entity entity = pending.next();
			Region region = regionAt(entity.chunkPosition());
			if (region != null && !region.isDead()) {
				pending.remove();
				removePendingFromChunk(entity);
				region.data().entities().add(entity);
			}
		}
		flushPendingBlockEntityTickers();
	}

	public synchronized void trackBlockEntityTicker(TickingBlockEntity ticker) {
		Region region = regionAt(ChunkPos.containing(ticker.getPos()));
		if (region != null && !region.isDead()) {
			this.pendingBlockEntityTickers.remove(ticker);
			region.data().blockEntityTickers().add(ticker);
			return;
		}
		this.pendingBlockEntityTickers.add(ticker);
	}

	public void enqueueVanillaTicker(TickingBlockEntity ticker) {
		this.vanillaTickerAdds.add(ticker);
	}

	public void drainVanillaTickers() {
		dev.apollo.mixin.accessor.LevelAccessor accessor = (dev.apollo.mixin.accessor.LevelAccessor) this.level;
		List<TickingBlockEntity> tickers = accessor.apollo$blockEntityTickers();
		TickingBlockEntity ticker;
		while ((ticker = this.vanillaTickerAdds.poll()) != null) {
			tickers.add(ticker);
		}
		tickers.removeIf(TickingBlockEntity::isRemoved);
		accessor.apollo$pendingBlockEntityTickers().removeIf(TickingBlockEntity::isRemoved);
	}

	private void retrackChunkEntities(int chunkX, int chunkZ) {
		long chunkKey = ChunkPos.pack(chunkX, chunkZ);
		Set<Entity> pending = this.pendingEntitiesByChunk.get(chunkKey);
		if (pending != null) {
			for (Entity entity : new ArrayList<>(pending)) {
				removePendingEntity(entity);
				trackEntity(entity);
			}
		}
		int minY = this.level.getMinY();
		int maxY = this.level.getMaxY();
		AABB box = new AABB(chunkX << 4, minY, chunkZ << 4, (chunkX << 4) + 16, maxY + 1, (chunkZ << 4) + 16);
		for (Entity entity : this.level.getEntities((Entity) null, box, candidate -> true)) {
			trackEntity(entity);
		}
	}

	private void flushPendingTickersForChunk(int chunkX, int chunkZ) {
		Iterator<TickingBlockEntity> pending = this.pendingBlockEntityTickers.iterator();
		while (pending.hasNext()) {
			TickingBlockEntity ticker = pending.next();
			ChunkPos pos = ChunkPos.containing(ticker.getPos());
			if (pos.x() == chunkX && pos.z() == chunkZ) {
				pending.remove();
				trackBlockEntityTicker(ticker);
			}
		}
	}

	private void flushPendingBlockEntityTickers() {
		Iterator<TickingBlockEntity> pending = this.pendingBlockEntityTickers.iterator();
		while (pending.hasNext()) {
			TickingBlockEntity ticker = pending.next();
			if (ticker.isRemoved()) {
				pending.remove();
				continue;
			}
			Region region = regionAt(ChunkPos.containing(ticker.getPos()));
			if (region != null && !region.isDead()) {
				pending.remove();
				region.data().blockEntityTickers().add(ticker);
			}
		}
	}

	private void addPendingEntity(Entity entity) {
		this.pendingEntities.add(entity);
		long key = entity.chunkPosition().pack();
		Set<Entity> bucket = this.pendingEntitiesByChunk.get(key);
		if (bucket == null) {
			bucket = ConcurrentHashMap.newKeySet();
			this.pendingEntitiesByChunk.put(key, bucket);
		}
		bucket.add(entity);
	}

	private void removePendingEntity(Entity entity) {
		this.pendingEntities.remove(entity);
		removePendingFromChunk(entity);
	}

	private void removePendingFromChunk(Entity entity) {
		long key = entity.chunkPosition().pack();
		Set<Entity> bucket = this.pendingEntitiesByChunk.get(key);
		if (bucket != null) {
			bucket.remove(entity);
			if (bucket.isEmpty()) {
				this.pendingEntitiesByChunk.remove(key);
			}
		}
	}

	private Region pickOwner(List<Region> nearby) {
		for (Region region : nearby) {
			if (region.state() != RegionState.TICKING && region.state() != RegionState.TRANSIENT) {
				return region;
			}
		}
		return createRegion();
	}

	private boolean adjacent(Region left, Region right) {
		LongIterator it = left.sections().iterator();
		while (it.hasNext()) {
			long section = it.nextLong();
			if (!sectionHasLiveChunk(section)) {
				continue;
			}
			int sx = SectionPosKey.x(section);
			int sz = SectionPosKey.z(section);
			for (int dx = -this.config.mergeRadius; dx <= this.config.mergeRadius; dx++) {
				for (int dz = -this.config.mergeRadius; dz <= this.config.mergeRadius; dz++) {
					if (dx == 0 && dz == 0) {
						continue;
					}
					long neighbor = SectionPosKey.pack(sx + dx, sz + dz);
					if (right.sections().contains(neighbor) && sectionHasLiveChunk(neighbor)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private void dropEmptySections(Region region) {
		List<Long> empty = new ArrayList<>();
		LongIterator sections = new LongOpenHashSet(region.sections()).iterator();
		while (sections.hasNext()) {
			long section = sections.nextLong();
			if (!sectionHasLiveChunk(section) && !isBufferSection(region, section)) {
				empty.add(section);
			}
		}
		for (long section : empty) {
			region.sections().remove(section);
			if (this.sectionOwners.get(section) == region) {
				this.sectionOwners.remove(section);
			}
		}
	}

	private boolean isBufferSection(Region region, long section) {
		int sx = SectionPosKey.x(section);
		int sz = SectionPosKey.z(section);
		int radius = this.config.bufferRadius;
		LongIterator live = region.sections().iterator();
		while (live.hasNext()) {
			long other = live.nextLong();
			if (!sectionHasLiveChunk(other)) {
				continue;
			}
			int dx = Math.abs(SectionPosKey.x(other) - sx);
			int dz = Math.abs(SectionPosKey.z(other) - sz);
			if (dx <= radius && dz <= radius) {
				return true;
			}
		}
		return false;
	}

	private void reassignBufferSections(LongSet leftover, List<Region> created) {
		for (long section : leftover) {
			if (sectionHasLiveChunk(section)) {
				continue;
			}
			Region nearest = null;
			int best = Integer.MAX_VALUE;
			for (Region candidate : created) {
				if (candidate.isDead()) {
					continue;
				}
				int distance = nearestLiveDistance(candidate, section);
				if (distance < best) {
					best = distance;
					nearest = candidate;
				}
			}
			if (nearest != null && best <= this.config.bufferRadius) {
				assignSection(nearest, section);
			} else if (this.sectionOwners.get(section) != null) {
				Region owner = this.sectionOwners.get(section);
				owner.sections().remove(section);
				this.sectionOwners.remove(section);
			}
		}
	}

	private int nearestLiveDistance(Region region, long section) {
		int sx = SectionPosKey.x(section);
		int sz = SectionPosKey.z(section);
		int best = Integer.MAX_VALUE;
		LongIterator it = region.sections().iterator();
		while (it.hasNext()) {
			long other = it.nextLong();
			if (!sectionHasLiveChunk(other)) {
				continue;
			}
			int distance = Math.max(Math.abs(SectionPosKey.x(other) - sx), Math.abs(SectionPosKey.z(other) - sz));
			if (distance < best) {
				best = distance;
			}
		}
		return best;
	}

	private boolean sectionHasLiveChunk(long section) {
		int sx = SectionPosKey.x(section);
		int sz = SectionPosKey.z(section);
		int size = 1 << this.config.sectionShift;
		for (int x = 0; x < size; x++) {
			for (int z = 0; z < size; z++) {
				if (this.liveChunks.contains(ChunkPos.pack((sx << this.config.sectionShift) + x, (sz << this.config.sectionShift) + z))) {
					return true;
				}
			}
		}
		return false;
	}

	private void dropEmptyRegion(Region region) {
		if (region.state() == RegionState.TICKING || region.state() == RegionState.TRANSIENT) {
			return;
		}
		if (!region.sections().isEmpty() || region.data().chunkCount() > 0) {
			return;
		}
		region.markDead();
		this.regions.remove(region.id());
	}

	private void rehomeData(Region from, Region to) {
		for (Entity entity : from.data().entities()) {
			if (to.data().containsChunk(entity.chunkPosition().pack())) {
				from.data().entities().remove(entity);
				to.data().entities().add(entity);
			}
		}
		for (TickingBlockEntity ticker : from.data().blockEntityTickers()) {
			if (to.data().containsChunk(ChunkPos.containing(ticker.getPos()).pack())) {
				from.data().blockEntityTickers().remove(ticker);
				to.data().blockEntityTickers().add(ticker);
			}
		}
	}

	private void createSectionNeighborhood(int sectionX, int sectionZ, LongSet created) {
		int radius = this.config.bufferRadius;
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				created.add(SectionPosKey.pack(sectionX + dx, sectionZ + dz));
			}
		}
	}

	private List<Region> collectNearbyRegions(int sectionX, int sectionZ) {
		List<Region> nearby = new ArrayList<>();
		int radius = this.config.bufferRadius + this.config.mergeRadius;
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				Region region = this.sectionOwners.get(SectionPosKey.pack(sectionX + dx, sectionZ + dz));
				if (region != null && !region.isDead() && !nearby.contains(region)) {
					nearby.add(region);
				}
			}
		}
		return nearby;
	}

	private Region createRegion() {
		Region region = new Region(this.level);
		this.regions.put(region.id(), region);
		// Niente schedule qui: la region e' ancora vuota, ci pensa chi la riempie.
		return region;
	}

	private static void scheduleIfContinuous(Region region) {
		if (region == null || region.isDead() || !dev.apollo.bootstrap.ApolloKernel.isRunning()) {
			return;
		}
		dev.apollo.schedule.RegionScheduler scheduler = dev.apollo.bootstrap.ApolloKernel.get().scheduler();
		if (!scheduler.barrierMode()) {
			scheduler.schedule(region);
		}
	}

	private void assignSection(Region region, long section) {
		Region previous = this.sectionOwners.put(section, region);
		if (previous != null && previous != region) {
			previous.sections().remove(section);
		}
		region.sections().add(section);
	}

	private void mergeInto(Region from, Region into) {
		if (from == into || from.isDead()) {
			return;
		}
		long tickOffset = into.data().currentTick() - from.data().currentTick();
		long redstoneOffset = into.data().redstoneTime() - from.data().redstoneTime();
		List<Long> moved = new ArrayList<>();
		LongIterator it = from.sections().iterator();
		while (it.hasNext()) {
			moved.add(it.nextLong());
		}
		for (long section : moved) {
			assignSection(into, section);
		}
		into.data().mergeFrom(from.data(), tickOffset, redstoneOffset);
		from.mailbox().closeInto(into.mailbox());
		// Senza questo, i tick eseguiti da "from" restano per sempre in alreadyRunThisTick.
		into.setLastBlockTicks(concat(into.lastBlockTicks(), from.lastBlockTicks()));
		into.setLastFluidTicks(concat(into.lastFluidTicks(), from.lastFluidTicks()));
		from.markDead();
		this.regions.remove(from.id());
	}

	private static <T> List<T> concat(List<T> first, List<T> second) {
		List<T> all = new ArrayList<>(first);
		all.addAll(second);
		return all;
	}

	private void reassignSections(Region region) {
		LongIterator it = region.sections().iterator();
		while (it.hasNext()) {
			this.sectionOwners.put(it.nextLong(), region);
		}
	}

	private void rebuildChunkIndex(Region region) {
		LongSet next = new LongOpenHashSet();
		LongIterator chunks = this.liveChunks.iterator();
		while (chunks.hasNext()) {
			long chunkKey = chunks.nextLong();
			ChunkPos pos = ChunkPos.unpack(chunkKey);
			if (regionAtChunk(pos.x(), pos.z()) == region) {
				next.add(chunkKey);
			}
		}
		synchronized (region.data()) {
			region.data().chunks().clear();
			region.data().chunks().addAll(next);
		}
		if (region.sections().isEmpty()) {
			region.markDead();
			this.regions.remove(region.id());
		}
	}

	private List<LongSet> connectedComponents(Region region) {
		LongSet remaining = new LongOpenHashSet();
		LongIterator sections = region.sections().iterator();
		while (sections.hasNext()) {
			long section = sections.nextLong();
			if (sectionHasLiveChunk(section)) {
				remaining.add(section);
			}
		}
		List<LongSet> components = new ArrayList<>();
		while (!remaining.isEmpty()) {
			long start = remaining.iterator().nextLong();
			LongSet component = new LongOpenHashSet();
			ArrayList<Long> stack = new ArrayList<>();
			stack.add(start);
			remaining.remove(start);
			while (!stack.isEmpty()) {
				long current = stack.removeLast();
				component.add(current);
				int sx = SectionPosKey.x(current);
				int sz = SectionPosKey.z(current);
				int radius = Math.max(1, this.config.mergeRadius);
				for (int dx = -radius; dx <= radius; dx++) {
					for (int dz = -radius; dz <= radius; dz++) {
						if (dx == 0 && dz == 0) {
							continue;
						}
						long neighbor = SectionPosKey.pack(sx + dx, sz + dz);
						if (remaining.remove(neighbor)) {
							stack.add(neighbor);
						}
					}
				}
			}
			components.add(component);
		}
		return components;
	}

	private long sectionKey(int chunkX, int chunkZ) {
		return SectionPosKey.pack(
			SectionPosKey.sectionCoord(chunkX, this.config.sectionShift),
			SectionPosKey.sectionCoord(chunkZ, this.config.sectionShift)
		);
	}
}
