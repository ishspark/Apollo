package dev.apollo.mixin.accessor;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ChunkMap.class)
public interface ChunkMapAccessor {
	@Accessor("visibleChunkMap")
	Long2ObjectLinkedOpenHashMap<ChunkHolder> apollo$getVisibleChunkMap();

	@Accessor("updatingChunkMap")
	Long2ObjectLinkedOpenHashMap<ChunkHolder> apollo$getUpdatingChunkMap();

	@Accessor("entityMap")
	Int2ObjectMap<?> apollo$entityMap();

	@Invoker("sendEntityChanges")
	void apollo$sendEntityChanges();

	@Invoker("tick")
	void apollo$tickTracking();
}
