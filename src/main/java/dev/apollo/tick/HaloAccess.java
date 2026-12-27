package dev.apollo.tick;

import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.region.Region;
import dev.apollo.schedule.TickContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

public final class HaloAccess {
	private HaloAccess() {
	}

	public static BlockState getBlockState(ServerLevel level, BlockPos pos) {
		if (!ApolloKernel.isRunning()) {
			return null;
		}
		TickContext context = TickContext.current();
		if (context == null || !context.isRegion()) {
			return null;
		}
		Region current = context.region();
		Region owner = ApolloKernel.get().regionizer(level).regionAt(ChunkPos.containing(pos));
		if (owner == null || owner == current) {
			return null;
		}
		return owner.borderSnapshot().getBlockState(pos);
	}

	public static FluidState getFluidState(ServerLevel level, BlockPos pos) {
		if (!ApolloKernel.isRunning()) {
			return null;
		}
		TickContext context = TickContext.current();
		if (context == null || !context.isRegion()) {
			return null;
		}
		Region current = context.region();
		Region owner = ApolloKernel.get().regionizer(level).regionAt(ChunkPos.containing(pos));
		if (owner == null || owner == current) {
			return null;
		}
		return owner.borderSnapshot().getFluidState(pos);
	}

	public static boolean canTickWithNeighbors(Region region) {
		if (!ApolloKernel.get().config().haloParallel || region.borderWrite()) {
			return false;
		}
		for (Region neighbor : ApolloKernel.get().regionizer(region.level()).neighbors(region)) {
			if (neighbor.borderWrite() && neighbor.isTicking()) {
				return false;
			}
		}
		return true;
	}
}
