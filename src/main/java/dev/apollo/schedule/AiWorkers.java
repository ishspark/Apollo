package dev.apollo.schedule;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

public final class AiWorkers {
	private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(
		Math.max(1, Runtime.getRuntime().availableProcessors() / 4),
		factory()
	);

	private AiWorkers() {
	}

	public static void execute(Runnable task) {
		EXECUTOR.execute(task);
	}

	private static ThreadFactory factory() {
		AtomicInteger ids = new AtomicInteger();
		return runnable -> {
			Thread thread = new Thread(runnable, "apollo-ai-" + ids.incrementAndGet());
			thread.setDaemon(true);
			return thread;
		};
	}
}
