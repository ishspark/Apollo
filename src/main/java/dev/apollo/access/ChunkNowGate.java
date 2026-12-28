package dev.apollo.access;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.schedule.TickContext;
import dev.apollo.mixin.accessor.ServerChunkCacheAccessor;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

public final class ChunkNowGate {
	private ChunkNowGate() {
	}

	public static LevelChunk getChunkNow(ServerChunkCache cache, int x, int z, Operation<LevelChunk> original) {
		ServerChunkCacheAccessor accessor = (ServerChunkCacheAccessor) cache;
		if (Thread.currentThread() == accessor.apollo$mainThread()) {
			return original.call(x, z);
		}
		if (!ApolloKernel.isRunning()) {
			return null;
		}
		TickContext context = TickContext.current();
		if (context == null || !context.isRegion()) {
			return null;
		}
		// Come vanilla: getChunkNow controlla soltanto, non carica mai.
		return lookupVisibleFull(accessor, x, z);
	}

	public static ChunkAccess getChunk(
		ServerChunkCache cache,
		int x,
		int z,
		ChunkStatus targetStatus,
		boolean loadOrGenerate,
		Operation<ChunkAccess> original
	) {
		ServerChunkCacheAccessor accessor = (ServerChunkCacheAccessor) cache;
		if (Thread.currentThread() == accessor.apollo$mainThread()) {
			return original.call(x, z, targetStatus, loadOrGenerate);
		}
		if (!ApolloKernel.isRunning()) {
			return original.call(x, z, targetStatus, loadOrGenerate);
		}
		TickContext context = TickContext.current();
		if (context == null || !context.isRegion()) {
			return original.call(x, z, targetStatus, loadOrGenerate);
		}
		ChunkAccess visible = lookupVisible(accessor, x, z, targetStatus);
		if (visible != null || !loadOrGenerate) {
			return visible;
		}
		ChunkAccess loaded = ChunkLoadQueue.loadBlocking(cache, x, z, targetStatus);
		if (loaded == null) {
			requestLoad(cache, x, z, targetStatus);
		}
		return loaded;
	}

	public static LevelChunk lookupVisibleFull(ServerChunkCache cache, int x, int z) {
		return lookupVisibleFull((ServerChunkCacheAccessor) cache, x, z);
	}

	public static void requestLoad(ServerChunkCache cache, int x, int z, ChunkStatus status) {
		ChunkLoadQueue.request(cache, x, z, status);
	}

	private static LevelChunk lookupVisibleFull(ServerChunkCacheAccessor cache, int x, int z) {
		ChunkAccess chunk = lookupVisible(cache, x, z, ChunkStatus.FULL);
		return chunk instanceof LevelChunk levelChunk ? levelChunk : null;
	}

	private static ChunkAccess lookupVisible(ServerChunkCacheAccessor cache, int x, int z, ChunkStatus status) {
		ServerChunkCache chunkCache = (ServerChunkCache) cache;
		long key = ChunkPos.pack(x, z);
		synchronized (chunkCache.chunkMap.getDistanceManager()) {
			synchronized (chunkCache.chunkMap) {
				ChunkHolder holder = cache.apollo$getVisibleChunkIfPresent(key);
				if (holder == null) {
					holder = chunkCache.chunkMap.getUpdatingChunkIfPresent(key);
				}
				if (holder == null) {
					return null;
				}
				return holder.getChunkIfPresent(status);
			}
		}
	}

	public static ServerChunkCache cache(ServerLevel level) {
		return level.getChunkSource();
	}
}
