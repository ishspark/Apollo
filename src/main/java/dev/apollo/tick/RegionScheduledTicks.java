package dev.apollo.tick;

import dev.apollo.duck.ApolloTickClockDuck;
import dev.apollo.mixin.accessor.LevelTicksAccessor;
import dev.apollo.mixin.accessor.ServerLevelAccessor;
import dev.apollo.region.Region;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockEventData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickContainerAccess;

public final class RegionScheduledTicks {
	private static final int MAX_TICKS = 65536;

	private RegionScheduledTicks() {
	}

	public static void tick(Region region) {
		ServerLevel level = region.level();
		if (!level.tickRateManager().runsNormally()) {
			return;
		}
		long gameTime = level.getGameTime();
		ServerLevelAccessor accessor = (ServerLevelAccessor) level;
		forgetPrevious(accessor.apollo$blockTicks(), region.lastBlockTicks());
		forgetPrevious(accessor.apollo$fluidTicks(), region.lastFluidTicks());
		List<ScheduledTick<Block>> blockWork = collectBlockTicks(region, level, accessor, gameTime);
		List<ScheduledTick<Fluid>> fluidWork = collectFluidTicks(region, level, accessor, gameTime);
		sortByPriority(blockWork);
		sortByPriority(fluidWork);
		markWillTick(accessor.apollo$blockTicks(), blockWork);
		markWillTick(accessor.apollo$fluidTicks(), fluidWork);
		try {
			for (ScheduledTick<Block> tick : blockWork) {
				// Un errore non deve far perdere tutti i tick successivi (gia' tolti dal chunk).
				try {
					accessor.apollo$tickBlock(tick.pos(), tick.type());
				} catch (RuntimeException e) {
					dev.apollo.Apollo.LOGGER.error("Block tick failed at {}", tick.pos(), e);
				}
			}
			for (ScheduledTick<Fluid> tick : fluidWork) {
				try {
					accessor.apollo$tickFluid(tick.pos(), tick.type());
				} catch (RuntimeException e) {
					dev.apollo.Apollo.LOGGER.error("Fluid tick failed at {}", tick.pos(), e);
				}
			}
		} finally {
			finishWillTick(accessor.apollo$blockTicks(), blockWork);
			finishWillTick(accessor.apollo$fluidTicks(), fluidWork);
			region.setLastBlockTicks(blockWork);
			region.setLastFluidTicks(fluidWork);
		}
	}

	// Come vanilla: priorita' e ordine di creazione anche tra chunk diversi (serve alla redstone).
	private static <T> void sortByPriority(List<ScheduledTick<T>> work) {
		work.sort((a, b) -> {
			int byPriority = a.priority().compareTo(b.priority());
			return byPriority != 0 ? byPriority : Long.compare(a.subTickOrder(), b.subTickOrder());
		});
	}

	public static void tickBlockEvents(Region region) {
		ServerLevel level = region.level();
		if (!level.tickRateManager().runsNormally()) {
			return;
		}
		runBlockEvents(region, (ServerLevelAccessor) level);
	}

	private static List<ScheduledTick<Block>> collectBlockTicks(Region region, ServerLevel level, ServerLevelAccessor accessor, long gameTime) {
		List<ScheduledTick<Block>> work = new ArrayList<>();
		List<LevelChunk> tickable = tickableChunks(region, level);
		synchronized (accessor.apollo$blockTicks()) {
			int remaining = MAX_TICKS;
			for (LevelChunk chunk : tickable) {
				remaining -= collectFromContainer(chunk.getBlockTicks(), gameTime, remaining, work);
				if (remaining <= 0) {
					break;
				}
			}
		}
		return work;
	}

	private static List<ScheduledTick<Fluid>> collectFluidTicks(Region region, ServerLevel level, ServerLevelAccessor accessor, long gameTime) {
		List<ScheduledTick<Fluid>> work = new ArrayList<>();
		List<LevelChunk> tickable = tickableChunks(region, level);
		synchronized (accessor.apollo$fluidTicks()) {
			int remaining = MAX_TICKS;
			for (LevelChunk chunk : tickable) {
				remaining -= collectFromContainer(chunk.getFluidTicks(), gameTime, remaining, work);
				if (remaining <= 0) {
					break;
				}
			}
		}
		return work;
	}

	private static List<LevelChunk> tickableChunks(Region region, ServerLevel level) {
		List<LevelChunk> tickable = new ArrayList<>();
		for (LevelChunk chunk : region.data().tickingChunks()) {
			if (level.shouldTickBlocksAt(chunk.getPos().pack())) {
				tickable.add(chunk);
			}
		}
		return tickable;
	}

	private static <T> void markWillTick(LevelTicks<T> ticks, List<ScheduledTick<T>> work) {
		synchronized (ticks) {
			LevelTicksAccessor<T> accessor = (LevelTicksAccessor<T>) ticks;
			accessor.apollo$toRunThisTick().addAll(work);
			accessor.apollo$toRunThisTickSet().addAll(work);
		}
	}

	private static <T> void finishWillTick(LevelTicks<T> ticks, List<ScheduledTick<T>> work) {
		synchronized (ticks) {
			LevelTicksAccessor<T> accessor = (LevelTicksAccessor<T>) ticks;
			accessor.apollo$toRunThisTick().removeAll(work);
			accessor.apollo$alreadyRunThisTick().addAll(work);
			accessor.apollo$toRunThisTickSet().removeAll(work);
		}
	}

	private static <T> void forgetPrevious(LevelTicks<T> ticks, List<ScheduledTick<T>> previous) {
		if (previous == null || previous.isEmpty()) {
			return;
		}
		synchronized (ticks) {
			((LevelTicksAccessor<T>) ticks).apollo$alreadyRunThisTick().removeAll(previous);
		}
	}

	private static <T> int collectFromContainer(TickContainerAccess<T> container, long gameTime, int remaining, List<ScheduledTick<T>> work) {
		if (!(container instanceof LevelChunkTicks<T> ticks)) {
			return 0;
		}
		// L'orario e' quello del chunk, non quello del server.
		long chunkTime = ((ApolloTickClockDuck) (Object) ticks).apollo$clock().time(gameTime);
		int ran = 0;
		while (ran < remaining) {
			ScheduledTick<T> next = ticks.peek();
			if (next == null || next.triggerTick() > chunkTime) {
				break;
			}
			ticks.poll();
			work.add(next);
			ran++;
		}
		return ran;
	}

	private static void runBlockEvents(Region region, ServerLevelAccessor accessor) {
		ServerLevel level = region.level();
		var events = accessor.apollo$blockEvents();
		List<BlockEventData> owned = new ArrayList<>();
		List<BlockEventData> deferred = new ArrayList<>();
		synchronized (events) {
			Iterator<BlockEventData> iterator = events.iterator();
			while (iterator.hasNext()) {
				BlockEventData eventData = iterator.next();
				ChunkPos pos = ChunkPos.containing(eventData.pos());
				if (!region.data().snapshotContains(pos.pack())) {
					continue;
				}
				iterator.remove();
				owned.add(eventData);
			}
		}
		for (BlockEventData eventData : owned) {
			if (!level.shouldTickBlocksAt(eventData.pos())) {
				deferred.add(eventData);
				continue;
			}
			if (accessor.apollo$doBlockEvent(eventData)) {
				level.getServer()
					.getPlayerList()
					.broadcast(
						null,
						eventData.pos().getX(),
						eventData.pos().getY(),
						eventData.pos().getZ(),
						64.0,
						level.dimension(),
						new ClientboundBlockEventPacket(eventData.pos(), eventData.block(), eventData.paramA(), eventData.paramB())
					);
			}
		}
		if (!deferred.isEmpty()) {
			synchronized (events) {
				events.addAll(deferred);
			}
		}
	}

	public static void enqueueBlockEvent(ServerLevel level, BlockPos pos, Block block, int paramA, int paramB) {
		ServerLevelAccessor accessor = (ServerLevelAccessor) level;
		var events = accessor.apollo$blockEvents();
		synchronized (events) {
			events.add(new BlockEventData(pos.immutable(), block, paramA, paramB));
		}
	}
}
