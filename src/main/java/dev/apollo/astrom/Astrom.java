package dev.apollo.astrom;

import dev.apollo.ApolloConfig;
import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.region.Region;
import dev.apollo.region.RegionState;
import dev.apollo.region.Regionizer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.server.level.ServerLevel;

public final class Astrom {
	private final ApolloConfig config;
	private final ConcurrentLinkedQueue<MergeRequest> mergeQueue = new ConcurrentLinkedQueue<>();

	public Astrom(ApolloConfig config) {
		this.config = config;
	}

	public void requestMerge(ServerLevel level, Region left, Region right, int priority) {
		if (left == null || right == null || left == right || left.isDead() || right.isDead()) {
			return;
		}
		MergeRequest request = new MergeRequest(level, left.id(), right.id(), priority);
		for (MergeRequest existing : this.mergeQueue) {
			if (existing.level() == request.level() && existing.leftId() == request.leftId() && existing.rightId() == request.rightId()) {
				return;
			}
		}
		this.mergeQueue.add(request);
	}

	public int stalledMerges() {
		return this.mergeQueue.size();
	}

	public void tickTopology(ApolloKernel kernel) {
		kernel.global().mailbox().drain();
		processMerges(kernel);
		for (ServerLevel level : kernel.server().getAllLevels()) {
			Regionizer regionizer = kernel.regionizer(level);
			scoreAndPredict(kernel, regionizer);
			regionizer.collectAdjacentMergeRequests(this);
			regionizer.splitIfNeeded();
			regionizer.flushPendingEntities();
			regionizer.drainVanillaTickers();
			cleanupStoppedRaids(level);
		}
		processMerges(kernel);
	}

	private static void cleanupStoppedRaids(ServerLevel level) {
		net.minecraft.world.entity.raid.Raids raids = ((dev.apollo.mixin.accessor.ServerLevelAccessor) level).apollo$raids();
		if (raids == null) {
			return;
		}
		var active = ((dev.apollo.mixin.accessor.RaidsAccessor) raids).apollo$raidMap().values();
		// Togliere un raid modifica la lista che i worker leggono: pausa solo se serve.
		if (active.stream().anyMatch(net.minecraft.world.entity.raid.Raid::isStopped)) {
			dev.apollo.schedule.WorldPause.run(() -> {
				synchronized (raids) {
					active.removeIf(net.minecraft.world.entity.raid.Raid::isStopped);
				}
			});
		}
	}

	public void scheduleRegions(ApolloKernel kernel) {
		for (ServerLevel level : kernel.server().getAllLevels()) {
			Regionizer regionizer = kernel.regionizer(level);
			regionizer.flushPendingEntities();
			regionizer.drainVanillaTickers();
			for (Region region : regionizer.regions()) {
				kernel.scheduler().schedule(region);
			}
		}
	}

	public void afterRegionTick(Region region) {
		// Con la barriera tutte le region vanno a 20 TPS: niente rallentamenti ne' tick di recupero.
		if (ApolloKernel.get().scheduler().barrierMode()) {
			return;
		}
		double mspt = region.stats().msptAvg();
		boolean players = hasPlayers(region);
		if (region.stats().samples() < 20) {
			return;
		}
		if (mspt > this.config.overloadNanos / 1_000_000.0) {
			region.setIdleStreak(0);
			region.setOverloadStreak(region.overloadStreak() + 1);
			if (region.overloadStreak() >= 4) {
				region.setTickRate(Math.max(10, region.tickRate() - 1));
				region.setOverloadStreak(0);
				region.setLastTopologyReason("overload");
			}
			return;
		}
		if (!players && mspt < (this.config.overloadNanos / 4.0) / 1_000_000.0) {
			region.setOverloadStreak(0);
			region.setIdleStreak(region.idleStreak() + 1);
			if (region.idleStreak() >= 20) {
				region.setTickRate(this.config.idleTickRate);
				region.setIdleStreak(0);
			}
			return;
		}
		region.setOverloadStreak(0);
		region.setIdleStreak(0);
		if (players && region.tickRate() != 20) {
			region.setTickRate(20);
			region.setCatchUpTicks(this.config.catchUpLimit);
		} else if (region.tickRate() != 20 && players) {
			region.setTickRate(20);
		} else if (region.tickRate() != 20) {
			region.setTickRate(20);
		}
	}

	private void scoreAndPredict(ApolloKernel kernel, Regionizer regionizer) {
		for (Region region : regionizer.regions()) {
			double score = region.stats().msptAvg()
				+ region.mailbox().pending() * 0.5
				+ region.data().entities().size() * 0.02
				+ region.data().chunkCount() * 0.01;
			region.setScore(score);
			if (region.readyForTopology() && region.stats().msptAvg() > 30.0 && region.sections().size() >= 2) {
				region.setLastTopologyReason("predict-split");
				regionizer.splitIfNeeded();
			}
		}
	}

	private static boolean hasPlayers(Region region) {
		for (var entity : region.data().entities()) {
			if (entity instanceof net.minecraft.server.level.ServerPlayer) {
				return true;
			}
		}
		return false;
	}

	private void processMerges(ApolloKernel kernel) {
		List<MergeRequest> stalled = new ArrayList<>();
		MergeRequest request;
		while ((request = this.mergeQueue.poll()) != null) {
			Regionizer regionizer = kernel.regionizer(request.level());
			Region left = regionizer.regionById(request.leftId());
			Region right = regionizer.regionById(request.rightId());
			if (left == null || right == null || left.isDead() || right.isDead() || !regionizer.canMerge(left, right)) {
				continue;
			}
			if (!left.readyForTopology() || !right.readyForTopology() || !regionizer.mergeIfReady(left, right)) {
				// Almeno una e' occupata: si prenotano entrambe e si riprova al prossimo tick.
				left.hold();
				right.hold();
				stalled.add(request);
			}
		}
		this.mergeQueue.addAll(stalled);
	}

	public void routeToRegion(Region owner, Runnable task) {
		if (owner != null && !owner.isDead()) {
			owner.mailbox().enqueue(task);
		}
	}

	public Iterator<MergeRequest> stalledRequests() {
		return this.mergeQueue.iterator();
	}
}
