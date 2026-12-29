package dev.apollo.mixin.server;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreAccess;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** I punteggi (morti, uccisioni...) vengono scritti dai worker: squadre e obiettivi solo dai comandi. */
@Mixin(Scoreboard.class)
public abstract class ScoreboardMixin {
	@SuppressWarnings("rawtypes")
	@Mutable
	@Final
	@Shadow
	private Map playerScores;

	@Unique
	private final Object apollo$scoreLock = new Object();

	@SuppressWarnings("unchecked")
	@Inject(method = "<init>", at = @At("TAIL"))
	private void apollo$threadSafeScores(CallbackInfo ci) {
		this.playerScores = new ConcurrentHashMap<>(this.playerScores);
	}

	@WrapMethod(method = "getOrCreatePlayerScore(Lnet/minecraft/world/scores/ScoreHolder;Lnet/minecraft/world/scores/Objective;Z)Lnet/minecraft/world/scores/ScoreAccess;")
	private ScoreAccess apollo$createScoreOnce(ScoreHolder holder, Objective objective, boolean forceWritable, Operation<ScoreAccess> original) {
		synchronized (this.apollo$scoreLock) {
			return original.call(holder, objective, forceWritable);
		}
	}
}
