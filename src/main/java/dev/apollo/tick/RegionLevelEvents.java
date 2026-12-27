package dev.apollo.tick;

import dev.apollo.mixin.accessor.RaidsAccessor;
import dev.apollo.mixin.accessor.ServerLevelAccessor;
import dev.apollo.region.Region;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raids;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.dimension.end.EnderDragonFight;

public final class RegionLevelEvents {
	private RegionLevelEvents() {
	}

	public static void tick(Region region) {
		ServerLevel level = region.level();
		if (!level.tickRateManager().runsNormally()) {
			return;
		}
		tickRaids(region, level);
		tickDragon(region, level);
	}

	private static void tickRaids(Region region, ServerLevel level) {
		Raids raids = ((ServerLevelAccessor) level).apollo$raids();
		if (raids == null) {
			return;
		}
		RaidsAccessor accessor = (RaidsAccessor) raids;
		synchronized (raids) {
			for (Raid raid : accessor.apollo$raidMap().values()) {
				if (raid.isStopped()) {
					continue;
				}
				ChunkPos center = ChunkPos.containing(raid.getCenter());
				if (region.data().snapshotContains(center.pack())) {
					raid.tick(level);
				}
			}
		}
	}

	private static void tickDragon(Region region, ServerLevel level) {
		EnderDragonFight fight = ((ServerLevelAccessor) level).apollo$dragonFight();
		if (fight == null) {
			return;
		}
		if (region.data().snapshotContains(ChunkPos.pack(0, 0))) {
			fight.tick();
		}
	}
}
