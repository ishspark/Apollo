package dev.apollo.duck;

public interface ApolloEntityDuck {
	default boolean apollo$isTeleporting() {
		return false;
	}

	default void apollo$setTeleporting(boolean teleporting) {
	}
}
