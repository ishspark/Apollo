package dev.apollo.mixin.accessor;

import java.util.Queue;
import net.minecraft.network.PacketProcessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PacketProcessor.class)
public interface PacketProcessorAccessor {
	@Accessor("packetsToBeHandled")
	Queue<?> apollo$packetsToBeHandled();

	@Accessor("closed")
	boolean apollo$closed();
}
