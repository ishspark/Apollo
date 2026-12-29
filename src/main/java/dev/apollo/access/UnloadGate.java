package dev.apollo.access;

import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.region.Region;
import dev.apollo.schedule.TickContext;
import dev.apollo.schedule.WorldPause;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/**
 * Impedisce al main thread di scaricare o salvare un chunk che un worker sta ancora usando.
 * Non aspetta mai: se la region e' occupata si riprova piu' tardi.
 */
public final class UnloadGate {
	// Solo main thread. Per ogni chunk in attesa: id della region e tick finiti quando e' stato visto.
	private final Long2ObjectMap<long[]> waiting = new Long2ObjectOpenHashMap<>();

	/**
	 * Per lo scaricamento: true finche' non e' finito il tick che era in corso alla prima richiesta.
	 * I tick iniziati dopo non vedono piu' il chunk, quindi anche una region sempre occupata lo libera.
	 */
	public boolean isBusy(ServerLevel level, long chunkKey) {
		if (bypass()) {
			return false;
		}
		ChunkPos pos = ChunkPos.unpack(chunkKey);
		Region owner = ApolloKernel.get().regionizer(level).regionAtChunk(pos.x(), pos.z());
		if (owner == null || owner.isDead() || !owner.executing()) {
			this.waiting.remove(chunkKey);
			return false;
		}
		long[] first = this.waiting.get(chunkKey);
		if (first == null || first[0] != owner.id()) {
			this.waiting.put(chunkKey, new long[] {owner.id(), owner.releases()});
			return true;
		}
		if (owner.releases() > first[1]) {
			this.waiting.remove(chunkKey);
			return false;
		}
		return true;
	}

	/** Per il salvataggio di un chunk ancora in uso: si fa solo se la region e' ferma, e la si tiene ferma. */
	public static boolean whileIdle(ServerLevel level, ChunkPos pos, BooleanSupplier action) {
		if (bypass()) {
			return action.getAsBoolean();
		}
		Region owner = ApolloKernel.get().regionizer(level).regionAtChunk(pos.x(), pos.z());
		if (owner == null || owner.isDead()) {
			return action.getAsBoolean();
		}
		if (!owner.tryClaim()) {
			return false;
		}
		try {
			return action.getAsBoolean();
		} finally {
			owner.release();
		}
	}

	// Durante una pausa globale i worker sono gia' fermi.
	private static boolean bypass() {
		if (!ApolloKernel.isRunning() || WorldPause.active()) {
			return true;
		}
		TickContext context = TickContext.current();
		return context != null && context.isRegion();
	}
}
