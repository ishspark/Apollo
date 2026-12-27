package dev.apollo.mixin.accessor;

import java.util.Optional;
import net.minecraft.world.level.chunk.storage.SectionStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(SectionStorage.class)
public interface SectionStorageAccessor<R> {
	@Invoker("get")
	Optional<R> apollo$get(long sectionPos);

	@Invoker("outsideStoredRange")
	boolean apollo$outsideStoredRange(long sectionPos);
}
