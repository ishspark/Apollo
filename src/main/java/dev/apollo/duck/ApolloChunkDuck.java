package dev.apollo.duck;

public interface ApolloChunkDuck {
	default long apollo$regionId() {
		return -1L;
	}

	default void apollo$setRegionId(long regionId) {
	}
}
