package dev.apollo.access;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.schedule.TickContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

public final class LevelReadGate {
	private LevelReadGate() {
	}

	public static boolean offMainRegionRead(Level level) {
		if (!ApolloKernel.isRunning() || !(level instanceof ServerLevel)) {
			return false;
		}
		if (Thread.currentThread() == ApolloKernel.get().server().getRunningThread()) {
			return false;
		}
		TickContext context = TickContext.current();
		return context != null && context.isRegion();
	}

	public static BlockState getBlockState(Level level, BlockPos pos, Operation<BlockState> original) {
		if (!offMainRegionRead(level)) {
			return original.call(pos);
		}
		if (!level.isInValidBounds(pos)) {
			return Blocks.VOID_AIR.defaultBlockState();
		}
		BlockState halo = dev.apollo.tick.HaloAccess.getBlockState((ServerLevel) level, pos);
		if (halo != null) {
			return halo;
		}
		LevelChunk chunk = lookupOrRequest((ServerLevel) level, pos.getX() >> 4, pos.getZ() >> 4);
		return chunk == null ? Blocks.VOID_AIR.defaultBlockState() : chunk.getBlockState(pos);
	}

	public static FluidState getFluidState(Level level, BlockPos pos, Operation<FluidState> original) {
		if (!offMainRegionRead(level)) {
			return original.call(pos);
		}
		if (!level.isInValidBounds(pos)) {
			return Fluids.EMPTY.defaultFluidState();
		}
		FluidState halo = dev.apollo.tick.HaloAccess.getFluidState((ServerLevel) level, pos);
		if (halo != null) {
			return halo;
		}
		LevelChunk chunk = lookupOrRequest((ServerLevel) level, pos.getX() >> 4, pos.getZ() >> 4);
		return chunk == null ? Fluids.EMPTY.defaultFluidState() : chunk.getFluidState(pos);
	}

	public static LevelChunk getChunk(Level level, int chunkX, int chunkZ, Operation<LevelChunk> original) {
		if (!offMainRegionRead(level)) {
			return original.call(chunkX, chunkZ);
		}
		ServerLevel serverLevel = (ServerLevel) level;
		LevelChunk chunk = lookupOrRequest(serverLevel, chunkX, chunkZ);
		return chunk != null ? chunk : EmptyChunks.get(serverLevel, chunkX, chunkZ, false);
	}

	public static LevelChunk getChunkAt(Level level, BlockPos pos, Operation<LevelChunk> original) {
		if (!offMainRegionRead(level)) {
			return original.call(pos);
		}
		ServerLevel serverLevel = (ServerLevel) level;
		int chunkX = SectionPos.blockToSectionCoord(pos.getX());
		int chunkZ = SectionPos.blockToSectionCoord(pos.getZ());
		LevelChunk chunk = lookupOrRequest(serverLevel, chunkX, chunkZ);
		return chunk != null ? chunk : EmptyChunks.get(serverLevel, chunkX, chunkZ, true);
	}

	public static ChunkAccess getChunkStatus(Level level, int chunkX, int chunkZ, ChunkStatus status, boolean loadOrGenerate, Operation<ChunkAccess> original) {
		if (!offMainRegionRead(level)) {
			return original.call(chunkX, chunkZ, status, loadOrGenerate);
		}
		return ((ServerLevel) level).getChunkSource().getChunk(chunkX, chunkZ, status, loadOrGenerate);
	}

	private static LevelChunk lookupOrRequest(ServerLevel level, int chunkX, int chunkZ) {
		LevelChunk chunk = ChunkNowGate.lookupVisibleFull(level.getChunkSource(), chunkX, chunkZ);
		if (chunk != null) {
			return chunk;
		}
		if (ChunkLoadQueue.loadBlocking(level.getChunkSource(), chunkX, chunkZ, ChunkStatus.FULL) instanceof LevelChunk loaded) {
			return loaded;
		}
		ChunkNowGate.requestLoad(level.getChunkSource(), chunkX, chunkZ, ChunkStatus.FULL);
		return null;
	}
}
