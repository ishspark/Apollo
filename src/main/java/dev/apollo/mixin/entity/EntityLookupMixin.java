package dev.apollo.mixin.entity;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntityLookup;
import net.minecraft.world.level.entity.EntityTypeTest;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(EntityLookup.class)
public abstract class EntityLookupMixin<T extends EntityAccess> {
	@WrapMethod(method = "add(Lnet/minecraft/world/level/entity/EntityAccess;)V")
	private void apollo$wrapAdd(T entity, Operation<Void> original) {
		synchronized (this) {
			original.call(entity);
		}
	}

	@WrapMethod(method = "remove(Lnet/minecraft/world/level/entity/EntityAccess;)V")
	private void apollo$wrapRemove(T entity, Operation<Void> original) {
		synchronized (this) {
			original.call(entity);
		}
	}

	@WrapMethod(method = "getEntity(I)Lnet/minecraft/world/level/entity/EntityAccess;")
	private T apollo$wrapGetById(int id, Operation<T> original) {
		synchronized (this) {
			return original.call(id);
		}
	}

	@WrapMethod(method = "getEntity(Ljava/util/UUID;)Lnet/minecraft/world/level/entity/EntityAccess;")
	private T apollo$wrapGetByUuid(UUID uuid, Operation<T> original) {
		synchronized (this) {
			return original.call(uuid);
		}
	}

	@WrapMethod(method = "getEntities(Lnet/minecraft/world/level/entity/EntityTypeTest;Lnet/minecraft/util/AbortableIterationConsumer;)V")
	private <U extends T> void apollo$wrapGetEntities(EntityTypeTest<T, U> test, AbortableIterationConsumer<U> consumer, Operation<Void> original) {
		synchronized (this) {
			original.call(test, consumer);
		}
	}

	@WrapMethod(method = "getAllEntities()Ljava/lang/Iterable;")
	private Iterable<T> apollo$wrapGetAll(Operation<Iterable<T>> original) {
		synchronized (this) {
			List<T> copy = new ArrayList<>();
			original.call().forEach(copy::add);
			return copy;
		}
	}

	@WrapMethod(method = "count()I")
	private int apollo$wrapCount(Operation<Integer> original) {
		synchronized (this) {
			return original.call();
		}
	}
}
