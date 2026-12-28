package dev.apollo.mixin.chunk;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.tick.RegionBroadcast;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerChunkCache.class)
public abstract class ChunkBroadcastMixin {
	@Mutable
	@Final
	@Shadow
	private Set<ChunkHolder> chunkHoldersToBroadcast;

	// La lista viene usata da piu' thread: quella originale non lo permette.
	@Inject(method = "<init>", at = @At("TAIL"))
	private void apollo$threadSafeBroadcastSet(CallbackInfo ci) {
		Set<ChunkHolder> set = ConcurrentHashMap.newKeySet();
		set.addAll(this.chunkHoldersToBroadcast);
		this.chunkHoldersToBroadcast = set;
	}

	@WrapMethod(method = "broadcastChangedChunks(Lnet/minecraft/util/profiling/ProfilerFiller;)V")
	private void apollo$broadcastUnownedOnly(ProfilerFiller profiler, Operation<Void> original) {
		if (!ApolloKernel.isRunning()) {
			original.call(profiler);
			return;
		}
		RegionBroadcast.tickUnowned((ServerChunkCache) (Object) this);
	}
}
