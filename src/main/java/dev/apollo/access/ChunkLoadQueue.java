package dev.apollo.access;

import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.mixin.accessor.ServerChunkCacheInvoker;
import dev.apollo.schedule.RegionScheduler;
import dev.apollo.schedule.TickContext;
import dev.apollo.schedule.WorldGate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

public final class ChunkLoadQueue {
	private static final Set<String> PENDING = ConcurrentHashMap.newKeySet();

	private static final int MAX_PENDING = 64;

	private ChunkLoadQueue() {
	}

	private record Blocking(ServerChunkCache cache, int x, int z, ChunkStatus status, CompletableFuture<ChunkAccess> future) {
	}

	private static final ConcurrentLinkedQueue<Blocking> BLOCKING = new ConcurrentLinkedQueue<>();

	/** Chiamato dal main thread mentre aspetta i worker: li mette tutti in pausa e carica. */
	public static void runBlockingLoads() {
		if (BLOCKING.isEmpty()) {
			return;
		}
		WorldGate gate = ApolloKernel.get().scheduler().gate();
		gate.close();
		try {
			if (!gate.awaitQuiet(2_000L)) {
				// Meglio caricare comunque che restare bloccati: un worker aspetta un lock.
				dev.apollo.Apollo.LOGGER.error("Apollo: workers not paused after 2s, loading chunks anyway");
			}
			List<Runnable> results = new ArrayList<>();
			Blocking load;
			while ((load = BLOCKING.poll()) != null) {
				results.add(load(load));
			}
			// I worker si risvegliano solo dopo che tutti i caricamenti sono finiti.
			results.forEach(Runnable::run);
		} finally {
			gate.open();
		}
	}

	/** TPS indipendenti: carica subito, senza fermare le altre region. Solo main thread. */
	public static void serveWithoutPause() {
		Blocking load;
		while ((load = BLOCKING.poll()) != null) {
			load(load).run();
		}
	}

	/** Carica il chunk e restituisce l'azione che risveglia il worker. */
	private static Runnable load(Blocking request) {
		CompletableFuture<ChunkAccess> future = request.future();
		try {
			ChunkAccess chunk = request.cache().getChunk(request.x(), request.z(), request.status(), true);
			return () -> future.complete(chunk);
		} catch (Throwable t) {
			return () -> future.completeExceptionally(t);
		}
	}

	/** Allo spegnimento nessuno caricherebbe piu': si liberano i worker in attesa. */
	public static void cancelBlocking() {
		Blocking load;
		while ((load = BLOCKING.poll()) != null) {
			load.future().complete(null);
		}
	}

	/**
	 * Un worker chiede un chunk e aspetta. Restituisce null se aspettare non e' sicuro,
	 * cioe' se ha in mano un blocco che serve anche al main thread per caricare.
	 */
	public static ChunkAccess loadBlocking(ServerChunkCache cache, int x, int z, ChunkStatus status) {
		TickContext context = TickContext.current();
		if (context == null || !context.isRegion()
			|| Thread.holdsLock(context.region().level())
			|| Thread.holdsLock(cache.chunkMap)
			|| Thread.holdsLock(cache.chunkMap.getDistanceManager())) {
			return null;
		}
		RegionScheduler scheduler = ApolloKernel.get().scheduler();
		CompletableFuture<ChunkAccess> future = new CompletableFuture<>();
		BLOCKING.add(new Blocking(cache, x, z, status, future));
		if (!scheduler.accepting()) {
			cancelBlocking();
		} else if (!scheduler.barrierMode()) {
			// Senza barriera il main non sta aspettando: gli si chiede di passare.
			ApolloKernel.get().server().execute(ChunkLoadQueue::serveWithoutPause);
		}
		WorldGate gate = scheduler.gate();
		gate.exit();
		try {
			return future.get(20L, TimeUnit.SECONDS);
		} catch (InterruptedException interrupted) {
			Thread.currentThread().interrupt();
			return null;
		} catch (ExecutionException | TimeoutException e) {
			dev.apollo.Apollo.LOGGER.error("Chunk load failed at [{}, {}]", x, z, e);
			return null;
		} finally {
			gate.enter();
		}
	}

	public static void request(ServerChunkCache cache, int x, int z, ChunkStatus status) {
		String key = System.identityHashCode(cache) + ":" + ChunkPos.pack(x, z) + ":" + status;
		// Limite: troppe richieste insieme intasano il main thread. Si riprova alla lettura successiva.
		if (PENDING.size() >= MAX_PENDING || !PENDING.add(key)) {
			return;
		}
		Runnable load = () -> ((ServerChunkCacheInvoker) cache)
			.apollo$getChunkFutureMainThread(x, z, status, true)
			.whenComplete((result, error) -> PENDING.remove(key));
		if (!ApolloKernel.isRunning() || Thread.currentThread() == ((dev.apollo.mixin.accessor.ServerChunkCacheAccessor) cache).apollo$mainThread()) {
			load.run();
			return;
		}
		ApolloKernel.get().server().execute(() -> {
			try {
				load.run();
			} catch (Throwable t) {
				PENDING.remove(key);
				throw t;
			}
		});
	}
}
