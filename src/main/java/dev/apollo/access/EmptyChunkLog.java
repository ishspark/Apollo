package dev.apollo.access;

import dev.apollo.Apollo;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

public final class EmptyChunkLog {
	private static final long INTERVAL_NANOS = 10_000_000_000L;
	private static final Map<Long, Long> LAST_LOG = new ConcurrentHashMap<>();
	private static final AtomicLong MISSES = new AtomicLong();

	private EmptyChunkLog() {
	}

	public static void warn(ServerLevel level, int chunkX, int chunkZ, boolean write) {
		long misses = MISSES.incrementAndGet();
		long key = ChunkPos.pack(chunkX, chunkZ) ^ ((long) System.identityHashCode(level) << 32);
		long now = System.nanoTime();
		Long previous = LAST_LOG.get(key);
		if (previous != null && now - previous < INTERVAL_NANOS) {
			return;
		}
		LAST_LOG.put(key, now);
		Apollo.LOGGER.warn(
			"Apollo worker used EmptyLevelChunk at {} [{}, {}] thread={} write={} misses={}",
			level.dimension().identifier(),
			chunkX,
			chunkZ,
			Thread.currentThread().getName(),
			write,
			misses
		);
	}
}
