package dev.apollo.global;

public record GlobalSnapshot(
	long gameTime,
	boolean raining,
	boolean thundering,
	int randomTickSpeed,
	boolean spawnMobs,
	int playersSleepingPercentage,
	boolean advanceTime,
	boolean advanceWeather
) {
	public static final GlobalSnapshot EMPTY = new GlobalSnapshot(0L, false, false, 3, true, 100, true, true);
}
