package dev.apollo.schedule;

import dev.apollo.bootstrap.ApolloKernel;
import java.util.function.Supplier;

/** Esegue sul main thread un'operazione globale (salvataggio, ingresso, uscita) con i worker fermi. */
public final class WorldPause {
	// Letto e scritto solo dal main thread.
	private static int depth;

	private WorldPause() {
	}

	/** True se il main thread sta lavorando con tutti i worker fermi. */
	public static boolean active() {
		return depth > 0;
	}

	public static <T> T call(Supplier<T> action) {
		if (depth > 0 || !ApolloKernel.isRunning() || Thread.currentThread() != ApolloKernel.get().server().getRunningThread()) {
			return action.get();
		}
		WorldGate gate = ApolloKernel.get().scheduler().gate();
		gate.close();
		depth++;
		try {
			// Con la barriera i worker sono gia' fermi e non si aspetta nulla.
			if (!gate.awaitQuiet(5_000L)) {
				dev.apollo.Apollo.LOGGER.error("Apollo: workers not paused after 5s, continuing anyway");
			}
			return action.get();
		} finally {
			depth--;
			gate.open();
		}
	}

	public static void run(Runnable action) {
		call(() -> {
			action.run();
			return null;
		});
	}
}
