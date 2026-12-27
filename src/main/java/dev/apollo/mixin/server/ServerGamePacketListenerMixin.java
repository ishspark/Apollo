package dev.apollo.mixin.server;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.schedule.TickContext;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerMixin {
	@WrapOperation(
		method = "tick()V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;tickPlayer()Z")
	)
	private boolean apollo$skipMainTickPlayer(ServerGamePacketListenerImpl listener, Operation<Boolean> original) {
		if (!ApolloKernel.isRunning()) {
			return original.call(listener);
		}
		TickContext context = TickContext.current();
		if (context != null && context.isRegion()) {
			return original.call(listener);
		}
		return true;
	}

	@WrapMethod(method = "handleClientCommand(Lnet/minecraft/network/protocol/game/ServerboundClientCommandPacket;)V")
	private void apollo$respawnOnMainThread(ServerboundClientCommandPacket packet, Operation<Void> original) {
		if (ApolloKernel.isRunning()
			&& packet.getAction() == ServerboundClientCommandPacket.Action.PERFORM_RESPAWN
			&& Thread.currentThread() != ApolloKernel.get().server().getRunningThread()) {
			ServerGamePacketListenerImpl self = (ServerGamePacketListenerImpl) (Object) this;
			if (self.player instanceof dev.apollo.duck.ApolloEntityDuck duck) {
				duck.apollo$setTeleporting(true);
			}
			ApolloKernel.get().server().execute(() -> {
				try {
					self.handleClientCommand(packet);
				} finally {
					if (self.player instanceof dev.apollo.duck.ApolloEntityDuck duck) {
						duck.apollo$setTeleporting(false);
					}
				}
			});
			return;
		}
		original.call(packet);
	}
}
