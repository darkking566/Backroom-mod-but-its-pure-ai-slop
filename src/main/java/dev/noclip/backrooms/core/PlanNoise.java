package dev.noclip.backrooms.core;

/**
 * Seeded hashing and smooth value noise for the levels' world plans: pure and deterministic, so a plan answers the
 * same anywhere (the generator, the tests, the server's exits) without loading chunks. Same maths as Level 9's
 * plan, kept here so later levels need not copy it.
 */
public final class PlanNoise {
	private PlanNoise() {
	}

	public static long mix(long h) {
		h ^= h >>> 33;
		h *= 0xFF51AFD7ED558CCDL;
		h ^= h >>> 33;
		h *= 0xC4CEB9FE1A85EC53L;
		h ^= h >>> 33;
		return h;
	}

	public static long hash(long seed, int a, int b, int salt) {
		return mix(seed ^ mix(a * 0x9E3779B97F4A7C15L ^ mix(b * 0xC2B2AE3D27D4EB4FL + salt * 0x165667B19E3779F9L)));
	}

	/** A seeded number in {@code [0, 1)}. */
	public static double unit(long seed, int a, int b, int salt) {
		return (hash(seed, a, b, salt) >>> 11) * 0x1.0p-53;
	}

	/** A seeded int in {@code [0, n)}. */
	public static int below(long seed, int a, int b, int salt, int n) {
		return (int) Math.floorMod(hash(seed, a, b, salt), (long) n);
	}

	/** Smooth value noise in 0..1 with one lattice point per unit. */
	public static double noise(long seed, double x, double z, int salt) {
		int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
		double fx = x - ix, fz = z - iz;
		fx = fx * fx * (3 - 2 * fx);
		fz = fz * fz * (3 - 2 * fz);
		double a = unit(seed, ix, iz, salt), b = unit(seed, ix + 1, iz, salt);
		double c = unit(seed, ix, iz + 1, salt), d = unit(seed, ix + 1, iz + 1, salt);
		return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fz;
	}
}
