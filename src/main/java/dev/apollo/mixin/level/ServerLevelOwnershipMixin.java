package dev.apollo.mixin.level;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.duck.ApolloChunkDuck;
import dev.apollo.duck.ApolloLevelDuck;
import dev.apollo.ownership.Ownership;
import dev.apollo.ownership.OwnershipGate;
import dev.apollo.region.Region;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
public abstract class ServerLevelOwnershipMixin {
	@WrapMethod(method = "addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z")
	private boolean apollo$wrapAddFreshEntity(Entity entity, Operation<Boolean> original) {
		return OwnershipGate.addFreshEntity((ServerLevel) (Object) this, entity, original);
	}

	@WrapMethod(method = "addWithUUID(Lnet/minecraft/world/entity/Entity;)Z")
	private boolean apollo$wrapAddWithUUID(Entity entity, Operation<Boolean> original) {
		return OwnershipGate.addWithUUID((ServerLevel) (Object) this, entity, original);
	}

	@Inject(method = "tickNonPassenger(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"))
	private void apollo$checkTickNonPassenger(Entity entity, CallbackInfo ci) {
		dev.apollo.schedule.TickContext context = dev.apollo.schedule.TickContext.current();
		if (context != null && context.isRegion()) {
			Ownership.checkEntity(entity);
		}
	}

	@Inject(method = "tickChunk(Lnet/minecraft/world/level/chunk/LevelChunk;I)V", at = @At("HEAD"))
	private void apollo$markChunkOwner(LevelChunk chunk, int tickSpeed, CallbackInfo ci) {
		ServerLevel level = (ServerLevel) (Object) this;
		Region region = ((ApolloLevelDuck) level).apollo$regionizer() == null ? null : ((ApolloLevelDuck) level).apollo$regionizer().regionAt(chunk.getPos());
		if (region != null) {
			((ApolloChunkDuck) chunk).apollo$setRegionId(region.id());
		}
	}
}
