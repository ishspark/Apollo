package dev.apollo.tick;

/**
 * Orologio dei tick programmati di un chunk: orario del server meno i tick che la region ha saltato.
 * Sta nel chunk, quindi resta valido anche quando le region si uniscono o si separano.
 */
public final class TickClock {
	private static final long NEVER = Long.MIN_VALUE;

	private long lag;
	private long lastRun = NEVER;

	public synchronized long time(long gameTime) {
		return gameTime - this.lag - missed(gameTime);
	}

	/** Chiamato quando la region esegue un tick per questo chunk. */
	public synchronized void advance(long gameTime) {
		this.lag += missed(gameTime);
		this.lastRun = gameTime;
	}

	private long missed(long gameTime) {
		return this.lastRun == NEVER ? 0L : Math.max(0L, gameTime - this.lastRun - 1L);
	}
}
