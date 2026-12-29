package dev.apollo.schedule;

import dev.apollo.region.Region;
import dev.apollo.region.RegionState;
import dev.apollo.tick.HaloAccess;
import dev.apollo.tick.RegionTick;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.server.level.ServerPlayer;

public final class RegionScheduler {
	private final int threads;
	private final Worker[] workers;
	private final PriorityBlockingQueue<ReadyRegion> ready = new PriorityBlockingQueue<>(32, ReadyRegion.ORDER);
	private final Object readyLock = new Object();
	private final ConcurrentLinkedQueue<Region> waiting = new ConcurrentLinkedQueue<>();
	private final Object idleLock = new Object();
	private final AtomicInteger busy = new AtomicInteger();
	private volatile boolean accepting = true;
	private volatile boolean barrierMode = true;
	private volatile long lastWatchdogNanos;
	private final Object lifecycleLock = new Object();
	private final WorldGate gate = new WorldGate();

	public WorldGate gate() {
		return this.gate;
	}

	public boolean accepting() {
		return this.accepting;
	}

	public RegionScheduler(int threads) {
		this.threads = Math.max(1, threads);
		this.workers = new Worker[this.threads];
		for (int i = 0; i < this.threads; i++) {
			Worker worker = new Worker("apollo-region-" + (i + 1));
			this.workers[i] = worker;
			worker.thread.start();
		}
	}

	public int threads() {
		return this.threads;
	}

	public void setBarrierMode(boolean barrierMode) {
		this.barrierMode = barrierMode;
	}

	public boolean barrierMode() {
		return this.barrierMode;
	}

	public void schedule(Region region) {
		synchronized (this.lifecycleLock) {
			if (!this.accepting || region == null || region.isDead() || region.state() == RegionState.TICKING || region.state() == RegionState.TRANSIENT) {
				return;
			}
			if (!region.tryMarkScheduled()) {
				return;
			}
			this.busy.incrementAndGet();
		}
		offer(region);
	}

	private void offer(Region region) {
		if (blockedByNeighbor(region)) {
			synchronized (this.lifecycleLock) {
				if (!this.accepting) {
					region.clearScheduled();
					releaseBusy();
					return;
				}
				this.waiting.add(region);
			}
			wakeWorkers();
			return;
		}
		long startAt = this.barrierMode ? System.nanoTime() : Math.max(System.nanoTime(), region.nextStartNanos());
		ReadyRegion readyRegion = new ReadyRegion(region, startAt, priority(region));
		Worker affinity = affinityWorker(region);
		if (affinity != null) {
			affinity.local.add(readyRegion);
		} else {
			synchronized (this.readyLock) {
				this.ready.add(readyRegion);
			}
		}
		wakeWorkers();
	}

	private void runRegion(Region region) {
		this.gate.enter();
		try {
			runInsideGate(region);
		} finally {
			this.gate.exit();
		}
	}

	private void runInsideGate(Region region) {
		if (!this.accepting || region.isDead()) {
			region.clearScheduled();
			releaseBusy();
			return;
		}
		// Con la barriera unioni e separazioni avvengono comunque a fine tick: non si trattiene nulla.
		if ((!this.barrierMode && region.held()) || !region.tryClaim()) {
			// Occupata o prenotata per un'unione o separazione: riprova tra 1 ms.
			region.setNextStartNanos(System.nanoTime() + 1_000_000L);
			offer(region);
			return;
		}
		try {
			long start = System.nanoTime();
			try {
				region.clearScheduled();
				region.setNextStartNanos(start + region.tickIntervalNanos());
				region.setTickStartedNanos(start);
				region.setPreferredThread(Thread.currentThread().getName());
				RegionTick.tick(region);
			} catch (Throwable t) {
				dev.apollo.Apollo.LOGGER.error("Region {} tick failed", region.id(), t);
				region.markNotTicking();
			} finally {
				region.setTickStartedNanos(0L);
				region.release();
			}
			wakeWaiting();
			// Si riprogramma solo dopo il release, cosi' un altro worker non la trova occupata.
			if (!this.barrierMode && this.accepting && !region.isDead()) {
				region.setNextStartNanos(start + region.tickIntervalNanos());
				schedule(region);
			}
		} finally {
			releaseBusy();
		}
	}

	/** Il main thread aspetta qui i worker e intanto carica i chunk che gli chiedono. */
	public boolean awaitIdle(long timeout, TimeUnit unit, Runnable mainThreadWork) {
		long deadline = System.nanoTime() + unit.toNanos(timeout);
		while (this.busy.get() > 0) {
			mainThreadWork.run();
			wakeWaiting();
			if (System.nanoTime() >= deadline) {
				dev.apollo.Apollo.LOGGER.error("Apollo region workers did not become idle within {} {}", timeout, unit);
				return false;
			}
			synchronized (this.idleLock) {
				if (this.busy.get() > 0) {
					try {
						this.idleLock.wait(1L);
					} catch (InterruptedException interrupted) {
						Thread.currentThread().interrupt();
						return false;
					}
				}
			}
		}
		return true;
	}

	public void stopAccepting() {
		synchronized (this.lifecycleLock) {
			this.accepting = false;
			Region waitingRegion;
			while ((waitingRegion = this.waiting.poll()) != null) {
				waitingRegion.clearScheduled();
				releaseBusy();
			}
		}
		this.gate.open();
		wakeWorkers();
	}

	public boolean shutdownAndAwait(long timeout, TimeUnit unit) {
		stopAccepting();
		wakeWorkers();
		long deadline = System.nanoTime() + unit.toNanos(timeout);
		for (Worker worker : this.workers) {
			long remaining = deadline - System.nanoTime();
			if (remaining <= 0L) {
				break;
			}
			try {
				worker.thread.join(TimeUnit.NANOSECONDS.toMillis(remaining) + 1L);
			} catch (InterruptedException interrupted) {
				Thread.currentThread().interrupt();
				return false;
			}
		}
		for (Worker worker : this.workers) {
			if (worker.thread.isAlive()) {
				worker.thread.interrupt();
				try {
					worker.thread.join(1_000L);
				} catch (InterruptedException interrupted) {
					Thread.currentThread().interrupt();
					return false;
				}
			}
		}
		boolean stopped = true;
		for (Worker worker : this.workers) {
			if (worker.thread.isAlive()) {
				stopped = false;
			}
		}
		if (!stopped) {
			dev.apollo.Apollo.LOGGER.error("Apollo region workers did not stop within {} {}", timeout, unit);
		}
		return stopped;
	}

	public void shutdown() {
		shutdownAndAwait(15L, TimeUnit.SECONDS);
	}

	private void wakeWaiting() {
		List<Region> retry = new ArrayList<>();
		Region region;
		while ((region = this.waiting.poll()) != null) {
			retry.add(region);
		}
		for (Region candidate : retry) {
			if (!this.accepting || candidate.isDead()) {
				candidate.clearScheduled();
				releaseBusy();
				continue;
			}
			offer(candidate);
		}
	}

	private boolean blockedByNeighbor(Region region) {
		if (!dev.apollo.bootstrap.ApolloKernel.isRunning()) {
			return false;
		}
		if (HaloAccess.canTickWithNeighbors(region)) {
			return false;
		}
		for (Region neighbor : dev.apollo.bootstrap.ApolloKernel.get().regionizer(region.level()).neighbors(region)) {
			if (neighbor.isTicking() || neighbor.state() == RegionState.TRANSIENT) {
				return true;
			}
		}
		return false;
	}

	private int priority(Region region) {
		if (hasPlayers(region)) {
			return 0;
		}
		if (region.mailbox().pending() > 0) {
			return 1;
		}
		if (region.score() >= 20.0) {
			return 2;
		}
		return 3;
	}

	private static boolean hasPlayers(Region region) {
		for (var entity : region.data().entities()) {
			if (entity instanceof ServerPlayer) {
				return true;
			}
		}
		return false;
	}

	private Worker affinityWorker(Region region) {
		String preferred = region.preferredThread();
		if (preferred == null) {
			return null;
		}
		for (Worker worker : this.workers) {
			if (preferred.equals(worker.thread.getName())) {
				return worker;
			}
		}
		return null;
	}

	private void wakeWorkers() {
		for (Worker worker : this.workers) {
			LockSupport.unpark(worker.thread);
		}
	}

	private void releaseBusy() {
		if (this.busy.decrementAndGet() == 0) {
			synchronized (this.idleLock) {
				this.idleLock.notifyAll();
			}
		}
	}

	private void watchRegions() {
		long now = System.nanoTime();
		if (now - this.lastWatchdogNanos < 1_000_000_000L) {
			return;
		}
		this.lastWatchdogNanos = now;
		if (!dev.apollo.bootstrap.ApolloKernel.isRunning()) {
			return;
		}
		// Rete di sicurezza: le region in attesa non devono dipendere solo dal tick di altre.
		wakeWaiting();
		for (Region region : dev.apollo.bootstrap.ApolloKernel.get().allRegions()) {
			long started = region.tickStartedNanos();
			if (started != 0L && now - started > 5_000_000_000L) {
				dev.apollo.Apollo.LOGGER.error("Region {} tick exceeded 5s", region.id());
				if (now - started > 15_000_000_000L) {
					dev.apollo.Apollo.LOGGER.error("Region {} is unrecoverable; halting the server", region.id());
					dev.apollo.bootstrap.ApolloKernel.get().server().halt(false);
				}
			}
			if (!this.barrierMode && this.accepting && !region.isDead() && region.state() == RegionState.READY && !region.scheduled() && !region.executing()) {
				schedule(region);
			}
		}
	}

	private ReadyRegion takeDue(ConcurrentLinkedQueue<ReadyRegion> queue) {
		int remaining = queue.size();
		ReadyRegion chosen = null;
		long now = System.nanoTime();
		for (int i = 0; i < remaining; i++) {
			ReadyRegion next = queue.poll();
			if (next == null) {
				break;
			}
			if (chosen == null && next.startAt <= now) {
				chosen = next;
			} else {
				queue.add(next);
			}
		}
		return chosen;
	}

	private ReadyRegion takeDueGlobal() {
		synchronized (this.readyLock) {
			List<ReadyRegion> deferred = new ArrayList<>();
			ReadyRegion chosen = null;
			long now = System.nanoTime();
			ReadyRegion next;
			while ((next = this.ready.poll()) != null) {
				if (next.startAt <= now) {
					chosen = next;
					break;
				}
				deferred.add(next);
			}
			if (!deferred.isEmpty()) {
				this.ready.addAll(deferred);
			}
			return chosen;
		}
	}

	private final class Worker {
		private final Thread thread;
		private final ConcurrentLinkedQueue<ReadyRegion> local = new ConcurrentLinkedQueue<>();

		private Worker(String name) {
			this.thread = new Thread(this::loop, name);
			this.thread.setDaemon(true);
		}

		private void loop() {
			while ((accepting || busy.get() > 0) && !Thread.currentThread().isInterrupted()) {
				watchRegions();
				ReadyRegion next = takeReady();
				if (next == null) {
					LockSupport.parkNanos(1_000_000L);
					continue;
				}
				runRegion(next.region);
			}
		}

		private ReadyRegion takeReady() {
			ReadyRegion localReady = takeDue(this.local);
			if (localReady != null) {
				return localReady;
			}
			ReadyRegion global = takeDueGlobal();
			if (global != null) {
				return global;
			}
			// Work stealing: un worker libero prende il lavoro in coda agli altri.
			for (Worker other : workers) {
				if (other != null && other != this) {
					ReadyRegion stolen = takeDue(other.local);
					if (stolen != null) {
						return stolen;
					}
				}
			}
			return null;
		}
	}

	private record ReadyRegion(Region region, long startAt, int priority) {
		private static final Comparator<ReadyRegion> ORDER = Comparator
			.comparingInt(ReadyRegion::priority)
			.thenComparingLong(ReadyRegion::startAt)
			.thenComparingLong(ready -> ready.region.id());
	}
}
