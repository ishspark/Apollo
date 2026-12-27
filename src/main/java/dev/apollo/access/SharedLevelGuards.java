package dev.apollo.access;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.region.Region;
import dev.apollo.schedule.TickContext;
import dev.apollo.mixin.accessor.GameEventRegistryAccessor;
import dev.apollo.mixin.accessor.ServerChunkCacheAccessor;
import dev.apollo.mixin.accessor.ServerLevelAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.EuclideanGameEventListenerRegistry;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.GameEventListenerRegistry;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathTypeCache;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class SharedLevelGuards {
	private SharedLevelGuards() {
	}

	public static void blockChanged(ServerChunkCache cache, BlockPos pos, Operation<Void> original) {
		if (!ApolloKernel.isRunning()) {
			original.call(pos);
			return;
		}
		ServerChunkCacheAccessor accessor = (ServerChunkCacheAccessor) cache;
		ChunkHolder holder = accessor.apollo$getVisibleChunkIfPresent(ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4));
		if (holder == null) {
			return;
		}
		boolean firstChange;
		synchronized (holder) {
			firstChange = holder.blockChanged(pos);
		}
		if (firstChange) {
			Set<ChunkHolder> broadcast = accessor.apollo$chunkHoldersToBroadcast();
			synchronized (broadcast) {
				broadcast.add(holder);
			}
		}
	}

	public static PathType getOrCompute(PathTypeCache cache, net.minecraft.world.level.BlockGetter level, BlockPos pos, Operation<PathType> original) {
		synchronized (cache) {
			return original.call(level, pos);
		}
	}

	public static void invalidate(PathTypeCache cache, BlockPos pos, Operation<Void> original) {
		synchronized (cache) {
			original.call(pos);
		}
	}

	public static void sendBlockUpdated(ServerLevel level, BlockPos pos, BlockState oldState, BlockState newState, int flags, Operation<Void> original) {
		if (!ApolloKernel.isRunning()) {
			original.call(pos, oldState, newState, flags);
			return;
		}
		synchronized (level) {
			sendBlockUpdatedLocked(level, pos, oldState, newState, flags, original);
		}
	}

	private static void sendBlockUpdatedLocked(ServerLevel level, BlockPos pos, BlockState oldState, BlockState newState, int flags, Operation<Void> original) {
		level.getChunkSource().blockChanged(pos);
		ServerLevelAccessor accessor = (ServerLevelAccessor) level;
		accessor.apollo$pathTypesByPosCache().invalidate(pos);
		VoxelShape oldShape = oldState.getCollisionShape(level, pos);
		VoxelShape newShape = newState.getCollisionShape(level, pos);
		if (!Shapes.joinIsNotEmpty(oldShape, newShape, BooleanOp.NOT_SAME)) {
			return;
		}
		List<PathNavigation> toUpdate = new ArrayList<>();
		Set<Mob> navigating = accessor.apollo$navigatingMobs();
		synchronized (navigating) {
			for (Mob mob : navigating) {
				PathNavigation navigation = mob.getNavigation();
				if (navigation.shouldRecomputePath(pos) && ownsMob(level, mob)) {
					toUpdate.add(navigation);
				} else if (navigation.shouldRecomputePath(pos)) {
					Region owner = ApolloKernel.get().regionizer(level).regionAt(mob.chunkPosition());
					if (owner != null && !owner.isDead()) {
						owner.mailbox().enqueue(navigation::recomputePath);
					}
				}
			}
		}
		// Si lavora su una copia, quindi non serve il flag "isUpdatingNavigations" di vanilla:
		// e' condiviso da tutto il mondo e faceva segnalare errore agli altri thread.
		for (PathNavigation navigation : toUpdate) {
			navigation.recomputePath();
		}
	}

	public static boolean visitListeners(
		EuclideanGameEventListenerRegistry registry,
		net.minecraft.core.Holder<net.minecraft.world.level.gameevent.GameEvent> event,
		net.minecraft.world.phys.Vec3 source,
		net.minecraft.world.level.gameevent.GameEvent.Context context,
		GameEventListenerRegistry.ListenerVisitor visitor,
		Operation<Boolean> original
	) {
		if (!ApolloKernel.isRunning()) {
			return original.call(event, source, context, visitor);
		}
		List<GameEventListener> snapshot;
		synchronized (registry) {
			snapshot = new ArrayList<>(((GameEventRegistryAccessor) registry).apollo$listeners());
		}
		boolean applicable = false;
		for (GameEventListener listener : snapshot) {
			var position = listener.getListenerSource().getPosition(((GameEventRegistryAccessor) registry).apollo$level());
			if (position.isEmpty()) {
				continue;
			}
			double distance = BlockPos.containing(position.get()).distSqr(BlockPos.containing(source));
			int radiusSqr = listener.getListenerRadius() * listener.getListenerRadius();
			if (distance > radiusSqr) {
				continue;
			}
			visitor.visit(listener, position.get());
			applicable = true;
		}
		return applicable;
	}

	private static boolean ownsMob(ServerLevel level, Mob mob) {
		TickContext context = TickContext.current();
		if (context == null || !context.isRegion()) {
			return true;
		}
		Region owner = ApolloKernel.get().regionizer(level).regionAt(mob.chunkPosition());
		return owner == context.region();
	}
}
