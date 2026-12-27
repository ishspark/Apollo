package dev.apollo.mixin.accessor;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.SleepStatus;
import net.minecraft.util.debug.LevelDebugSynchronizers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.raid.Raids;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import net.minecraft.world.level.BlockEventData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.dimension.end.EnderDragonFight;
import net.minecraft.world.level.entity.EntityTickList;
import net.minecraft.world.level.entity.LevelEntityGetter;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.redstone.CollectingNeighborUpdater;
import net.minecraft.world.ticks.LevelTicks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ServerLevel.class)
public interface ServerLevelAccessor {
	@Accessor("handlingTick")
	void apollo$setHandlingTick(boolean handlingTick);

	@Accessor("sleepStatus")
	SleepStatus apollo$sleepStatus();

	@Accessor("players")
	List<ServerPlayer> apollo$players();

	@Accessor("blockTicks")
	LevelTicks<Block> apollo$blockTicks();

	@Accessor("fluidTicks")
	LevelTicks<Fluid> apollo$fluidTicks();

	@Accessor("blockEvents")
	ObjectLinkedOpenHashSet<BlockEventData> apollo$blockEvents();

	@Accessor("blockEventsToReschedule")
	List<BlockEventData> apollo$blockEventsToReschedule();

	@Accessor("raids")
	Raids apollo$raids();

	@Accessor("emptyTime")
	int apollo$emptyTime();

	@Accessor("emptyTime")
	void apollo$setEmptyTime(int emptyTime);

	@Accessor("dragonFight")
	EnderDragonFight apollo$dragonFight();

	@Accessor("entityTickList")
	EntityTickList apollo$entityTickList();

	@Accessor("entityManager")
	PersistentEntitySectionManager<Entity> apollo$entityManager();

	@Accessor("debugSynchronizers")
	LevelDebugSynchronizers apollo$debugSynchronizers();

	@Accessor("chunkSource")
	ServerChunkCache apollo$chunkSource();

	@Accessor("pathTypesByPosCache")
	net.minecraft.world.level.pathfinder.PathTypeCache apollo$pathTypesByPosCache();

	@Accessor("navigatingMobs")
	java.util.Set<net.minecraft.world.entity.Mob> apollo$navigatingMobs();

	@Accessor("isUpdatingNavigations")
	boolean apollo$isUpdatingNavigations();

	@Accessor("isUpdatingNavigations")
	void apollo$setUpdatingNavigations(boolean updating);

	@Accessor("server")
	MinecraftServer apollo$server();

	@Invoker("advanceWeatherCycle")
	void apollo$advanceWeatherCycle();

	@Invoker("wakeUpAllPlayers")
	void apollo$wakeUpAllPlayers();

	@Invoker("tickTime")
	void apollo$tickTime();

	@Invoker("runBlockEvents")
	void apollo$runBlockEvents();

	@Invoker("tickBlock")
	void apollo$tickBlock(BlockPos pos, Block type);

	@Invoker("tickFluid")
	void apollo$tickFluid(BlockPos pos, Fluid type);

	@Invoker("doBlockEvent")
	boolean apollo$doBlockEvent(BlockEventData eventData);

	@Invoker("getEntities")
	LevelEntityGetter<Entity> apollo$getEntities();
}
