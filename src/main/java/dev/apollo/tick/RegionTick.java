package dev.apollo.tick;

import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.global.GlobalSnapshot;
import dev.apollo.region.Region;
import dev.apollo.schedule.TickContext;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

public final class RegionTick {
	private RegionTick() {
	}

	public static void tick(Region region) {
		if (!region.tryMarkTicking()) {
			return;
		}

		ServerLevel level = region.level();
		GlobalSnapshot snapshot = ApolloKernel.get().global().snapshot();
		TickContext.enterRegion(region, snapshot);
		long start = System.nanoTime();
		try {
			region.mailbox().drain();
			region.data().beginTick();
			collectOwnedChunks(region);
			snapshotEntityTicking(region);
			dev.apollo.region.BorderSnapshot.capture(region);
			tickOwnedScheduled(region);
			RegionSpawning.tick(region);
			RegionLevelEvents.tick(region);
			tickOwnedChunks(region, snapshot);
			RegionScheduledTicks.tickBlockEvents(region);
			tickOwnedEntities(region);
			tickOwnedBlockEntities(region);
			RegionPlayerTick.tickPlayers(region);
			RegionTracking.tick(region);
			int catchUp = region.catchUpTicks();
			if (catchUp > 0) {
				region.setCatchUpTicks(catchUp - 1);
				tickOwnedEntities(region);
			}
		} finally {
			long duration = System.nanoTime() - start;
			region.setLastTickNanos(duration);
			region.stats().record(start, duration);
			dev.apollo.schedule.RegionSnapshot.publish(region);
			region.markNotTicking();
			ApolloKernel.get().regionizer(level).flushDeferredRemovals();
			TickContext.exit();
			ApolloKernel.get().astrom().afterRegionTick(region);
		}
	}

	private static void collectOwnedChunks(Region region) {
		ServerLevel level = region.level();
		for (long chunkKey : region.data().chunkSnapshot()) {
			ChunkPos pos = ChunkPos.unpack(chunkKey);
			LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x(), pos.z());
			if (chunk != null) {
				region.data().tickingChunks().add(chunk);
			} else {
				dev.apollo.access.ChunkNowGate.requestLoad(level.getChunkSource(), pos.x(), pos.z(), net.minecraft.world.level.chunk.status.ChunkStatus.FULL);
			}
		}
	}

	private static void snapshotEntityTicking(Region region) {
		ServerLevel level = region.level();
		for (long chunkKey : region.data().chunkSnapshot()) {
			if (level.getChunkSource().chunkMap.getDistanceManager().inEntityTickingRange(chunkKey)) {
				region.data().entityTickingChunks().add(chunkKey);
			}
		}
	}

	private static void tickOwnedScheduled(Region region) {
		RegionScheduledTicks.tick(region);
	}

	private static void tickOwnedChunks(Region region, GlobalSnapshot snapshot) {
		ServerLevel level = region.level();
		if (!level.tickRateManager().runsNormally()) {
			return;
		}
		int tickSpeed = snapshot.randomTickSpeed();
		for (LevelChunk chunk : region.data().tickingChunks()) {
			level.tickChunk(chunk, tickSpeed);
		}
	}

	private static void tickOwnedEntities(Region region) {
		ServerLevel level = region.level();
		TickRateManager tickRateManager = level.tickRateManager();
		List<Entity> entities = new ArrayList<>(region.data().entities());
		for (Entity entity : entities) {
			if (entity.isRemoved()) {
				region.data().entities().remove(entity);
				continue;
			}
			if (entity instanceof dev.apollo.duck.ApolloEntityDuck duck && duck.apollo$isTeleporting()) {
				continue;
			}
			if (!region.data().snapshotContains(entity.chunkPosition().pack())) {
				continue;
			}
			if (tickRateManager.isEntityFrozen(entity)) {
				continue;
			}
			entity.checkDespawn();
			if (entity instanceof ServerPlayer player && player.connection == null) {
				continue;
			}
			if (entity instanceof ServerPlayer || region.data().isEntityTicking(entity.chunkPosition().pack())) {
				Entity vehicle = entity.getVehicle();
				if (vehicle != null) {
					if (!vehicle.isRemoved() && vehicle.hasPassenger(entity)) {
						continue;
					}
					entity.stopRiding();
				}
				level.guardEntityTick(level::tickNonPassenger, entity);
			}
		}
	}

	private static void tickOwnedBlockEntities(Region region) {
		ServerLevel level = region.level();
		boolean tick = level.tickRateManager().runsNormally();
		List<TickingBlockEntity> tickers = new ArrayList<>(region.data().blockEntityTickers());
		for (TickingBlockEntity ticker : tickers) {
			if (ticker.isRemoved()) {
				region.data().blockEntityTickers().remove(ticker);
				continue;
			}
			if (!region.data().snapshotContains(ChunkPos.containing(ticker.getPos()).pack())) {
				continue;
			}
			if (tick && level.shouldTickBlocksAt(ticker.getPos())) {
				ticker.tick();
			}
		}
	}
}
