package dev.apollo.access;

import dev.apollo.Apollo;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.server.level.ServerLevel;

public final class EmptyChunkLog {
	private static final long INTERVAL_NANOS = 10_000_000_000L;
	private static final AtomicLong NEXT_LOG = new AtomicLong(System.nanoTime());
	private static final AtomicLong MISSES = new AtomicLong();

	private EmptyChunkLog() {
	}

	/** Al massimo una riga ogni 10 secondi, con il conteggio totale. */
	public static void warn(ServerLevel level, int chunkX, int chunkZ, boolean chunkAt) {
		long misses = MISSES.incrementAndGet();
		long now = System.nanoTime();
		long next = NEXT_LOG.get();
		if (now - next < 0 || !NEXT_LOG.compareAndSet(next, now + INTERVAL_NANOS)) {
			return;
		}
		Apollo.LOGGER.warn(
			"Apollo: {} letture di chunk non caricati finora (ultimo: {} [{}, {}], getChunkAt={})",
			misses,
			level.dimension().identifier(),
			chunkX,
			chunkZ,
			chunkAt
		);
	}
}
