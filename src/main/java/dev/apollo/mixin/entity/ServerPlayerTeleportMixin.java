package dev.apollo.mixin.entity;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.duck.ApolloEntityDuck;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerTeleportMixin {
	@WrapMethod(method = "teleport(Lnet/minecraft/world/level/portal/TeleportTransition;)Lnet/minecraft/server/level/ServerPlayer;")
	private ServerPlayer apollo$wrapTeleport(TeleportTransition transition, Operation<ServerPlayer> original) {
		return (ServerPlayer) apollo$exclusive(() -> original.call(transition));
	}

	@WrapMethod(method = "teleportTo(DDD)V")
	private void apollo$wrapTeleportTo(double x, double y, double z, Operation<Void> original) {
		apollo$exclusive(() -> {
			original.call(x, y, z);
			return null;
		});
	}

	@WrapMethod(method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FFZ)Z")
	private boolean apollo$wrapTeleportToLevel(
		ServerLevel level,
		double x,
		double y,
		double z,
		Set<Relative> relatives,
		float yRot,
		float xRot,
		boolean resetCamera,
		Operation<Boolean> original
	) {
		Boolean result = (Boolean) apollo$exclusive(() -> original.call(level, x, y, z, relatives, yRot, xRot, resetCamera));
		return result != null && result;
	}

	@WrapMethod(method = "die(Lnet/minecraft/world/damagesource/DamageSource;)V")
	private void apollo$wrapDie(DamageSource source, Operation<Void> original) {
		apollo$exclusive(() -> {
			original.call(source);
			return null;
		});
	}

	private Object apollo$exclusive(java.util.function.Supplier<Object> action) {
		if (!ApolloKernel.isRunning() || Thread.currentThread() != ApolloKernel.get().server().getRunningThread()) {
			return action.get();
		}
		ApolloEntityDuck duck = (ApolloEntityDuck) this;
		boolean previous = duck.apollo$isTeleporting();
		duck.apollo$setTeleporting(true);
		try {
			return action.get();
		} finally {
			duck.apollo$setTeleporting(previous);
		}
	}
}
