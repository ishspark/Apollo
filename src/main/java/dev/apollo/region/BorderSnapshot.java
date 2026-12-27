package dev.apollo.region;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

public final class BorderSnapshot {
	public static final BorderSnapshot EMPTY = new BorderSnapshot(0L, new Long2ObjectOpenHashMap<>());

	private final long epoch;
	private final Long2ObjectOpenHashMap<ChunkCopy> chunks;

	private BorderSnapshot(long epoch, Long2ObjectOpenHashMap<ChunkCopy> chunks) {
		this.epoch = epoch;
		this.chunks = chunks;
	}

	public static void capture(Region region) {
		Long2ObjectOpenHashMap<ChunkCopy> border = new Long2ObjectOpenHashMap<>();
		for (LevelChunk chunk : region.data().tickingChunks()) {
			ChunkPos pos = chunk.getPos();
			if (isBorder(region, pos.x(), pos.z())) {
				border.put(pos.pack(), ChunkCopy.of(chunk));
			}
		}
		region.setBorderSnapshot(new BorderSnapshot(region.epoch(), border));
		region.setBorderWrite(false);
	}

	public BlockState getBlockState(BlockPos pos) {
		ChunkCopy chunk = this.chunks.get(ChunkPos.containing(pos).pack());
		return chunk == null ? null : chunk.getBlockState(pos);
	}

	public FluidState getFluidState(BlockPos pos) {
		ChunkCopy chunk = this.chunks.get(ChunkPos.containing(pos).pack());
		return chunk == null ? null : chunk.getFluidState(pos);
	}

	public long epoch() {
		return this.epoch;
	}

	private static boolean isBorder(Region region, int chunkX, int chunkZ) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (dx == 0 && dz == 0) {
					continue;
				}
				Region owner = dev.apollo.bootstrap.ApolloKernel.get().regionizer(region.level()).regionAtChunk(chunkX + dx, chunkZ + dz);
				if (owner != null && owner != region) {
					return true;
				}
			}
		}
		return false;
	}

	private record ChunkCopy(int minSectionY, LevelChunkSection[] sections) {
		private static ChunkCopy of(LevelChunk chunk) {
			LevelChunkSection[] source = chunk.getSections();
			LevelChunkSection[] copy = new LevelChunkSection[source.length];
			for (int i = 0; i < source.length; i++) {
				copy[i] = source[i].copy();
			}
			return new ChunkCopy(chunk.getMinSectionY(), copy);
		}

		private BlockState getBlockState(BlockPos pos) {
			LevelChunkSection section = section(pos);
			return section == null ? Blocks.VOID_AIR.defaultBlockState() : section.getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
		}

		private FluidState getFluidState(BlockPos pos) {
			LevelChunkSection section = section(pos);
			return section == null ? Fluids.EMPTY.defaultFluidState() : section.getFluidState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
		}

		private LevelChunkSection section(BlockPos pos) {
			int index = (pos.getY() >> 4) - this.minSectionY;
			if (index < 0 || index >= this.sections.length) {
				return null;
			}
			return this.sections[index];
		}
	}
}
