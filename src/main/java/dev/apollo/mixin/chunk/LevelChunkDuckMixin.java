package dev.apollo.mixin.chunk;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.duck.ApolloChunkDuck;
import dev.apollo.ownership.OwnershipGate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LevelChunk.class)
public abstract class LevelChunkDuckMixin implements ApolloChunkDuck {
	@Unique
	private long apollo$regionId = -1L;

	@Override
	public long apollo$regionId() {
		return this.apollo$regionId;
	}

	@Override
	public void apollo$setRegionId(long regionId) {
		this.apollo$regionId = regionId;
	}

	@WrapMethod(method = "setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Lnet/minecraft/world/level/block/state/BlockState;")
	private BlockState apollo$wrapSetBlockState(BlockPos pos, BlockState state, int flags, Operation<BlockState> original) {
		return OwnershipGate.setBlockState((LevelChunk) (Object) this, pos, state, flags, original);
	}
}
