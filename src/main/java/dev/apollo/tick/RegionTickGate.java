package dev.apollo.tick;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.ownership.Ownership;
import dev.apollo.schedule.TickContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.LevelChunk;

public final class RegionTickGate {
	private RegionTickGate() {
	}

	public static void tickChunk(LevelChunk chunk, int tickSpeed, Operation<Void> original) {
		if (ApolloKernel.isRunning()) {
			TickContext context = TickContext.current();
			if (context == null || context.isGlobal()) {
				return;
			}
			if (!Ownership.ownsChunk(chunk)) {
				return;
			}
		}
		original.call(chunk, tickSpeed);
	}

	public static void tickNonPassenger(Entity entity, Operation<Void> original) {
		if (ApolloKernel.isRunning()) {
			TickContext context = TickContext.current();
			if (context != null && context.isGlobal()) {
				return;
			}
			if (context != null && context.isRegion()) {
				Ownership.checkEntity(entity);
			}
		}
		original.call(entity);
	}

	public static void checkDespawn(Entity entity, Operation<Void> original) {
		if (ApolloKernel.isRunning()) {
			TickContext context = TickContext.current();
			if (context == null || context.isGlobal()) {
				return;
			}
		}
		original.call(entity);
	}

	public static boolean skipGlobalScheduledWork() {
		if (!ApolloKernel.isRunning()) {
			return false;
		}
		TickContext context = TickContext.current();
		return context == null || context.isGlobal();
	}
}
