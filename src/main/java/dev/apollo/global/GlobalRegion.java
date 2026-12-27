package dev.apollo.global;

import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.global.GlobalSnapshot;
import dev.apollo.schedule.Mailbox;
import dev.apollo.schedule.TickContext;
import dev.apollo.schedule.TickStats;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gamerules.GameRules;

public final class GlobalRegion {
	private final Mailbox mailbox = new Mailbox();
	private final TickStats stats = new TickStats();
	private volatile GlobalSnapshot snapshot = GlobalSnapshot.EMPTY;
	private volatile Thread thread;
	private long tickStartNanos;

	public Mailbox mailbox() {
		return this.mailbox;
	}

	public TickStats stats() {
		return this.stats;
	}

	public GlobalSnapshot snapshot() {
		return this.snapshot;
	}

	public Thread thread() {
		return this.thread;
	}

	public void bindThread(Thread thread) {
		this.thread = thread;
	}

	public GlobalSnapshot capture(MinecraftServer server) {
		ServerLevel overworld = server.overworld();
		GameRules rules = server.getGameRules();
		GlobalSnapshot captured = new GlobalSnapshot(
			overworld.getGameTime(),
			overworld.isRaining(),
			overworld.isThundering(),
			rules.get(GameRules.RANDOM_TICK_SPEED),
			rules.get(GameRules.SPAWN_MOBS),
			rules.get(GameRules.PLAYERS_SLEEPING_PERCENTAGE),
			rules.get(GameRules.ADVANCE_TIME),
			rules.get(GameRules.ADVANCE_WEATHER)
		);
		this.snapshot = captured;
		return captured;
	}

	public void beginTick(MinecraftServer server) {
		bindThread(Thread.currentThread());
		this.tickStartNanos = System.nanoTime();
		GlobalSnapshot captured = capture(server);
		TickContext.enterGlobal(captured);
		this.mailbox.drain();
	}

	public void endTick() {
		this.stats.record(this.tickStartNanos, System.nanoTime() - this.tickStartNanos);
		TickContext.exit();
	}

	public void enqueue(Runnable task) {
		this.mailbox.enqueue(task);
	}

	public boolean isGlobalThread() {
		Thread current = Thread.currentThread();
		return current == this.thread || (ApolloKernel.isRunning() && current == ApolloKernel.get().server().getRunningThread());
	}
}
