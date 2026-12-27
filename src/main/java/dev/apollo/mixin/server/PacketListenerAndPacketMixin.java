package dev.apollo.mixin.server;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.access.PacketDispatch;
import net.minecraft.network.PacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "net.minecraft.network.PacketProcessor$ListenerAndPacket")
public abstract class PacketListenerAndPacketMixin {
	@Shadow
	public abstract PacketListener listener();

	@WrapMethod(method = "handle()V")
	private void apollo$wrapHandle(Operation<Void> original) {
		if (!PacketDispatch.routeToRegion(listener(), original::call)) {
			original.call();
		}
	}
}
