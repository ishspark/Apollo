package dev.apollo.tick;

import dev.apollo.duck.ApolloEntityDuck;
import dev.apollo.mixin.accessor.ServerGamePacketListenerAccessor;
import dev.apollo.region.Region;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

public final class RegionPlayerTick {
	private RegionPlayerTick() {
	}

	public static void tickPlayers(Region region) {
		List<Entity> entities = new ArrayList<>(region.data().entities());
		for (Entity entity : entities) {
			if (!(entity instanceof ServerPlayer player)) {
				continue;
			}
			if (player instanceof ApolloEntityDuck duck && duck.apollo$isTeleporting()) {
				continue;
			}
			if (!region.data().snapshotContains(player.chunkPosition().pack())) {
				continue;
			}
			if (player.connection == null) {
				continue;
			}
			((ServerGamePacketListenerAccessor) player.connection).apollo$tickPlayer();
			player.connection.chunkSender.sendNextChunks(player);
		}
	}
}
