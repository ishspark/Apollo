package dev.apollo.tick;

import dev.apollo.mixin.accessor.ServerChunkCacheInvoker;
import dev.apollo.region.Region;
import java.util.List;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LocalMobCapCalculator;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gamerules.GameRules;

public final class RegionSpawning {
	private RegionSpawning() {
	}

	public static void tick(Region region) {
		ServerLevel level = region.level();
		if (!level.tickRateManager().runsNormally()) {
			return;
		}
		ServerChunkCache cache = level.getChunkSource();
		int spawnable = Math.max(1, region.data().tickingChunks().size());
		NaturalSpawner.SpawnState state = NaturalSpawner.createState(
			spawnable,
			level,
			(packed, consumer) -> {
				ChunkPos pos = ChunkPos.unpack(packed);
				LevelChunk chunk = cache.getChunkNow(pos.x(), pos.z());
				if (chunk != null) {
					consumer.accept(chunk);
				}
			},
			new LocalMobCapCalculator(cache.chunkMap)
		);
		boolean spawnEnemies = level.getGameRules().get(GameRules.SPAWN_MOBS);
		List<MobCategory> categories = NaturalSpawner.getFilteredSpawningCategories(
			state,
			spawnEnemies,
			level.getGameTime() % 400L == 0L
		);
		ServerChunkCacheInvoker invoker = (ServerChunkCacheInvoker) cache;
		for (LevelChunk chunk : region.data().tickingChunks()) {
			invoker.apollo$tickSpawningChunk(chunk, categories, state);
		}
		ChunkPos spawn = ChunkPos.containing(level.getRespawnData().pos());
		if (region.data().snapshotContains(spawn.pack())) {
			level.tickCustomSpawners(spawnEnemies);
		}
	}
}
