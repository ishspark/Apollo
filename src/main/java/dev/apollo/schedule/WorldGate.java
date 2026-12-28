package dev.apollo.schedule;

/** Permette al main thread di mettere in pausa tutti i worker mentre modifica il mondo. */
public final class WorldGate {
	private int active;
	private boolean closed;

	/** Il worker inizia (o riprende) a lavorare sul mondo. */
	public synchronized void enter() {
		boolean interrupted = false;
		while (this.closed) {
			try {
				wait();
			} catch (InterruptedException e) {
				interrupted = true;
			}
		}
		this.active++;
		if (interrupted) {
			Thread.currentThread().interrupt();
		}
	}

	/** Il worker ha finito, oppure si ferma ad aspettare il main thread. */
	public synchronized void exit() {
		this.active--;
		notifyAll();
	}

	public synchronized void close() {
		this.closed = true;
	}

	public synchronized void open() {
		this.closed = false;
		notifyAll();
	}

	/** True se tutti i worker si sono fermati entro il tempo dato. */
	public synchronized boolean awaitQuiet(long millis) {
		long deadline = System.nanoTime() + millis * 1_000_000L;
		while (this.active > 0) {
			long remaining = (deadline - System.nanoTime()) / 1_000_000L;
			if (remaining <= 0L) {
				return false;
			}
			try {
				wait(remaining);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				return false;
			}
		}
		return true;
	}
}
