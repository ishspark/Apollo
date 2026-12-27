package dev.apollo.global;

import dev.apollo.mixin.accessor.MinecraftServerAccessor;
import java.util.function.BooleanSupplier;
import net.minecraft.CrashReport;
import net.minecraft.ReportedException;
import net.minecraft.gametest.framework.GameTestTicker;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;

public final class GlobalTick {
	private GlobalTick() {
	}

	public static void runTickChildren(MinecraftServer server, BooleanSupplier haveTime) {
		if (dev.apollo.bootstrap.ApolloKernel.isRunning()) {
			dev.apollo.bootstrap.ApolloKernel.get().onGlobalTickStart();
		}
		try {
			tickChildren(server, haveTime);
		} finally {
			if (dev.apollo.bootstrap.ApolloKernel.isRunning()) {
				dev.apollo.bootstrap.ApolloKernel.get().onGlobalTickEnd();
			}
		}
	}

	public static void tickChildren(MinecraftServer server, BooleanSupplier haveTime) {
		MinecraftServerAccessor accessor = (MinecraftServerAccessor) server;
		ProfilerFiller profiler = Profiler.get();
		server.getPlayerList().getPlayers().forEach(player -> player.connection.suspendFlushing());
		profiler.push("commandFunctions");
		server.getFunctions().tick();
		profiler.pop();
		if (accessor.apollo$tickRateManager().runsNormally()) {
			profiler.push("clocks");
			accessor.apollo$clockManager().tick();
			profiler.pop();
		}

		if (accessor.apollo$tickCount() % 20 == 0) {
			profiler.push("timeSync");
			server.forceGameTimeSynchronization();
			profiler.pop();
		}

		profiler.push("levels");
		accessor.apollo$updateEffectiveRespawnData();

		for (ServerLevel level : server.getAllLevels()) {
			profiler.push(() -> level + " " + level.dimension().identifier());
			profiler.push("tick");

			try {
				level.tick(haveTime);
			} catch (Throwable t) {
				CrashReport report = CrashReport.forThrowable(t, "Exception ticking world");
				level.fillReportDetails(report);
				throw new ReportedException(report);
			}

			profiler.pop();
			profiler.pop();
		}

		profiler.popPush("connection");
		accessor.apollo$tickConnection();
		profiler.popPush("players");
		accessor.apollo$playerList().tick();
		profiler.popPush("debugSubscribers");
		accessor.apollo$debugSubscribers().tick();
		if (accessor.apollo$tickRateManager().runsNormally()) {
			profiler.popPush("gameTests");
			GameTestTicker.SINGLETON.tick();
		}

		profiler.popPush("server gui refresh");

		for (Runnable tickable : accessor.apollo$tickables()) {
			tickable.run();
		}

		profiler.popPush("send chunks");

		for (ServerPlayer player : accessor.apollo$playerList().getPlayers()) {
			if (!dev.apollo.bootstrap.ApolloKernel.isRunning()) {
				player.connection.chunkSender.sendNextChunks(player);
			}
			player.connection.resumeFlushing();
		}

		profiler.pop();
		accessor.apollo$serverActivityMonitor().tick();
	}
}
