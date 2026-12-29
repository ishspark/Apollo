package dev.apollo.mixin.chunk;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Le luci arrivano dal main thread mentre una region puo' star inviando lo stesso chunk. */
@Mixin(ChunkHolder.class)
public abstract class ChunkHolderLightMixin {
	@Unique
	private final Object apollo$lightLock = new Object();

	@WrapMethod(method = "sectionLightChanged(Lnet/minecraft/world/level/LightLayer;I)Z")
	private boolean apollo$lockLightChange(LightLayer layer, int chunkY, Operation<Boolean> original) {
		synchronized (this.apollo$lightLock) {
			return original.call(layer, chunkY);
		}
	}

	@WrapMethod(method = "broadcastChanges(Lnet/minecraft/world/level/chunk/LevelChunk;)V")
	private void apollo$lockBroadcast(LevelChunk chunk, Operation<Void> original) {
		synchronized (this.apollo$lightLock) {
			original.call(chunk);
		}
	}
}
