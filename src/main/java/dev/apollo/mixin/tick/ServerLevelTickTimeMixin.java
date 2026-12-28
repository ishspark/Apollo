package dev.apollo.mixin.tick;

import dev.apollo.tick.RegionClock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickPriority;
import org.spongepowered.asm.mixin.Mixin;

/** Sostituisce i due metodi default di LevelAccessor, che usano sempre l'orario del server. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelTickTimeMixin {
	public <T> ScheduledTick<T> createTick(BlockPos pos, T type, int tickDelay, TickPriority priority) {
		ServerLevel level = (ServerLevel) (Object) this;
		return new ScheduledTick<>(type, pos, RegionClock.time(level, pos) + tickDelay, priority, level.nextSubTickCount());
	}

	public <T> ScheduledTick<T> createTick(BlockPos pos, T type, int tickDelay) {
		ServerLevel level = (ServerLevel) (Object) this;
		return new ScheduledTick<>(type, pos, RegionClock.time(level, pos) + tickDelay, level.nextSubTickCount());
	}
}
