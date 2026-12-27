package dev.apollo.access;

import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.region.Region;
import dev.apollo.schedule.TickContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

public final class PacketDispatch {
	private PacketDispatch() {
	}

	public static boolean routeToRegion(Object listener, Runnable handle) {
		if (!ApolloKernel.isRunning()) {
			return false;
		}
		TickContext context = TickContext.current();
		if (context != null && context.isRegion()) {
			return false;
		}
		if (!(listener instanceof ServerGamePacketListenerImpl game) || game.player == null) {
			return false;
		}
		if (!(game.player.level() instanceof ServerLevel level)) {
			return false;
		}
		Region region = ApolloKernel.get().regionizer(level).regionAt(game.player.chunkPosition());
		if (region == null || region.isDead()) {
			return false;
		}
		region.mailbox().enqueue(dev.apollo.schedule.Mailbox.Priority.PACKET, handle);
		return true;
	}
}
