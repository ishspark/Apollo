package dev.apollo.mixin.accessor;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ServerChunkCache.class)
public interface ServerChunkCacheInvoker {
	@Invoker("tickSpawningChunk")
	void apollo$tickSpawningChunk(LevelChunk chunk, List<MobCategory> categories, NaturalSpawner.SpawnState spawnState);

	@Invoker("getChunkFutureMainThread")
	CompletableFuture<ChunkResult<ChunkAccess>> apollo$getChunkFutureMainThread(int x, int z, ChunkStatus status, boolean loadOrGenerate);
}
