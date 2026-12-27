package dev.apollo.tick;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.schedule.TickContext;

public final class BlockEntityTickGate {
	private BlockEntityTickGate() {
	}

	public static void tick(Operation<Void> original) {
		if (ApolloKernel.isRunning()) {
			TickContext context = TickContext.current();
			if (context == null || context.isGlobal()) {
				return;
			}
		}
		original.call();
	}
}
