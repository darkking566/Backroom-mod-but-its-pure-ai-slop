package dev.noclip.backrooms.level10;

import static dev.noclip.backrooms.core.PlanNoise.below;
import static dev.noclip.backrooms.core.PlanNoise.noise;
import static dev.noclip.backrooms.core.PlanNoise.unit;

import org.jspecify.annotations.Nullable;

/**
 * Level 10's plan (docs/5-樓層/017-Level10-豐裕麥田.md 二.1), pure so the tests can walk it: an endless wheat field cut
 * into plots by hedgerows of trees and bushes all the same height, lakes in the low places with untilled mud and grass
 * round them, dirt cart tracks (two ruts with grass between) along the hedges, the long tracks that lead to Level 11,
 * and one building in about every other plot.
 *
 * <p>Hedge lines: x-lines run along z at {@code x = lineX(i, z)}, z-lines run along x at {@code z = lineZ(j, x)}; both
 * wander a block or two. Plot {@code (pi, pj)} lies between x-lines {@code pi, pi+1} and z-lines {@code pj, pj+1}. A
 * track runs on the + side of a hedge line, {@link #TRACK_AT} off it; the long roads are the tracks of every fifth or
 * so x-line, endless, with stretches of {@link #ROAD_MIN}..{@link #ROAD_MAX} that count as the way to Level 11.
 */
final class Level10Layout {
	static final int MIN_Y = 0, HEIGHT = 160, MAX_Y = MIN_Y + HEIGHT - 1, GROUND = 64;
	/** Plot pitch and how far a hedge line strays from its grid place. */
	static final int PLOT = 80, JITTER = 9;
	/** A hedge is three wide (offsets -1..1). */
	static final int HEDGE_HALF = 1, BUSH = 2;
	/** Track centre off its hedge line, and its half width (ruts at ±1, a verge at ±2). */
	static final int TRACK_AT = 5, TRACK_HALF = 2;
	static final int NO_LAKE = Integer.MIN_VALUE;
	/** Lakes: the water's top, and lakeness thresholds for meadow, shore and water. */
	static final int WATER_TOP = GROUND - 1, DEEPEST = 7;
	static final double MEADOW = 0.52, SHORE = 0.60, WATERLINE = 0.68;
	/** The long roads (四.5, 決策 4): a stretch every ROAD_PERIOD along the line, 3,000..5,000 long. */
	static final int ROAD_PERIOD = 6000, ROAD_MIN = 3000, ROAD_MAX = 5000;
	/** The last stretch of a road shows the city is near (poles, patched ruts). */
	static final int ROAD_NEAR = 320, POLE_EVERY = 40, WAYMARK_EVERY = 500;
	/** Buildings keep this far inside their plot's hedge lines (clear of a track and its wander). */
	static final int INSET = 11;
	/** One story barn per super-cell of this many blocks (四.7: always one within reach). */
	static final int SUPER = 1200;

	// salts
	private static final int S_JX = 1, S_JZ = 2, S_WX = 3, S_WZ = 4, S_G1 = 5, S_G2 = 6, S_L1 = 7, S_L2 = 8, S_LONG = 9,
			S_TX = 10, S_TZ = 11, S_GAPX = 12, S_GAPZ = 13, S_TREE = 14, S_MEANDER = 15, S_BUILD = 16, S_KIND = 17,
			S_CORNER = 18, S_ROAD = 19, S_ROADLEN = 20, S_CANOLA = 21, S_LODGE = 22, S_PUDDLE = 23, S_STORY = 24,
			S_VARIANT = 25, S_POST = 26, S_STONES = 27, S_PATCH = 28, S_HALF = 29, S_LAKESTONE = 30;

	private Level10Layout() {
	}

	// --- hedge lines -----------------------------------------------------------------------------------------------

	static int baseX(long seed, int i) {
		return i * PLOT + (int) Math.floor((unit(seed, i, 0, S_JX) - 0.5) * 2 * JITTER);
	}

	static int baseZ(long seed, int j) {
		return j * PLOT + (int) Math.floor((unit(seed, 0, j, S_JZ) - 0.5) * 2 * JITTER);
	}

	private static int wobble(long seed, int line, int along, int salt) {
		double p = unit(seed, line, 1, salt) * Math.PI * 2, q = unit(seed, line, 2, salt) * Math.PI * 2;
		return (int) Math.round(1.3 * Math.sin(along / 29.0 + p) + 0.6 * Math.sin(along / 11.0 + q));
	}

	/** The x of x-line i at z. */
	static int lineX(long seed, int i, int z) {
		return baseX(seed, i) + wobble(seed, i, z, S_WX);
	}

	/** The z of z-line j at x. */
	static int lineZ(long seed, int j, int x) {
		return baseZ(seed, j) + wobble(seed, j, x, S_WZ);
	}

	/** The x-plot index of column x (between x-lines pi and pi+1). */
	static int plotX(long seed, int x, int z) {
		int i = Math.floorDiv(x, PLOT) + 1;
		while (lineX(seed, i, z) > x) i--;
		while (lineX(seed, i + 1, z) <= x) i++;
		return i;
	}

	static int plotZ(long seed, int x, int z) {
		int j = Math.floorDiv(z, PLOT) + 1;
		while (lineZ(seed, j, x) > z) j--;
		while (lineZ(seed, j + 1, x) <= z) j++;
		return j;
	}

	/** Whether x-line i carries a long road (Level 11's way; about one line in five). */
	static boolean longLine(long seed, int i) {
		return unit(seed, i, 0, S_LONG) < 0.2;
	}

	/** Whether the segment of x-line i beside x-plot... along z-plot pj has a track on its + side. */
	static boolean trackX(long seed, int i, int pj) {
		return longLine(seed, i) || unit(seed, i, pj, S_TX) < 0.42;
	}

	/** Whether the segment of z-line j along x-plot pi has a track on its + side. */
	static boolean trackZ(long seed, int j, int pi) {
		return unit(seed, pi, j, S_TZ) < 0.34;
	}

	/** A track's sideways meander around its place, so no track is a ruler line (三.4). */
	static int meander(long seed, int line, int along, int salt) {
		double p = unit(seed, line, 3, salt + S_MEANDER) * Math.PI * 2;
		return (int) Math.round(1.1 * Math.sin(along / 37.0 + p));
	}

	/** The track centre of x-line i at z (an x). */
	static int trackXAt(long seed, int i, int z) {
		return lineX(seed, i, z) + TRACK_AT + meander(seed, i, z, 0);
	}

	static int trackZAt(long seed, int j, int x) {
		return lineZ(seed, j, x) + TRACK_AT + meander(seed, j, x, 100);
	}

	// --- ground and lakes ------------------------------------------------------------------------------------------

	/** How lake-like a place is (0..1): above {@link #WATERLINE} it is water. Never near a hedge or a track. */
	static double lakeness(long seed, int x, int z, int edge) {
		double l = noise(seed, x / 120.0, z / 120.0, S_L1) * 0.72 + noise(seed, x / 31.0, z / 31.0, S_L2) * 0.28;
		// stretched so real lakes form (value noise bunches round the middle), and shifted so most low ground stays dry
		l = 0.5 + (l - 0.5) * 1.8 - 0.2;
		if (edge < 10) l -= (10 - edge) / 10.0 * 0.28;
		return l;
	}

	static int rolling(long seed, int x, int z) {
		return GROUND + (int) Math.round(2.2 * (noise(seed, x / 150.0, z / 150.0, S_G1) * 2 - 1)
				+ 0.9 * (noise(seed, x / 50.0, z / 50.0, S_G2) * 2 - 1) + 0.75 * (noise(seed, x / 17.0, z / 17.0, S_G2 + 7) * 2 - 1));
	}

	static int depth(double lake) {
		return Math.min(DEEPEST, 1 + (int) ((lake - WATERLINE) / 0.32 * 14));
	}

	// --- what lies where -------------------------------------------------------------------------------------------

	enum Cover {
		WHEAT, LODGED, STUBBLE, CANOLA, MEADOW, MUD, WATER, HEDGE, GAP, RUT, MEDIAN, VERGE, PUDDLE, YARD, BUILDING,
		/** The patch of asphalt in a rut near the road's city end. */
		PATCH
	}

	/** One long-road stretch on x-line {@code line}: z from start to start+length, walked toward +z. */
	record Road(int line, int start, int length) {
		double progress(double z) {
			return z - start;
		}

		long key() {
			return (long) line << 32 ^ (start & 0xFFFFFFFFL);
		}
	}

	/** The road stretch of x-line i whose period holds z (it may not cover z). */
	static Road road(long seed, int i, int z) {
		int k = Math.floorDiv(z - (int) (unit(seed, i, 0, S_ROAD) * ROAD_PERIOD), ROAD_PERIOD);
		int start = k * ROAD_PERIOD + (int) (unit(seed, i, 0, S_ROAD) * ROAD_PERIOD);
		int length = ROAD_MIN + below(seed, i, k, S_ROADLEN, ROAD_MAX - ROAD_MIN + 1);
		return new Road(i, start, length);
	}

	/** The long-road stretch covering z on x-line i, or null. */
	static @Nullable Road roadAt(long seed, int i, int z) {
		if (!longLine(seed, i)) return null;
		Road r = road(seed, i, z);
		double p = r.progress(z);
		return p >= 0 && p <= r.length() ? r : null;
	}

	/**
	 * One column: its ground (top solid block), the water's top or {@link #NO_LAKE}, lakeness, what covers it, the
	 * plot it is in, its hedge or track (line index and offset across it), the long road it is on, and the building
	 * that stands on it, with the column's place in that building's frame.
	 */
	record Column(int x, int z, int ground, int water, double lake, Cover cover, int pi, int pj, int hedgeLine, boolean hedgeAlongZ,
			int hedgeOffset, @Nullable Road road, Level10Buildings.@Nullable Building building, int u, int v, int nearX, int offX,
			int nearZ, int offZ) {
	}

	static Column column(long seed, int x, int z) {
		int pi = plotX(seed, x, z), pj = plotZ(seed, x, z);
		int lx0 = lineX(seed, pi, z), lx1 = lineX(seed, pi + 1, z), lz0 = lineZ(seed, pj, x), lz1 = lineZ(seed, pj + 1, x);
		int ox = x - lx0, oz = z - lz0;
		// the nearer x-line (offset signed: + is the line's track side)
		int nearXLine = x - lx0 <= lx1 - x ? pi : pi + 1;
		int offX = x - (nearXLine == pi ? lx0 : lx1);
		int nearZLine = z - lz0 <= lz1 - z ? pj : pj + 1;
		int offZ = z - (nearZLine == pj ? lz0 : lz1);
		int edge = Math.min(Math.min(Math.abs(offX), Math.abs(offZ)), 99);

		Level10Buildings.Building b = Level10Buildings.of(seed, pi, pj);
		int ground = rolling(seed, x, z);
		double lake = lakeness(seed, x, z, b != null && b.yard(x, z, 6) ? 0 : edge);
		Road road = null;
		// tracks (they also cut gaps in the hedges they cross)
		int tx = x - trackXAt(seed, pi, z);
		boolean onTrackX = Math.abs(tx) <= TRACK_HALF && trackX(seed, pi, pj);
		int tz = z - trackZAt(seed, pj, x);
		boolean onTrackZ = !onTrackX && Math.abs(tz) <= TRACK_HALF && trackZ(seed, pj, pi);
		if (onTrackX) road = roadAt(seed, pi, z);

		Cover cover;
		int hedgeLine = 0, hedgeOffset = 0;
		boolean along = false;
		if (Math.abs(offX) <= HEDGE_HALF || Math.abs(offZ) <= HEDGE_HALF) {
			along = Math.abs(offX) <= HEDGE_HALF;
			hedgeLine = along ? nearXLine : nearZLine;
			hedgeOffset = along ? offX : offZ;
			cover = gap(seed, x, z, along, hedgeLine, along ? pj : pi) ? Cover.GAP : Cover.HEDGE;
			if (cover == Cover.GAP) {
				// a track through the gap keeps its ruts
				int t = across(seed, x, z, pi, pj);
				if (t != Integer.MIN_VALUE) cover = Math.abs(t) == 1 ? Cover.RUT : t == 0 ? Cover.MEDIAN : Cover.VERGE;
			}
		} else if (onTrackX || onTrackZ) {
			int t = onTrackX ? tx : tz;
			cover = Math.abs(t) == 1 ? Cover.RUT : t == 0 ? Cover.MEDIAN : Cover.VERGE;
			if (cover == Cover.RUT) {
				if (road != null && road.length() - road.progress(z) < ROAD_NEAR
						&& unit(seed, x, z, S_PATCH) < 0.15 + 0.6 * (1 - (road.length() - road.progress(z)) / ROAD_NEAR)) cover = Cover.PATCH;
				else if (noise(seed, x / 5.0, z / 5.0, S_PUDDLE) > 0.8) cover = Cover.PUDDLE;
			}
		} else {
			cover = Cover.WHEAT;
		}

		// near a lake the ground rises to its brim, so the water never spills out over a low bank
		if (lake > MEADOW) {
			int brim = Math.max(ground, WATER_TOP);
			ground = (int) Math.round(ground + (brim - ground) * Math.min(1, (lake - MEADOW) / (SHORE - MEADOW)));
		}
		int water = NO_LAKE;
		if (cover == Cover.WHEAT) {
			if (lake > WATERLINE) {
				cover = Cover.WATER;
				water = WATER_TOP;
				ground = WATER_TOP - depth(lake);
			} else if (lake > SHORE) {
				cover = noise(seed, x / 6.0, z / 6.0, S_L2 + 50) > 0.45 ? Cover.MUD : Cover.MEADOW;
				ground = (int) Math.round(ground + (WATER_TOP - ground) * Math.min(1, (lake - SHORE) / (WATERLINE - SHORE)));
			} else if (lake > MEADOW) {
				cover = Cover.MEADOW;
			}
		}

		if (b != null && b.yard(x, z, 2) && cover != Cover.HEDGE && cover != Cover.GAP) {
			ground = b.pad();
			int[] uv = b.local(x, z);
			if (b.inside(x, z)) return new Column(x, z, ground, NO_LAKE, lake, Cover.BUILDING, pi, pj, 0, false, 0, road, b, uv[0], uv[1],
					nearXLine, offX, nearZLine, offZ);
			if (cover == Cover.WHEAT || cover == Cover.MEADOW || cover == Cover.LODGED) cover = Cover.YARD;
			return new Column(x, z, ground, NO_LAKE, lake, cover, pi, pj, hedgeLine, along, hedgeOffset, road, b, uv[0], uv[1],
					nearXLine, offX, nearZLine, offZ);
		}

		if (cover == Cover.WHEAT) cover = crop(seed, x, z, pi, pj, b);
		return new Column(x, z, ground, water, lake, cover, pi, pj, hedgeLine, along, hedgeOffset, road, null, 0, 0,
				nearXLine, offX, nearZLine, offZ);
	}

	/** The offset across a track running over this column (x-tracks of x-line pi, z-tracks of z-line pj), or MIN_VALUE. */
	static int across(long seed, int x, int z, int pi, int pj) {
		for (int i = pi; i <= pi + 1; i++) {
			int t = x - trackXAt(seed, i, z);
			if (Math.abs(t) <= TRACK_HALF && (trackX(seed, i, pj) || trackX(seed, i, pj - 1) || trackX(seed, i, pj + 1))) return t;
		}
		for (int j = pj; j <= pj + 1; j++) {
			int t = z - trackZAt(seed, j, x);
			if (Math.abs(t) <= TRACK_HALF && (trackZ(seed, j, pi) || trackZ(seed, j, pi - 1) || trackZ(seed, j, pi + 1))) return t;
		}
		return Integer.MIN_VALUE;
	}

	/** A hedge's gaps: one walk-through gap per segment, and wherever a track crosses it. */
	static boolean gap(long seed, int x, int z, boolean alongZ, int line, int segment) {
		int at = alongZ ? z : x;
		int from = alongZ ? lineZ(seed, segment, x) : lineX(seed, segment, z);
		int to = alongZ ? lineZ(seed, segment + 1, x) : lineX(seed, segment + 1, z);
		int gapAt = from + 14 + (int) (unit(seed, line, segment, alongZ ? S_GAPX : S_GAPZ) * Math.max(1, to - from - 28));
		if (Math.abs(at - gapAt) <= 2) return true;
		// a track running across this hedge (on the perpendicular lines) passes through
		if (alongZ) {
			// x-line hedge: crossed by z-tracks of the z-lines near z, on the plots either side of the line
			for (int j = segment; j <= segment + 1; j++) {
				if (Math.abs(z - trackZAt(seed, j, x)) <= TRACK_HALF && (trackZ(seed, j, line - 1) || trackZ(seed, j, line))) return true;
			}
		} else {
			for (int i = segment; i <= segment + 1; i++) {
				if (Math.abs(x - trackXAt(seed, i, z)) <= TRACK_HALF && (trackX(seed, i, line - 1) || trackX(seed, i, line))) return true;
			}
		}
		return false;
	}

	/** A plot's crop at a column (三.2): wheat, flattened patches, M.E.G.'s half-cut plots, a canola patch. */
	private static Cover crop(long seed, int x, int z, int pi, int pj, Level10Buildings.@Nullable Building b) {
		int[] canola = canola(seed, pi, pj);
		if (canola != null) {
			double dx = (x - canola[0]) / (double) canola[2], dz = (z - canola[1]) / (double) canola[3];
			if (dx * dx + dz * dz <= 1.0) return Cover.CANOLA;
		}
		if (b != null && b.kind() == Level10Buildings.Kind.BARN && b.variant() == Level10Buildings.Variant.MEG) {
			// M.E.G. stopped halfway through (四.6): one side of the plot cut to stubble
			int cx = (baseX(seed, pi) + baseX(seed, pi + 1)) / 2, cz = (baseZ(seed, pj) + baseZ(seed, pj + 1)) / 2;
			boolean cut = unit(seed, pi, pj, S_HALF) < 0.5 ? x < cx + (z - cz) / 6 : z < cz + (x - cx) / 6;
			if (cut) return Cover.STUBBLE;
		}
		if (noise(seed, x / 7.0, z / 7.0, S_LODGE) > 0.82) return Cover.LODGED;
		return Cover.WHEAT;
	}

	/** A plot's canola patch (五.2 → 184), about one plot in ten: centre x, z and radii, or null. */
	static int @Nullable [] canola(long seed, int pi, int pj) {
		if (unit(seed, pi, pj, S_CANOLA) >= 0.1) return null;
		int x0 = baseX(seed, pi), x1 = baseX(seed, pi + 1), z0 = baseZ(seed, pj), z1 = baseZ(seed, pj + 1);
		// the quadrant away from the plot's building corner
		Level10Buildings.Building b = Level10Buildings.of(seed, pi, pj);
		int corner = b == null ? below(seed, pi, pj, S_CANOLA + 1, 4) : (b.corner() + 2) % 4;
		int cx = (corner & 1) == 0 ? x0 + 26 : x1 - 26, cz = (corner & 2) == 0 ? z0 + 26 : z1 - 26;
		return new int[] {cx, cz, 6 + below(seed, pi, pj, S_CANOLA + 2, 4), 5 + below(seed, pi, pj, S_CANOLA + 3, 4)};
	}

	/** The field post in a plot's corner (三.2), or null: x, z. */
	static int @Nullable [] fieldPost(long seed, int pi, int pj) {
		if (unit(seed, pi, pj, S_POST) >= 0.55) return null;
		Level10Buildings.Building b = Level10Buildings.of(seed, pi, pj);
		int corner = b == null ? below(seed, pi, pj, S_POST + 1, 4) : (b.corner() + 1) % 4;
		int x = (corner & 1) == 0 ? baseX(seed, pi) + 9 : baseX(seed, pi + 1) - 9;
		int z = (corner & 2) == 0 ? baseZ(seed, pj) + 9 : baseZ(seed, pj + 1) - 9;
		return new int[] {x, z};
	}

	/** The fieldstone pile cleared off a plot (三.2), or null: x, z, radius. */
	static int @Nullable [] stones(long seed, int pi, int pj) {
		if (unit(seed, pi, pj, S_STONES) >= 0.4) return null;
		Level10Buildings.Building b = Level10Buildings.of(seed, pi, pj);
		int corner = b == null ? below(seed, pi, pj, S_STONES + 1, 4) : (b.corner() + 3) % 4;
		int x = (corner & 1) == 0 ? baseX(seed, pi) + 12 : baseX(seed, pi + 1) - 12;
		int z = (corner & 2) == 0 ? baseZ(seed, pj) + 12 : baseZ(seed, pj + 1) - 12;
		return new int[] {x, z, 1 + below(seed, pi, pj, S_STONES + 2, 2)};
	}

	/** A carved stone on a lake's brim (五.2: the words by the lake's way out); a few to a lake. */
	static boolean lakeStone(long seed, Column c) {
		return (c.cover() == Cover.MUD || c.cover() == Cover.MEADOW) && c.lake() > SHORE + 0.04 && c.building() == null
				&& unit(seed, c.x(), c.z(), S_LAKESTONE) < 0.012;
	}

	/** The canola patch's marker post (五.2), just outside the patch on its +x side: x, z. */
	static int[] canolaPost(int[] canola) {
		return new int[] {canola[0] + canola[2] + 2, canola[1]};
	}

	// --- hedge trees -----------------------------------------------------------------------------------------------

	/** Hedge trees stand on the line's middle every few blocks; all as tall (Wikidot: they do not vie to grow). */
	static final int TREE_EVERY = 8, TRUNK = 5;

	/** Whether a hedge tree stands at {@code along} on its line (along = z for x-lines, x for z-lines). */
	static boolean tree(long seed, int line, boolean alongZ, int along) {
		int k = Math.floorDiv(along, TREE_EVERY);
		int at = k * TREE_EVERY + below(seed, line * 2 + (alongZ ? 0 : 1), k, S_TREE, TREE_EVERY - 3);
		return at == along && unit(seed, line * 2 + (alongZ ? 0 : 1), k, S_TREE + 1) < 0.7;
	}

	// --- the super-cell's story barn -------------------------------------------------------------------------------

	/** The plot holding the super-cell's story barn (四.7): pi, pj. */
	static int[] storyCell(long seed, int si, int sj) {
		int per = SUPER / PLOT;
		for (int k = 0; k < 8; k++) {
			int pi = si * per + 3 + below(seed, si, sj * 8 + k, S_STORY, per - 6);
			int pj = sj * per + 3 + below(seed, si, sj * 8 + k, S_STORY + 1, per - 6);
			int cx = (baseX(seed, pi) + baseX(seed, pi + 1)) / 2, cz = (baseZ(seed, pj) + baseZ(seed, pj + 1)) / 2;
			if (lakeness(seed, cx, cz, 99) < 0.4 || k == 7) return new int[] {pi, pj};
		}
		throw new AssertionError();
	}

	private record SuperKey(long seed, int si, int sj) {
	}

	/** Super-cells looked at lately; bounded, keyed by seed and cell. */
	private static final java.util.Map<SuperKey, int[]> STORIES = java.util.Collections.synchronizedMap(
			new java.util.LinkedHashMap<>(16, 0.75F, true) {
				@Override
				protected boolean removeEldestEntry(java.util.Map.Entry<SuperKey, int[]> eldest) {
					return size() > 256;
				}
			});

	static boolean storyPlot(long seed, int pi, int pj) {
		int per = SUPER / PLOT;
		int si = Math.floorDiv(pi, per), sj = Math.floorDiv(pj, per);
		int[] s = STORIES.computeIfAbsent(new SuperKey(seed, si, sj), k -> storyCell(k.seed(), k.si(), k.sj()));
		return s[0] == pi && s[1] == pj;
	}

	static int variantRoll(long seed, int pi, int pj, int n) {
		return below(seed, pi, pj, S_VARIANT, n);
	}

	static double buildRoll(long seed, int pi, int pj, int salt) {
		return unit(seed, pi, pj, salt == 0 ? S_BUILD : salt == 1 ? S_KIND : S_CORNER);
	}

	// --- standing ---------------------------------------------------------------------------------------------------

	/** The nearest long-road start to an anchor, for arrivals: x, z (on the median, a few blocks in), the road. */
	static Road nearestRoad(long seed, int x, int z) {
		int i0 = Math.floorDiv(x, PLOT);
		Road best = null;
		double bestD = Double.MAX_VALUE;
		for (int di = 0; di < 60; di++) {
			for (int s = -1; s <= 1; s += 2) {
				int i = i0 + di * s;
				if (!longLine(seed, i)) continue;
				for (int dk = -1; dk <= 1; dk++) {
					Road r = road(seed, i, z + dk * ROAD_PERIOD);
					double d = Math.hypot(baseX(seed, i) - x, r.start() - z);
					if (d < bestD) {
						bestD = d;
						best = r;
					}
				}
			}
			if (best != null && di * PLOT > bestD) break;
		}
		if (best == null) throw new IllegalStateException("no long road near " + x + "," + z);
		return best;
	}
}
