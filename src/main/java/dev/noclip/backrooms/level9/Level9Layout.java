package dev.noclip.backrooms.level9;

import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Level 9's street network and its bands (docs/5-樓層/016-Level9-黑暗郊區.md 二.1). The world is cut into
 * {@value #CELL}-block cells; a cell is suburb or forest by a slow noise. Main streets run along the cell lines, but only
 * between two suburb cells (so suburbs come in clusters with forest between them), plus the signpost highways, which run
 * straight on through anything. Everything else is measured from the nearest main street:
 * <ul>
 *   <li>road {@code d < 5} (10 wide), sidewalk to 7;</li>
 *   <li>house lots 7..31 (each {@value #LOT_W} along the street by {@value #LOT_D} deep, six a side per segment);</li>
 *   <li>the back band of strange houses 40..120; the forest beyond {@value #FOREST}.</li>
 * </ul>
 * Pure functions of the seed, for the generator, the arrivals and the unit tests alike.
 */
public final class Level9Layout {
	public static final int MIN_Y = 0;
	public static final int HEIGHT = 160;
	public static final int MAX_Y = MIN_Y + HEIGHT - 1;
	/** Mean ground level; the land rolls a few blocks either way, the forest's hills more. */
	public static final int GROUND = 64;
	public static final int CELL = 160;
	public static final double ROAD = 5, WALK = 7;
	public static final int LOT_NEAR = 7, LOT_W = 16, LOT_D = 24, LOT_FROM = 32, LOTS = 6;
	public static final int BACK = 40, FOREST = 120;
	/** In a lot: the porch's front row and the front door's column (B07 builds the house round these). */
	public static final int PORCH_V = 4, DOOR_U = 5;

	/** Signpost highways (四.6): 1 km = 100 blocks, so 100..200 miles is 16,100..32,200 blocks. */
	public static final int HIGHWAY_MIN = 16_100, HIGHWAY_MAX = 32_200;
	/** Highways repeat along their line this often, so wherever you are on one you are on a section or near one. */
	static final int HIGHWAY_PERIOD = 40_000;

	/** How far into the forest the Level 8 cave mouths open, behind their street. */
	public static final int MOUTH_DEPTH = 135;

	public enum Band { ROAD, SIDEWALK, LOTS, BACK, FOREST }

	/** How someone arrives (五.1): on a street (the default, and out of Level 8's crack), at a cave mouth, on a porch. */
	public enum Landing { STREET, CAVE, PORCH }

	public record Spot(double x, double y, double z, float yaw) {
	}

	/**
	 * The nearest main street to a spot: the segment (vertical ones run along z on the line {@code x = line * CELL}),
	 * the distance to it, the side the spot is on (+1 toward larger x or z), how far along the segment it is (0..CELL,
	 * clamped) and whether it is square to the segment rather than off its end.
	 */
	public record Street(boolean vertical, int line, int seg, double d, int side, double along, boolean square) {
		/** A spot at {@code offset} blocks out from the line on this street's side, {@code along} blocks into its segment. */
		public int[] world(int offset, int along) {
			int lineAt = line * CELL, segAt = seg * CELL + along;
			int out = side > 0 ? lineAt + offset : lineAt - 1 - offset;
			return vertical ? new int[] {out, segAt} : new int[] {segAt, out};
		}
	}

	/** A section of signpost highway on a vertical line: it starts at {@code start} and runs {@code length} toward {@code dir}. */
	public record Highway(int line, int start, int length, int dir) {
		public int end() {
			return start + dir * length;
		}

		/** How far along it a spot is from its start (negative before it). */
		public double progress(double z) {
			return (z - start) * dir;
		}

		boolean covers(double z) {
			return Math.min(start, end()) <= z && z <= Math.max(start, end());
		}
	}

	private Level9Layout() {
	}

	// --- hashing and noise -------------------------------------------------------------------------------------

	static long mix(long h) {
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

	public static double unit(long seed, int a, int b, int salt) {
		return (hash(seed, a, b, salt) >>> 11) * 0x1.0p-53;
	}

	/** Smooth value noise in 0..1 with one lattice point per unit. */
	static double noise(long seed, double x, double z, int salt) {
		int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
		double fx = x - ix, fz = z - iz;
		fx = fx * fx * (3 - 2 * fx);
		fz = fz * fz * (3 - 2 * fz);
		double a = unit(seed, ix, iz, salt), b = unit(seed, ix + 1, iz, salt);
		double c = unit(seed, ix, iz + 1, salt), d = unit(seed, ix + 1, iz + 1, salt);
		return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fz;
	}

	// --- the street network ------------------------------------------------------------------------------------

	/** Whether the cell {@code (a, b)} (x in {@code [a*CELL, (a+1)*CELL)}) is suburb rather than forest. */
	public static boolean suburb(long seed, int a, int b) {
		return noise(seed, a / 2.6, b / 2.6, 11) > 0.42;
	}

	/** The street along {@code x = i*CELL} for z in {@code [j*CELL, (j+1)*CELL]}. */
	public static boolean vertical(long seed, int i, int j) {
		return highwayOn(seed, i, j) || suburb(seed, i - 1, j) && suburb(seed, i, j);
	}

	/** The street along {@code z = j*CELL} for x in {@code [i*CELL, (i+1)*CELL]}. */
	public static boolean horizontal(long seed, int i, int j) {
		return suburb(seed, i, j - 1) && suburb(seed, i, j);
	}

	public static boolean highwayLine(long seed, int i) {
		return Math.floorMod(hash(seed, i, 0, 21), 5) == 0;
	}

	/** The highway section of line {@code i} in period {@code k}. */
	static Highway section(long seed, int i, int k) {
		long h = hash(seed, i, k, 22);
		int lo = k * HIGHWAY_PERIOD + (int) Math.floorMod(h, 4000L);
		int length = HIGHWAY_MIN + (int) Math.floorMod(h >>> 16, (long) (HIGHWAY_MAX - HIGHWAY_MIN + 1));
		int dir = ((h >>> 47) & 1) == 0 ? 1 : -1;
		return new Highway(i, dir > 0 ? lo : lo + length, length, dir);
	}

	/** The highway section on line {@code i} covering {@code z}, or null. */
	public static @Nullable Highway highway(long seed, int i, double z) {
		if (!highwayLine(seed, i)) return null;
		Highway h = section(seed, i, Math.floorDiv((int) Math.floor(z), HIGHWAY_PERIOD));
		return h.covers(z) ? h : null;
	}

	private static boolean highwayOn(long seed, int i, int j) {
		return highway(seed, i, j * CELL) != null || highway(seed, i, (j + 1) * CELL) != null
				|| highway(seed, i, j * CELL + CELL / 2.0) != null;
	}

	/** The nearest main street (searched in the cell lines round the spot), or null when there is none within a cell. */
	public static @Nullable Street street(long seed, int x, int z) {
		double px = x + 0.5, pz = z + 0.5;
		int i0 = Math.floorDiv(x, CELL), j0 = Math.floorDiv(z, CELL);
		Street best = null;
		for (int i = i0; i <= i0 + 1; i++) {
			for (int j = j0 - 1; j <= j0 + 1; j++) {
				if (vertical(seed, i, j)) best = closer(best, true, i, j, px, pz);
			}
		}
		for (int j = j0; j <= j0 + 1; j++) {
			for (int i = i0 - 1; i <= i0 + 1; i++) {
				if (horizontal(seed, i, j)) best = closer(best, false, j, i, px, pz);
			}
		}
		return best;
	}

	private static Street closer(@Nullable Street best, boolean vertical, int line, int seg, double px, double pz) {
		double across = vertical ? px : pz, along = vertical ? pz : px;
		double lineAt = line * (double) CELL, from = seg * (double) CELL;
		double t = Math.max(0, Math.min(CELL, along - from));
		double d = Math.hypot(across - lineAt, along - from - t);
		if (best != null && best.d() <= d) return best;
		return new Street(vertical, line, seg, d, across >= lineAt ? 1 : -1, t, along - from >= 0 && along - from <= CELL);
	}

	public static Band band(double d) {
		if (d < ROAD) return Band.ROAD;
		if (d < WALK) return Band.SIDEWALK;
		if (d < BACK) return Band.LOTS;
		if (d < FOREST) return Band.BACK;
		return Band.FOREST;
	}

	public static Band band(@Nullable Street street) {
		return street == null ? Band.FOREST : band(street.d());
	}

	/** The gentle swells of the land with no hills on them: what the streets follow. */
	public static double baseGround(long seed, int x, int z) {
		return GROUND + (noise(seed, x / 150.0, z / 150.0, 31) - 0.5) * 10;
	}

	/** Ground level: gentle swells everywhere, real hills only deep in the forest, still lakes sunk into it. */
	public static int ground(long seed, int x, int z, @Nullable Street street) {
		double d = street == null ? 400 : street.d();
		double wild = Math.max(0, Math.min(1, (d - 100) / 80));
		double hills = (noise(seed, x / 60.0, z / 60.0, 32) - 0.5) * 18 * wild;
		int g = (int) Math.round(baseGround(seed, x, z) + hills);
		int lake = lake(seed, x, z, d);
		return lake == NO_LAKE ? g : Math.min(g, lake - 1 - lakeDepth(seed, x, z));
	}

	public static final int NO_LAKE = Integer.MIN_VALUE;

	/**
	 * The still lakes of the forest (Fandom: shallow lakes and standing water everywhere): the water's top block, or
	 * {@link #NO_LAKE}. A lake's surface is a fixed level per lake region so its water lies flat.
	 */
	public static int lake(long seed, int x, int z, double d) {
		if (d < FOREST + 30) return NO_LAKE;
		if (noise(seed, x / 70.0, z / 70.0, 33) > 0.2) return NO_LAKE;
		int rx = Math.floorDiv(x, 96), rz = Math.floorDiv(z, 96);
		return GROUND - 3 + (int) Math.floorMod(hash(seed, rx, rz, 34), 3L);
	}

	static int lakeDepth(long seed, int x, int z) {
		double n = noise(seed, x / 70.0, z / 70.0, 33);
		return 1 + (int) Math.min(2, (0.2 - n) * 25);
	}

	/** The top of a road (or, one half more, a sidewalk) in half blocks: the street's own line, so it is level across. */
	public static int roadHalves(long seed, Street s, int x, int z) {
		int lx = s.vertical() ? s.line() * CELL : x, lz = s.vertical() ? z : s.line() * CELL;
		return (int) Math.round(2 * baseGround(seed, lx, lz));
	}

	// --- the Level 8 cave mouths -------------------------------------------------------------------------------

	/**
	 * A cave mouth in the forest behind a street (Fandom: Level 8's tunnels come out at night into the woods): it opens
	 * {@value #MOUTH_DEPTH} blocks back from the street's side, behind lot {@code lot}, which stays an empty lot so the
	 * dirt trail can run straight down to the sidewalk.
	 */
	public record Mouth(Street street, int lot, int x, int z) {
		/** The trail's middle along the street (the middle of the lot it crosses). */
		public int trailAlong() {
			return LOT_FROM + lot * LOT_W + LOT_W / 2;
		}
	}

	private static final int MOUTH_CACHE = 4096;
	private static final Map<Long, Mouth> MOUTHS = new LinkedHashMap<>(256, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Long, Mouth> eldest) {
			return size() > MOUTH_CACHE;
		}
	};
	private static final Mouth NO_MOUTH = new Mouth(new Street(true, 0, 0, 0, 0, 0, false), -1, 0, 0);

	/** The cave mouth behind one side of a street segment, or null (about one segment side in four has one). */
	public static @Nullable Mouth mouth(long seed, boolean vertical, int line, int seg, int side) {
		long key = hash(seed, line * 2 + (vertical ? 1 : 0), seg * 2 + (side > 0 ? 1 : 0), 40);
		Mouth cached;
		synchronized (MOUTHS) {
			cached = MOUTHS.get(key);
		}
		if (cached == null) {
			cached = findMouth(seed, vertical, line, seg, side);
			synchronized (MOUTHS) {
				MOUTHS.put(key, cached);
			}
		}
		return cached == NO_MOUTH ? null : cached;
	}

	private static Mouth findMouth(long seed, boolean vertical, int line, int seg, int side) {
		if (!(vertical ? vertical(seed, line, seg) : horizontal(seed, seg, line))) return NO_MOUTH;
		long h = hash(seed, line * 2 + (vertical ? 1 : 0), seg * 2 + (side > 0 ? 1 : 0), 41);
		if (Math.floorMod(h, 4L) != 0) return NO_MOUTH;
		int lot = (int) Math.floorMod(h >>> 8, (long) LOTS);
		Street own = new Street(vertical, line, seg, 0, side, 0, true);
		int[] at = own.world(MOUTH_DEPTH, LOT_FROM + lot * LOT_W + LOT_W / 2);
		Street nearest = street(seed, at[0], at[1]);
		// Only where this street is really the nearest and the mouth is truly in the forest.
		if (nearest == null || nearest.vertical() != vertical || nearest.line() != line || nearest.seg() != seg
				|| nearest.d() < FOREST || !nearest.square()) return NO_MOUTH;
		// The trail back to the street must stay this street's own: nothing nearer along the way.
		for (int o = LOT_NEAR; o < MOUTH_DEPTH; o += 8) {
			int[] w = own.world(o, LOT_FROM + lot * LOT_W + LOT_W / 2);
			Street s = street(seed, w[0], w[1]);
			if (s == null || s.vertical() != vertical || s.line() != line || s.seg() != seg) return NO_MOUTH;
		}
		return new Mouth(nearest, lot, at[0], at[1]);
	}

	/** Whether a front lot is left empty (a cave trail crosses it). */
	public static boolean trailLot(long seed, Street street, int lot) {
		Mouth m = mouth(seed, street.vertical(), street.line(), street.seg(), street.side());
		return m != null && m.lot() == lot;
	}

	// --- arrivals ----------------------------------------------------------------------------------------------

	/** The street segment nearest a spot, searched outward ring by ring: {vertical ? 1 : 0, line, seg}. */
	static int[] nearestSegment(long seed, int x, int z) {
		int ci = Math.floorDiv(x, CELL), cj = Math.floorDiv(z, CELL);
		for (int r = 0; r < 64; r++) {
			for (int di = -r; di <= r; di++) {
				for (int dj = -r; dj <= r; dj++) {
					if (Math.max(Math.abs(di), Math.abs(dj)) != r) continue;
					if (vertical(seed, ci + di, cj + dj)) return new int[] {1, ci + di, cj + dj};
					if (horizontal(seed, ci + di, cj + dj)) return new int[] {0, cj + dj, ci + di};
				}
			}
		}
		return new int[] {1, highwayNear(seed, ci), Math.floorDiv(z, CELL)};
	}

	private static int highwayNear(long seed, int ci) {
		for (int i = ci; ; i++) if (highwayLine(seed, i)) return i;
	}

	/** Facing along a street toward larger x or z, or square to it toward its line from {@code side}. */
	static float yawAlong(boolean vertical) {
		return vertical ? 0 : -90;
	}

	static float yawToward(boolean vertical, int side) {
		if (vertical) return side > 0 ? 90 : -90;
		return side > 0 ? 180 : 0;
	}

	/** Where someone arriving near {@code (x, z)} is put, and facing which way. */
	public static Spot landing(long seed, Landing kind, int x, int z) {
		int[] seg = nearestSegment(seed, x, z);
		boolean vertical = seg[0] == 1;
		if (kind == Landing.CAVE) {
			Spot cave = cave(seed, x, z);
			if (cave != null) return cave;
		}
		if (kind == Landing.PORCH) {
			Street street = new Street(vertical, seg[1], seg[2], 0, 1, 0, true);
			for (int lot = 2; lot < LOTS + 2; lot++) {
				if (trailLot(seed, street, lot % LOTS)) continue;
				int[] at = street.world(LOT_NEAR + PORCH_V, LOT_FROM + (lot % LOTS) * LOT_W + DOOR_U);
				return new Spot(at[0] + 0.5, lotFloor(seed, street, lot % LOTS) + 1, at[1] + 0.5, yawToward(vertical, 1));
			}
		}
		Street street = new Street(vertical, seg[1], seg[2], 0, 1, 0, true);
		int[] at = street.world(0, CELL / 2);
		return new Spot(at[0] + 0.5, standOn(seed, at[0], at[1]), at[1] + 0.5, yawAlong(vertical));
	}

	/** The cave mouth nearest {@code (x, z)}, standing just outside it facing down the trail; null if none is near. */
	static @Nullable Spot cave(long seed, int x, int z) {
		int ci = Math.floorDiv(x, CELL), cj = Math.floorDiv(z, CELL);
		for (int r = 0; r < 24; r++) {
			for (int di = -r; di <= r; di++) {
				for (int dj = -r; dj <= r; dj++) {
					if (Math.max(Math.abs(di), Math.abs(dj)) != r) continue;
					for (int side = -1; side <= 1; side += 2) {
						Mouth m = mouth(seed, true, ci + di, cj + dj, side);
						if (m == null) m = mouth(seed, false, cj + dj, ci + di, side);
						if (m == null) continue;
						int[] out = new Street(m.street().vertical(), m.street().line(), m.street().seg(), 0, side, 0, true)
								.world(MOUTH_DEPTH - 3, m.trailAlong());
						return new Spot(out[0] + 0.5, standOn(seed, out[0], out[1]), out[1] + 0.5,
								yawToward(m.street().vertical(), side));
					}
				}
			}
		}
		return null;
	}

	/** Where feet go on a column: on its top block, or on the half block over it. */
	static double standOn(long seed, int x, int z) {
		Level9ChunkGenerator.Column c = Level9ChunkGenerator.column(seed, x, z);
		return c.ground() + (c.half() ? 1.5 : 1);
	}

	/** The level of a cave mouth's floor (and the trail's top end). */
	public static int mouthFloor(long seed, Mouth m) {
		return ground(seed, m.x(), m.z(), m.street());
	}

	/** The level a lot's house stands at: the ground at the lot's middle, kept within a block of the street so yards do not end in a cliff. */
	public static int lotFloor(long seed, Street street, int lot) {
		int along = LOT_FROM + lot * LOT_W + LOT_W / 2;
		int[] mid = street.world(LOT_NEAR + LOT_D / 2, along);
		int[] edge = street.world(0, along);
		int g = ground(seed, mid[0], mid[1], new Street(street.vertical(), street.line(), street.seg(), LOT_NEAR + LOT_D / 2.0,
				street.side(), 0, true));
		int road = (int) Math.round(baseGround(seed, street.vertical() ? street.line() * CELL : edge[0], street.vertical() ? edge[1] : street.line() * CELL));
		return Math.max(road - 1, Math.min(road + 1, g));
	}
}
