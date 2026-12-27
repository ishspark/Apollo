package dev.apollo.mixin.event;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.tick.RegionGameEvents;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventDispatcher;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(GameEventDispatcher.class)
public abstract class GameEventDispatcherMixin {
	@Shadow
	@Final
	private ServerLevel level;

	@WrapMethod(method = "post(Lnet/minecraft/core/Holder;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/level/gameevent/GameEvent$Context;)V")
	private void apollo$wrapPost(Holder<GameEvent> gameEvent, Vec3 position, GameEvent.Context context, Operation<Void> original) {
		RegionGameEvents.post(this.level, gameEvent, position, context, original);
	}
}
