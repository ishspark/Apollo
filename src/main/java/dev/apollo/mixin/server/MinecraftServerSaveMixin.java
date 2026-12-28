package dev.apollo.mixin.server;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.schedule.WorldPause;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(MinecraftServer.class)
public abstract class MinecraftServerSaveMixin {
	@WrapMethod(method = "saveEverything(ZZZ)Z")
	private boolean apollo$saveWithWorkersPaused(boolean silent, boolean flush, boolean force, Operation<Boolean> original) {
		return WorldPause.call(() -> original.call(silent, flush, force));
	}
}
