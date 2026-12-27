package dev.apollo.access;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.ThreadSafeLegacyRandomSource;

public final class LevelRandoms {
	private LevelRandoms() {
	}

	@SuppressWarnings("deprecation")
	public static RandomSource threadSafe() {
		return new ThreadSafeLegacyRandomSource(RandomSupport.generateUniqueSeed());
	}
}
