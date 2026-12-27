package dev.apollo.tick;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.schedule.TickContext;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.GameEventListenerRegistry;
import net.minecraft.world.phys.Vec3;

public final class RegionGameEvents {
	private RegionGameEvents() {
	}

	public static void post(ServerLevel level, Holder<GameEvent> gameEvent, Vec3 position, GameEvent.Context context, Operation<Void> original) {
		if (!ApolloKernel.isRunning()) {
			original.call(gameEvent, position, context);
			return;
		}
		TickContext tick = TickContext.current();
		if (tick == null || !tick.isRegion()) {
			original.call(gameEvent, position, context);
			return;
		}
		int radius = gameEvent.value().notificationRadius();
		BlockPos center = BlockPos.containing(position);
		int minX = SectionPos.blockToSectionCoord(center.getX() - radius);
		int minY = SectionPos.blockToSectionCoord(center.getY() - radius);
		int minZ = SectionPos.blockToSectionCoord(center.getZ() - radius);
		int maxX = SectionPos.blockToSectionCoord(center.getX() + radius);
		int maxY = SectionPos.blockToSectionCoord(center.getY() + radius);
		int maxZ = SectionPos.blockToSectionCoord(center.getZ() + radius);
		List<GameEvent.ListenerInfo> delayed = new ArrayList<>();
		GameEventListenerRegistry.ListenerVisitor visitor = (listener, pos) -> {
			if (listener.getDeliveryMode() == GameEventListener.DeliveryMode.BY_DISTANCE) {
				delayed.add(new GameEvent.ListenerInfo(gameEvent, position, context, listener, pos));
			} else {
				listener.handleGameEvent(level, gameEvent, context, position);
			}
		};
		for (int chunkX = minX; chunkX <= maxX; chunkX++) {
			for (int chunkZ = minZ; chunkZ <= maxZ; chunkZ++) {
				if (!tick.region().data().snapshotContains(ChunkPos.pack(chunkX, chunkZ))) {
					continue;
				}
				ChunkAccess chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
				if (chunk == null) {
					continue;
				}
				for (int section = minY; section <= maxY; section++) {
					chunk.getListenerRegistry(section).visitInRangeListeners(gameEvent, position, context, visitor);
				}
			}
		}
		if (!delayed.isEmpty()) {
			Collections.sort(delayed);
			for (GameEvent.ListenerInfo info : delayed) {
				info.recipient().handleGameEvent(level, info.gameEvent(), info.context(), info.source());
			}
		}
	}
}
