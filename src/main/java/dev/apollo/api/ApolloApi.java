package dev.apollo.api;

import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.region.Region;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

public final class ApolloApi {
	private ApolloApi() {
	}

	public static boolean isRunning() {
		return ApolloKernel.isRunning();
	}

	public static long regionIdAt(ServerLevel level, ChunkPos pos) {
		if (!ApolloKernel.isRunning()) {
			return -1L;
		}
		Region region = ApolloKernel.get().regionizer(level).regionAt(pos);
		return region == null ? -1L : region.id();
	}

	public static void runOnRegion(ServerLevel level, ChunkPos pos, Runnable task) {
		if (!ApolloKernel.isRunning()) {
			task.run();
			return;
		}
		Region region = ApolloKernel.get().regionizer(level).regionAt(pos);
		if (region == null || region.isDead()) {
			ApolloKernel.get().global().enqueue(task);
			return;
		}
		region.mailbox().enqueue(task);
	}

	public static void runGlobal(Runnable task) {
		if (!ApolloKernel.isRunning()) {
			task.run();
			return;
		}
		ApolloKernel.get().global().enqueue(task);
	}
}
