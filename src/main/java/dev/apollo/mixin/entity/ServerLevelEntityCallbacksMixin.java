package dev.apollo.mixin.entity;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.apollo.bootstrap.ApolloKernel;
import java.util.Set;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.server.level.ServerLevel$EntityCallbacks")
public abstract class ServerLevelEntityCallbacksMixin {
	@WrapOperation(
		method = "onTrackingStart(Lnet/minecraft/world/entity/Entity;)V",
		at = @At(value = "INVOKE", target = "Ljava/util/Set;add(Ljava/lang/Object;)Z")
	)
	private boolean apollo$wrapNavigatingAdd(Set<Mob> set, Object mob, Operation<Boolean> original) {
		if (!ApolloKernel.isRunning()) {
			return original.call(set, mob);
		}
		synchronized (set) {
			return original.call(set, mob);
		}
	}

	@WrapOperation(
		method = "onTrackingEnd(Lnet/minecraft/world/entity/Entity;)V",
		at = @At(value = "INVOKE", target = "Ljava/util/Set;remove(Ljava/lang/Object;)Z")
	)
	private boolean apollo$wrapNavigatingRemove(Set<Mob> set, Object mob, Operation<Boolean> original) {
		if (!ApolloKernel.isRunning()) {
			return original.call(set, mob);
		}
		synchronized (set) {
			return original.call(set, mob);
		}
	}
}
