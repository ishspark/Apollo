package dev.apollo.mixin.chunk;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ChunkMap.class)
public abstract class ChunkMapMixin {
	@WrapMethod(method = "tick(Ljava/util/function/BooleanSupplier;)V")
	private void apollo$wrapTickHaveTime(BooleanSupplier haveTime, Operation<Void> original) {
		apollo$withChunkMapLock(() -> original.call(haveTime));
	}

	@WrapMethod(method = "tick()V")
	private void apollo$wrapTick(Operation<Void> original) {
		if (dev.apollo.bootstrap.ApolloKernel.isRunning()) {
			dev.apollo.schedule.TickContext context = dev.apollo.schedule.TickContext.current();
			if (context != null && context.isRegion()) {
				return;
			}
		}
		apollo$withChunkMapLock(() -> original.call());
	}

	@WrapMethod(method = "promoteChunkMap()Z")
	private boolean apollo$wrapPromote(Operation<Boolean> original) {
		synchronized (apollo$distanceManager()) {
			synchronized (this) {
				return original.call();
			}
		}
	}

	@WrapMethod(method = "addEntity(Lnet/minecraft/world/entity/Entity;)V")
	private void apollo$wrapAddEntity(Entity entity, Operation<Void> original) {
		apollo$withChunkMapLock(() -> original.call(entity));
	}

	@WrapMethod(method = "removeEntity(Lnet/minecraft/world/entity/Entity;)V")
	private void apollo$wrapRemoveEntity(Entity entity, Operation<Void> original) {
		apollo$withChunkMapLock(() -> original.call(entity));
	}

	@WrapMethod(method = "sendEntityChanges()V")
	private void apollo$wrapSendEntityChanges(Operation<Void> original) {
		apollo$withChunkMapLock(() -> original.call());
	}

	@WrapMethod(method = "getPlayersCloseForSpawning(Lnet/minecraft/world/level/ChunkPos;)Ljava/util/List;")
	private java.util.List<ServerPlayer> apollo$wrapPlayersClose(net.minecraft.world.level.ChunkPos pos, Operation<java.util.List<ServerPlayer>> original) {
		synchronized (apollo$distanceManager()) {
			synchronized (this) {
				return original.call(pos);
			}
		}
	}

	@WrapMethod(method = "move(Lnet/minecraft/server/level/ServerPlayer;)V")
	private void apollo$wrapMove(ServerPlayer player, Operation<Void> original) {
		apollo$withChunkMapLock(() -> original.call(player));
	}

	private void apollo$withChunkMapLock(Runnable action) {
		synchronized (apollo$distanceManager()) {
			synchronized (this) {
				action.run();
			}
		}
	}

	private net.minecraft.server.level.DistanceManager apollo$distanceManager() {
		return ((ChunkMap) (Object) this).getDistanceManager();
	}
}
