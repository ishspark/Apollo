package dev.apollo.mixin.tick;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.ticks.ScheduledTick;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(LevelTicks.class)
public abstract class LevelTicksMixin<T> {
	@WrapMethod(method = "schedule(Lnet/minecraft/world/ticks/ScheduledTick;)V")
	private void apollo$wrapSchedule(ScheduledTick<T> tick, Operation<Void> original) {
		synchronized (this) {
			original.call(tick);
		}
	}

	@WrapMethod(method = "addContainer(Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/world/ticks/LevelChunkTicks;)V")
	private void apollo$wrapAddContainer(ChunkPos pos, LevelChunkTicks<T> container, Operation<Void> original) {
		synchronized (this) {
			original.call(pos, container);
		}
	}

	@WrapMethod(method = "removeContainer(Lnet/minecraft/world/level/ChunkPos;)V")
	private void apollo$wrapRemoveContainer(ChunkPos pos, Operation<Void> original) {
		synchronized (this) {
			original.call(pos);
		}
	}

	@WrapMethod(method = "tick(JILjava/util/function/BiConsumer;)V")
	private void apollo$wrapTick(long currentTick, int maxTicksToProcess, java.util.function.BiConsumer<net.minecraft.core.BlockPos, T> output, Operation<Void> original) {
		synchronized (this) {
			original.call(currentTick, maxTicksToProcess, output);
		}
	}

	@WrapMethod(method = "willTickThisTick(Lnet/minecraft/core/BlockPos;Ljava/lang/Object;)Z")
	private boolean apollo$wrapWillTickThisTick(net.minecraft.core.BlockPos pos, T type, Operation<Boolean> original) {
		synchronized (this) {
			return original.call(pos, type);
		}
	}

	@WrapMethod(method = "hasScheduledTick(Lnet/minecraft/core/BlockPos;Ljava/lang/Object;)Z")
	private boolean apollo$wrapHasScheduledTick(net.minecraft.core.BlockPos pos, T type, Operation<Boolean> original) {
		synchronized (this) {
			return original.call(pos, type);
		}
	}
}
