package dev.apollo.mixin.entity;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.access.EntityManagerLocks;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.minecraft.world.level.entity.Visibility;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(PersistentEntitySectionManager.class)
public abstract class PersistentEntitySectionManagerMixin<T extends EntityAccess> {
	@WrapMethod(method = "addNewEntity(Lnet/minecraft/world/level/entity/EntityAccess;)Z")
	private boolean apollo$wrapAddNew(T entity, Operation<Boolean> original) {
		synchronized (apollo$distanceManager()) {
			synchronized (this) {
				return original.call(entity);
			}
		}
	}

	@WrapMethod(method = "addLegacyChunkEntities(Ljava/util/stream/Stream;)V")
	private void apollo$wrapAddLegacy(Stream<T> entities, Operation<Void> original) {
		synchronized (apollo$distanceManager()) {
			synchronized (this) {
				original.call(entities);
			}
		}
	}

	@WrapMethod(method = "addWorldGenChunkEntities(Ljava/util/stream/Stream;)V")
	private void apollo$wrapAddWorldGen(Stream<T> entities, Operation<Void> original) {
		synchronized (apollo$distanceManager()) {
			synchronized (this) {
				original.call(entities);
			}
		}
	}

	@WrapMethod(method = "updateChunkStatus(Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/server/level/FullChunkStatus;)V")
	private void apollo$wrapUpdateFull(ChunkPos pos, FullChunkStatus status, Operation<Void> original) {
		synchronized (apollo$distanceManager()) {
			synchronized (this) {
				original.call(pos, status);
			}
		}
	}

	@WrapMethod(method = "updateChunkStatus(Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/world/level/entity/Visibility;)V")
	private void apollo$wrapUpdateVisibility(ChunkPos pos, Visibility visibility, Operation<Void> original) {
		synchronized (apollo$distanceManager()) {
			synchronized (this) {
				original.call(pos, visibility);
			}
		}
	}

	@WrapMethod(method = "tick()V")
	private void apollo$wrapTick(Operation<Void> original) {
		synchronized (apollo$distanceManager()) {
			synchronized (this) {
				original.call();
			}
		}
	}

	@WrapMethod(method = "processPendingLoads()V")
	private void apollo$wrapPendingLoads(Operation<Void> original) {
		synchronized (apollo$distanceManager()) {
			synchronized (this) {
				original.call();
			}
		}
	}

	@WrapMethod(method = "processUnloads()V")
	private void apollo$wrapProcessUnloads(Operation<Void> original) {
		synchronized (apollo$distanceManager()) {
			synchronized (this) {
				original.call();
			}
		}
	}

	@WrapMethod(method = "unloadEntity(Lnet/minecraft/world/level/entity/EntityAccess;)V")
	private void apollo$wrapUnloadEntity(T entity, Operation<Void> original) {
		synchronized (apollo$distanceManager()) {
			synchronized (this) {
				original.call(entity);
			}
		}
	}

	@WrapMethod(method = "processChunkUnload(J)Z")
	private boolean apollo$wrapProcessChunkUnload(long chunkKey, Operation<Boolean> original) {
		synchronized (apollo$distanceManager()) {
			synchronized (this) {
				return original.call(chunkKey);
			}
		}
	}

	@WrapMethod(method = "stopTracking(Lnet/minecraft/world/level/entity/EntityAccess;)V")
	private void apollo$wrapStopTracking(T entity, Operation<Void> original) {
		synchronized (apollo$distanceManager()) {
			synchronized (this) {
				original.call(entity);
			}
		}
	}

	@WrapMethod(method = "stopTicking(Lnet/minecraft/world/level/entity/EntityAccess;)V")
	private void apollo$wrapStopTicking(T entity, Operation<Void> original) {
		synchronized (apollo$distanceManager()) {
			synchronized (this) {
				original.call(entity);
			}
		}
	}

	@WrapMethod(method = "canPositionTick(Lnet/minecraft/core/BlockPos;)Z")
	private boolean apollo$wrapCanPositionTickBlock(BlockPos pos, Operation<Boolean> original) {
		synchronized (apollo$distanceManager()) {
			synchronized (this) {
				return original.call(pos);
			}
		}
	}

	@WrapMethod(method = "canPositionTick(Lnet/minecraft/world/level/ChunkPos;)Z")
	private boolean apollo$wrapCanPositionTickChunk(ChunkPos pos, Operation<Boolean> original) {
		synchronized (apollo$distanceManager()) {
			synchronized (this) {
				return original.call(pos);
			}
		}
	}

	private Object apollo$distanceManager() {
		return EntityManagerLocks.distanceManager(this);
	}
}
