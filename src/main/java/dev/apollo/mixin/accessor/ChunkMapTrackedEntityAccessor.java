package dev.apollo.mixin.accessor;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
public interface ChunkMapTrackedEntityAccessor {
	@Accessor("entity")
	Entity apollo$entity();

	@Invoker("sendChanges")
	void apollo$sendChanges();
}
