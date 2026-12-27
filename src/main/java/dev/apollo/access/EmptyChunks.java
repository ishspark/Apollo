package dev.apollo.access;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.LevelChunk;

public final class EmptyChunks {
	private EmptyChunks() {
	}

	public static LevelChunk get(ServerLevel level, int chunkX, int chunkZ, boolean write) {
		EmptyChunkLog.warn(level, chunkX, chunkZ, write);
		Holder<Biome> plains = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS);
		return new EmptyLevelChunk(level, new ChunkPos(chunkX, chunkZ), plains);
	}
}
