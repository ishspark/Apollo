package dev.apollo.access;

import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.mixin.accessor.ServerChunkCacheInvoker;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;

public final class ChunkLoadQueue {
	private static final Set<String> PENDING = ConcurrentHashMap.newKeySet();

	private static final int MAX_PENDING = 64;

	private ChunkLoadQueue() {
	}

	public static void request(ServerChunkCache cache, int x, int z, ChunkStatus status) {
		String key = System.identityHashCode(cache) + ":" + ChunkPos.pack(x, z) + ":" + status;
		// Limite: troppe richieste insieme intasano il main thread. Si riprova alla lettura successiva.
		if (PENDING.size() >= MAX_PENDING || !PENDING.add(key)) {
			return;
		}
		Runnable load = () -> ((ServerChunkCacheInvoker) cache)
			.apollo$getChunkFutureMainThread(x, z, status, true)
			.whenComplete((result, error) -> PENDING.remove(key));
		if (!ApolloKernel.isRunning() || Thread.currentThread() == ((dev.apollo.mixin.accessor.ServerChunkCacheAccessor) cache).apollo$mainThread()) {
			load.run();
			return;
		}
		ApolloKernel.get().server().execute(() -> {
			try {
				load.run();
			} catch (Throwable t) {
				PENDING.remove(key);
				throw t;
			}
		});
	}
}
