package dev.apollo.schedule;

import dev.apollo.global.GlobalSnapshot;
import dev.apollo.region.Region;

public final class TickContext {
	private static final ThreadLocal<TickContext> CURRENT = new ThreadLocal<>();

	public enum Kind {
		GLOBAL,
		REGION
	}

	private final Kind kind;
	private final Region region;
	private final GlobalSnapshot snapshot;
	private final long epoch;

	private TickContext(Kind kind, Region region, GlobalSnapshot snapshot, long epoch) {
		this.kind = kind;
		this.region = region;
		this.snapshot = snapshot;
		this.epoch = epoch;
	}

	public static TickContext current() {
		return CURRENT.get();
	}

	public static void enterGlobal(GlobalSnapshot snapshot) {
		CURRENT.set(new TickContext(Kind.GLOBAL, null, snapshot, 0L));
	}

	public static void enterRegion(Region region, GlobalSnapshot snapshot) {
		CURRENT.set(new TickContext(Kind.REGION, region, snapshot, region.epoch()));
	}

	public static void restore(TickContext previous) {
		if (previous == null) {
			CURRENT.remove();
		} else {
			CURRENT.set(previous);
		}
	}

	public static void exit() {
		CURRENT.remove();
	}

	public Kind kind() {
		return this.kind;
	}

	public boolean isGlobal() {
		return this.kind == Kind.GLOBAL;
	}

	public boolean isRegion() {
		return this.kind == Kind.REGION;
	}

	public Region region() {
		return this.region;
	}

	public GlobalSnapshot snapshot() {
		return this.snapshot;
	}

	public long epoch() {
		return this.epoch;
	}
}
