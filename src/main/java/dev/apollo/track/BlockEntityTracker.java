package dev.apollo.track;

import dev.apollo.bootstrap.ApolloKernel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;

public final class BlockEntityTracker {
	private BlockEntityTracker() {
	}

	public static void track(Level level, TickingBlockEntity ticker) {
		if (ApolloKernel.isRunning() && level instanceof ServerLevel serverLevel) {
			ApolloKernel.get().regionizer(serverLevel).trackBlockEntityTicker(ticker);
		}
	}

	public static boolean addTicker(Level level, TickingBlockEntity ticker, com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		if (!ApolloKernel.isRunning() || !(level instanceof ServerLevel serverLevel)) {
			original.call(ticker);
			return true;
		}
		if (Thread.currentThread() != ApolloKernel.get().server().getRunningThread()) {
			track(level, ticker);
			ApolloKernel.get().regionizer(serverLevel).enqueueVanillaTicker(ticker);
			return true;
		}
		original.call(ticker);
		track(level, ticker);
		return true;
	}
}
