package dev.noclip.backrooms.level2;

import static dev.noclip.backrooms.level2.Level2Plan.EAST;
import static dev.noclip.backrooms.level2.Level2Plan.NORTH;
import static dev.noclip.backrooms.level2.Level2Plan.SOUTH;
import static dev.noclip.backrooms.level2.Level2Plan.WEST;

import dev.noclip.backrooms.level2.Level2Layout.Part;
import dev.noclip.backrooms.level2.Level2Layout.PartKind;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The Zero Boiler (docs/5-樓層, Level 2): one region in 36 has a 50x50 well in the middle with a dead boiler standing in
 * it. u and v are blocks from the well's north-west corner, 0..49; u 0 and 49, v 0 and 49 are its walls.
 */
final class Level2Boiler {
	/** Cells 3..12 of the region. */
	static final int CELL0 = 3, CELLS = 10, LAST = CELLS * Level2Plan.CELL - 1;
	private static final int SPREAD = 6, SALT = 215;
	static final int BED = 4, WATER_TOP = 7, STOKER = 12, GALLERY = 22, MAIN = 32, CONTROL = 40, ROOF = 46;
	private static final int BODY0 = 17, BODY1 = 32;
	/** The break in the south bridge: nothing but air down to the water. */
	static final int GAP_U0 = 23, GAP_U1 = 24, GAP_V0 = 37, GAP_V1 = 38;

	/** Ladders: u, v, lowest, highest, the way they face. Each tops out two above the floor you step off onto. */
	private static final int[][] LADDERS = {
			// out of the water to the stoker floor, on the west and south faces
			{16, 20, BED + 1, STOKER + 2, WEST}, {24, 33, BED + 1, STOKER + 2, SOUTH},
			// stoker floor to pipe gallery, west face
			{16, 22, STOKER + 1, 19, WEST}, {16, 25, 18, GALLERY + 2, WEST},
			// pipe gallery to the east bridge
			{33, 22, GALLERY + 1, 29, EAST}, {33, 25, 28, MAIN + 2, EAST},
			// rim to the control room, up the north wall
			{14, 1, MAIN + 1, 38, SOUTH}, {17, 1, 37, CONTROL + 2, SOUTH}};

	/** Heights of the furnace windows, from the bed up: they light in this order. */
	static final int[] WINDOW_Y = {9, 10, 19, 20, 29, 30, 42, 43};
	/**
	 * Heights of the lamps that stay dark until the boiler is lit, and of the glow that fills the well then: two above each
	 * walk, six apart, so nowhere on a walk is further than eight from one.
	 */
	private static final int[] LAMP_Y = {9, 19, 29, 39, 44}, GLOW_Y = {10, 15, 25, 35, 43};
	private static final int[] GLOW_ACROSS = {4, 10, 16, 22, 27, 33, 39, 45};
	/** The storeroom inside the boiler, behind the furnace door on the north face of the stoker floor. */
	static final int ROOM0 = 19, ROOM1 = 30;

	/** The things of the boiler that are more than structure. */
	enum Fixture {
		WINDOW, VALVE_A, VALVE_B, VALVE_C, TERMINAL, DESK_CRATE, DOOR_LEFT_LOW, DOOR_LEFT_HIGH, DOOR_RIGHT_LOW, DOOR_RIGHT_HIGH,
		SUPPLY, MATERIAL, HOPPER, SAFE, HATCH_LOW, HATCH_HIGH, STOCK, LAMP
	}

	private Level2Boiler() {
	}

	/** {u, v, rx, rz} of a column inside a boiler's well, or null. */
	static int[] well(long seed, int x, int z) {
		int rx = Math.floorDiv(x, Level2Plan.SIZE), rz = Math.floorDiv(z, Level2Plan.SIZE);
		int u = Math.floorMod(x, Level2Plan.SIZE) - CELL0 * Level2Plan.CELL, v = Math.floorMod(z, Level2Plan.SIZE) - CELL0 * Level2Plan.CELL;
		return u < 0 || v < 0 || u > LAST || v > LAST || !at(seed, rx, rz) ? null : new int[] {u, v, rx, rz};
	}

	/** A 2 wide window in the middle of each face of the boiler, at the window heights. */
	static boolean window(int u, int v, int y) {
		boolean height = false;
		for (int each : WINDOW_Y) height |= each == y;
		return height && ((u == 24 || u == 25) && (v == BODY0 || v == BODY1) || (v == 24 || v == 25) && (u == BODY0 || u == BODY1));
	}

	/** A lamp on a face of the boiler or on a wall of the well, dark while it is cold. */
	private static boolean lampSpot(int u, int v, int y) {
		boolean height = false;
		for (int each : LAMP_Y) height |= each == y;
		if (!height) return false;
		if ((u == 16 || u == 33) && (v == 19 || v == 30) || (v == 16 || v == 33) && (u == 19 || u == 30)) return true;
		return (u == 1 || u == LAST - 1) && (v == 11 || v == 25 || v == 38) || (v == 1 || v == LAST - 1) && (u == 11 || u == 38);
	}

	/**
	 * What lights up at step i of the ignition, as {u, y, v, kind}: 0 a window, 1 a lamp, 2 a spot for the unseen glow
	 * (only if it is still air). Step i takes the lamps and glow above the window height before it, up to its own.
	 */
	static List<int[]> ignition(int i) {
		return IGNITION.get(i);
	}

	private static final List<List<int[]>> IGNITION = ignitionSteps();

	private static List<List<int[]>> ignitionSteps() {
		List<List<int[]>> steps = new ArrayList<>();
		int below = BED;
		for (int i = 0; i < WINDOW_Y.length; i++) {
			int top = i == WINDOW_Y.length - 1 ? ROOF - 1 : WINDOW_Y[i];
			List<int[]> step = new ArrayList<>();
			for (int y = below + 1; y <= top; y++) {
				for (int u = 1; u < LAST; u++) {
					for (int v = 1; v < LAST; v++) {
						if (window(u, v, y)) step.add(new int[] {u, y, v, 0});
						if (lampSpot(u, v, y)) step.add(new int[] {u, y, v, 1});
					}
				}
				for (int glow : GLOW_Y) {
					if (glow != y) continue;
					for (int u : GLOW_ACROSS) {
						for (int v : GLOW_ACROSS) {
							if (!body(u, v) && !(u >= BODY0 && u <= BODY1 && v >= BODY0 && v <= BODY1)) step.add(new int[] {u, y, v, 2});
						}
					}
				}
			}
			steps.add(List.copyOf(step));
			below = top;
		}
		return List.copyOf(steps);
	}

	private static Part fixture(Fixture fixture) {
		return new Part(PartKind.FIXTURE, fixture.ordinal());
	}

	/** The storeroom, its door, the valves and the control desk, laid over the bare structure. */
	private static void furnish(Part[] parts, int u, int v) {
		for (int y : WINDOW_Y) {
			if (window(u, v, y)) parts[y] = fixture(Fixture.WINDOW);
		}
		if (u >= ROOM0 && u <= ROOM1 && v >= ROOM0 && v <= ROOM1) {
			parts[STOKER] = new Part(PartKind.FLOOR, 0);
			Arrays.fill(parts, STOKER + 1, STOKER + 6, new Part(PartKind.AIR, 0));
			if ((u == 22 || u == 27) && (v == 22 || v == 27)) parts[STOKER + 5] = new Part(PartKind.BULB, 0);
			boolean row = v >= 21 && v <= 27 && v % 2 == 1;
			if (u == ROOM0 && row) parts[STOKER + 1] = fixture(Fixture.SUPPLY);
			if (u == ROOM1 && row) parts[STOKER + 1] = fixture(Fixture.MATERIAL);
			if (u == 24 && v == 24) parts[STOKER + 1] = fixture(Fixture.HOPPER);
			if (u == 21 && v == ROOM1) parts[STOKER + 1] = fixture(Fixture.SAFE);
			if ((u == 27 || u == 28) && v == ROOM1) {
				parts[STOKER + 1] = fixture(Fixture.STOCK);
				parts[STOKER + 2] = fixture(Fixture.STOCK);
			}
		}
		// The way in: the door flush with the boiler's face, a block of passage behind it.
		if ((u == 24 || u == 25) && (v == BODY0 || v == BODY0 + 1)) {
			parts[STOKER] = new Part(PartKind.FLOOR, 0);
			boolean door = v == BODY0;
			parts[STOKER + 1] = !door ? new Part(PartKind.AIR, 0) : fixture(u == 24 ? Fixture.DOOR_LEFT_LOW : Fixture.DOOR_RIGHT_LOW);
			parts[STOKER + 2] = !door ? new Part(PartKind.AIR, 0) : fixture(u == 24 ? Fixture.DOOR_LEFT_HIGH : Fixture.DOOR_RIGHT_HIGH);
		}
		// The hatch to 127, set into the far wall.
		if (u == 24 && v == ROOM1 + 1) {
			parts[STOKER + 1] = fixture(Fixture.HATCH_LOW);
			parts[STOKER + 2] = fixture(Fixture.HATCH_HIGH);
		}
		if (u == 29 && v == 1) parts[CONTROL + 1] = fixture(Fixture.VALVE_A);
		if (u == 22 && v == BODY0 - 1) {
			parts[GALLERY + 1] = fixture(Fixture.VALVE_B);
			parts[STOKER + 1] = fixture(Fixture.VALVE_C);
		}
		if (u == 20 && v == 1) parts[CONTROL + 1] = fixture(Fixture.TERMINAL);
		if (u == 30 && v == 2) parts[CONTROL + 1] = fixture(Fixture.DESK_CRATE);
	}

	/** One region in every SPREAD x SPREAD. */
	static boolean at(long seed, int rx, int rz) {
		int gx = Math.floorDiv(rx, SPREAD), gz = Math.floorDiv(rz, SPREAD);
		int pick = Math.floorMod(Level2Layout.hash(seed, gx, gz, SALT), SPREAD * SPREAD);
		return Math.floorMod(rx, SPREAD) == pick % SPREAD && Math.floorMod(rz, SPREAD) == pick / SPREAD;
	}

	private static int edge(int u, int v) {
		return Math.min(Math.min(u, v), Math.min(LAST - u, LAST - v));
	}

	/** The boiler's body: 16x16 with the corners cut. */
	static boolean body(int u, int v) {
		int a = Math.min(u - BODY0, BODY1 - u), b = Math.min(v - BODY0, BODY1 - v);
		return a >= 0 && b >= 0 && a + b >= 3;
	}

	/** Whether a column of a bridge: 0 not, 1 its deck, 2 its side, where the railing runs. */
	private static int bridge(int u, int v) {
		for (int turn = 0; turn < 2; turn++) {
			int across = turn == 0 ? v : u, along = turn == 0 ? u : v;
			if (across < 22 || across > 27 || body(u, v)) continue;
			if (along >= 4 && along < BODY0 || along > BODY1 && along <= LAST - 4) return across == 22 || across == 27 ? 2 : 1;
		}
		return 0;
	}

	private static boolean gap(int u, int v) {
		return u >= GAP_U0 && u <= GAP_U1 && v >= GAP_V0 && v <= GAP_V1;
	}

	/** How far out from the boiler's square, for the ring walks: 0 in its cut corners. */
	private static int ring(int u, int v) {
		return Math.max(Math.max(Math.max(BODY0 - u, u - BODY1), Math.max(BODY0 - v, v - BODY1)), 0);
	}

	/** What a column is in plan, for the main floor: the walks are ROOM, everything over the drop is not. */
	static Level2Layout.Tile tile(int u, int v, boolean doorway) {
		if (u == 0 || v == 0 || u == LAST || v == LAST) return doorway ? Level2Layout.Tile.ROOM : Level2Layout.Tile.WALL;
		if (!railed(u, v, MAIN + 1) && (edge(u, v) < 4 || bridge(u, v) == 1 && !gap(u, v))) return Level2Layout.Tile.ROOM;
		return new Level2Layout.Tile(Level2Layout.Kind.WELL, 0, null);
	}

	/** Whether iron bars stand at (u, y, v). Every walk off the ground is fenced two high. */
	private static boolean railed(int u, int v, int y) {
		if (u <= 0 || v <= 0 || u >= LAST || v >= LAST || body(u, v)) return false;
		if (y == MAIN + 1 || y == MAIN + 2) {
			int b = bridge(u, v);
			if (b == 2 || edge(u, v) == 4 && b == 0) return true;
		}
		for (int floor : new int[] {STOKER, GALLERY}) {
			if ((y == floor + 1 || y == floor + 2) && ring(u, v) == 3) return true;
		}
		// Rest platforms half way up the face ladders: west at 17, east at 27.
		if ((y == 18 || y == 19) && (u == 14 && v >= 22 && v <= 25 || u == 15 && (v == 22 || v == 25))) return true;
		if ((y == 28 || y == 29) && (u == 35 && v >= 22 && v <= 25 || u == 34 && (v == 22 || v == 25))) return true;
		// And on the way up the north wall.
		if ((y == 37 || y == 38) && (v == 3 && u >= 14 && u <= 17 || v == 2 && (u == 14 || u == 17))) return true;
		// The control room: open only where its ladder comes up.
		return (y == CONTROL + 1 || y == CONTROL + 2)
				&& (v == 8 && u >= 18 && u <= 31 || u == 31 && v <= 8 || u == 18 && v >= 2 && v <= 8);
	}

	private static boolean floored(int u, int v, int y) {
		if (y == MAIN) return edge(u, v) <= 4 || bridge(u, v) > 0 && !gap(u, v);
		if (y == STOKER || y == GALLERY) return ring(u, v) <= 3;
		if (y == 17) return u >= 14 && u <= 16 && v >= 22 && v <= 25;
		if (y == 27) return u >= 33 && u <= 35 && v >= 22 && v <= 25;
		if (y == 36) return u >= 14 && u <= 17 && v >= 1 && v <= 3;
		if (y == CONTROL) return u >= 18 && u <= 31 && v <= 8;
		return false;
	}

	private static boolean lamp(int u, int v, int y) {
		// Cold, these are all there is to see the well by: they draw the boiler's faces and the edges of the walks.
		if (y == 9 || y == STOKER + 3 || y == GALLERY + 3 || y == MAIN + 3) {
			// Two to a face of the boiler, clear of its ladders.
			if ((v == 21 || v == 28) && (u == 16 || u == 33) || (u == 21 || u == 28) && (v == 16 || v == 33)) return true;
		}
		// Over the corners of the ring walks' railings.
		if ((y == STOKER + 3 || y == GALLERY + 3) && (u == 14 || u == 35) && (v == 14 || v == 35)) return true;
		// Over the bridges' railings, half way out.
		if (y == MAIN + 3 && ((u == 10 || u == 39) && (v == 22 || v == 27) || (u == 22 || u == 27) && (v == 10 || v == 39))) return true;
		if (y == MAIN + 4) {
			return (u == 1 || u == LAST - 1) && (v == 4 || v == 18 || v == 31 || v == 45) || (v == 1 || v == LAST - 1) && (u == 4 || u == 18 || u == 31 || u == 45);
		}
		return y == ROOF - 1 && (v == 4 && (u == 22 || u == 28) || (u == 16 || u == 33) && v == 28);
	}

	/** The column at (u, v) by y, from the bed of the well to its roof; below and above are the usual rock. */
	static Part[] parts(int u, int v, boolean doorway) {
		Part[] parts = new Part[Level2ChunkGenerator.HEIGHT];
		Arrays.fill(parts, BED, ROOF, new Part(PartKind.AIR, 0));
		parts[BED] = new Part(PartKind.FLOOR, 0);
		parts[ROOF] = new Part(PartKind.CEILING, 0);
		if (u == 0 || v == 0 || u == LAST || v == LAST) {
			Arrays.fill(parts, BED, ROOF, new Part(PartKind.WALL, 0));
			if (doorway) {
				parts[MAIN] = new Part(PartKind.FLOOR, 0);
				Arrays.fill(parts, MAIN + 1, Level2ChunkGenerator.CEILING_Y, new Part(PartKind.AIR, 0));
			}
			return parts;
		}
		for (int y = BED + 1; y < ROOF; y++) {
			if (body(u, v)) {
				// Dark brick and bundled pipes, a steel hoop every eight.
				parts[y] = new Part(y % 8 == 0 ? PartKind.DECK : (u + v) % 3 == 0 ? PartKind.RISER : PartKind.DARK, 0);
				continue;
			}
			if (y <= WATER_TOP) parts[y] = new Part(PartKind.WATER, 0);
			// The mains cross from the walls to the boiler.
			if ((y == 18 || y == 38) && (v == 20 || v == 29) && (u < BODY0 || u > BODY1)) parts[y] = new Part(PartKind.PIPE, 0);
			if (floored(u, v, y)) parts[y] = new Part(y == MAIN && edge(u, v) < 4 || y == CONTROL ? PartKind.FLOOR : PartKind.DECK, 0);
			if (railed(u, v, y)) {
				int joins = 0;
				for (int d = 0; d < 4; d++) {
					if (railed(u + Level2Plan.DX[d], v + Level2Plan.DZ[d], y)) joins |= 1 << d;
				}
				parts[y] = new Part(PartKind.BARS, joins);
			}
			if (lamp(u, v, y)) parts[y] = new Part(PartKind.BULB, 0);
			if (v == 1 && u >= 22 && u <= 27) {
				if (y == CONTROL + 1) parts[y] = new Part(PartKind.CABINET, SOUTH);
				if (y == CONTROL + 2) parts[y] = new Part(PartKind.PANEL, SOUTH);
			}
		}
		furnish(parts, u, v);
		for (int y : LAMP_Y) {
			if (lampSpot(u, v, y) && parts[y].kind() == PartKind.AIR) parts[y] = fixture(Fixture.LAMP);
		}
		for (int[] ladder : LADDERS) {
			if (u != ladder[0] || v != ladder[1]) continue;
			for (int y = ladder[2]; y <= ladder[3]; y++) {
				parts[y] = new Part(y <= WATER_TOP ? PartKind.WET_LADDER : PartKind.LADDER, ladder[4]);
			}
		}
		return parts;
	}
}
