package dev.noclip.backrooms.level8;

/**
 * Level 8 ("Cave System", docs/5-樓層/015-Level8-洞穴系統.md) height bands and the B02 skeleton: solid rock from
 * bedrock to bedrock with one cavern round the entrance pool, where arrivals surface (Wikidot: you come up out of a lake
 * and climb ashore by a cobwebbed M.E.G. sign that welcomes you to the Ninth Avenue).
 * <ul>
 *   <li>Bands: upper {@code 300..383}, settlements {@code 220..299}, danger {@code 140..219}, ancient {@code 60..139},
 *       cold pools {@code 0..59}.</li>
 *   <li>The pool's top water block is {@code y = 340}; its shore is never lower, so the water stays in its bowl.</li>
 * </ul>
 */
public final class Level8Layout {
	public static final int MIN_Y = 0;
	public static final int HEIGHT = 384;
	public static final int MAX_Y = MIN_Y + HEIGHT - 1;

	public static final int UPPER_MIN_Y = 300;
	public static final int SETTLEMENT_MIN_Y = 220;
	public static final int DANGER_MIN_Y = 140;
	public static final int ANCIENT_MIN_Y = 60;

	/** The entrance pool: centre column, top water block, radius and depth at the middle. */
	public static final int POOL_X = 0;
	public static final int POOL_Z = 0;
	public static final int POOL_TOP = 340;
	public static final int POOL_RADIUS = 7;
	static final int POOL_DEPTH = 6;
	/** The cavern round the pool: mean radius and height of the dome over the middle. */
	static final int CAVERN_RADIUS = 20;
	static final int CAVERN_HEIGHT = 14;
	/** Anything this far from the pool is plain rock in B02. */
	static final int CAVERN_REACH = CAVERN_RADIUS + 6;

	/** The welcome sign on the north shore, facing the pool: a 3-wide, 2-high board on two posts. */
	public static final int SIGN_Z = POOL_Z - POOL_RADIUS - 3;
	public static final int SIGN_Y = POOL_TOP + 3;

	public enum Band { UPPER, SETTLEMENT, DANGER, ANCIENT, COLD_POOL }

	private Level8Layout() {
	}

	public static Band bandAt(int y) {
		if (y >= UPPER_MIN_Y) return Band.UPPER;
		if (y >= SETTLEMENT_MIN_Y) return Band.SETTLEMENT;
		if (y >= DANGER_MIN_Y) return Band.DANGER;
		if (y >= ANCIENT_MIN_Y) return Band.ANCIENT;
		return Band.COLD_POOL;
	}

	/** Where an arriving player comes up: the middle of the pool, facing the sign. */
	public static double[] arrival() {
		return new double[] {POOL_X + 0.5, POOL_TOP, POOL_Z + 0.5};
	}

	public static final float ARRIVAL_YAW = 180.0F;

	static double distance(int x, int z) {
		return Math.hypot(x - POOL_X, z - POOL_Z);
	}

	static boolean nearPool(int x, int z) {
		return Math.abs(x - POOL_X) <= CAVERN_REACH && Math.abs(z - POOL_Z) <= CAVERN_REACH;
	}

	private static double phase(long seed, int shift) {
		return ((seed >>> shift) & 0xFFFFL) / 65535.0 * Math.PI * 2.0;
	}

	/** Lumpy cavern outline: how far the floor reaches from the pool's middle in the direction of (x, z). */
	static double cavernRadius(long seed, int x, int z) {
		double angle = Math.atan2(z - POOL_Z, x - POOL_X);
		double p = phase(seed, 8);
		return CAVERN_RADIUS + 3.0 * Math.sin(3 * angle + p) + 2.0 * Math.cos(5 * angle - p);
	}

	static boolean inCavern(long seed, int x, int z) {
		return nearPool(x, z) && distance(x, z) < cavernRadius(seed, x, z);
	}

	/** Small bumps of -1..1 so no stretch of floor or ceiling is flat. */
	private static int bumps(long seed, int x, int z, int shift) {
		double p = phase(seed, shift);
		return (int) Math.round(0.7 * Math.sin(x * 0.53 + p) + 0.6 * Math.cos(z * 0.61 - p) + 0.4 * Math.sin((x - z) * 1.3 + p));
	}

	/** Top solid block of the cavern floor (only meaningful inside the cavern). */
	static int floorY(long seed, int x, int z) {
		double d = distance(x, z);
		if (d < POOL_RADIUS) {
			// A gentle bowl: never more than one block deeper per block in, so you can wade out anywhere.
			return POOL_TOP - (int) Math.round(POOL_DEPTH * (1.0 - d / POOL_RADIUS));
		}
		double t = (d - POOL_RADIUS) / Math.max(1.0, cavernRadius(seed, x, z) - POOL_RADIUS);
		int rise = (int) Math.round(3.0 * t * t);
		return POOL_TOP + Math.max(0, rise + bumps(seed, x, z, 16));
	}

	/** Lowest solid block of the cavern ceiling (only meaningful inside the cavern). */
	static int ceilingY(long seed, int x, int z) {
		double t = Math.min(1.0, distance(x, z) / cavernRadius(seed, x, z));
		int dome = (int) Math.round(CAVERN_HEIGHT * Math.sqrt(1.0 - t * t)) + 2 * bumps(seed, x, z, 24);
		return Math.max(floorY(seed, x, z) + 3, POOL_TOP + 1 + Math.max(3, dome));
	}

	static boolean inPool(long seed, int x, int z) {
		return inCavern(seed, x, z) && floorY(seed, x, z) < POOL_TOP;
	}
}
