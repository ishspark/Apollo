package dev.apollo.schedule;

import dev.apollo.region.Region;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class RegionSnapshot {
	public static final RegionSnapshot EMPTY = new RegionSnapshot(0L, 0L, List.of());

	private final long regionId;
	private final long epoch;
	private final List<EntityView> entities;

	private RegionSnapshot(long regionId, long epoch, List<EntityView> entities) {
		this.regionId = regionId;
		this.epoch = epoch;
		this.entities = entities;
	}

	public static void publish(Region region) {
		List<EntityView> views = new ArrayList<>();
		for (Entity entity : region.data().entities()) {
			views.add(new EntityView(entity.getId(), entity.position(), entity.chunkPosition().pack()));
		}
		region.setPublished(new RegionSnapshot(region.id(), region.epoch(), List.copyOf(views)));
	}

	public long regionId() {
		return this.regionId;
	}

	public long epoch() {
		return this.epoch;
	}

	public List<EntityView> entities() {
		return this.entities;
	}

	public record EntityView(int id, Vec3 position, long chunkKey) {
	}
}
