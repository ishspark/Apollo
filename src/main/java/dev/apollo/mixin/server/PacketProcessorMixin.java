package dev.apollo.mixin.server;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.schedule.TickContext;
import net.minecraft.network.PacketProcessor;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(PacketProcessor.class)
public abstract class PacketProcessorMixin {
	@WrapMethod(method = "isSameThread()Z")
	private boolean apollo$wrapIsSameThread(Operation<Boolean> original) {
		if (original.call()) {
			return true;
		}
		if (!ApolloKernel.isRunning()) {
			return false;
		}
		TickContext context = TickContext.current();
		return context != null && context.isRegion();
	}
}
