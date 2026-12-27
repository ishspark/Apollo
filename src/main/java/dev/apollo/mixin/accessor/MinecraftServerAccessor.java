package dev.apollo.mixin.accessor;

import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerTickRateManager;
import net.minecraft.server.notifications.ServerActivityMonitor;
import net.minecraft.server.players.PlayerList;
import net.minecraft.util.debug.ServerDebugSubscribers;
import net.minecraft.world.clock.ServerClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MinecraftServer.class)
public interface MinecraftServerAccessor {
	@Accessor("tickRateManager")
	ServerTickRateManager apollo$tickRateManager();

	@Accessor("clockManager")
	ServerClockManager apollo$clockManager();

	@Accessor("tickCount")
	int apollo$tickCount();

	@Accessor("playerList")
	PlayerList apollo$playerList();

	@Accessor("debugSubscribers")
	ServerDebugSubscribers apollo$debugSubscribers();

	@Accessor("tickables")
	List<Runnable> apollo$tickables();

	@Accessor("serverActivityMonitor")
	ServerActivityMonitor apollo$serverActivityMonitor();

	@Invoker("updateEffectiveRespawnData")
	void apollo$updateEffectiveRespawnData();

	@Invoker("tickConnection")
	void apollo$tickConnection();
}
