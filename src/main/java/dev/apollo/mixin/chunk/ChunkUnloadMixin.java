package dev.apollo.mixin.chunk;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.access.UnloadGate;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ChunkMap.class)
public abstract class ChunkUnloadMixin {
	@Shadow
	@Final
	private ServerLevel level;

	@Shadow
	@Final
	private LongSet toDrop;

	@Unique
	private final UnloadGate apollo$unloadGate = new UnloadGate();

	@WrapMethod(method = "processUnloads(Ljava/util/function/BooleanSupplier;)V")
	private void apollo$keepBusyChunks(BooleanSupplier haveTime, Operation<Void> original) {
		LongArrayList held = new LongArrayList();
		for (LongIterator iterator = this.toDrop.iterator(); iterator.hasNext(); ) {
			long pos = iterator.nextLong();
			if (this.apollo$unloadGate.isBusy(this.level, pos)) {
				held.add(pos);
				iterator.remove();
			}
		}
		try {
			original.call(haveTime);
		} finally {
			for (int i = 0; i < held.size(); i++) {
				this.toDrop.add(held.getLong(i));
			}
		}
	}

	// Se rifiuta, vanilla tiene il chunk in lista e riprova.
	@WrapMethod(method = "saveChunkIfNeeded(Lnet/minecraft/server/level/ChunkHolder;J)Z")
	private boolean apollo$saveOnlyIdleRegions(ChunkHolder chunk, long now, Operation<Boolean> original) {
		return UnloadGate.whileIdle(this.level, chunk.getPos(), () -> original.call(chunk, now));
	}
}
