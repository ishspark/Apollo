package dev.apollo.mixin.path;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.access.SectionStorageGate;
import java.util.Optional;
import net.minecraft.world.level.chunk.storage.SectionStorage;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SectionStorage.class)
public abstract class SectionStorageMixin<R> {
	@WrapMethod(method = "getOrLoad(J)Ljava/util/Optional;")
	private Optional<R> apollo$wrapGetOrLoad(long sectionPos, Operation<Optional<R>> original) {
		return SectionStorageGate.getOrLoad((SectionStorage<R, ?>) (Object) this, sectionPos, original);
	}
}
