package dev.apollo.tick;

import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.mixin.accessor.ServerChunkCacheAccessor;
import dev.apollo.region.Region;
import java.util.Set;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

/** Ogni region invia ai giocatori i blocchi cambiati nei propri chunk, alla fine del suo tick. */
public final class RegionBroadcast {
	private RegionBroadcast() {
	}

	public static void tick(Region region) {
		ServerChunkCache cache = region.level().getChunkSource();
		Set<ChunkHolder> pending = ((ServerChunkCacheAccessor) cache).apollo$chunkHoldersToBroadcast();
		if (pending.isEmpty()) {
			return;
		}
		// getPlayers legge la mappa dei giocatori, che altri worker modificano quando si muovono.
		synchronized (cache.chunkMap.getDistanceManager()) {
			synchronized (cache.chunkMap) {
				for (ChunkHolder holder : pending) {
					if (region.data().snapshotContains(holder.getPos().pack())) {
						send(pending, holder);
					}
				}
			}
		}
	}

	/** Main thread: invia solo i chunk che nessuna region gestisce. */
	public static void tickUnowned(ServerChunkCache cache) {
		ServerLevel level = (ServerLevel) cache.getLevel();
		Set<ChunkHolder> pending = ((ServerChunkCacheAccessor) cache).apollo$chunkHoldersToBroadcast();
		for (ChunkHolder holder : pending) {
			ChunkPos pos = holder.getPos();
			Region owner = ApolloKernel.get().regionizer(level).regionAtChunk(pos.x(), pos.z());
			if (owner == null || owner.isDead() || !owner.data().snapshotContains(pos.pack())) {
				send(pending, holder);
			}
		}
	}

	private static void send(Set<ChunkHolder> pending, ChunkHolder holder) {
		// Prima si toglie: un cambiamento successivo rimette il chunk in lista.
		if (!pending.remove(holder)) {
			return;
		}
		LevelChunk chunk = holder.getTickingChunk();
		if (chunk != null) {
			holder.broadcastChanges(chunk);
		}
	}
}
