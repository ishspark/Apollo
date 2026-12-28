package dev.apollo.mixin.accessor;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.ticks.ScheduledTick;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LevelTicks.class)
public interface LevelTicksAccessor<T> {
	@Accessor("allContainers")
	Long2ObjectMap<LevelChunkTicks<T>> apollo$allContainers();

	@Accessor("toRunThisTick")
	Queue<ScheduledTick<T>> apollo$toRunThisTick();

	@Accessor("alreadyRunThisTick")
	List<ScheduledTick<T>> apollo$alreadyRunThisTick();

	@Accessor("toRunThisTickSet")
	Set<ScheduledTick<?>> apollo$toRunThisTickSet();
}
