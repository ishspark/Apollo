package dev.apollo.mixin.server;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.schedule.MainThreadCalls;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.execution.ExecutionContext;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Commands.class)
public abstract class CommandsMixin {
	// Command block: anche la lettura del testo del comando avviene sul main thread.
	@WrapMethod(method = "performPrefixedCommand(Lnet/minecraft/commands/CommandSourceStack;Ljava/lang/String;)V")
	private void apollo$commandOnMain(CommandSourceStack sender, String command, Operation<Void> original) {
		MainThreadCalls.exclusive(() -> {
			original.call(sender, command);
			return null;
		});
	}

	// Punto da cui passano tutti gli altri comandi: chat, console, funzioni.
	@WrapMethod(method = "executeCommandInContext(Lnet/minecraft/commands/CommandSourceStack;Ljava/util/function/Consumer;)V")
	private static void apollo$executeOnMain(
		CommandSourceStack context,
		Consumer<ExecutionContext<CommandSourceStack>> config,
		Operation<Void> original
	) {
		MainThreadCalls.exclusive(() -> {
			original.call(context, config);
			return null;
		});
	}
}
