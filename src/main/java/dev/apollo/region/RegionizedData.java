package dev.apollo.region;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

public final class RegionizedData {
	private final LongSet chunks = new LongOpenHashSet();
	private final Set<Entity> entities = ConcurrentHashMap.newKeySet();
	private final Set<TickingBlockEntity> blockEntityTickers = ConcurrentHashMap.newKeySet();
	private final List<LevelChunk> tickingChunks = new ArrayList<>();
	private final LongSet entityTickingChunks = new LongOpenHashSet();
	private long[] chunkSnapshot = new long[0];
	// Sostituito e mai modificato: il main thread puo' leggerlo mentre la region lo aggiorna.
	private volatile LongSet chunkSnapshotSet = new LongOpenHashSet();
	private long currentTick;
	private long redstoneTime;

	public synchronized LongSet chunks() {
		return this.chunks;
	}

	public synchronized long[] snapshotChunks() {
		this.chunkSnapshot = this.chunks.toLongArray();
		this.chunkSnapshotSet = new LongOpenHashSet(this.chunks);
		return this.chunkSnapshot;
	}

	public long[] chunkSnapshot() {
		return this.chunkSnapshot;
	}

	public boolean snapshotContains(long chunkKey) {
		return this.chunkSnapshotSet.contains(chunkKey);
	}

	public Set<Entity> entities() {
		return this.entities;
	}

	public Set<TickingBlockEntity> blockEntityTickers() {
		return this.blockEntityTickers;
	}

	public List<LevelChunk> tickingChunks() {
		return this.tickingChunks;
	}

	public LongSet entityTickingChunks() {
		return this.entityTickingChunks;
	}

	public boolean isEntityTicking(long chunkKey) {
		return this.entityTickingChunks.contains(chunkKey);
	}

	public long currentTick() {
		return this.currentTick;
	}

	public long redstoneTime() {
		return this.redstoneTime;
	}

	public void beginTick() {
		this.currentTick++;
		this.redstoneTime++;
		this.tickingChunks.clear();
		this.entityTickingChunks.clear();
		snapshotChunks();
	}

	public synchronized void addChunk(long chunkKey) {
		this.chunks.add(chunkKey);
	}

	public synchronized void removeChunk(long chunkKey) {
		this.chunks.remove(chunkKey);
	}

	public synchronized boolean containsChunk(long chunkKey) {
		return this.chunks.contains(chunkKey);
	}

	public synchronized int chunkCount() {
		return this.chunks.size();
	}

	public synchronized void mergeFrom(RegionizedData other, long tickOffset, long redstoneOffset) {
		this.chunks.addAll(other.chunks);
		this.entities.addAll(other.entities);
		this.blockEntityTickers.addAll(other.blockEntityTickers);
		this.currentTick = Math.max(this.currentTick, other.currentTick + tickOffset);
		this.redstoneTime = Math.max(this.redstoneTime, other.redstoneTime + redstoneOffset);
	}

	public void copyTicksFrom(RegionizedData other) {
		this.currentTick = other.currentTick;
		this.redstoneTime = other.redstoneTime;
	}

	public void clearTransient() {
		this.entities.clear();
		this.blockEntityTickers.clear();
		this.tickingChunks.clear();
	}
}
