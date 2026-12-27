package dev.apollo.mixin.event;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.access.SharedLevelGuards;
import net.minecraft.core.Holder;
import net.minecraft.world.level.gameevent.EuclideanGameEventListenerRegistry;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.GameEventListenerRegistry;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(EuclideanGameEventListenerRegistry.class)
public abstract class GameEventRegistryMixin {
	@WrapMethod(method = "register(Lnet/minecraft/world/level/gameevent/GameEventListener;)V")
	private void apollo$wrapRegister(GameEventListener listener, Operation<Void> original) {
		if (!ApolloKernel.isRunning()) {
			original.call(listener);
			return;
		}
		synchronized (this) {
			original.call(listener);
		}
	}

	@WrapMethod(method = "unregister(Lnet/minecraft/world/level/gameevent/GameEventListener;)V")
	private void apollo$wrapUnregister(GameEventListener listener, Operation<Void> original) {
		if (!ApolloKernel.isRunning()) {
			original.call(listener);
			return;
		}
		synchronized (this) {
			original.call(listener);
		}
	}

	@WrapMethod(method = "visitInRangeListeners(Lnet/minecraft/core/Holder;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/level/gameevent/GameEvent$Context;Lnet/minecraft/world/level/gameevent/GameEventListenerRegistry$ListenerVisitor;)Z")
	private boolean apollo$wrapVisit(Holder<GameEvent> event, Vec3 source, GameEvent.Context context, GameEventListenerRegistry.ListenerVisitor visitor, Operation<Boolean> original) {
		return SharedLevelGuards.visitListeners((EuclideanGameEventListenerRegistry) (Object) this, event, source, context, visitor, original);
	}
}
