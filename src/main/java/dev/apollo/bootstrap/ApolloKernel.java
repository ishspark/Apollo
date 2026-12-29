package dev.apollo.bootstrap;

import dev.apollo.Apollo;
import dev.apollo.ApolloConfig;
import dev.apollo.access.ChunkLoadQueue;
import dev.apollo.astrom.Astrom;
import dev.apollo.duck.ApolloLevelDuck;
import dev.apollo.global.GlobalRegion;
import dev.apollo.schedule.RegionScheduler;
import dev.apollo.mixin.accessor.ChunkMapAccessor;
import dev.apollo.region.Region;
import dev.apollo.region.Regionizer;
import dev.apollo.schedule.MainThreadCalls;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

public final class ApolloKernel {
	private static volatile ApolloKernel INSTANCE;

	private final MinecraftServer server;
	private final ApolloConfig config;
	private final GlobalRegion global = new GlobalRegion();
	private final RegionScheduler scheduler;
	private final Astrom astrom;
	private final Map<ServerLevel, Regionizer> regionizers = new ConcurrentHashMap<>();
	private volatile boolean running;
	private volatile boolean ownershipSelfTestDone;

	private ApolloKernel(MinecraftServer server, ApolloConfig config) {
		this.server = server;
		this.config = config;
		this.scheduler = new RegionScheduler(config.threads);
		this.astrom = new Astrom(config);
	}

	public static boolean isRunning() {
		ApolloKernel kernel = INSTANCE;
		return kernel != null && kernel.running;
	}

	public static ApolloKernel get() {
		ApolloKernel kernel = INSTANCE;
		if (kernel == null) {
			throw new IllegalStateException("Apollo kernel is not running");
		}
		return kernel;
	}

	public static synchronized void start(MinecraftServer server) {
		if (INSTANCE != null && INSTANCE.running) {
			return;
		}
		ApolloConfig config = ApolloConfig.load();
		ApolloKernel kernel = new ApolloKernel(server, config);
		kernel.running = true;
		kernel.global.bindThread(server.getRunningThread());
		INSTANCE = kernel;
		kernel.ensureSpawnChunks();
		kernel.syncAllLevels();
		kernel.rescanAllEntities();
		kernel.rescanAllBlockEntityTickers();
		// Barriera (predefinita): i worker girano solo mentre il main thread aspetta.
		kernel.scheduler.setBarrierMode(!config.independentTps);
		if (config.independentTps) {
			dev.apollo.Apollo.LOGGER.warn("Apollo: independentTps=true is experimental and can corrupt the world. Use a test world only.");
		}
		Apollo.LOGGER.info("Apollo kernel started with {} region worker(s)", config.threads);
	}

	public static synchronized void stop() {
		ApolloKernel kernel = INSTANCE;
		if (kernel == null) {
			return;
		}
		kernel.scheduler.stopAccepting();
		ChunkLoadQueue.cancelBlocking();
		MainThreadCalls.cancel();
		boolean stopped = kernel.scheduler.shutdownAndAwait(15L, TimeUnit.SECONDS);
		if (!stopped) {
			Apollo.LOGGER.error("Apollo kernel stop timed out waiting for region workers");
		}
		kernel.running = false;
		if (stopped) {
			// Con running=false le scritture passano direttamente: si eseguono prima del salvataggio.
			for (Region region : kernel.allRegions()) {
				region.mailbox().drain();
			}
			kernel.global.mailbox().drain();
		}
		for (Regionizer regionizer : kernel.regionizers.values()) {
			regionizer.shutdown();
		}
		kernel.regionizers.clear();
		INSTANCE = null;
		Apollo.LOGGER.info("Apollo kernel stopped");
	}

	public MinecraftServer server() {
		return this.server;
	}

	public ApolloConfig config() {
		return this.config;
	}

	public GlobalRegion global() {
		return this.global;
	}

	public RegionScheduler scheduler() {
		return this.scheduler;
	}

	public Astrom astrom() {
		return this.astrom;
	}

	public Regionizer regionizer(ServerLevel level) {
		return this.regionizers.computeIfAbsent(level, created -> {
			Regionizer regionizer = new Regionizer(created, this.config);
			((ApolloLevelDuck) created).apollo$setRegionizer(regionizer);
			return regionizer;
		});
	}

	public List<Region> allRegions() {
		List<Region> regions = new ArrayList<>();
		for (ServerLevel level : this.server.getAllLevels()) {
			regions.addAll(regionizer(level).regions());
		}
		regions.sort(Comparator.comparingLong(Region::id));
		return regions;
	}

	public Region regionById(long id) {
		for (ServerLevel level : this.server.getAllLevels()) {
			Region region = regionizer(level).regionById(id);
			if (region != null) {
				return region;
			}
		}
		return null;
	}

	public void onGlobalTickStart() {
		this.global.beginTick(this.server);
	}

	public void onGlobalTickEnd() {
		if (!this.scheduler.barrierMode()) {
			// Almeno una volta per tick, anche se il server e' in ritardo con le altre richieste.
			ChunkLoadQueue.serveWithoutPause();
			MainThreadCalls.serve();
		}
		for (ServerLevel level : this.server.getAllLevels()) {
			regionizer(level).flushDeferredRemovals();
		}
		this.astrom.tickTopology(this);
		// Porta chiusa: nessuna region parte finche' il main non ha finito di prepararle tutte.
		this.scheduler.gate().close();
		try {
			this.astrom.scheduleRegions(this);
		} finally {
			this.scheduler.gate().open();
		}
		if (this.scheduler.barrierMode()) {
			boolean idle = this.scheduler.awaitIdle(30L, TimeUnit.SECONDS, () -> {
				ChunkLoadQueue.runBlockingLoads();
				MainThreadCalls.serve();
			});
			if (!idle) {
				Apollo.LOGGER.error("Apollo region workers missed the tick barrier; halting the server");
				this.scheduler.stopAccepting();
				this.server.halt(false);
			}
		}
		if (this.config.debug) {
			runOwnershipSelfTest();
		}
		this.global.endTick();
	}

	public void onChunkLoad(ServerLevel level, LevelChunk chunk) {
		if (!this.running) {
			return;
		}
		ChunkPos pos = chunk.getPos();
		regionizer(level).addChunk(pos.x(), pos.z());
	}

	public void onChunkUnload(ServerLevel level, LevelChunk chunk) {
		if (!this.running) {
			return;
		}
		ChunkPos pos = chunk.getPos();
		regionizer(level).removeChunk(pos.x(), pos.z());
	}

	public void onEntityLoad(ServerLevel level, Entity entity) {
		if (!this.running) {
			return;
		}
		regionizer(level).trackEntity(entity);
	}

	public void onEntityUnload(ServerLevel level, Entity entity) {
		if (!this.running) {
			return;
		}
		regionizer(level).untrackEntity(entity);
	}

	public void onEntityMoved(Entity entity, ChunkPos from, ChunkPos to) {
		if (!this.running || !(entity.level() instanceof ServerLevel level) || from.equals(to)) {
			return;
		}
		regionizer(level).moveEntity(entity, from, to);
	}

	private void runOwnershipSelfTest() {
		if (this.ownershipSelfTestDone || !this.config.ownershipStrict) {
			return;
		}
		List<Region> regions = allRegions();
		if (regions.isEmpty() || regions.getFirst().data().chunkCount() == 0) {
			return;
		}
		Region first = regions.getFirst();
		long chunkKey = first.data().snapshotChunks()[0];
		ChunkPos owned = ChunkPos.unpack(chunkKey);
		ChunkPos pos = new ChunkPos(owned.x() + 512, owned.z() + 512);
		dev.apollo.schedule.TickContext.enterRegion(first, this.global.snapshot());
		try {
			dev.apollo.ownership.Ownership.checkChunk(first.level(), pos, "ownership-self-test");
			Apollo.LOGGER.error("Ownership self-test failed: cross-region mutation was allowed");
		} catch (dev.apollo.ownership.OwnershipViolation expected) {
			Apollo.LOGGER.info("Ownership self-test passed: {}", expected.getMessage());
			this.ownershipSelfTestDone = true;
		} finally {
			dev.apollo.schedule.TickContext.enterGlobal(this.global.snapshot());
		}
	}

	public void syncAllLevels() {
		for (ServerLevel level : this.server.getAllLevels()) {
			syncLevel(level);
		}
	}

	public void rescanAllEntities() {
		for (ServerLevel level : this.server.getAllLevels()) {
			regionizer(level).rescanLoadedEntities();
		}
	}

	public void rescanAllBlockEntityTickers() {
		for (ServerLevel level : this.server.getAllLevels()) {
			regionizer(level).rescanLoadedBlockEntityTickers();
		}
	}

	private void ensureSpawnChunks() {
		for (ServerLevel level : this.server.getAllLevels()) {
			if (level.getChunkSource().getLoadedChunksCount() > 0) {
				continue;
			}
			BlockPos spawn = level.getRespawnData().pos();
			level.getChunk(spawn.getX() >> 4, spawn.getZ() >> 4);
		}
	}

	public void syncLevel(ServerLevel level) {
		Regionizer regionizer = regionizer(level);
		ChunkMapAccessor chunkMap = (ChunkMapAccessor) level.getChunkSource().chunkMap;
		syncHolders(regionizer, chunkMap.apollo$getUpdatingChunkMap());
		syncHolders(regionizer, chunkMap.apollo$getVisibleChunkMap());
	}

	private static void syncHolders(Regionizer regionizer, Long2ObjectLinkedOpenHashMap<ChunkHolder> holders) {
		if (holders == null) {
			return;
		}
		ObjectIterator<ChunkHolder> iterator = holders.values().iterator();
		while (iterator.hasNext()) {
			ChunkHolder holder = iterator.next();
			ChunkPos pos = holder.getPos();
			regionizer.addChunk(pos.x(), pos.z());
		}
	}
}
