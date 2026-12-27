package dev.apollo.region;

public final class SectionPosKey {
	private SectionPosKey() {
	}

	public static long pack(int sectionX, int sectionZ) {
		return (sectionX & 0xFFFFFFFFL) | ((sectionZ & 0xFFFFFFFFL) << 32);
	}

	public static int x(long key) {
		return (int) key;
	}

	public static int z(long key) {
		return (int) (key >>> 32);
	}

	public static int sectionCoord(int chunkCoord, int shift) {
		return chunkCoord >> shift;
	}
}
