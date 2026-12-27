package dev.apollo.mixin.level;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.ownership.OwnershipGate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Level.class)
public abstract class LevelOwnershipMixin {
	@WrapMethod(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z")
	private boolean apollo$wrapSetBlock(BlockPos pos, BlockState state, int flags, int recursionLeft, Operation<Boolean> original) {
		return OwnershipGate.setBlock((Level) (Object) this, pos, state, flags, recursionLeft, original);
	}

	@WrapMethod(method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z")
	private boolean apollo$wrapDestroyBlock(BlockPos pos, boolean drop, Entity breaker, int recursionLeft, Operation<Boolean> original) {
		return OwnershipGate.destroyBlock((Level) (Object) this, pos, drop, breaker, recursionLeft, original);
	}

	@WrapMethod(method = "removeBlock(Lnet/minecraft/core/BlockPos;Z)Z")
	private boolean apollo$wrapRemoveBlock(BlockPos pos, boolean movedByPiston, Operation<Boolean> original) {
		return OwnershipGate.removeBlock((Level) (Object) this, pos, movedByPiston, original);
	}
}
