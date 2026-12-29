package dev.apollo.mixin.entity;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.access.EntityManagerLocks;
import dev.apollo.access.UnloadGate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(PersistentEntitySectionManager.class)
public abstract class EntityUnloadMixin {
	@Unique
	private final UnloadGate apollo$entityGate = new UnloadGate();

	// Se rifiuta, vanilla riprova al tick successivo.
	@WrapMethod(method = "processChunkUnload(J)Z")
	private boolean apollo$keepBusyEntities(long chunkKey, Operation<Boolean> original) {
		ServerLevel level = EntityManagerLocks.level(this);
		if (level != null && this.apollo$entityGate.isBusy(level, chunkKey)) {
			return false;
		}
		return original.call(chunkKey);
	}
}
