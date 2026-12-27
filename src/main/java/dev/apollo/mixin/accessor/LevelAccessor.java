package dev.apollo.mixin.accessor;

import java.util.List;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import net.minecraft.world.level.redstone.CollectingNeighborUpdater;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Level.class)
public interface LevelAccessor {
	@Accessor("blockEntityTickers")
	List<TickingBlockEntity> apollo$blockEntityTickers();

	@Accessor("pendingBlockEntityTickers")
	List<TickingBlockEntity> apollo$pendingBlockEntityTickers();

	@Accessor("tickingBlockEntities")
	boolean apollo$tickingBlockEntities();

	@Accessor("tickingBlockEntities")
	void apollo$setTickingBlockEntities(boolean ticking);

	@Accessor("neighborUpdater")
	CollectingNeighborUpdater apollo$neighborUpdater();
}
