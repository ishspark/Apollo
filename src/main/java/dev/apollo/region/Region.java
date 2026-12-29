package dev.apollo.region;

import dev.apollo.access.RegionNeighborUpdaters;
import dev.apollo.schedule.Mailbox;
import dev.apollo.schedule.TickStats;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.server.level.ServerLevel;

public final class Region {
	private static final AtomicLong IDS = new AtomicLong();

	private final long id = IDS.incrementAndGet();
	private final ServerLevel level;
	private final LongSet sections = new LongOpenHashSet();
	private final RegionizedData data = new RegionizedData();
	private final Mailbox mailbox = new Mailbox();
	private final TickStats stats = new TickStats();
	private final List<Region> mergeLater = new ArrayList<>();
	private final AtomicReference<RegionState> state = new AtomicReference<>(RegionState.READY);
	private final AtomicBoolean scheduled = new AtomicBoolean();
	private final AtomicBoolean executing = new AtomicBoolean();
	private volatile long epoch = 1L;
	private volatile int tickRate = 20;
	private volatile long lastTickNanos;
	private volatile long nextStartNanos;
	private int overloadStreak;
	private int idleStreak;
	private volatile long tickStartedNanos;
	private volatile String preferredThread;
	private volatile double score;
	private volatile String lastTopologyReason = "none";
	private volatile boolean borderWrite;
	private volatile int catchUpTicks;
	private volatile dev.apollo.region.BorderSnapshot borderSnapshot = dev.apollo.region.BorderSnapshot.EMPTY;
	private volatile dev.apollo.schedule.RegionSnapshot published = dev.apollo.schedule.RegionSnapshot.EMPTY;
	private java.util.List<net.minecraft.world.ticks.ScheduledTick<net.minecraft.world.level.block.Block>> lastBlockTicks = java.util.List.of();
	private java.util.List<net.minecraft.world.ticks.ScheduledTick<net.minecraft.world.level.material.Fluid>> lastFluidTicks = java.util.List.of();

	public Region(ServerLevel level) {
		this.level = level;
	}

	public long id() {
		return this.id;
	}

	public ServerLevel level() {
		return this.level;
	}

	public LongSet sections() {
		return this.sections;
	}

	public RegionizedData data() {
		return this.data;
	}

	public Mailbox mailbox() {
		return this.mailbox;
	}

	public TickStats stats() {
		return this.stats;
	}

	public List<Region> mergeLater() {
		return this.mergeLater;
	}

	public RegionState state() {
		return this.state.get();
	}

	public long epoch() {
		return this.epoch;
	}

	public long bumpEpoch() {
		this.epoch++;
		return this.epoch;
	}

	public void setState(RegionState state) {
		this.state.set(state);
	}

	public int tickRate() {
		return this.tickRate;
	}

	public void setTickRate(int tickRate) {
		this.tickRate = Math.max(1, Math.min(20, tickRate));
	}

	public long tickIntervalNanos() {
		return 1_000_000_000L / this.tickRate;
	}

	public long lastTickNanos() {
		return this.lastTickNanos;
	}

	public void setLastTickNanos(long lastTickNanos) {
		this.lastTickNanos = lastTickNanos;
	}

	public long nextStartNanos() {
		return this.nextStartNanos;
	}

	public void setNextStartNanos(long nextStartNanos) {
		this.nextStartNanos = nextStartNanos;
	}

	public boolean scheduled() {
		return this.scheduled.get();
	}

	public boolean tryMarkScheduled() {
		return this.scheduled.compareAndSet(false, true);
	}

	public void clearScheduled() {
		this.scheduled.set(false);
	}

	public boolean executing() {
		return this.executing.get();
	}

	// Scritto solo da chi ha l'accesso esclusivo.
	private volatile long releases;

	private static final long HOLD_NANOS = 250_000_000L;
	private volatile long holdUntilNanos;

	/** Prenota un'unione o separazione: la region non inizia altri tick. Scade da sola. */
	public void hold() {
		this.holdUntilNanos = System.nanoTime() + HOLD_NANOS;
	}

	public void unhold() {
		this.holdUntilNanos = 0L;
	}

	public boolean held() {
		long until = this.holdUntilNanos;
		return until != 0L && until - System.nanoTime() > 0L;
	}

	/** Accesso esclusivo: lo usa chi ticka la region oppure chi la unisce o separa. */
	public boolean tryClaim() {
		return this.executing.compareAndSet(false, true);
	}

	/** Quante volte la region e' stata liberata: se cresce, il tick che era in corso e' finito. */
	public long releases() {
		return this.releases;
	}

	public void release() {
		this.releases++;
		this.executing.set(false);
	}

	public void setScheduled(boolean scheduled) {
		this.scheduled.set(scheduled);
	}

	public int overloadStreak() {
		return this.overloadStreak;
	}

	public void setOverloadStreak(int overloadStreak) {
		this.overloadStreak = overloadStreak;
	}

	public int idleStreak() {
		return this.idleStreak;
	}

	public void setIdleStreak(int idleStreak) {
		this.idleStreak = idleStreak;
	}

	public boolean tryMarkTicking() {
		return this.state.compareAndSet(RegionState.READY, RegionState.TICKING);
	}

	public boolean tryMarkTransient() {
		return this.state.compareAndSet(RegionState.READY, RegionState.TRANSIENT);
	}

	public void markReadyFromTransient() {
		this.state.compareAndSet(RegionState.TRANSIENT, RegionState.READY);
	}

	public void markNotTicking() {
		this.state.compareAndSet(RegionState.TICKING, RegionState.READY);
	}

	public boolean isDead() {
		return this.state.get() == RegionState.DEAD;
	}

	public boolean isTicking() {
		return this.state.get() == RegionState.TICKING;
	}

	public boolean readyForTopology() {
		// Una region solo in coda si puo' modificare: conta che nessuno la stia usando.
		return this.state.get() == RegionState.READY && !this.executing.get();
	}

	public java.util.List<net.minecraft.world.ticks.ScheduledTick<net.minecraft.world.level.block.Block>> lastBlockTicks() {
		return this.lastBlockTicks;
	}

	public void setLastBlockTicks(java.util.List<net.minecraft.world.ticks.ScheduledTick<net.minecraft.world.level.block.Block>> lastBlockTicks) {
		this.lastBlockTicks = lastBlockTicks;
	}

	public java.util.List<net.minecraft.world.ticks.ScheduledTick<net.minecraft.world.level.material.Fluid>> lastFluidTicks() {
		return this.lastFluidTicks;
	}

	public void setLastFluidTicks(java.util.List<net.minecraft.world.ticks.ScheduledTick<net.minecraft.world.level.material.Fluid>> lastFluidTicks) {
		this.lastFluidTicks = lastFluidTicks;
	}

	public long tickStartedNanos() {
		return this.tickStartedNanos;
	}

	public void setTickStartedNanos(long tickStartedNanos) {
		this.tickStartedNanos = tickStartedNanos;
	}

	public String preferredThread() {
		return this.preferredThread;
	}

	public void setPreferredThread(String preferredThread) {
		this.preferredThread = preferredThread;
	}

	public double score() {
		return this.score;
	}

	public void setScore(double score) {
		this.score = score;
	}

	public String lastTopologyReason() {
		return this.lastTopologyReason;
	}

	public void setLastTopologyReason(String lastTopologyReason) {
		this.lastTopologyReason = lastTopologyReason;
	}

	public boolean borderWrite() {
		return this.borderWrite;
	}

	public void setBorderWrite(boolean borderWrite) {
		this.borderWrite = borderWrite;
	}

	public int catchUpTicks() {
		return this.catchUpTicks;
	}

	public void setCatchUpTicks(int catchUpTicks) {
		this.catchUpTicks = Math.max(0, Math.min(2, catchUpTicks));
	}

	public BorderSnapshot borderSnapshot() {
		return this.borderSnapshot;
	}

	public void setBorderSnapshot(BorderSnapshot borderSnapshot) {
		this.borderSnapshot = borderSnapshot;
	}

	public dev.apollo.schedule.RegionSnapshot published() {
		return this.published;
	}

	public void setPublished(dev.apollo.schedule.RegionSnapshot published) {
		this.published = published;
	}

	public void markDead() {
		this.state.set(RegionState.DEAD);
		if (dev.apollo.bootstrap.ApolloKernel.isRunning()) {
			this.mailbox.closeInto(dev.apollo.bootstrap.ApolloKernel.get().global().mailbox());
		} else {
			this.mailbox.clear();
		}
		this.sections.clear();
		this.data.clearTransient();
		this.mergeLater.clear();
		this.scheduled.set(false);
		this.executing.set(false);
		RegionNeighborUpdaters.remove(this.level, this.id);
	}
}
