package dev.apollo.mixin.path;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.access.SharedLevelGuards;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathTypeCache;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(PathTypeCache.class)
public abstract class PathTypeCacheMixin {
	@WrapMethod(method = "getOrCompute(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/pathfinder/PathType;")
	private PathType apollo$wrapGetOrCompute(BlockGetter level, BlockPos pos, Operation<PathType> original) {
		return SharedLevelGuards.getOrCompute((PathTypeCache) (Object) this, level, pos, original);
	}

	@WrapMethod(method = "invalidate(Lnet/minecraft/core/BlockPos;)V")
	private void apollo$wrapInvalidate(BlockPos pos, Operation<Void> original) {
		SharedLevelGuards.invalidate((PathTypeCache) (Object) this, pos, original);
	}
}
