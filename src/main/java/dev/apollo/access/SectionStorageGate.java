package dev.apollo.access;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.schedule.TickContext;
import dev.apollo.mixin.accessor.SectionStorageAccessor;
import java.util.Optional;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.storage.SectionStorage;

public final class SectionStorageGate {
	private SectionStorageGate() {
	}

	@SuppressWarnings("unchecked")
	public static <R> Optional<R> getOrLoad(SectionStorage<R, ?> storage, long sectionPos, Operation<Optional<R>> original) {
		if (!ApolloKernel.isRunning() || Thread.currentThread() == ApolloKernel.get().server().getRunningThread()) {
			return original.call(sectionPos);
		}
		TickContext context = TickContext.current();
		if (context == null || !context.isRegion()) {
			return original.call(sectionPos);
		}
		SectionStorageAccessor<R> accessor = (SectionStorageAccessor<R>) storage;
		if (accessor.apollo$outsideStoredRange(sectionPos)) {
			return Optional.empty();
		}
		Optional<R> loaded = accessor.apollo$get(sectionPos);
		if (loaded != null) {
			return loaded;
		}
		if (context.region() != null && context.region().level() instanceof ServerLevel level) {
			ChunkNowGate.requestLoad(level.getChunkSource(), SectionPos.x(sectionPos), SectionPos.z(sectionPos), ChunkStatus.FULL);
		}
		return Optional.empty();
	}
}
