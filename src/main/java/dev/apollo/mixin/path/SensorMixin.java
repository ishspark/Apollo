package dev.apollo.mixin.path;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.sensing.Sensor;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Sensor.class)
public abstract class SensorMixin<E extends LivingEntity> {
	@WrapMethod(method = "tick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;)V")
	private void apollo$wrapTick(ServerLevel level, E entity, Operation<Void> original) {
		original.call(level, entity);
	}
}
