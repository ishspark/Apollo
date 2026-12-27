package dev.apollo.mixin.entity;

import dev.apollo.duck.ApolloEntityDuck;
import dev.apollo.ownership.Ownership;
import dev.apollo.schedule.TickContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityOwnershipMixin implements ApolloEntityDuck {
	@Unique
	private volatile boolean apollo$teleporting;

	@Override
	public boolean apollo$isTeleporting() {
		return this.apollo$teleporting;
	}

	@Override
	public void apollo$setTeleporting(boolean teleporting) {
		this.apollo$teleporting = teleporting;
	}

	@Inject(method = "tick()V", at = @At("HEAD"), cancellable = true)
	private void apollo$skipTeleportingTick(CallbackInfo ci) {
		if (this.apollo$teleporting) {
			ci.cancel();
			return;
		}
		TickContext context = TickContext.current();
		if (context != null && context.isRegion()) {
			Ownership.checkEntity((Entity) (Object) this);
		}
	}

	@Inject(method = "setPos(DDD)V", at = @At("TAIL"))
	private void apollo$trackChunkMove(double x, double y, double z, CallbackInfo ci) {
		apollo$rehomeIfNeeded();
	}

	@Inject(method = "setPos(Lnet/minecraft/world/phys/Vec3;)V", at = @At("TAIL"))
	private void apollo$trackChunkMoveVec(Vec3 pos, CallbackInfo ci) {
		apollo$rehomeIfNeeded();
	}

	@Unique
	private ChunkPos apollo$lastChunk;

	@Unique
	private void apollo$rehomeIfNeeded() {
		this.apollo$lastChunk = dev.apollo.track.EntityRegionTracker.rehome((Entity) (Object) this, this.apollo$lastChunk);
	}
}
