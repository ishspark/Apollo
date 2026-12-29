package dev.apollo.mixin.server;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.schedule.MainThreadCalls;
import java.util.Collection;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.functions.CommandFunction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.ServerFunctionManager;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerFunctionManager.class)
public abstract class ServerFunctionManagerMixin {
	// Una sola pausa per tutte le funzioni del tick, e nessuna se non ce ne sono.
	@WrapMethod(method = "executeTagFunctions(Ljava/util/Collection;Lnet/minecraft/resources/Identifier;)V")
	private void apollo$oncePerTick(Collection<CommandFunction<CommandSourceStack>> functions, Identifier tag, Operation<Void> original) {
		if (functions.isEmpty()) {
			original.call(functions, tag);
			return;
		}
		MainThreadCalls.exclusive(() -> {
			original.call(functions, tag);
			return null;
		});
	}
}
