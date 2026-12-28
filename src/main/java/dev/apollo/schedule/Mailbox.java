package dev.apollo.schedule;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

public final class Mailbox {
	public enum Priority {
		PACKET,
		TELEPORT,
		NORMAL
	}

	private final ConcurrentLinkedQueue<Runnable> packets = new ConcurrentLinkedQueue<>();
	private final ConcurrentLinkedQueue<Runnable> teleports = new ConcurrentLinkedQueue<>();
	private final ConcurrentLinkedQueue<Runnable> normal = new ConcurrentLinkedQueue<>();
	private final AtomicInteger pending = new AtomicInteger();

	private Mailbox forwardTo;

	public void enqueue(Runnable task) {
		enqueue(Priority.NORMAL, task);
	}

	public synchronized void enqueue(Priority priority, Runnable task) {
		if (this.forwardTo != null) {
			this.forwardTo.enqueue(priority, task);
			return;
		}
		queue(priority).add(task);
		this.pending.incrementAndGet();
	}

	public int drain() {
		int ran = 0;
		ran += drain(this.packets);
		ran += drain(this.teleports);
		ran += drain(this.normal);
		return ran;
	}

	/** Sposta le operazioni in coda, e quelle che arriveranno dopo, in un'altra mailbox. */
	public synchronized void closeInto(Mailbox other) {
		if (this.forwardTo != null) {
			return;
		}
		this.forwardTo = other;
		transferTo(other);
	}

	public synchronized void transferTo(Mailbox other) {
		transfer(this.packets, other, Priority.PACKET);
		transfer(this.teleports, other, Priority.TELEPORT);
		transfer(this.normal, other, Priority.NORMAL);
	}

	public boolean isEmpty() {
		return this.pending.get() == 0;
	}

	public int pending() {
		return this.pending.get();
	}

	public void clear() {
		this.packets.clear();
		this.teleports.clear();
		this.normal.clear();
		this.pending.set(0);
	}

	private ConcurrentLinkedQueue<Runnable> queue(Priority priority) {
		return switch (priority) {
			case PACKET -> this.packets;
			case TELEPORT -> this.teleports;
			case NORMAL -> this.normal;
		};
	}

	private int drain(ConcurrentLinkedQueue<Runnable> queue) {
		int ran = 0;
		Runnable task;
		// Solo i task gia' presenti: uno che si rimette in coda non blocca il tick.
		for (int remaining = queue.size(); remaining > 0 && (task = queue.poll()) != null; remaining--) {
			this.pending.decrementAndGet();
			try {
				task.run();
			} catch (RuntimeException e) {
				dev.apollo.Apollo.LOGGER.error("Mailbox task failed", e);
			}
			ran++;
		}
		return ran;
	}

	private void transfer(ConcurrentLinkedQueue<Runnable> queue, Mailbox other, Priority priority) {
		Runnable task;
		while ((task = queue.poll()) != null) {
			this.pending.decrementAndGet();
			other.enqueue(priority, task);
		}
	}
}
