package dev.apollo.mixin.entity;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.function.Consumer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntityTickList;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(EntityTickList.class)
public abstract class EntityTickListMixin {
	@WrapMethod(method = "add(Lnet/minecraft/world/entity/Entity;)V")
	private void apollo$wrapAdd(Entity entity, Operation<Void> original) {
		synchronized (this) {
			original.call(entity);
		}
	}

	@WrapMethod(method = "remove(Lnet/minecraft/world/entity/Entity;)V")
	private void apollo$wrapRemove(Entity entity, Operation<Void> original) {
		synchronized (this) {
			original.call(entity);
		}
	}

	@WrapMethod(method = "contains(Lnet/minecraft/world/entity/Entity;)Z")
	private boolean apollo$wrapContains(Entity entity, Operation<Boolean> original) {
		synchronized (this) {
			return original.call(entity);
		}
	}

	@WrapMethod(method = "forEach(Ljava/util/function/Consumer;)V")
	private void apollo$wrapForEach(Consumer<Entity> consumer, Operation<Void> original) {
		synchronized (this) {
			original.call(consumer);
		}
	}
}
