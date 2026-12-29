package dev.apollo.mixin.entity;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.duck.ApolloEntityDuck;
import dev.apollo.ownership.Ownership;
import dev.apollo.region.Region;
import dev.apollo.schedule.TickContext;
import dev.apollo.schedule.WorldPause;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Entity.class)
public abstract class EntityTeleportMixin {
	@WrapMethod(method = "teleport(Lnet/minecraft/world/level/portal/TeleportTransition;)Lnet/minecraft/world/entity/Entity;")
	private Entity apollo$wrapTeleport(TeleportTransition transition, Operation<Entity> original) {
		if (!ApolloKernel.isRunning() || transition == null || transition.newLevel() == null) {
			return original.call(transition);
		}
		// Teletrasporto da comando: i worker sono fermi, si esegue subito.
		if (Ownership.isMainThread() && WorldPause.active()) {
			return original.call(transition);
		}
		Entity self = (Entity) (Object) this;
		ApolloEntityDuck duck = (ApolloEntityDuck) self;
		if (duck.apollo$isTeleporting()) {
			TickContext context = TickContext.current();
			if (context != null && context.isRegion()) {
				Entity result = original.call(transition);
				duck.apollo$setTeleporting(false);
				if (result != null) {
					((ApolloEntityDuck) result).apollo$setTeleporting(false);
				}
				return result;
			}
		}
		ServerLevel destination = transition.newLevel();
		ChunkPos destChunk = ChunkPos.containing(BlockPos.containing(transition.position()));
		Region destRegion = ApolloKernel.get().regionizer(destination).regionAt(destChunk);
		TickContext context = TickContext.current();
		if (destRegion == null || destRegion.isDead()) {
			return original.call(transition);
		}
		if (context != null && context.isRegion() && context.region() == destRegion && self.level() == destination) {
			return original.call(transition);
		}
		duck.apollo$setTeleporting(true);
		destRegion.mailbox().enqueue(dev.apollo.schedule.Mailbox.Priority.TELEPORT, () -> {
			try {
				Entity result = original.call(transition);
				if (result != null) {
					((ApolloEntityDuck) result).apollo$setTeleporting(false);
				}
			} finally {
				duck.apollo$setTeleporting(false);
			}
		});
		return self;
	}
}
