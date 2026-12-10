package dev.noclip.backrooms.level8;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Ninth Avenue (docs/5-樓層/015-Level8-洞穴系統.md 四.5, B09): the one way through Level 8 that never changes. It is
 * the same in every world (it does not read the seed) and spirals down a ring of caves seven cells out from the middle,
 * from the first cave by the entrance pool to the bottom layer, about 3,400 blocks.
 * <ul>
 *   <li>Its caves ({@link Kind#STOP}) always exist, have their floor down, never flip and never reshuffle; the tunnel
 *       from one to the next is always open.</li>
 *   <li>It goes down a layer by a ramp: a sloping bore over four cells of rock ({@link Kind#RAMP} cells hold nothing
 *       else), so no tunnel ever runs along gravity.</li>
 *   <li>Now and then, on a straight stretch, one cave has its floor on a wall ({@link Kind#TURN}): the announced
 *       turning sections, crossed like any seam between two gravities.</li>
 *   <li>Markers every {@value #MARK_EVERY} blocks along it, numbered from the first cave; the outpost (B12) is the
 *       cave about {@value #OUTPOST_AT} blocks in, on the settlement band.</li>
 * </ul>
 */
public final class Level8Avenue {
	public enum Kind {
		STOP, TURN, RAMP
	}

	/** One marker: its number, where on the avenue's centre line it stands, and which way the avenue runs there. */
	public record Mark(int number, Vec3 at, Direction travel, boolean beforeTurn) {
	}

	public static final int RING = 7;
	public static final int MARK_EVERY = 25;
	public static final int OUTPOST_AT = 1400;
	static final int RAMP_CELLS = 4;
	/** A turning cave every this many flat caves, never in the first ones by the entrance. */
	static final int TURN_EVERY = 10, NO_TURN_BEFORE = 10;
	/** Half the walkway's width (blocks whose centre is this close to the line). */
	static final double WALK_HALF = 1.5;
	private static final Route ROUTE = new Route();

	private Level8Avenue() {
	}

	public static @Nullable Kind kind(int cx, int cy, int cz) {
		return ROUTE.kinds.get(Level8Caves.key(cx, cy, cz));
	}

	/** The avenue's gravity in its cell (down, or a turning cave's wall), or null off the avenue. */
	public static @Nullable Direction gravity(int cx, int cy, int cz) {
		Kind k = kind(cx, cy, cz);
		if (k == null) return null;
		return k == Kind.TURN ? ROUTE.turns.get(Level8Caves.key(cx, cy, cz)) : Direction.DOWN;
	}

	/** Whether the avenue steps from this cave to the next one along {@code d} (a flat step, so the tunnel is open). */
	public static boolean step(int cx, int cy, int cz, Direction d) {
		Integer a = ROUTE.order.get(Level8Caves.key(cx, cy, cz));
		Integer b = ROUTE.order.get(Level8Caves.key(cx + d.getStepX(), cy + d.getStepY(), cz + d.getStepZ()));
		return a != null && b != null && Math.abs(a - b) == 1 && !ROUTE.ramps.containsKey(Math.min(a, b));
	}

	/** Inside a ramp's bore (the same swell and pinch as the caves' tunnels). */
	public static boolean inRamp(int x, int y, int z) {
		int[] segments = ROUTE.rampCells.get(Level8Caves.key(Math.floorDiv(x, Level8Caves.CELL), Math.floorDiv(y, Level8Caves.CELL),
				Math.floorDiv(z, Level8Caves.CELL)));
		if (segments == null) return false;
		Vec3 p = new Vec3(x + 0.5, y + 0.5, z + 0.5);
		double r = Level8Caves.boreRadius(p);
		for (int i : segments) {
			if (Level8Caves.segmentDistanceSqr(p, ROUTE.points.get(i), ROUTE.points.get(i + 1)) < r * r) return true;
		}
		return false;
	}

	/**
	 * The walkway (null off it): along the line between two floor-down stops, three blocks wide, rock under your feet
	 * and three blocks of air above, so the cave floor's bumps, hollows, spikes and pools never block the way; on a
	 * ramp it is a stair of one-block steps. Turning caves have none (crossing a seam, like any other).
	 */
	public static Level8Caves.@Nullable Fill walkway(int x, int y, int z) {
		int[] segments = ROUTE.walkCells.get(Level8Caves.key(Math.floorDiv(x, Level8Caves.CELL), Math.floorDiv(y, Level8Caves.CELL),
				Math.floorDiv(z, Level8Caves.CELL)));
		if (segments == null) return null;
		double px = x + 0.5, pz = z + 0.5;
		Level8Caves.Fill out = null;
		for (int i : segments) {
			Vec3 a = ROUTE.points.get(i), b = ROUTE.points.get(i + 1);
			double dx = b.x - a.x, dz = b.z - a.z, len2 = dx * dx + dz * dz;
			double t = Math.clamp(((px - a.x) * dx + (pz - a.z) * dz) / len2, 0.0, 1.0);
			double ox = px - (a.x + t * dx), oz = pz - (a.z + t * dz);
			if (ox * ox + oz * oz > WALK_HALF * WALK_HALF) continue;
			int feet = (int) Math.floor(a.y + t * (b.y - a.y)) - 2;
			if (y >= feet && y <= feet + 2) return Level8Caves.Fill.AIR;
			if (y == feet - 1) out = Level8Caves.Fill.ROCK;
		}
		return out;
	}

	/** The caves in order (first cave first), ramps' far ends included. */
	public static List<int[]> stops() {
		return ROUTE.stops;
	}

	/** The centre line: one point per stop (where its tunnels meet), in order. */
	public static List<Vec3> line() {
		return ROUTE.points;
	}

	public static double length() {
		return ROUTE.along[ROUTE.along.length - 1];
	}

	/** How far along the avenue stop {@code i} is. */
	public static double along(int i) {
		return ROUTE.along[i];
	}

	public static List<Mark> marks() {
		return ROUTE.marks;
	}

	/** The cave the outpost goes in (B12): the first stop at least {@value #OUTPOST_AT} blocks along. */
	/** The n-th plain stop (not a turn, not a ramp) after this one along the avenue. */
	public static int[] stopAfter(int[] from, int n) {
		int i = 0;
		while (i < ROUTE.stops.size() && !java.util.Arrays.equals(ROUTE.stops.get(i), from)) i++;
		for (i++; i < ROUTE.stops.size(); i++) {
			int[] c = ROUTE.stops.get(i);
			if (kind(c[0], c[1], c[2]) == Kind.STOP && --n == 0) return c;
		}
		throw new IllegalStateException("the avenue ends before " + n + " more stops");
	}

	public static int[] outpost() {
		for (int i = 0; i < ROUTE.stops.size(); i++) {
			if (ROUTE.along[i] >= OUTPOST_AT && kind(ROUTE.stops.get(i)[0], ROUTE.stops.get(i)[1], ROUTE.stops.get(i)[2]) == Kind.STOP) {
				return ROUTE.stops.get(i);
			}
		}
		throw new IllegalStateException("the avenue is shorter than the way to the outpost");
	}

	/** Built once; every world has the same avenue. Instance fields, not static collections: it never changes. */
	private static final class Route {
		final Map<Long, Kind> kinds = new HashMap<>();
		final Map<Long, Direction> turns = new HashMap<>();
		final Map<Long, Integer> order = new HashMap<>();
		/** Ramps by the index of the stop they start from. */
		final Map<Integer, Boolean> ramps = new HashMap<>();
		/** For each cell a ramp passes, the indices of the ramps' first stops. */
		final Map<Long, int[]> rampCells = new HashMap<>();
		/** For each cell a walkway passes, the indices of the walkways' first stops. */
		final Map<Long, int[]> walkCells = new HashMap<>();
		final List<int[]> stops = new ArrayList<>();
		final List<Vec3> points = new ArrayList<>();
		final double[] along;
		final List<Mark> marks = new ArrayList<>();

		Route() {
			int x = Level8Caves.FIRST_X, y = Level8Caves.FIRST_Y, z = Level8Caves.FIRST_Z;
			List<Direction> moves = new ArrayList<>();
			List<Boolean> rampMove = new ArrayList<>();
			for (int i = 0; i < RING - x; i++) {
				moves.add(Direction.EAST);
				rampMove.add(false);
			}
			// The ring, clockwise from (RING, 0): south, west, north, east, back to the start of the next lap.
			Direction[] ring = {Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST};
			int[] legs = {RING, 2 * RING, 2 * RING, 2 * RING, RING};
			List<Direction> path = new ArrayList<>();
			while (path.size() < 400) {
				for (int leg = 0; leg < legs.length; leg++) for (int n = 0; n < legs[leg]; n++) path.add(ring[leg % 4]);
			}
			double dist = moves.size() * (double) Level8Caves.CELL;
			int layer = y, p = 0;
			double ramp = Math.hypot(RAMP_CELLS * Level8Caves.CELL, Level8Caves.CELL);
			while (layer > 0 || dist < 3300) {
				boolean straight = p + RAMP_CELLS <= path.size() && path.subList(p, p + RAMP_CELLS).stream().distinct().count() == 1;
				if (layer > 0 && layer > target(dist) + 0.5 && straight) {
					moves.add(path.get(p));
					rampMove.add(true);
					p += RAMP_CELLS;
					layer--;
					dist += ramp;
				} else {
					moves.add(path.get(p++));
					rampMove.add(false);
					dist += Level8Caves.CELL;
				}
			}
			// Lay the stops out.
			stops.add(new int[] {x, y, z});
			for (int i = 0; i < moves.size(); i++) {
				Direction d = moves.get(i);
				if (rampMove.get(i)) {
					ramps.put(stops.size() - 1, true);
					x += d.getStepX() * RAMP_CELLS;
					z += d.getStepZ() * RAMP_CELLS;
					y--;
				} else {
					x += d.getStepX();
					z += d.getStepZ();
				}
				stops.add(new int[] {x, y, z});
			}
			for (int i = 0; i < stops.size(); i++) {
				int[] s = stops.get(i);
				long key = Level8Caves.key(s[0], s[1], s[2]);
				if (kinds.put(key, Kind.STOP) != null) throw new IllegalStateException("the avenue crosses itself at " + s[0] + "," + s[1] + "," + s[2]);
				order.put(key, i);
			}
			// Turning caves: on a straight flat stretch, floor on the wall to the right of the way.
			int flat = 0;
			for (int i = 1; i + 1 < stops.size(); i++) {
				boolean straightFlat = !ramps.containsKey(i - 1) && !ramps.containsKey(i) && moves.get(i - 1) == moves.get(i);
				if (!straightFlat) continue;
				if (++flat >= NO_TURN_BEFORE && flat % TURN_EVERY == 0) {
					int[] s = stops.get(i);
					long key = Level8Caves.key(s[0], s[1], s[2]);
					kinds.put(key, Kind.TURN);
					turns.put(key, moves.get(i).getClockWise());
				}
			}
			for (int[] s : stops) points.add(Level8Caves.tunnelEnd(s[0], s[1], s[2], gravityOf(s)));
			along = new double[points.size()];
			for (int i = 1; i < points.size(); i++) along[i] = along[i - 1] + points.get(i).distanceTo(points.get(i - 1));
			// The cells each ramp bores through (a little above and below the line, for the bore's radius).
			for (int i : ramps.keySet()) {
				Vec3 a = points.get(i), b = points.get(i + 1);
				java.util.Set<Long> cells = new java.util.HashSet<>();
				for (double t = 0; t <= 1.0; t += 0.25 / a.distanceTo(b)) {
					Vec3 q = a.add(b.subtract(a).scale(t));
					for (double dy = -4; dy <= 4; dy += 1) {
						cells.add(Level8Caves.key(Math.floorDiv((int) Math.floor(q.x), Level8Caves.CELL),
								Math.floorDiv((int) Math.floor(q.y + dy), Level8Caves.CELL), Math.floorDiv((int) Math.floor(q.z), Level8Caves.CELL)));
					}
				}
				for (long c : cells) {
					kinds.putIfAbsent(c, Kind.RAMP);
					add(rampCells, c, i);
				}
			}
			for (int i = 0; i + 1 < stops.size(); i++) {
				if (kindOf(stops.get(i)) == Kind.TURN || kindOf(stops.get(i + 1)) == Kind.TURN) continue;
				Vec3 a = points.get(i), b = points.get(i + 1);
				java.util.Set<Long> cells = new java.util.HashSet<>();
				for (double t = 0; t <= 1.0; t += 0.25 / a.distanceTo(b)) {
					Vec3 q = a.add(b.subtract(a).scale(t));
					for (int dy = -4; dy <= 1; dy++) for (int dx = -2; dx <= 2; dx += 4) for (int dz = -2; dz <= 2; dz += 4) {
						cells.add(Level8Caves.key(Math.floorDiv((int) Math.floor(q.x + dx), Level8Caves.CELL),
								Math.floorDiv((int) Math.floor(q.y + dy), Level8Caves.CELL), Math.floorDiv((int) Math.floor(q.z + dz), Level8Caves.CELL)));
					}
				}
				for (long c : cells) add(walkCells, c, i);
			}
			// Markers every MARK_EVERY blocks; not in turning caves (the one before says so instead).
			int number = 0;
			for (double d = MARK_EVERY; d < length(); d += MARK_EVERY) {
				number++;
				int i = 0;
				while (along[i + 1] < d) i++;
				Vec3 a = points.get(i), b = points.get(i + 1);
				Vec3 at = a.add(b.subtract(a).scale((d - along[i]) / (along[i + 1] - along[i])));
				int[] cell = {Math.floorDiv((int) Math.floor(at.x), Level8Caves.CELL), Math.floorDiv((int) Math.floor(at.y), Level8Caves.CELL),
						Math.floorDiv((int) Math.floor(at.z), Level8Caves.CELL)};
				if (kinds.get(Level8Caves.key(cell[0], cell[1], cell[2])) == Kind.TURN) continue;
				Direction travel = Direction.getApproximateNearest(b.x - a.x, 0, b.z - a.z);
				boolean beforeTurn = i + 1 < stops.size() && kindOf(stops.get(i + 1)) == Kind.TURN
						|| i + 2 < stops.size() && kindOf(stops.get(i + 2)) == Kind.TURN && along[i + 1] - d < MARK_EVERY;
				marks.add(new Mark(number, at, travel, beforeTurn));
			}
		}

		private static void add(Map<Long, int[]> map, long cell, int segment) {
			int[] had = map.get(cell);
			int[] now = had == null ? new int[1] : java.util.Arrays.copyOf(had, had.length + 1);
			now[now.length - 1] = segment;
			map.put(cell, now);
		}

		private double length() {
			return along[along.length - 1];
		}

		private Kind kindOf(int[] s) {
			return kinds.get(Level8Caves.key(s[0], s[1], s[2]));
		}

		private Direction gravityOf(int[] s) {
			Direction g = turns.get(Level8Caves.key(s[0], s[1], s[2]));
			return g == null ? Direction.DOWN : g;
		}

		/** The layer the avenue should be on this far along: three layers down to the outpost, the rest after it. */
		private static double target(double dist) {
			if (dist < OUTPOST_AT - 150) return Level8Caves.FIRST_Y - 3 * dist / (OUTPOST_AT - 150);
			return Level8Caves.FIRST_Y - 3 - 7 * (dist - OUTPOST_AT) / 2000;
		}
	}
}
