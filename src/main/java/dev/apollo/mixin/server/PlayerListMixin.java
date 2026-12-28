package dev.apollo.mixin.server;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.schedule.WorldPause;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

/** Ingresso, uscita, rinascita e salvataggio dei giocatori toccano dati usati da tutte le region. */
@Mixin(PlayerList.class)
public abstract class PlayerListMixin {
	@WrapMethod(method = "placeNewPlayer(Lnet/minecraft/network/Connection;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/server/network/CommonListenerCookie;)V")
	private void apollo$pauseForJoin(Connection connection, ServerPlayer player, CommonListenerCookie cookie, Operation<Void> original) {
		WorldPause.run(() -> original.call(connection, player, cookie));
	}

	@WrapMethod(method = "remove(Lnet/minecraft/server/level/ServerPlayer;)V")
	private void apollo$pauseForLeave(ServerPlayer player, Operation<Void> original) {
		WorldPause.run(() -> original.call(player));
	}

	@WrapMethod(method = "respawn(Lnet/minecraft/server/level/ServerPlayer;ZLnet/minecraft/world/entity/Entity$RemovalReason;)Lnet/minecraft/server/level/ServerPlayer;")
	private ServerPlayer apollo$pauseForRespawn(ServerPlayer player, boolean keepAllData, Entity.RemovalReason reason, Operation<ServerPlayer> original) {
		return WorldPause.call(() -> original.call(player, keepAllData, reason));
	}

	@WrapMethod(method = "saveAll()V")
	private void apollo$pauseForSaveAll(Operation<Void> original) {
		WorldPause.run(() -> original.call());
	}
}
