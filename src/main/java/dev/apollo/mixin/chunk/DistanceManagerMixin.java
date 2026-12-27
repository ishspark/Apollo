package dev.apollo.mixin.chunk;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.TriState;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(DistanceManager.class)
public abstract class DistanceManagerMixin {
	@WrapMethod(method = "runAllUpdates(Lnet/minecraft/server/level/ChunkMap;)Z")
	private boolean apollo$wrapRunAllUpdates(ChunkMap chunkMap, Operation<Boolean> original) {
		synchronized (this) {
			return original.call(chunkMap);
		}
	}

	@WrapMethod(method = "hasPlayersNearby(J)Lnet/minecraft/util/TriState;")
	private TriState apollo$wrapHasPlayersNearby(long chunkKey, Operation<TriState> original) {
		synchronized (this) {
			return original.call(chunkKey);
		}
	}

	@WrapMethod(method = "addPlayer(Lnet/minecraft/core/SectionPos;Lnet/minecraft/server/level/ServerPlayer;)V")
	private void apollo$wrapAddPlayer(SectionPos pos, ServerPlayer player, Operation<Void> original) {
		synchronized (this) {
			original.call(pos, player);
		}
	}

	@WrapMethod(method = "removePlayer(Lnet/minecraft/core/SectionPos;Lnet/minecraft/server/level/ServerPlayer;)V")
	private void apollo$wrapRemovePlayer(SectionPos pos, ServerPlayer player, Operation<Void> original) {
		synchronized (this) {
			original.call(pos, player);
		}
	}

	@WrapMethod(method = "inEntityTickingRange(J)Z")
	private boolean apollo$wrapEntityRange(long chunkKey, Operation<Boolean> original) {
		synchronized (this) {
			return original.call(chunkKey);
		}
	}

	@WrapMethod(method = "inBlockTickingRange(J)Z")
	private boolean apollo$wrapBlockRange(long chunkKey, Operation<Boolean> original) {
		synchronized (this) {
			return original.call(chunkKey);
		}
	}
}
