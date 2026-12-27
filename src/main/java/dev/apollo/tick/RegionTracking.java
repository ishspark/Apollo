package dev.apollo.tick;

import dev.apollo.mixin.accessor.ChunkMapAccessor;
import dev.apollo.mixin.accessor.ChunkMapTrackedEntityAccessor;
import dev.apollo.region.Region;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

public final class RegionTracking {
	private RegionTracking() {
	}

	public static void tick(Region region) {
		ServerLevel level = region.level();
		ChunkMap chunkMap = level.getChunkSource().chunkMap;
		ChunkMapAccessor accessor = (ChunkMapAccessor) chunkMap;
		synchronized (chunkMap.getDistanceManager()) {
			synchronized (chunkMap) {
				for (Object tracked : accessor.apollo$entityMap().values()) {
					ChunkMapTrackedEntityAccessor trackedEntity = (ChunkMapTrackedEntityAccessor) tracked;
					Entity entity = trackedEntity.apollo$entity();
					if (entity == null || !region.data().entities().contains(entity)) {
						continue;
					}
					if (!region.data().snapshotContains(entity.chunkPosition().pack())) {
						continue;
					}
					trackedEntity.apollo$sendChanges();
				}
			}
		}
	}
}
