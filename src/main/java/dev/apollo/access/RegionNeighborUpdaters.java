package dev.apollo.access;

import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.region.Region;
import dev.apollo.schedule.TickContext;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.redstone.CollectingNeighborUpdater;

public final class RegionNeighborUpdaters {
	private static final Map<ServerLevel, Map<Long, CollectingNeighborUpdater>> UPDATERS = new ConcurrentHashMap<>();

	private RegionNeighborUpdaters() {
	}

	public static CollectingNeighborUpdater current(Level level) {
		if (!ApolloKernel.isRunning() || !(level instanceof ServerLevel serverLevel)) {
			return null;
		}
		TickContext context = TickContext.current();
		if (context == null || !context.isRegion() || context.region() == null) {
			return null;
		}
		Region region = context.region();
		if (region.level() != serverLevel) {
			return null;
		}
		return UPDATERS
			.computeIfAbsent(serverLevel, ignored -> new ConcurrentHashMap<>())
			.computeIfAbsent(region.id(), ignored -> new CollectingNeighborUpdater(serverLevel, serverLevel.getServer().getMaxChainedNeighborUpdates()));
	}

	public static void remove(ServerLevel level, long regionId) {
		Map<Long, CollectingNeighborUpdater> byRegion = UPDATERS.get(level);
		if (byRegion != null) {
			byRegion.remove(regionId);
		}
	}

	public static void clearLevel(ServerLevel level) {
		UPDATERS.remove(level);
	}
}
