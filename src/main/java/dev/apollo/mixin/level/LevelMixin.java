package dev.apollo.mixin.level;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.tick.BlockEntityTickGate;
import dev.apollo.track.BlockEntityTracker;
import dev.apollo.access.LevelRandoms;
import dev.apollo.access.LevelReadGate;
import dev.apollo.access.RegionNeighborUpdaters;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.redstone.CollectingNeighborUpdater;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.WritableLevelData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Level.class)
public abstract class LevelMixin {
	@Mutable
	@Final
	@Shadow
	protected RandomSource random;

	@Inject(method = "<init>(Lnet/minecraft/world/level/storage/WritableLevelData;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/core/Holder;ZI)V", at = @At("TAIL"))
	private void apollo$useThreadSafeRandom(
		WritableLevelData levelData,
		ResourceKey<Level> dimension,
		RegistryAccess registryAccess,
		Holder<DimensionType> dimensionTypeRegistration,
		boolean isClientSide,
		int skyDarken,
		CallbackInfo ci
	) {
		this.random = LevelRandoms.threadSafe();
	}

	@Unique
	private final Object apollo$subTickLock = new Object();

	// L'originale fa subTickCount++: con piu' worker due tick potevano avere lo stesso numero.
	@WrapMethod(method = "nextSubTickCount()J")
	private long apollo$wrapNextSubTickCount(Operation<Long> original) {
		synchronized (this.apollo$subTickLock) {
			return original.call();
		}
	}

	@WrapMethod(method = "tickBlockEntities()V")
	private void apollo$wrapTickBlockEntities(Operation<Void> original) {
		BlockEntityTickGate.tick(original);
	}

	@WrapMethod(method = "addBlockEntityTicker(Lnet/minecraft/world/level/block/entity/TickingBlockEntity;)V")
	private void apollo$wrapAddBlockEntityTicker(TickingBlockEntity ticker, Operation<Void> original) {
		BlockEntityTracker.addTicker((Level) (Object) this, ticker, original);
	}

	@WrapMethod(method = "getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;")
	private BlockState apollo$wrapGetBlockState(BlockPos pos, Operation<BlockState> original) {
		return LevelReadGate.getBlockState((Level) (Object) this, pos, original);
	}

	@WrapMethod(method = "getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;")
	private FluidState apollo$wrapGetFluidState(BlockPos pos, Operation<FluidState> original) {
		return LevelReadGate.getFluidState((Level) (Object) this, pos, original);
	}

	@WrapMethod(method = "getChunk(II)Lnet/minecraft/world/level/chunk/LevelChunk;")
	private LevelChunk apollo$wrapGetChunk(int chunkX, int chunkZ, Operation<LevelChunk> original) {
		return LevelReadGate.getChunk((Level) (Object) this, chunkX, chunkZ, original);
	}

	@WrapMethod(method = "getChunkAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/chunk/LevelChunk;")
	private LevelChunk apollo$wrapGetChunkAt(BlockPos pos, Operation<LevelChunk> original) {
		return LevelReadGate.getChunkAt((Level) (Object) this, pos, original);
	}

	@WrapMethod(method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;")
	private ChunkAccess apollo$wrapGetChunkStatus(int chunkX, int chunkZ, ChunkStatus status, boolean loadOrGenerate, Operation<ChunkAccess> original) {
		return LevelReadGate.getChunkStatus((Level) (Object) this, chunkX, chunkZ, status, loadOrGenerate, original);
	}

	@WrapMethod(method = "neighborShapeChanged(Lnet/minecraft/core/Direction;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)V")
	private void apollo$wrapNeighborShapeChanged(Direction direction, BlockPos pos, BlockPos neighborPos, BlockState neighborState, int flags, int updateLimit, Operation<Void> original) {
		CollectingNeighborUpdater updater = RegionNeighborUpdaters.current((Level) (Object) this);
		if (updater == null) {
			original.call(direction, pos, neighborPos, neighborState, flags, updateLimit);
			return;
		}
		updater.shapeUpdate(direction, neighborState, pos, neighborPos, flags, updateLimit);
	}
}
