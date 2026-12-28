package dev.apollo;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class ApolloConfig {
	private static final Path PATH = Path.of("config", "apollo.properties");

	public final int threads;
	public final int sectionShift;
	public final int mergeRadius;
	public final int bufferRadius;
	public final boolean ownershipStrict;
	public final int idleTickRate;
	public final long overloadNanos;
	public final boolean debug;
	public final boolean haloParallel;
	public final int catchUpLimit;
	public final boolean independentTps;

	private ApolloConfig(
		int threads,
		int sectionShift,
		int mergeRadius,
		int bufferRadius,
		boolean ownershipStrict,
		int idleTickRate,
		long overloadNanos,
		boolean debug,
		boolean haloParallel,
		int catchUpLimit,
		boolean independentTps
	) {
		this.threads = threads;
		this.sectionShift = sectionShift;
		this.mergeRadius = mergeRadius;
		this.bufferRadius = bufferRadius;
		this.ownershipStrict = ownershipStrict;
		this.idleTickRate = idleTickRate;
		this.overloadNanos = overloadNanos;
		this.debug = debug;
		this.haloParallel = haloParallel;
		this.catchUpLimit = catchUpLimit;
		this.independentTps = independentTps;
	}

	public static ApolloConfig load() {
		Properties properties = new Properties();
		properties.setProperty("threads", Integer.toString(Math.max(2, Runtime.getRuntime().availableProcessors() / 2)));
		properties.setProperty("sectionShift", "3");
		properties.setProperty("mergeRadius", "1");
		properties.setProperty("bufferRadius", "1");
		properties.setProperty("ownershipStrict", "true");
		properties.setProperty("idleTickRate", "5");
		properties.setProperty("overloadMillis", "40");
		properties.setProperty("debug", "false");
		properties.setProperty("haloParallel", "true");
		properties.setProperty("catchUpLimit", "2");
		properties.setProperty("independentTps", "false");

		try {
			Files.createDirectories(PATH.getParent());
			if (Files.exists(PATH)) {
				try (InputStream in = Files.newInputStream(PATH)) {
					properties.load(in);
				}
			}
			try (OutputStream out = Files.newOutputStream(PATH)) {
				properties.store(out, "Apollo region kernel");
			}
		} catch (IOException ignored) {
		}

		int sectionShift = clamp(parseInt(properties, "sectionShift", 3), 1, 5);
		return new ApolloConfig(
			Math.max(1, parseInt(properties, "threads", 2)),
			sectionShift,
			Math.max(0, parseInt(properties, "mergeRadius", 1)),
			Math.max(0, parseInt(properties, "bufferRadius", 1)),
			Boolean.parseBoolean(properties.getProperty("ownershipStrict", "true")),
			clamp(parseInt(properties, "idleTickRate", 5), 1, 20),
			Math.max(1L, parseInt(properties, "overloadMillis", 40)) * 1_000_000L,
			Boolean.parseBoolean(properties.getProperty("debug", "false")),
			Boolean.parseBoolean(properties.getProperty("haloParallel", "true")),
			clamp(parseInt(properties, "catchUpLimit", 2), 0, 2),
			Boolean.parseBoolean(properties.getProperty("independentTps", "false"))
		);
	}

	private static int parseInt(Properties properties, String key, int fallback) {
		try {
			return Integer.parseInt(properties.getProperty(key, Integer.toString(fallback)).trim());
		} catch (NumberFormatException ignored) {
			return fallback;
		}
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}
}
