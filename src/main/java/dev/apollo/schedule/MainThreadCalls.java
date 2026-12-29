package dev.apollo.schedule;

import dev.apollo.bootstrap.ApolloKernel;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;

/**
 * Operazioni che toccano tutto il mondo (comandi, datapack, nuovi raid): le esegue il main thread con
 * i worker fermi. Un worker che le richiede aspetta il risultato, come se le avesse eseguite lui.
 */
public final class MainThreadCalls {
	private record Call(Supplier<Object> action, CompletableFuture<Object> result) {
	}

	private static final ConcurrentLinkedQueue<Call> QUEUE = new ConcurrentLinkedQueue<>();

	private MainThreadCalls() {
	}

	@SuppressWarnings("unchecked")
	public static <T> T exclusive(Supplier<T> action) {
		if (!ApolloKernel.isRunning()) {
			return action.get();
		}
		if (Thread.currentThread() == ApolloKernel.get().server().getRunningThread()) {
			return WorldPause.call(action);
		}
		TickContext context = TickContext.current();
		if (context == null || !context.isRegion()) {
			return action.get();
		}
		ServerLevel level = context.region().level();
		if (Thread.holdsLock(level.getChunkSource().chunkMap) || Thread.holdsLock(level.getChunkSource().chunkMap.getDistanceManager())) {
			// Aspettare con un lock in mano bloccherebbe il main: si esegue qui come prima.
			dev.apollo.Apollo.LOGGER.warn("Apollo: global operation run on a worker because it holds a lock");
			return action.get();
		}
		RegionScheduler scheduler = ApolloKernel.get().scheduler();
		CompletableFuture<Object> result = new CompletableFuture<>();
		QUEUE.add(new Call((Supplier<Object>) action, result));
		if (!scheduler.accepting()) {
			cancel();
		} else if (!scheduler.barrierMode()) {
			ApolloKernel.get().server().execute(MainThreadCalls::serve);
		}
		WorldGate gate = scheduler.gate();
		gate.exit();
		try {
			return (T) result.get(60L, TimeUnit.SECONDS);
		} catch (InterruptedException interrupted) {
			Thread.currentThread().interrupt();
			return null;
		} catch (ExecutionException failed) {
			// Lo stesso errore che si avrebbe eseguendo qui.
			if (failed.getCause() instanceof RuntimeException runtime) {
				throw runtime;
			}
			if (failed.getCause() instanceof Error error) {
				throw error;
			}
			throw new IllegalStateException(failed.getCause());
		} catch (TimeoutException timeout) {
			dev.apollo.Apollo.LOGGER.error("Apollo: main thread did not run a global operation within 60s");
			return null;
		} finally {
			gate.enter();
		}
	}

	/** Solo main thread. */
	public static void serve() {
		Call call;
		while ((call = QUEUE.poll()) != null) {
			try {
				call.result().complete(WorldPause.call(call.action()));
			} catch (Throwable t) {
				call.result().completeExceptionally(t);
			}
		}
	}

	/** Allo spegnimento nessuno servirebbe piu' la coda. */
	public static void cancel() {
		Call call;
		while ((call = QUEUE.poll()) != null) {
			call.result().complete(null);
		}
	}
}
