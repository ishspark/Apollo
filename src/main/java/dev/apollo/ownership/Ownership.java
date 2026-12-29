package dev.apollo.ownership;

import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.region.Region;
import dev.apollo.region.RegionState;
import dev.apollo.schedule.TickContext;
import dev.apollo.schedule.WorldPause;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;

public final class Ownership {
	private Ownership() {
	}

	public enum Decision {
		ALLOW,
		ROUTE,
		DENY
	}

	public static void checkBlock(Level level, BlockPos pos) {
		if (!(level instanceof ServerLevel serverLevel) || !ApolloKernel.isRunning()) {
			return;
		}
		Decision decision = decide(serverLevel, ChunkPos.containing(pos));
		if (decision == Decision.ALLOW) {
			return;
		}
		deny(serverLevel, ChunkPos.containing(pos), "block " + pos, decision);
	}

	public static void checkChunk(ServerLevel level, ChunkPos pos, String what) {
		if (!ApolloKernel.isRunning()) {
			return;
		}
		Decision decision = decide(level, pos);
		if (decision == Decision.ALLOW) {
			return;
		}
		deny(level, pos, what, decision);
	}

	public static void checkEntity(Entity entity) {
		if (!(entity.level() instanceof ServerLevel level) || !ApolloKernel.isRunning()) {
			return;
		}
		checkChunk(level, entity.chunkPosition(), "entity " + entity);
	}

	public static Decision decide(ServerLevel level, ChunkPos pos) {
		if (!ApolloKernel.isRunning()) {
			return Decision.ALLOW;
		}
		// Con tutti i worker fermi (comandi, salvataggi, giocatori) il main scrive subito.
		if (isMainThread() && WorldPause.active()) {
			return Decision.ALLOW;
		}
		TickContext context = TickContext.current();
		Region owner = ApolloKernel.get().regionizer(level).regionAt(pos);
		if (context == null) {
			if (isMainThread()) {
				return decideGlobal(owner);
			}
			if (owner == null || owner.isDead()) {
				return Decision.ALLOW;
			}
			return Decision.ROUTE;
		}
		if (context.isGlobal()) {
			return decideGlobal(owner);
		}
		if (context.isRegion()) {
			Region current = context.region();
			if (owner == current && current != null && current.epoch() == context.epoch()) {
				return Decision.ALLOW;
			}
			return owner == null ? Decision.DENY : Decision.ROUTE;
		}
		return Decision.DENY;
	}

	private static Decision decideGlobal(Region owner) {
		if (owner != null && !owner.isDead() && ApolloKernel.get().config().ownershipStrict) {
			return Decision.ROUTE;
		}
		return Decision.ALLOW;
	}

	public static boolean route(ServerLevel level, ChunkPos pos, Runnable mutation) {
		Region owner = ApolloKernel.get().regionizer(level).regionAt(pos);
		if (owner == null || owner.isDead()) {
			return false;
		}
		owner.mailbox().enqueue(mutation);
		return true;
	}

	public static Region owner(ServerLevel level, ChunkPos pos) {
		return ApolloKernel.get().regionizer(level).regionAt(pos);
	}

	public static boolean waitUntilWritable(ServerLevel level, ChunkPos pos) {
		Region owner = owner(level, pos);
		if (owner == null || owner.isDead()) {
			return false;
		}
		for (int i = 0; i < 50; i++) {
			RegionState state = owner.state();
			if (state != RegionState.TICKING && state != RegionState.TRANSIENT) {
				return true;
			}
			try {
				Thread.sleep(1L);
			} catch (InterruptedException interrupted) {
				Thread.currentThread().interrupt();
				return false;
			}
		}
		RegionState state = owner.state();
		return state != RegionState.TICKING && state != RegionState.TRANSIENT;
	}

	public static boolean ownsChunk(ServerLevel level, ChunkPos pos) {
		return decide(level, pos) == Decision.ALLOW;
	}

	public static boolean ownsChunk(LevelChunk chunk) {
		if (!(chunk.getLevel() instanceof ServerLevel level)) {
			return true;
		}
		return ownsChunk(level, chunk.getPos());
	}

	public static boolean isMainThread() {
		return ApolloKernel.isRunning() && Thread.currentThread() == ApolloKernel.get().server().getRunningThread();
	}

	private static void deny(ServerLevel level, ChunkPos pos, String what, Decision decision) {
		if (!ApolloKernel.get().config().ownershipStrict) {
			return;
		}
		TickContext context = TickContext.current();
		Region owner = ApolloKernel.get().regionizer(level).regionAt(pos);
		String actor = context == null ? "none" : context.isGlobal() ? "global" : "region " + context.region().id();
		throw new OwnershipViolation(
			actor + " cannot mutate " + what + " owned by " + (owner == null ? "none" : owner.id()) + " (" + decision + ")"
		);
	}

}
