package dev.apollo.ownership;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.region.Region;
import dev.apollo.region.RegionState;
import dev.apollo.schedule.TickContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

public final class OwnershipGate {
	private OwnershipGate() {
	}

	public static boolean setBlock(Level level, BlockPos pos, BlockState state, int flags, int recursionLeft, Operation<Boolean> original) {
		if (!(level instanceof ServerLevel serverLevel) || !ApolloKernel.isRunning()) {
			return original.call(pos, state, flags, recursionLeft);
		}
		// La copia va fatta subito: chi chiama spesso riusa e sposta una posizione mutabile.
		BlockPos immutable = pos.immutable();
		return mutateBlock(
			serverLevel,
			immutable,
			original,
			() -> original.call(immutable, state, flags, recursionLeft),
			() -> serverLevel.setBlock(immutable, state, flags, recursionLeft)
		);
	}

	public static boolean destroyBlock(Level level, BlockPos pos, boolean drop, Entity breaker, int recursionLeft, Operation<Boolean> original) {
		if (!(level instanceof ServerLevel serverLevel) || !ApolloKernel.isRunning()) {
			return original.call(pos, drop, breaker, recursionLeft);
		}
		BlockPos immutable = pos.immutable();
		return mutateBlock(
			serverLevel,
			immutable,
			original,
			() -> original.call(immutable, drop, breaker, recursionLeft),
			() -> serverLevel.destroyBlock(immutable, drop, breaker, recursionLeft)
		);
	}

	public static boolean removeBlock(Level level, BlockPos pos, boolean movedByPiston, Operation<Boolean> original) {
		if (!(level instanceof ServerLevel serverLevel) || !ApolloKernel.isRunning()) {
			return original.call(pos, movedByPiston);
		}
		BlockPos immutable = pos.immutable();
		return mutateBlock(
			serverLevel,
			immutable,
			original,
			() -> original.call(immutable, movedByPiston),
			() -> serverLevel.removeBlock(immutable, movedByPiston)
		);
	}

	public static BlockState setBlockState(LevelChunk chunk, BlockPos pos, BlockState state, int flags, Operation<BlockState> original) {
		if (!(chunk.getLevel() instanceof ServerLevel serverLevel) || !ApolloKernel.isRunning()) {
			return original.call(pos, state, flags);
		}
		Ownership.Decision decision = Ownership.decide(serverLevel, chunk.getPos());
		if (decision == Ownership.Decision.ALLOW) {
			markBorderWrite(serverLevel, chunk.getPos());
			return original.call(pos, state, flags);
		}
		if (decision == Ownership.Decision.ROUTE) {
			Region claimed = claimFromMain(serverLevel, chunk.getPos());
			if (claimed != null) {
				TickContext previous = enter(claimed);
				try {
					markBorderWrite(serverLevel, chunk.getPos());
					return original.call(pos, state, flags);
				} finally {
					leave(claimed, previous);
				}
			}
			BlockPos immutable = pos.immutable();
			Ownership.route(serverLevel, chunk.getPos(), () -> chunk.setBlockState(immutable, state, flags));
			return chunk.getBlockState(immutable);
		}
		Ownership.checkBlock(serverLevel, pos);
		return chunk.getBlockState(pos);
	}

	public static boolean addFreshEntity(ServerLevel level, Entity entity, Operation<Boolean> original) {
		return addEntity(level, entity, original);
	}

	public static boolean addWithUUID(ServerLevel level, Entity entity, Operation<Boolean> original) {
		return addEntity(level, entity, original);
	}

	private static boolean addEntity(ServerLevel level, Entity entity, Operation<Boolean> original) {
		if (!ApolloKernel.isRunning()) {
			return original.call(entity);
		}
		Ownership.Decision decision = Ownership.decide(level, entity.chunkPosition());
		if (decision == Ownership.Decision.ALLOW) {
			return original.call(entity);
		}
		if (decision == Ownership.Decision.ROUTE) {
			return Ownership.route(level, entity.chunkPosition(), () -> level.addFreshEntity(entity));
		}
		Ownership.checkEntity(entity);
		return false;
	}

	private static boolean mutateBlock(
		ServerLevel level,
		BlockPos pos,
		Operation<Boolean> original,
		java.util.function.BooleanSupplier execute,
		Runnable routed
	) {
		ChunkPos chunkPos = ChunkPos.containing(pos);
		Ownership.Decision decision = Ownership.decide(level, chunkPos);
		if (decision == Ownership.Decision.ALLOW) {
			markBorderWrite(level, chunkPos);
			return execute.getAsBoolean();
		}
		if (decision == Ownership.Decision.ROUTE) {
			Region claimed = claimFromMain(level, chunkPos);
			if (claimed != null) {
				TickContext previous = enter(claimed);
				try {
					markBorderWrite(level, chunkPos);
					return execute.getAsBoolean();
				} finally {
					leave(claimed, previous);
				}
			}
			return Ownership.route(level, chunkPos, routed);
		}
		Ownership.checkBlock(level, pos);
		return false;
	}

	/**
	 * Il main thread (es. rifinitura dei chunk appena generati) scrive subito se nessuno sta
	 * usando la region: rimandando, chi legge dopo vedrebbe ancora il blocco vecchio.
	 */
	private static Region claimFromMain(ServerLevel level, ChunkPos pos) {
		TickContext context = TickContext.current();
		if (!Ownership.isMainThread() || (context != null && context.isRegion())) {
			return null;
		}
		Region owner = Ownership.owner(level, pos);
		if (owner == null || !owner.tryClaim()) {
			return null;
		}
		// Se ci sono gia' scritture in coda si accoda anche questa, per mantenere l'ordine.
		if (owner.state() != RegionState.READY || owner.mailbox().pending() > 0) {
			owner.release();
			return null;
		}
		return owner;
	}

	private static TickContext enter(Region region) {
		TickContext previous = TickContext.current();
		TickContext.enterRegion(region, ApolloKernel.get().global().snapshot());
		return previous;
	}

	private static void leave(Region region, TickContext previous) {
		TickContext.restore(previous);
		region.release();
	}

	private static void markBorderWrite(ServerLevel level, ChunkPos chunkPos) {
		TickContext context = TickContext.current();
		if (context == null || !context.isRegion() || context.region() == null) {
			return;
		}
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (dx == 0 && dz == 0) {
					continue;
				}
				Region other = ApolloKernel.get().regionizer(level).regionAtChunk(chunkPos.x() + dx, chunkPos.z() + dz);
				if (other != null && other != context.region()) {
					context.region().setBorderWrite(true);
					return;
				}
			}
		}
	}
}
