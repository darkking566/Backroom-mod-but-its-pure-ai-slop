package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.gravity.Gravity;
import dev.noclip.backrooms.core.gravity.GravityZones;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * B06 cave network (docs/5-樓層/015-Level8-洞穴系統.md 三.3, 四.2, 四.3): the rock is cut into 32-block cells; most
 * cells hold one cave, neighbours are joined by round tunnels, and every cave has its own gravity.
 *
 * <p>Each cave is drawn in its own gravity's frame (local -y is the cave's floor side), so a cave whose floor is the
 * east wall really has its floor, puddles and rubble on the east side. Every floor sits at local -7 next to the
 * middle, where the tunnels come in, so walking in is never a fall. Three profiles:
 * <ul>
 *   <li>{@link Type#TUBE} phreatic tube: an elliptical pipe with a wavering bore and a wet belly;</li>
 *   <li>{@link Type#VADOSE} vadose canyon: tall and narrow, with a water-filled slot cut down its floor; in about a
 *       quarter of them the slot runs along a wall or the ceiling instead ("不總是可靠");</li>
 *   <li>{@link Type#BREAKDOWN} breakdown chamber: a wide hall, flat ceiling with holes where slabs fell out, rubble
 *       heaps and boulders hanging in the air.</li>
 * </ul>
 *
 * <p>Tunnels only run across both caves' gravity (never along it), so no tunnel is a shaft to fall down; going down the
 * cylinder means walking the walls of sideways caves. The lost caves reshuffle (Level8Shuffle): a cave's
 * <em>version</em> changes its type and shape, never its gravity, its tunnels, nor anything within {@link #SEAM} of
 * its faces, so the tunnels always meet whatever version each cave is.
 */
public final class Level8Caves {
	public static final int CELL = 32;
	static final int HALF = CELL / 2;
	/** Cave bodies stay this far inside their cell (|local| <= 13); the rest belongs to the tunnels and never changes. */
	static final int BODY = 13;
	static final int SEAM = HALF - BODY;
	static final double TUNNEL_RADIUS = 2.3;
	/** Tunnels end this far toward each cave's floor from its middle, so their floor meets the cave floor (local -7). */
	static final double TUNNEL_DROP = 5.0;
	static final double FLOOR = -7.0;
	public static final int LAYERS = (Level8Layout.MAX_Y + 1 - Level8Layout.MIN_Y) / CELL;

	/** The first cave, joined to the entrance cavern by its passage: always there, always down, never reshuffled. */
	public static final int FIRST_X = 1, FIRST_Y = 10, FIRST_Z = 0;
	/** The entrance cavern owns everything from here up in its four cells (Level8ChunkGenerator). */
	static final int ENTRANCE_MIN_Y = FIRST_Y * CELL;

	public enum Type {
		ROCK, TUBE, VADOSE, BREAKDOWN, SPIKE_FOREST, SQUEEZE, VERTICAL_SHAFT, RUBBLE_FLOOR
	}

	/**
	 * What a cell holds at one version. {@code slot} is where a canyon's slot is cut, in the cave's frame: 0 floor,
	 * 1 and 2 the two long walls, 3 the ceiling (lying when it is not the floor).
	 */
	public record Cell(int cx, int cy, int cz, Type type, Direction gravity, float strength, boolean flippable, int slot,
			int version) {
		public boolean lying() {
			return type == Type.VADOSE && slot != 0;
		}

		public Vec3 center() {
			return new Vec3(cx * CELL + HALF, cy * CELL + HALF, cz * CELL + HALF);
		}

		public AABB box() {
			return new AABB(cx * CELL, cy * CELL, cz * CELL, cx * CELL + CELL, cy * CELL + CELL, cz * CELL + CELL);
		}
	}

	/** Versions of the reshuffling caves (0 for any not yet reshuffled). */
	@FunctionalInterface
	public interface Versions {
		int of(int cx, int cy, int cz);

		Versions NONE = (x, y, z) -> 0;
	}

	private Level8Caves() {
	}

	public static long key(int cx, int cy, int cz) {
		return ((long) cx & 0x3FFFFFL) | (((long) cy & 0xFFFFFL) << 22) | (((long) cz & 0x3FFFFFL) << 42);
	}

	/** The four cells around the entrance cavern's top layers: kept as rock (the cavern is drawn there instead). */
	static boolean entranceCell(int cx, int cy, int cz) {
		return (cx == -1 || cx == 0) && (cz == -1 || cz == 0) && cy >= FIRST_Y;
	}

	static boolean first(int cx, int cy, int cz) {
		return cx == FIRST_X && cy == FIRST_Y && cz == FIRST_Z;
	}

	/** The first cave's three neighbours on its layer (west is the entrance): always there, down, and open to it. */
	static boolean besideFirst(int cx, int cy, int cz) {
		return cy == FIRST_Y && Math.abs(cx - FIRST_X) + Math.abs(cz - FIRST_Z) == 1 && !entranceCell(cx, cy, cz);
	}

	/** Whether this cave reshuffles when nobody is near (every cave but the first; B09 adds the Ninth Avenue). */
	public static boolean shuffles(long seed, int cx, int cy, int cz) {
		return !first(cx, cy, cz) && Level8Avenue.kind(cx, cy, cz) == null && !built(cx, cy, cz) && exists(seed, cx, cy, cz);
	}

	/** A place dug off the avenue as its own cave (the jungle, B18's places): fixed, plain downward gravity. */
	static boolean built(int cx, int cy, int cz) {
		return Level8Jungle.cell(cx, cy, cz) || Level8SideCaves.cell(cx, cy, cz);
	}

	/**
	 * A drowned diving tube (四.4, B15): about one cave in twenty below the settlements is water from wall to wall
	 * (still water drawn down: it never spills into the tunnels), never one on the avenue or by the first cave.
	 * Like gravity and air it does not change with the shuffle.
	 */
	public static boolean flooded(long seed, int cx, int cy, int cz) {
		return cy * CELL < Level8Layout.SETTLEMENT_MIN_Y && shuffles(seed, cx, cy, cz) && !besideFirst(cx, cy, cz)
				&& gravity(seed, cx, cy, cz) == Direction.DOWN && unit(seed, cx, cy, cz, 30) < 0.05;
	}

	/** A low cave that floods now and then (四.4: in eight seconds, B15): about a quarter of the down caves below the entrance band. */
	public static boolean floodProne(long seed, int cx, int cy, int cz) {
		return cy * CELL < Level8Layout.UPPER_MIN_Y && shuffles(seed, cx, cy, cz) && !besideFirst(cx, cy, cz) && !flooded(seed, cx, cy, cz)
				&& gravity(seed, cx, cy, cz) == Direction.DOWN && unit(seed, cx, cy, cz, 31) < 0.25;
	}

	// ---- hashing --------------------------------------------------------------------------------------------------

	static double unit(long seed, int a, int b, int c, int salt) {
		long h = seed ^ 0x9E3779B97F4A7C15L * (salt + 1);
		h ^= a * 0xBF58476D1CE4E5B9L;
		h = Long.rotateLeft(h, 23) ^ b * 0x94D049BB133111EBL;
		h = Long.rotateLeft(h, 29) ^ c * 0xD6E8FEB86659FD93L;
		h ^= h >>> 31;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 29;
		return (h >>> 11) * 0x1.0p-53;
	}

	static boolean exists(long seed, int cx, int cy, int cz) {
		if (cy < 0 || cy >= LAYERS) return false;
		if (first(cx, cy, cz) || besideFirst(cx, cy, cz)) return true;
		Level8Avenue.Kind avenue = Level8Avenue.kind(cx, cy, cz);
		if (avenue != null) return avenue != Level8Avenue.Kind.RAMP;
		if (entranceCell(cx, cy, cz)) return false;
		return unit(seed, cx, cy, cz, 1) < 0.9;
	}

	/** Whether the tunnel between this cell and the next one along {@code d} is open (the same from both sides). */
	static boolean open(long seed, int cx, int cy, int cz, Direction d) {
		int nx = cx + d.getStepX(), ny = cy + d.getStepY(), nz = cz + d.getStepZ();
		if (!exists(seed, cx, cy, cz) || !exists(seed, nx, ny, nz)) return false;
		// Never along either cave's gravity: that tunnel would be a shaft to fall down.
		// Nor between opposite gravities: turning there drops you across the whole bore.
		Direction.Axis axis = d.getAxis();
		Direction ga = gravity(seed, cx, cy, cz), gb = gravity(seed, nx, ny, nz);
		if (axis == ga.getAxis() || axis == gb.getAxis() || ga == gb.getOpposite()) return false;
		if (Level8Outpost.closes(cx, cy, cz, d) || Level8Landmarks.closes(cx, cy, cz, d)
				|| Level8Jungle.closes(cx, cy, cz, d) || Level8SideCaves.closes(cx, cy, cz, d)) return false;
		if (Level8Avenue.step(cx, cy, cz, d)) return true;
		if (first(cx, cy, cz) || first(nx, ny, nz)) return true;
		int ax = Math.min(cx, nx), ay = Math.min(cy, ny), az = Math.min(cz, nz);
		return unit(seed, ax, ay, az, 10 + axis.ordinal()) < 0.9;
	}

	private static final Direction[] SIDEWAYS = {Direction.UP, Direction.EAST, Direction.WEST, Direction.SOUTH, Direction.NORTH};

	/** Gravity never depends on the version: a reshuffled cave keeps its floor. */
	static Direction gravity(long seed, int cx, int cy, int cz) {
		if (first(cx, cy, cz) || besideFirst(cx, cy, cz) || built(cx, cy, cz)) return Direction.DOWN;
		Direction avenue = Level8Avenue.gravity(cx, cy, cz);
		if (avenue != null) return avenue;
		double g = unit(seed, cx, cy, cz, 2);
		return g < 0.4 ? Direction.DOWN : SIDEWAYS[Math.min(4, (int) ((g - 0.4) / 0.6 * 5))];
	}

	static float strength(long seed, int cx, int cy, int cz) {
		if (first(cx, cy, cz) || Level8Avenue.kind(cx, cy, cz) != null || built(cx, cy, cz)) return 1.0F;
		if (gravity(seed, cx, cy, cz) == Direction.DOWN && unit(seed, cx, cy, cz, 3) < 0.6) return 1.0F;
		return Math.round((0.6 + 0.8 * unit(seed, cx, cy, cz, 4)) * 10) / 10.0F;
	}

	/** About a third of the caves can suddenly flip (四.3); the first cave never. */
	static boolean flippable(long seed, int cx, int cy, int cz) {
		return !first(cx, cy, cz) && Level8Avenue.kind(cx, cy, cz) == null && !built(cx, cy, cz) && unit(seed, cx, cy, cz, 5) < 0.35;
	}

	/** What the air of a cave is like (四.4); it never depends on the version, like gravity. */
	public enum Air {
		NORMAL, CO2, H2S, HOT
	}

	/**
	 * Carbon dioxide pools in some caves below the settlements, a few are chemically hot (43°C). Hydrogen sulphide is
	 * Neo Moville's (B18) alone. The first cave and its neighbours are always fine.
	 */
	public static Air air(long seed, int cx, int cy, int cz) {
		if (Level8SideCaves.movile(cx, cy, cz)) return Air.H2S;
		if (Level8Avenue.kind(cx, cy, cz) != null) return Air.NORMAL;
		if (first(cx, cy, cz) || besideFirst(cx, cy, cz) || !exists(seed, cx, cy, cz)) return Air.NORMAL;
		double r = unit(seed, cx, cy, cz, 20);
		if (r < 0.06 && cy * CELL < Level8Layout.SETTLEMENT_MIN_Y) return Air.CO2;
		if (r >= 0.06 && r < 0.09) return Air.HOT;
		return Air.NORMAL;
	}

	public static Cell cell(long seed, int cx, int cy, int cz, int version) {
		if (!exists(seed, cx, cy, cz)) return new Cell(cx, cy, cz, Type.ROCK, Direction.DOWN, 1.0F, false, 0, version);
		double t = unit(seed, cx, cy, cz, 20 + version * 7);
		Type type;
		if (first(cx, cy, cz) || Level8Avenue.kind(cx, cy, cz) != null || built(cx, cy, cz)) {
			type = t < 0.34 ? Type.TUBE : t < 0.67 ? Type.VADOSE : Type.BREAKDOWN;
		} else {
			if (t < 0.18) type = Type.TUBE;
			else if (t < 0.36) type = Type.VADOSE;
			else if (t < 0.52) type = Type.BREAKDOWN;
			else if (t < 0.64) type = Type.SPIKE_FOREST;
			else if (t < 0.76) type = Type.SQUEEZE;
			else if (t < 0.88) type = Type.VERTICAL_SHAFT;
			else type = Type.RUBBLE_FLOOR;
		}
		int slot = 0;
		if (type == Type.VADOSE && !first(cx, cy, cz) && Level8Avenue.kind(cx, cy, cz) == null && unit(seed, cx, cy, cz, 21 + version * 7) < 0.25) {
			slot = 1 + (int) (unit(seed, cx, cy, cz, 22 + version * 7) * 3);
		}
		return new Cell(cx, cy, cz, type, gravity(seed, cx, cy, cz), strength(seed, cx, cy, cz), flippable(seed, cx, cy, cz),
				slot, version);
	}

	/** Which way a canyon's slot points, in world terms (the cave's gravity unless it is lying). */
	public static Direction slotDirection(long seed, Cell c) {
		Shape s = new Shape(seed, c);
		Vec3 local = switch (c.slot()) {
			case 1 -> s.alongX ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0);
			case 2 -> s.alongX ? new Vec3(0, 0, -1) : new Vec3(-1, 0, 0);
			case 3 -> new Vec3(0, 1, 0);
			default -> new Vec3(0, -1, 0);
		};
		return Direction.getApproximateNearest(Gravity.toWorld(c.gravity(), local));
	}

	/** Level 8's gravity field (GravityZones.Field): one zone per cave, weak gravity near the Rotness Jungle roof vents, first cave normal. */
	public static GravityZones.@Nullable Zone zone(long seed, int x, int y, int z) {
		int cx = Math.floorDiv(x, CELL), cy = Math.floorDiv(y, CELL), cz = Math.floorDiv(z, CELL);
		if (Level8Jungle.cell(cx, cy, cz) && y >= Level8Jungle.ROOF - 8 && y <= Level8Jungle.ROOF + 3) {
			long k = key(cx, cy, cz) ^ 0x4A554E47L;
			AABB pocket = new AABB(Level8Jungle.X0, Level8Jungle.ROOF - 8, Level8Jungle.Z0,
					Level8Jungle.X0 + CELL, Level8Jungle.ROOF + 4, Level8Jungle.Z0 + CELL);
			return new GravityZones.Zone((int) (k ^ (k >>> 32)), pocket, Direction.DOWN, 0.55F, false);
		}
		if (!exists(seed, cx, cy, cz) || first(cx, cy, cz)) return null;
		long k = key(cx, cy, cz);
		AABB box = new AABB(cx * CELL, cy * CELL, cz * CELL, cx * CELL + CELL, cy * CELL + CELL, cz * CELL + CELL);
		return new GravityZones.Zone((int) (k ^ (k >>> 32)), box, gravity(seed, cx, cy, cz), strength(seed, cx, cy, cz),
				flippable(seed, cx, cy, cz));
	}

	/** True when (x,y,z) belongs to an unstable (~25%) floating boulder inside a BREAKDOWN chamber. */
	static boolean isUnstableBoulder(long seed, Cell c, int x, int y, int z) {
		if (c.type() != Type.BREAKDOWN) return false;
		double px = x + 0.5 - (c.cx() * CELL + HALF), py = y + 0.5 - (c.cy() * CELL + HALF), pz = z + 0.5 - (c.cz() * CELL + HALF);
		Vec3 l = Gravity.toLocal(c.gravity(), new Vec3(px, py, pz));
		return new Shape(seed, c).unstableBoulderIndex(l.x, l.y, l.z) >= 0;
	}

	/** World centers of any unstable floating boulders in a BREAKDOWN cell (for ambient dust particles). */
	static java.util.List<Vec3> unstableBoulderCenters(long seed, Cell c) {
		if (c.type() != Type.BREAKDOWN) return java.util.List.of();
		java.util.List<Vec3> out = new java.util.ArrayList<>();
		int n = 2 + (int) (unit(seed, c.cx(), c.cy(), c.cz(), 50 + c.version()) * 3);
		for (int i = 0; i < n; i++) {
			if (unit(seed, c.cx(), c.cy(), c.cz(), 70 + i + c.version() * 17) >= 0.25) continue;
			int salt = 60 + i * 3 + c.version() * 17;
			double bx = (unit(seed, c.cx(), c.cy(), c.cz(), salt) - 0.5) * 12;
			double by = unit(seed, c.cx(), c.cy(), c.cz(), salt + 1) * 4;
			double bz = (unit(seed, c.cx(), c.cy(), c.cz(), salt + 2) - 0.5) * 12;
			out.add(c.center().add(Gravity.toWorld(c.gravity(), new Vec3(bx, by, bz))));
		}
		return out;
	}

	// ---- shapes -----------------------------------------------------------------------------------------------------

	/** What fills a block of the network; spikes grow out of the cave's own floor or ceiling, whichever way that faces. */
	public enum Fill {
		AIR, ROCK, RUBBLE, PUDDLE, SPIKE_FLOOR, SPIKE_CEILING, CLIMB_HOLD
	}

	/** World direction pointing from the attached rock wall into the cave for a VERTICAL_SHAFT climb hold. */
	static Direction climbHoldFacing(long seed, Cell c, int x, int y, int z) {
		double px = x + 0.5 - (c.cx() * CELL + HALF), py = y + 0.5 - (c.cy() * CELL + HALF), pz = z + 0.5 - (c.cz() * CELL + HALF);
		Vec3 l = Gravity.toLocal(c.gravity(), new Vec3(px, py, pz));
		Shape s = new Shape(seed, c);
		int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
		for (int[] d : dirs) {
			if (!s.body(l.x + d[0], l.y, l.z + d[1])) {
				return Direction.getApproximateNearest(Gravity.toWorld(c.gravity(), new Vec3(-d[0], 0, -d[1])));
			}
		}
		return c.gravity().getOpposite();
	}

	public static Fill fill(long seed, Versions versions, int x, int y, int z) {
		int cx = Math.floorDiv(x, CELL), cy = Math.floorDiv(y, CELL), cz = Math.floorDiv(z, CELL);
		Fill walkway = Level8Avenue.walkway(x, y, z);
		if (walkway != null) return walkway;
		if (!exists(seed, cx, cy, cz)) return Level8Avenue.inRamp(x, y, z) ? Fill.AIR : Fill.ROCK;
		return fill(seed, cell(seed, cx, cy, cz, first(cx, cy, cz) ? 0 : versions.of(cx, cy, cz)), x, y, z);
	}

	/** The block at (x, y, z), which must be inside {@code c}. */
	static Fill fill(long seed, Cell c, int x, int y, int z) {
		Fill walkway = Level8Avenue.walkway(x, y, z);
		if (walkway != null) return walkway;
		if (Level8Avenue.inRamp(x, y, z)) return Fill.AIR;
		if (c.type() == Type.ROCK) return Fill.ROCK;
		double px = x + 0.5 - (c.cx() * CELL + HALF), py = y + 0.5 - (c.cy() * CELL + HALF), pz = z + 0.5 - (c.cz() * CELL + HALF);
		Fill tunnel = tunnel(seed, c, px, py, pz);
		if (tunnel != null) return tunnel;
		Vec3 l = Gravity.toLocal(c.gravity(), new Vec3(px, py, pz));
		Shape s = new Shape(seed, c);
		if (!s.body(l.x, l.y, l.z)) return Fill.ROCK;
		if (s.puddle(l.y)) return Fill.PUDDLE;
		boolean floor = !s.body(l.x, l.y - 1, l.z);
		boolean ceiling = !s.body(l.x, l.y + 1, l.z);
		if (c.type() == Type.VERTICAL_SHAFT && l.y >= FLOOR && l.y <= 7.5 && Math.hypot(l.x, l.z) > 2.5) {
			int ix = Mth.floor(l.x + HALF), iz = Mth.floor(l.z + HALF);
			boolean climbCol = (ix + iz) % 3 == 0;
			if (climbCol && (!s.body(l.x + 1, l.y, l.z) || !s.body(l.x - 1, l.y, l.z)
					|| !s.body(l.x, l.y, l.z + 1) || !s.body(l.x, l.y, l.z - 1))) {
				return Fill.CLIMB_HOLD;
			}
		}
		double r = unit(seed ^ c.version(), x, y, z, 40);
		if (c.type() == Type.SPIKE_FOREST) {
			double t = s.alongX ? l.x : l.z, u = s.alongX ? l.z : l.x;
			boolean safeTrail = Math.hypot(l.x, l.z) <= 2.5 || Math.abs(u - 2.6 * Math.sin(t * 0.28 + s.ph)) < 1.6;
			if (floor) {
				if (r < 0.16) return Fill.RUBBLE;
				if (!safeTrail && r < 0.56) return Fill.SPIKE_FLOOR;
			} else if (ceiling && !safeTrail && r < 0.34) {
				return Fill.SPIKE_CEILING;
			}
			return Fill.AIR;
		}
		if (c.type() == Type.SQUEEZE) {
			// Keep tight squeeze crawlways free of floor spikes; scatter minor rubble in wider pockets.
			if (floor && r < 0.12 && s.body(l.x, l.y + 1, l.z)) return Fill.RUBBLE;
			return Fill.AIR;
		}
		if (c.type() == Type.RUBBLE_FLOOR) {
			if (floor) {
				if (r < 0.65) return Fill.RUBBLE;
				if (Math.hypot(l.x, l.z) > 3.0 && r < 0.74) return Fill.SPIKE_FLOOR;
			} else if (ceiling && r < 0.09) {
				return Fill.SPIKE_CEILING;
			}
			return Fill.AIR;
		}
		if (c.type() == Type.VERTICAL_SHAFT) {
			if (floor) {
				if (r < 0.25) return Fill.RUBBLE;
				if (Math.hypot(l.x, l.z) > 4.0 && l.y < FLOOR - 0.5 && r < 0.36) return Fill.SPIKE_FLOOR;
			} else if (ceiling && r < 0.08) {
				return Fill.SPIKE_CEILING;
			}
			return Fill.AIR;
		}
		if (floor) {
			if (r < 0.2) return Fill.RUBBLE;
			if (r < 0.26) return Fill.SPIKE_FLOOR;
		} else if (ceiling && r < 0.1) {
			return Fill.SPIKE_CEILING;
		}
		return Fill.AIR;
	}

	/** Where a cell's tunnels end: toward that cave's floor from its middle. */
	static Vec3 tunnelEnd(long seed, int cx, int cy, int cz) {
		return tunnelEnd(cx, cy, cz, gravity(seed, cx, cy, cz));
	}

	static Vec3 tunnelEnd(int cx, int cy, int cz, Direction g) {
		return new Vec3(cx * CELL + HALF + g.getStepX() * TUNNEL_DROP, cy * CELL + HALF + g.getStepY() * TUNNEL_DROP,
				cz * CELL + HALF + g.getStepZ() * TUNNEL_DROP);
	}

	/**
	 * Round tunnels from this cave's end to each open neighbour's end (p is the offset from the cell's middle), each
	 * with a walkway along its line in this cave's frame (see {@link #walkway}): AIR or ROCK, or null if no tunnel here.
	 */
	static boolean inTunnel(long seed, Cell c, int x, int y, int z) {
		double px = x + 0.5 - (c.cx() * CELL + HALF), py = y + 0.5 - (c.cy() * CELL + HALF), pz = z + 0.5 - (c.cz() * CELL + HALF);
		return tunnel(seed, c, px, py, pz) != null;
	}

	private static @Nullable Fill tunnel(long seed, Cell c, double px, double py, double pz) {
		Vec3 p = c.center().add(px, py, pz);
		Vec3 a = tunnelEnd(seed, c.cx(), c.cy(), c.cz());
		// Bores swell and pinch along their length (by world position, so both caves agree at the seam).
		double r = boreRadius(p);
		boolean bore = false, bridge = false;
		for (Direction d : Direction.values()) {
			if (!open(seed, c.cx(), c.cy(), c.cz(), d)) continue;
			Vec3 b = tunnelEnd(seed, c.cx() + d.getStepX(), c.cy() + d.getStepY(), c.cz() + d.getStepZ());
			Fill w = walkway(p, a, b, c.gravity());
			if (w == Fill.AIR) return Fill.AIR;
			if (w == Fill.ROCK) bridge = true;
			else if (segmentDistanceSqr(p, a, b) < r * r) bore = true;
		}
		return bridge ? Fill.ROCK : bore ? Fill.AIR : null;
	}

	/** Half the walkway's width: blocks whose centre is this close to the tunnel's line, across it. */
	static final double WALK_HALF = 1.5;

	/**
	 * A tunnel's walkway at block centre {@code p} in a cave whose floor is {@code g}: three blocks wide along the line
	 * a-b, three blocks of air above a rock strip two below the line, so a cave floor that dips or bulges at the mouth,
	 * or a bore that pinches, never leaves a step you cannot climb (B06's tunnels had two to four in half the worlds).
	 * AIR, ROCK (the strip), or null off it. In whole blocks along the cave's up, so a sloping line makes one-block steps.
	 */
	static @Nullable Fill walkway(Vec3 p, Vec3 a, Vec3 b, Direction g) {
		Vec3 up = new Vec3(-g.getStepX(), -g.getStepY(), -g.getStepZ());
		Vec3 ab = b.subtract(a), ap = p.subtract(a);
		Vec3 abFlat = ab.subtract(up.scale(ab.dot(up))), apFlat = ap.subtract(up.scale(ap.dot(up)));
		double len2 = abFlat.lengthSqr();
		if (len2 < 1.0E-6) return null;
		double t = Mth.clamp(apFlat.dot(abFlat) / len2, 0.0, 1.0);
		Vec3 q = a.add(ab.scale(t)), qp = p.subtract(q);
		Vec3 across = qp.subtract(up.scale(qp.dot(up)));
		if (across.lengthSqr() > WALK_HALF * WALK_HALF) return null;
		int height = Mth.floor(p.dot(up)), feet = Mth.floor(q.dot(up)) - 2;
		if (height >= feet && height <= feet + 2) return Fill.AIR;
		return height == feet - 1 ? Fill.ROCK : null;
	}

	/** A bore's radius at {@code p}: it swells and pinches by world position, so both sides of a seam agree. */
	static double boreRadius(Vec3 p) {
		return TUNNEL_RADIUS + 0.6 * Math.sin(p.x * 0.5 + p.y * 0.4 + p.z * 0.45) + 0.4 * Math.sin(p.x * 1.3 - p.y * 1.1 + p.z * 1.7);
	}

	static double segmentDistanceSqr(Vec3 p, Vec3 a, Vec3 b) {
		Vec3 ab = b.subtract(a), ap = p.subtract(a);
		double t = Mth.clamp(ap.dot(ab) / ab.lengthSqr(), 0.0, 1.0);
		return ap.subtract(ab.scale(t)).lengthSqr();
	}

	/** One version of one cave, in its gravity's frame (offsets from the cell's middle). */
	static final class Shape {
		final long seed;
		final Cell c;
		final double ph, size;
		final boolean alongX;

		Shape(long seed, Cell c) {
			this.seed = seed;
			this.c = c;
			this.ph = unit(seed, c.cx(), c.cy(), c.cz(), 30 + c.version()) * Math.PI * 2;
			this.alongX = unit(seed, c.cx(), c.cy(), c.cz(), 31 + c.version()) < 0.5;
			this.size = unit(seed, c.cx(), c.cy(), c.cz(), 32 + c.version());
		}

		boolean body(double lx, double ly, double lz) {
			if (Math.abs(lx) > BODY || Math.abs(ly) > BODY || Math.abs(lz) > BODY) return false;
			double t = alongX ? lx : lz, u = alongX ? lz : lx;
			return switch (c.type()) {
				case ROCK -> false;
				case TUBE -> {
					// A wavering elliptical bore, wider than tall, rising and dipping either side of the middle (where the tunnels
					// come in at the floor line), capped at its ends.
					double a = 4.5 + 1.5 * size + 0.8 * Math.sin(t * 0.37 + ph), b = 3.2 + size + 1.0 * Math.cos(t * 0.29 - ph);
					double du = u - 1.6 * Math.sin(t * 0.21 + ph), dv = ly - (FLOOR + b + (size < 0.5 ? 3.0 : -3.0) * Math.sin(t * 0.4));
					double cap = Math.max(0, Math.abs(t) - (BODY - 3)) / 3.0;
					// The upper half is lumpier: swells, dips and small domes in the roof.
					double r = dv > 0 ? Math.max(1.8, b + 2.0 * Math.sin(t * 0.55 + ph) * Math.cos(u * 0.6 - ph) + dome(t, u)) : b + 1.6 * Math.sin(t * 0.9 + ph) * Math.sin(u * 0.9 - ph);
					yield du * du / (a * a) + dv * dv / (r * r) + cap * cap < 1.0;
				}
				case VADOSE -> {
					if (Math.abs(t) > BODY - 1) yield false;
					double s = u - 2.0 * Math.sin(t * 0.19 + ph);
					double du = Math.abs(s);
					double top = 8.5 + 1.5 * Math.sin(t * 0.31 - ph) + 0.8 * Math.cos(u * 0.9 + ph);
					double slot = 0.9 + 0.3 * size;
					double w = 2.2 + 0.9 * Math.sin(t * 0.43 + ph) + 0.5 * size + (ly - FLOOR) * 0.06;
					if (ly >= FLOOR && ly <= top && du < w) yield true;
					yield switch (c.slot()) {
						case 0 -> ly >= FLOOR - 3 && ly < FLOOR && du < slot;
						case 1, 2 -> {
							double side = c.slot() == 1 ? s : -s;
							yield Math.abs(ly + 2) < slot && side > 0 && side < w + 4;
						}
						default -> ly > top && ly <= top + 4 && du < slot;
					};
				}
				case BREAKDOWN -> {
					// Wide hall: heaped floor, flat ceiling with holes where slabs fell out, boulders hanging in the air.
					double rx = 10.5 + 1.2 * Math.sin(lz * 0.35 + ph), rz = 10.5 + 1.2 * Math.cos(lx * 0.33 - ph);
					if (Math.abs(lx) > rx || Math.abs(lz) > rz) yield false;
					double heap = 2.0 + 2.6 * Math.sin(lx * 0.41 + ph) * Math.cos(lz * 0.37 - ph) + 1.4 * Math.sin((lx + lz) * 0.5);
					if (ly < FLOOR - 1 + heap || ly > 8 + pocket(lx, lz)) yield false;
					yield !boulder(lx, ly, lz);
				}
				case SPIKE_FOREST -> {
					double rx = 10.2 + 0.9 * Math.sin(lz * 0.31 + ph), rz = 10.2 + 0.9 * Math.cos(lx * 0.29 - ph);
					if (Math.abs(lx) > rx || Math.abs(lz) > rz) yield false;
					double blend = Mth.clamp((Math.hypot(lx, lz) - 2.0) / 2.0, 0.0, 1.0);
					double fl = FLOOR + blend * (1.2 + 2.3 * Math.sin(lx * 0.45 + ph) + 1.8 * Math.cos(lz * 0.42 - ph));
					double ce = Math.min(BODY - 0.5, 8.0 + 2.6 * Math.sin(lx * 0.5 - ph) + 1.8 * Math.cos(lz * 0.45 + ph));
					yield ly >= fl && ly <= ce;
				}
				case SQUEEZE -> {
					if (Math.abs(t) > BODY - 1) yield false;
					double amp = (1.8 + 1.1 * size) * (Math.sin(ph) >= 0 ? 1.0 : -1.0);
					double u0 = amp * Math.sin(t * 0.34);
					double halfW = 0.95 + 0.25 * Math.cos(t * 0.45 + ph);
					boolean main = Math.abs(u - u0) < halfW;
					// Dead-end side cracks for squeeze exploration & abandoned explorer packs
					boolean branchA = t >= -5.5 && t <= -3.5 && (u - u0) > 0 && (u - u0) < 5.0;
					boolean branchB = t >= 3.5 && t <= 5.5 && (u0 - u) > 0 && (u0 - u) < 4.8;
					if (!main && !branchA && !branchB) yield false;
					double top;
					if (Math.hypot(lx, lz) <= 2.2) {
						top = FLOOR + 1.9;
					} else if (branchA || branchB) {
						top = FLOOR + 1.6;
					} else if (Math.abs(t - 7.0) < 2.6 || Math.abs(t + 7.5) < 2.2) {
						// 1-block high crawlway pinch
						top = FLOOR + 0.9;
					} else {
						// 1.5-2 block high crouching fissure
						top = FLOOR + 1.85;
					}
					yield ly >= FLOOR && ly <= top;
				}
				case VERTICAL_SHAFT -> {
					if (Math.abs(lx) > 8.8 || Math.abs(lz) > 8.8) yield false;
					double fl;
					if (Math.hypot(lx, lz) <= 3.0) {
						fl = FLOOR;
					} else if (u <= -3.5 && t >= 1.5) {
						fl = 5.0;
					} else if (t >= 3.0 && u >= -2.5) {
						fl = 1.0;
					} else if (u >= 2.5) {
						fl = -3.0;
					} else if (t <= -3.5 && u <= -2.0) {
						fl = -9.0;
					} else {
						fl = FLOOR;
					}
					double ce = Math.min(BODY - 0.5, 8.8 + 2.6 * Math.sin(lx * 0.45 + ph) + 1.8 * Math.cos(lz * 0.45 - ph));
					yield ly >= fl && ly <= ce;
				}
				case RUBBLE_FLOOR -> {
					double rx = 10.5 + 1.0 * Math.sin(lz * 0.32 + ph), rz = 10.5 + 1.0 * Math.cos(lx * 0.34 - ph);
					if (Math.abs(lx) > rx || Math.abs(lz) > rz) yield false;
					double blend = Mth.clamp((Math.hypot(lx, lz) - 2.2) / 2.2, 0.0, 1.0);
					double fl = FLOOR + blend * (-0.4 + 0.38 * t + 1.9 * Math.sin(u * 0.48 + ph));
					double ce = Math.min(BODY - 0.5, 7.6 + 2.6 * Math.sin(lx * 0.42 + ph) + 1.8 * Math.cos(lz * 0.45 - ph));
					yield ly >= fl && ly <= ce;
				}
			};
		}

		/** Domes dissolved up into a tube's roof, on about a third of its 2x2 patches. */
		private double dome(double t, double u) {
			return unit(seed, c.cx() * 16 + Mth.floor(t / 2), c.cy(), c.cz() * 16 + Mth.floor(u / 2), 90 + c.version()) < 0.35 ? 3.0 : 0.0;
		}

		/** How deep a fallen-out slab left a hole in a breakdown chamber's flat ceiling (0 where none did). */
		private int pocket(double lx, double lz) {
			int px = Mth.floor(lx / 3), pz = Mth.floor(lz / 3);
			if (unit(seed, c.cx() * 16 + px, c.cy(), c.cz() * 16 + pz, 80 + c.version()) >= 0.35) return 0;
			return 3 + (int) (unit(seed, c.cx() * 16 + px, c.cy(), c.cz() * 16 + pz, 81 + c.version()) * 3);
		}

		/** Two to four boulders floating in a breakdown chamber; returns index i if unstable, else -1. */
		private boolean boulder(double lx, double ly, double lz) {
			return boulderIndex(lx, ly, lz) >= 0;
		}

		int unstableBoulderIndex(double lx, double ly, double lz) {
			int idx = boulderIndex(lx, ly, lz);
			if (idx < 0) return -1;
			return unit(seed, c.cx(), c.cy(), c.cz(), 70 + idx + c.version() * 17) < 0.25 ? idx : -1;
		}

		private int boulderIndex(double lx, double ly, double lz) {
			int n = 2 + (int) (unit(seed, c.cx(), c.cy(), c.cz(), 50 + c.version()) * 3);
			for (int i = 0; i < n; i++) {
				int salt = 60 + i * 3 + c.version() * 17;
				double bx = (unit(seed, c.cx(), c.cy(), c.cz(), salt) - 0.5) * 12;
				double by = unit(seed, c.cx(), c.cy(), c.cz(), salt + 1) * 4;
				double bz = (unit(seed, c.cx(), c.cy(), c.cz(), salt + 2) - 0.5) * 12;
				double r = 1.8 + unit(seed, c.cx(), c.cy(), c.cz(), 63 + i) * 1.2;
				double dx = lx - bx, dy = ly - by, dz = lz - bz;
				if (dx * dx + dy * dy * 1.4 + dz * dz < r * r) return i;
			}
			return -1;
		}

		/** Water lies in the lowest dips: a canyon's slot (when it is in the floor), a tube's belly, hollows between heaps. */
		boolean puddle(double ly) {
			return switch (c.type()) {
				case VADOSE -> c.slot() == 0 && ly < FLOOR;
				case TUBE -> ly < FLOOR - 1.5;
				case BREAKDOWN, SPIKE_FOREST -> ly < FLOOR - 0.6;
				case RUBBLE_FLOOR -> ly < FLOOR - 1.2;
				case VERTICAL_SHAFT -> ly < FLOOR - 1.0;
				case SQUEEZE, ROCK -> false;
			};
		}
	}

	// ---- the passage from the entrance cavern --------------------------------------------------------------------

	static final Vec3 LINK_FROM = new Vec3(13.5, Level8Layout.POOL_TOP + 3.5, 0.5);

	static Vec3 linkTo() {
		return tunnelEnd(0L, FIRST_X, FIRST_Y, FIRST_Z);
	}

	/** The sloping passage from the cavern's east side into the first cave. */
	static boolean inLink(int x, int y, int z) {
		return segmentDistanceSqr(new Vec3(x + 0.5, y + 0.5, z + 0.5), LINK_FROM, linkTo()) < TUNNEL_RADIUS * TUNNEL_RADIUS;
	}
}
