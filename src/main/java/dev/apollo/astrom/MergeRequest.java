package dev.apollo.astrom;

import net.minecraft.server.level.ServerLevel;

public record MergeRequest(ServerLevel level, long leftId, long rightId, int priority) {
	public static final int HIGH = 100;
	public static final int NORMAL = 10;

	public MergeRequest {
		if (leftId > rightId) {
			long swap = leftId;
			leftId = rightId;
			rightId = swap;
		}
	}
}
