package dev.apollo.tick;

import dev.apollo.duck.ApolloTickClockDuck;
import dev.apollo.mixin.accessor.LevelTicksAccessor;
import dev.apollo.region.Region;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.ticks.LevelTicks;

public final class RegionClock {
	private RegionClock() {
	}

	/** Orario da usare per un nuovo tick programmato in questa posizione. */
	public static long time(ServerLevel level, BlockPos pos) {
		long gameTime = level.getGameTime();
		LevelTicks<Block> ticks = level.getBlockTicks();
		Object container;
		synchronized (ticks) {
			container = ((LevelTicksAccessor<Block>) ticks).apollo$allContainers().get(ChunkPos.pack(pos));
		}
		return container instanceof ApolloTickClockDuck duck ? duck.apollo$clock().time(gameTime) : gameTime;
	}

	public static void advance(Region region) {
		long gameTime = region.level().getGameTime();
		for (LevelChunk chunk : region.data().tickingChunks()) {
			advance(chunk.getBlockTicks(), gameTime);
			advance(chunk.getFluidTicks(), gameTime);
		}
	}

	private static void advance(Object container, long gameTime) {
		if (container instanceof ApolloTickClockDuck duck) {
			duck.apollo$clock().advance(gameTime);
		}
	}
}
