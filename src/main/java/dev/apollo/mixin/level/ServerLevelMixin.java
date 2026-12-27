package dev.apollo.mixin.level;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.duck.ApolloLevelDuck;
import dev.apollo.tick.RegionScheduledTicks;
import dev.apollo.tick.RegionTickGate;
import dev.apollo.region.Regionizer;
import dev.apollo.access.RegionNeighborUpdaters;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.redstone.CollectingNeighborUpdater;
import net.minecraft.world.level.redstone.Orientation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin implements ApolloLevelDuck {
	@Unique
	private Regionizer apollo$regionizer;

	@Override
	public Regionizer apollo$regionizer() {
		return this.apollo$regionizer;
	}

	@Override
	public void apollo$setRegionizer(Regionizer regionizer) {
		this.apollo$regionizer = regionizer;
	}

	@WrapMethod(method = "tickChunk(Lnet/minecraft/world/level/chunk/LevelChunk;I)V")
	private void apollo$wrapTickChunk(LevelChunk chunk, int tickSpeed, Operation<Void> original) {
		RegionTickGate.tickChunk(chunk, tickSpeed, original);
	}

	@WrapMethod(method = "tickNonPassenger(Lnet/minecraft/world/entity/Entity;)V")
	private void apollo$wrapTickNonPassenger(Entity entity, Operation<Void> original) {
		RegionTickGate.tickNonPassenger(entity, original);
	}

	@WrapOperation(
		method = "lambda$tick$0(Lnet/minecraft/world/TickRateManager;Lnet/minecraft/util/profiling/ProfilerFiller;Lnet/minecraft/world/entity/Entity;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;checkDespawn()V")
	)
	private void apollo$wrapCheckDespawn(Entity entity, Operation<Void> original) {
		RegionTickGate.checkDespawn(entity, original);
	}

	@WrapOperation(
		method = "tick(Ljava/util/function/BooleanSupplier;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/ticks/LevelTicks;tick(JILjava/util/function/BiConsumer;)V")
	)
	private void apollo$skipGlobalLevelTicks(net.minecraft.world.ticks.LevelTicks<?> ticks, long gameTime, int maxTicks, java.util.function.BiConsumer<?, ?> output, Operation<Void> original) {
		if (RegionTickGate.skipGlobalScheduledWork()) {
			return;
		}
		original.call(ticks, gameTime, maxTicks, output);
	}

	@WrapOperation(
		method = "tick(Ljava/util/function/BooleanSupplier;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;runBlockEvents()V")
	)
	private void apollo$skipGlobalBlockEvents(ServerLevel level, Operation<Void> original) {
		if (RegionTickGate.skipGlobalScheduledWork()) {
			return;
		}
		original.call(level);
	}

	@WrapOperation(
		method = "tick(Ljava/util/function/BooleanSupplier;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/raid/Raids;tick(Lnet/minecraft/server/level/ServerLevel;)V")
	)
	private void apollo$skipGlobalRaids(net.minecraft.world.entity.raid.Raids raids, ServerLevel level, Operation<Void> original) {
		if (ApolloKernel.isRunning() && RegionTickGate.skipGlobalScheduledWork()) {
			return;
		}
		original.call(raids, level);
	}

	@WrapOperation(
		method = "tick(Ljava/util/function/BooleanSupplier;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/dimension/end/EnderDragonFight;tick()V")
	)
	private void apollo$skipGlobalDragon(net.minecraft.world.level.dimension.end.EnderDragonFight fight, Operation<Void> original) {
		if (ApolloKernel.isRunning() && RegionTickGate.skipGlobalScheduledWork()) {
			return;
		}
		original.call(fight);
	}

	@WrapMethod(method = "tickCustomSpawners(Z)V")
	private void apollo$skipGlobalCustomSpawners(boolean spawnEnemies, Operation<Void> original) {
		if (ApolloKernel.isRunning() && RegionTickGate.skipGlobalScheduledWork()) {
			return;
		}
		original.call(spawnEnemies);
	}

	@WrapOperation(
		method = "tick(Ljava/util/function/BooleanSupplier;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ChunkMap;sendEntityChanges()V")
	)
	private void apollo$skipGlobalEntityChanges(net.minecraft.server.level.ChunkMap chunkMap, Operation<Void> original) {
		if (ApolloKernel.isRunning() && RegionTickGate.skipGlobalScheduledWork()) {
			return;
		}
		original.call(chunkMap);
	}

	@WrapOperation(
		method = "tick(Ljava/util/function/BooleanSupplier;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/entity/EntityTickList;forEach(Ljava/util/function/Consumer;)V")
	)
	private void apollo$skipGlobalEntityIteration(net.minecraft.world.level.entity.EntityTickList list, java.util.function.Consumer<Entity> consumer, Operation<Void> original) {
		if (ApolloKernel.isRunning() && RegionTickGate.skipGlobalScheduledWork()) {
			return;
		}
		original.call(list, consumer);
	}

	@WrapMethod(method = "sendBlockUpdated(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;I)V")
	private void apollo$wrapSendBlockUpdated(BlockPos pos, BlockState oldState, BlockState newState, int flags, Operation<Void> original) {
		dev.apollo.access.SharedLevelGuards.sendBlockUpdated((ServerLevel) (Object) this, pos, oldState, newState, flags, original);
	}

	@WrapMethod(method = "blockEvent(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;II)V")
	private void apollo$wrapBlockEvent(BlockPos pos, Block block, int paramA, int paramB, Operation<Void> original) {
		if (ApolloKernel.isRunning()) {
			RegionScheduledTicks.enqueueBlockEvent((ServerLevel) (Object) this, pos, block, paramA, paramB);
			return;
		}
		original.call(pos, block, paramA, paramB);
	}

	@WrapMethod(method = "updateNeighborsAt(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;)V")
	private void apollo$wrapUpdateNeighborsAt(BlockPos pos, Block block, Operation<Void> original) {
		original.call(pos, block);
	}

	@WrapMethod(method = "updateNeighborsAt(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/world/level/redstone/Orientation;)V")
	private void apollo$wrapUpdateNeighborsAtOriented(BlockPos pos, Block block, Orientation orientation, Operation<Void> original) {
		CollectingNeighborUpdater updater = RegionNeighborUpdaters.current((ServerLevel) (Object) this);
		if (updater == null) {
			original.call(pos, block, orientation);
			return;
		}
		updater.updateNeighborsAtExceptFromFacing(pos, block, null, orientation);
	}

	@WrapMethod(method = "updateNeighborsAtExceptFromFacing(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/redstone/Orientation;)V")
	private void apollo$wrapUpdateNeighborsExcept(BlockPos pos, Block block, Direction skip, Orientation orientation, Operation<Void> original) {
		CollectingNeighborUpdater updater = RegionNeighborUpdaters.current((ServerLevel) (Object) this);
		if (updater == null) {
			original.call(pos, block, skip, orientation);
			return;
		}
		updater.updateNeighborsAtExceptFromFacing(pos, block, skip, orientation);
	}

	@WrapMethod(method = "neighborChanged(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/world/level/redstone/Orientation;)V")
	private void apollo$wrapNeighborChanged(BlockPos pos, Block block, Orientation orientation, Operation<Void> original) {
		CollectingNeighborUpdater updater = RegionNeighborUpdaters.current((ServerLevel) (Object) this);
		if (updater == null) {
			original.call(pos, block, orientation);
			return;
		}
		updater.neighborChanged(pos, block, orientation);
	}

	@WrapMethod(method = "neighborChanged(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/world/level/redstone/Orientation;Z)V")
	private void apollo$wrapNeighborChangedState(BlockState state, BlockPos pos, Block block, Orientation orientation, boolean movedByPiston, Operation<Void> original) {
		CollectingNeighborUpdater updater = RegionNeighborUpdaters.current((ServerLevel) (Object) this);
		if (updater == null) {
			original.call(state, pos, block, orientation, movedByPiston);
			return;
		}
		updater.neighborChanged(state, pos, block, orientation, movedByPiston);
	}
}
