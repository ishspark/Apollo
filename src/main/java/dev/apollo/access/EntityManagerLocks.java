package dev.apollo.access;

import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.mixin.accessor.ServerLevelAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;

public final class EntityManagerLocks {
	private EntityManagerLocks() {
	}

	public static Object distanceManager(Object manager) {
		if (!ApolloKernel.isRunning()) {
			return manager;
		}
		for (ServerLevel level : ApolloKernel.get().server().getAllLevels()) {
			PersistentEntitySectionManager<?> entityManager = ((ServerLevelAccessor) level).apollo$entityManager();
			if (entityManager == manager) {
				return level.getChunkSource().chunkMap.getDistanceManager();
			}
		}
		return manager;
	}
}
