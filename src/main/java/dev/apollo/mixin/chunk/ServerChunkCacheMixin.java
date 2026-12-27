package dev.apollo.mixin.chunk;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.access.ChunkNowGate;
import dev.apollo.access.SharedLevelGuards;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerChunkCache.class)
public abstract class ServerChunkCacheMixin {
	@WrapMethod(method = "getChunkNow(II)Lnet/minecraft/world/level/chunk/LevelChunk;")
	private LevelChunk apollo$wrapGetChunkNow(int x, int z, Operation<LevelChunk> original) {
		return ChunkNowGate.getChunkNow((ServerChunkCache) (Object) this, x, z, original);
	}

	@WrapMethod(method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;")
	private ChunkAccess apollo$wrapGetChunk(int x, int z, ChunkStatus status, boolean loadOrGenerate, Operation<ChunkAccess> original) {
		return ChunkNowGate.getChunk((ServerChunkCache) (Object) this, x, z, status, loadOrGenerate, original);
	}

	@WrapMethod(method = "blockChanged(Lnet/minecraft/core/BlockPos;)V")
	private void apollo$wrapBlockChanged(BlockPos pos, Operation<Void> original) {
		SharedLevelGuards.blockChanged((ServerChunkCache) (Object) this, pos, original);
	}

	@WrapMethod(method = "tickSpawningChunk(Lnet/minecraft/world/level/chunk/LevelChunk;Ljava/util/List;Lnet/minecraft/world/level/NaturalSpawner$SpawnState;)V")
	private void apollo$skipGlobalSpawning(LevelChunk chunk, java.util.List<net.minecraft.world.entity.MobCategory> categories, net.minecraft.world.level.NaturalSpawner.SpawnState state, Operation<Void> original) {
		if (dev.apollo.bootstrap.ApolloKernel.isRunning() && dev.apollo.tick.RegionTickGate.skipGlobalScheduledWork()) {
			return;
		}
		original.call(chunk, categories, state);
	}
}
