package dev.apollo.tick;

import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.region.Region;
import net.minecraft.server.level.ServerLevel;

public final class RegionChunkIo {
	private RegionChunkIo() {
	}

	public static void tick(Region region) {
		ServerLevel level = region.level();
		Region first = null;
		for (Region candidate : ApolloKernel.get().regionizer(level).regions()) {
			if (candidate.isDead()) {
				continue;
			}
			if (first == null || candidate.id() < first.id()) {
				first = candidate;
			}
		}
		if (first != region) {
			return;
		}
		synchronized (level.getChunkSource()) {
			level.getChunkSource().tick(() -> true, false);
		}
	}
}
