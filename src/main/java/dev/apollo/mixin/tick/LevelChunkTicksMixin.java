package dev.apollo.mixin.tick;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.apollo.duck.ApolloTickClockDuck;
import dev.apollo.tick.TickClock;
import java.util.List;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.SavedTick;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LevelChunkTicks.class)
public abstract class LevelChunkTicksMixin<T> implements ApolloTickClockDuck {
	@Unique
	private final TickClock apollo$clock = new TickClock();

	@Override
	public TickClock apollo$clock() {
		return this.apollo$clock;
	}

	// Salvataggio e caricamento usano l'orologio del chunk, cosi' il ritardo rimasto non cambia.
	@WrapMethod(method = "pack(J)Ljava/util/List;")
	private List<SavedTick<T>> apollo$wrapPack(long currentTick, Operation<List<SavedTick<T>>> original) {
		return original.call(this.apollo$clock.time(currentTick));
	}

	@WrapMethod(method = "unpack(J)V")
	private void apollo$wrapUnpack(long currentTick, Operation<Void> original) {
		original.call(this.apollo$clock.time(currentTick));
	}
}
