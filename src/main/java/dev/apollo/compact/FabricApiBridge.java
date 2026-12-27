package dev.apollo.compact;

import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.command.ApolloStatusCommand;
import dev.apollo.schedule.TickContext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.LevelChunk;

public final class FabricApiBridge {
	private FabricApiBridge() {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> ApolloKernel.stop());
		CommandRegistrationCallback.EVENT.register(ApolloStatusCommand::register);
		ServerTickEvents.START_SERVER_TICK.register(server -> {
			if (ApolloKernel.isRunning() && TickContext.current() == null) {
				ApolloKernel.get().global().bindThread(Thread.currentThread());
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (ApolloKernel.isRunning()) {
				ApolloKernel.get().global().mailbox().drain();
			}
		});
		ServerTickEvents.START_LEVEL_TICK.register(level -> {
			if (ApolloKernel.isRunning()) {
				ApolloKernel.get().regionizer(level);
			}
		});
		ServerChunkEvents.CHUNK_LOAD.register(FabricApiBridge::onChunkLoad);
		ServerChunkEvents.CHUNK_UNLOAD.register(FabricApiBridge::onChunkUnload);
		ServerEntityEvents.ENTITY_LOAD.register(FabricApiBridge::onEntityLoad);
		ServerEntityEvents.ENTITY_UNLOAD.register(FabricApiBridge::onEntityUnload);
	}

	private static void onChunkLoad(ServerLevel level, LevelChunk chunk, boolean generated) {
		if (ApolloKernel.isRunning()) {
			ApolloKernel.get().onChunkLoad(level, chunk);
		}
	}

	private static void onChunkUnload(ServerLevel level, LevelChunk chunk) {
		if (ApolloKernel.isRunning()) {
			ApolloKernel.get().onChunkUnload(level, chunk);
		}
	}

	private static void onEntityLoad(Entity entity, ServerLevel level) {
		if (ApolloKernel.isRunning()) {
			ApolloKernel.get().onEntityLoad(level, entity);
		}
	}

	private static void onEntityUnload(Entity entity, ServerLevel level) {
		if (ApolloKernel.isRunning()) {
			ApolloKernel.get().onEntityUnload(level, entity);
		}
	}
}
