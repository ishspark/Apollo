package dev.apollo.mixin.accessor;

import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerChunkCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ServerChunkCache.class)
public interface ServerChunkCacheAccessor {
	@Accessor("mainThread")
	Thread apollo$mainThread();

	@Invoker("getVisibleChunkIfPresent")
	ChunkHolder apollo$getVisibleChunkIfPresent(long key);

	@Accessor("chunkHoldersToBroadcast")
	java.util.Set<ChunkHolder> apollo$chunkHoldersToBroadcast();
}
