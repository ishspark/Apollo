package dev.apollo.mixin.server;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.schedule.MainThreadCalls;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raids;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Raids.class)
public abstract class RaidsMixin {
	// Creare un raid modifica la lista che tutte le region leggono.
	@WrapMethod(method = "createOrExtendRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/entity/raid/Raid;")
	private Raid apollo$createRaidOnMain(ServerPlayer player, BlockPos position, Operation<Raid> original) {
		return MainThreadCalls.exclusive(() -> original.call(player, position));
	}
}
