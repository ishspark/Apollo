package dev.apollo.schedule;

public final class TickStats {
	private static final int WINDOW = 100;

	private final long[] durationsNanos = new long[WINDOW];
	private final long[] startNanos = new long[WINDOW];
	private int index;
	private int filled;
	private volatile double tps;
	private volatile double msptAvg;
	private volatile double msptMax;
	private volatile long lastDurationNanos;

	public synchronized void record(long startNanoTime, long durationNanos) {
		this.durationsNanos[this.index] = durationNanos;
		this.startNanos[this.index] = startNanoTime;
		this.index = (this.index + 1) % WINDOW;
		if (this.filled < WINDOW) {
			this.filled++;
		}
		this.lastDurationNanos = durationNanos;
		recompute();
	}

	public double tps() {
		return this.tps;
	}

	public double msptAvg() {
		return this.msptAvg;
	}

	public double msptMax() {
		return this.msptMax;
	}

	public long lastDurationNanos() {
		return this.lastDurationNanos;
	}

	public int samples() {
		return this.filled;
	}

	private void recompute() {
		if (this.filled == 0) {
			this.tps = 0.0;
			this.msptAvg = 0.0;
			this.msptMax = 0.0;
			return;
		}

		long total = 0L;
		long max = 0L;
		long oldest = Long.MAX_VALUE;
		long newest = 0L;
		for (int i = 0; i < this.filled; i++) {
			int slot = this.filled < WINDOW ? i : (this.index + i) % WINDOW;
			long duration = this.durationsNanos[slot];
			total += duration;
			if (duration > max) {
				max = duration;
			}
			long start = this.startNanos[slot];
			if (start < oldest) {
				oldest = start;
			}
			if (start > newest) {
				newest = start;
			}
		}

		this.msptAvg = (total / (double) this.filled) / 1_000_000.0;
		this.msptMax = max / 1_000_000.0;
		long span = Math.max(1L, newest - oldest + this.durationsNanos[(this.index + WINDOW - 1) % WINDOW]);
		this.tps = this.filled * 1_000_000_000.0 / span;
	}
}
