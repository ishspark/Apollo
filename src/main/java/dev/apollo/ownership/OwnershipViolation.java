package dev.apollo.ownership;

public final class OwnershipViolation extends RuntimeException {
	public OwnershipViolation(String message) {
		super(message);
	}
}
