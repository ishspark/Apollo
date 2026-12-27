package dev.apollo.track;

import dev.apollo.bootstrap.ApolloKernel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;

public final class EntityRegionTracker {
	private EntityRegionTracker() {
	}

	public static ChunkPos rehome(Entity entity, ChunkPos lastChunk) {
		if (!ApolloKernel.isRunning()) {
			return lastChunk;
		}
		ChunkPos current = entity.chunkPosition();
		if (lastChunk == null) {
			return current;
		}
		if (!lastChunk.equals(current)) {
			ApolloKernel.get().onEntityMoved(entity, lastChunk, current);
		}
		return current;
	}
}
