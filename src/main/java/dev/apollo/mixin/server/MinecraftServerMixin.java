package dev.apollo.mixin.server;

import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.global.GlobalTick;
import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
	@Inject(method = "loadLevel()V", at = @At("TAIL"))
	private void apollo$startKernel(CallbackInfo info) {
		ApolloKernel.start((MinecraftServer) (Object) this);
	}

	@Inject(method = "stopServer()V", at = @At("HEAD"))
	private void apollo$stopKernel(CallbackInfo info) {
		ApolloKernel.stop();
	}

	/**
	 * @author Apollo
	 * @reason Global region owns commands, clocks, connections, and level-global work. Region ticks run independently.
	 */
	@Overwrite
	protected void tickChildren(BooleanSupplier haveTime) {
		GlobalTick.runTickChildren((MinecraftServer) (Object) this, haveTime);
	}
}
