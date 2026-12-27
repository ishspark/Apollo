package dev.apollo.duck;

import dev.apollo.region.Regionizer;

public interface ApolloLevelDuck {
	default Regionizer apollo$regionizer() {
		return null;
	}

	default void apollo$setRegionizer(Regionizer regionizer) {
	}
}
