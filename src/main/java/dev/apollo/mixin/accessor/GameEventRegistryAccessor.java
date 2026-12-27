package dev.apollo.mixin.accessor;

import java.util.List;
import net.minecraft.world.level.gameevent.EuclideanGameEventListenerRegistry;
import net.minecraft.world.level.gameevent.GameEventListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EuclideanGameEventListenerRegistry.class)
public interface GameEventRegistryAccessor {
	@Accessor("listeners")
	List<GameEventListener> apollo$listeners();

	@Accessor("level")
	net.minecraft.server.level.ServerLevel apollo$level();
}
