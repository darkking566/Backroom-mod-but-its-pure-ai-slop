package dev.noclip.backrooms.level2;

import static dev.noclip.backrooms.level2.Level2Plan.CELL;
import static dev.noclip.backrooms.level2.Level2Plan.EAST;
import static dev.noclip.backrooms.level2.Level2Plan.N;
import static dev.noclip.backrooms.level2.Level2Plan.NORTH;
import static dev.noclip.backrooms.level2.Level2Plan.SIZE;
import static dev.noclip.backrooms.level2.Level2Plan.SOUTH;
import static dev.noclip.backrooms.level2.Level2Plan.WEST;

import dev.noclip.backrooms.level2.Level2Plan.Feature;
import dev.noclip.backrooms.level2.Level2Plan.Room;
import dev.noclip.backrooms.level2.Level2Plan.RoomKind;

/**
 * Level 2's floor plan as a pure function of the seed and a column: what stands at (x, z), and what light,
 * wall finish and heat it has. Tunnels are three blocks wide inside their cells; along straight runs one of the
 * three is a bank of pipes floor to ceiling, which leaves two to walk in. Turns are cut off at the outer corner.
 */
public final class Level2Layout {
	static final int BANK = 203, WALLS = 204, LIGHTS = 205, FLOORS = 206, PALETTE = 207, ROOM_PROPS = 208, BANK_PARTS = 209, OFFICE = 210, PROFILE = 211, PIT_WATER = 214;
	private static final int NOCLIP = 0x41D9, NOCLIP_ONE_IN = 260;
	/** Lights are wired in series in blocks of 3x3 cells; one broken light takes its whole block down. */
	static final int CIRCUIT = 3;
	/** Cells around the door to 811 whose pipes carry blue pulsing lights. */
	static final int BLADE_TRAIL = 6;

	enum Kind {
		WALL, FLOOR, BANK, MACHINE, DOOR, LOCKED_DOOR, EXIT, WINDOW, ROOM, VOID, VOID_WALL, CRATE, DRUM, SCRAP, CABINET, TOOLBOX, CABLE_REEL, LUMBER_STACK,
		/** A niche one block deep in a tunnel wall. */
		ALCOVE,
		/** In halls: part of a column of pipes, the face of the great machine, a low pipe, pipes with bars over them. */
		PILLAR, BOILER, LOW_PIPE, RAILING,
		/** Columns that are not "stand at floor height": a pit, the railing round it, a ladder to a catwalk, a manhole, a shaft. */
		PIT, RIM, LADDER, HATCH, SHAFT,
		/** Anywhere in the boiler's well that is not a walk on the main floor; not a PIT, which is a sump's. */
		WELL,
		/** Something a point of interest stands on the floor; {@link Level2PoiPlan#at} says what. */
		POI,
		/** Realistic utility room equipment placed by {@link Level2UtilityRooms}. */
		UTILITY_PROP;

		/** Whether a player can stand here. Doors count: they open. */
		public boolean walkable() {
			return this == FLOOR || this == ROOM || this == VOID || this == DOOR || this == ALCOVE;
		}
	}

	/**
	 * What stands in one column. dir is the direction a door, exit, window, machine or pipe bank faces: away from
	 * the wall it is set into or bracketed to, towards where you stand.
	 */
	public record Tile(Kind kind, int dir, Level2Exit exit) {
		static final Tile WALL = new Tile(Kind.WALL, 0, null);
		static final Tile FLOOR = new Tile(Kind.FLOOR, 0, null);
		static final Tile ROOM = new Tile(Kind.ROOM, 0, null);
		static final Tile VOID = new Tile(Kind.VOID, 0, null);
		static final Tile VOID_WALL = new Tile(Kind.VOID_WALL, 0, null);
	}

	/** The cross-section of a straight run of tunnel, the same for a patch of 4x4 cells. */
	enum Profile {
		PLAIN,
		/** Pipe banks on both walls, one block left to walk in. */
		TWIN_BANKS,
		/** The bank changes sides every cell. */
		ZIGZAG_BANKS,
		/** Pipes hung low across the tunnel, lamps with them. */
		LOW_PIPES,
		/** The top corners filled in. */
		CHAMFER,
		/** Niches in the bare walls, a breaker box or gauge at the back. */
		ALCOVES,
		/** The middle of the floor a block lower. */
		TRENCH
	}

	enum Finish {
		/** Withered, chalky concrete: most of the level. */
		CONCRETE,
		/** The same with peeling and water stains. */
		STAINED,
		MUDDY_BRICK, BLACK_BRICK,
		/** White-painted brick. */
		PAINTED
	}

	enum Light {
		NONE, WHITE, WARM, DEAD, VIOLET, BULB, DEAD_BULB
	}

	enum Ground {
		PLAIN, DEBRIS, DAMP
	}

	enum Palette {
		/** Fat pipes in cream insulation, rusty steel above. */
		INSULATED,
		/** Fat pale green pipes. */
		GREEN
	}

	private Level2Layout() {
	}

	static Level2Plan plan(long seed, int x, int z) {
		return Level2Plan.of(seed, Math.floorDiv(x, SIZE), Math.floorDiv(z, SIZE));
	}

	public static Tile tile(long seed, int x, int z) {
		int rx = Math.floorDiv(x, SIZE), rz = Math.floorDiv(z, SIZE);
		int lx = Math.floorMod(x, SIZE), lz = Math.floorMod(z, SIZE);
		Level2Plan plan = Level2Plan.of(seed, rx, rz);
		int i = lx / CELL, j = lz / CELL, ox = lx % CELL, oz = lz % CELL;
		int cell = Level2Plan.cell(i, j);
		int room = plan.roomOf[cell];
		if (room >= 0) return roomTile(seed, plan, plan.rooms.get(room), lx, lz, x, z);
		if (plan.manhole(cell) && ox == 2 && oz == 2) return new Tile(Kind.HATCH, 0, null);
		if (cell == plan.shaftCell) {
			int r = shaftDepth(plan, cell, ox, oz), across = shaftAcross(plan, cell, ox, oz);
			if (r >= 2 && r <= 3 && across >= 1 && across <= 3) return new Tile(Kind.SHAFT, 0, null);
		}

		boolean edgeX = ox == 0 || ox == CELL - 1, edgeZ = oz == 0 || oz == CELL - 1;
		if (edgeX && edgeZ) return Tile.WALL;
		if (edgeX || edgeZ) {
			int d = oz == 0 ? NORTH : ox == CELL - 1 ? EAST : oz == CELL - 1 ? SOUTH : WEST;
			int along = d == NORTH || d == SOUTH ? ox : oz;
			if (plan.isOpen(cell, d)) return passage(seed, plan, rx, rz, i, j, d, along);
			if (alcove(seed, plan, rx, rz, i, j, d, along)) return new Tile(Kind.ALCOVE, Level2Plan.opposite(d), null);
			if (along != 2) return Tile.WALL;
			int facing = Level2Plan.opposite(d);
			return switch (plan.feature(cell, d)) {
				case DOOR -> new Tile(Kind.DOOR, facing, null);
				case LOCKED_DOOR -> new Tile(Kind.LOCKED_DOOR, facing, null);
				case EXIT -> new Tile(Kind.EXIT, facing, plan.exits[cell * 4 + d]);
				case WINDOW -> new Tile(Kind.WINDOW, facing, null);
				case NONE -> Tile.WALL;
			};
		}
		// A point of interest takes its columns before the pipes and the debris get them.
		Level2PoiPlan.Spot poi = Level2PoiPlan.at(seed, x, z);
		if (poi != null) {
			if (poi.thing().solid()) return new Tile(Kind.POI, poi.facing(), null);
			if (poi.poi().place == Level2PoiPlan.Place.NICHE || poi.poi().place == Level2PoiPlan.Place.STRIP) return Tile.FLOOR;
		}
		int banks = banks(seed, plan, rx, rz, i, j);
		for (int d = 0; d < 4; d++) {
			if ((banks & 1 << d) != 0 && bankColumn(d, ox, oz)) return new Tile(Kind.BANK, Level2Plan.opposite(d), null);
		}
		if (outerCorner(plan.open[cell], ox, oz)) return Tile.WALL;
		Tile debris = Level2PoiPlan.site(seed, x, z) == null ? deadEndDebris(seed, plan, i, j, ox, oz, x, z) : null;
		if (debris != null) return debris;
		return Tile.FLOOR;
	}

	/** An open side of a cell: tunnel floor, or the pipe bank running on into the next cell (or ending here in a machine). */
	private static Tile passage(long seed, Level2Plan plan, int rx, int rz, int i, int j, int d, int along) {
		if (along != 1 && along != 3) return Tile.FLOOR;
		int axis = plan.straightAxis(Level2Plan.cell(i, j));
		int bank = axis == 0 ? (along == 1 ? NORTH : SOUTH) : (along == 1 ? WEST : EAST);
		if ((banks(seed, plan, rx, rz, i, j) & 1 << bank) == 0) return Tile.FLOOR;
		// The next cell over, which may be in the next region.
		int gi = rx * N + i + Level2Plan.DX[d], gj = rz * N + j + Level2Plan.DZ[d];
		int nrx = Math.floorDiv(gi, N), nrz = Math.floorDiv(gj, N);
		Level2Plan next = nrx == rx && nrz == rz ? plan : Level2Plan.of(seed, nrx, nrz);
		int ni = Math.floorMod(gi, N), nj = Math.floorMod(gj, N);
		boolean continues = next.straightAxis(Level2Plan.cell(ni, nj)) == axis && (banks(seed, next, nrx, nrz, ni, nj) & 1 << bank) != 0;
		return new Tile(continues ? Kind.BANK : Kind.MACHINE, Level2Plan.opposite(bank), null);
	}

	/** Which walls of a cell carry a pipe bank, as bits 1 << direction. */
	private static int banks(long seed, Level2Plan plan, int rx, int rz, int i, int j) {
		int cell = Level2Plan.cell(i, j);
		int axis = plan.straightAxis(cell);
		if (plan.roomOf[cell] >= 0 || axis < 0 || plan.manhole(cell)) return 0;
		int a = axis == 0 ? NORTH : WEST;
		return switch (profile(seed, plan, rx, rz, i, j)) {
			case TWIN_BANKS -> 1 << a | 1 << Level2Plan.opposite(a);
			case ZIGZAG_BANKS -> 1 << (Math.floorMod(axis == 0 ? rx * N + i : rz * N + j, 2) == 0 ? a : Level2Plan.opposite(a));
			default -> {
				int side = bankSide(seed, plan, rx, rz, i, j);
				yield side < 0 ? 0 : 1 << side;
			}
		};
	}

	static Profile profile(long seed, Level2Plan plan, int rx, int rz, int i, int j) {
		int cell = Level2Plan.cell(i, j);
		if (plan.roomOf[cell] >= 0 || plan.straightAxis(cell) < 0) return Profile.PLAIN;
		int x = rx * SIZE + i * CELL, z = rz * SIZE + j * CELL;
		int roll = Math.floorMod(hash(seed, Math.floorDiv(x, CELL * 4), Math.floorDiv(z, CELL * 4), PROFILE), 100);
		Profile profile = roll < 8 ? Profile.TWIN_BANKS : roll < 16 ? Profile.ZIGZAG_BANKS : roll < 23 ? Profile.LOW_PIPES
				: roll < 31 ? Profile.CHAMFER : roll < 39 ? Profile.ALCOVES : roll < 45 ? Profile.TRENCH : Profile.PLAIN;
		if (profile == Profile.PLAIN || plan.manhole(cell)) return Profile.PLAIN;
		// Doors, exits and windows, the rails, the office corridors and the trail to 811 stay as they were.
		for (int d = 0; d < 4; d++) {
			if (plan.feature(cell, d) != Feature.NONE) return Profile.PLAIN;
		}
		if (isRailCell(plan, i, j) || isOfficePatch(seed, x, z) || bladeTrail(seed, x, z)) return Profile.PLAIN;
		// The spray-painted marks need a bare wall.
		boolean takesWalls = profile == Profile.TWIN_BANKS || profile == Profile.ZIGZAG_BANKS || profile == Profile.ALCOVES;
		return takesWalls && plan.markTo[cell] >= 0 ? Profile.PLAIN : profile;
	}

	static Profile profile(long seed, int x, int z) {
		return profile(seed, plan(seed, x, z), Math.floorDiv(x, SIZE), Math.floorDiv(z, SIZE),
				Math.floorMod(x, SIZE) / CELL, Math.floorMod(z, SIZE) / CELL);
	}

	/**
	 * Whether the wall column on closed side d of a cell is hollowed into a niche. North and west walls are cut one
	 * block before the middle, south and east walls one after, so two niches never meet through the wall.
	 */
	private static boolean alcove(long seed, Level2Plan plan, int rx, int rz, int i, int j, int d, int along) {
		if (along != (d == NORTH || d == WEST ? 1 : 3) || profile(seed, plan, rx, rz, i, j) != Profile.ALCOVES) return false;
		if ((banks(seed, plan, rx, rz, i, j) & 1 << d) != 0) return false;
		// The cell behind must keep its half of the wall plain: no room, door, exit or window there.
		int gi = rx * N + i + Level2Plan.DX[d], gj = rz * N + j + Level2Plan.DZ[d];
		Level2Plan next = Level2Plan.of(seed, Math.floorDiv(gi, N), Math.floorDiv(gj, N));
		int behind = Level2Plan.cell(Math.floorMod(gi, N), Math.floorMod(gj, N));
		if (next.roomOf[behind] >= 0 || next.feature(behind, Level2Plan.opposite(d)) != Feature.NONE) return false;
		// Nor may it take a noclip wall, or the block that backs one.
		boolean alongX = d == NORTH || d == SOUTH;
		int edge = d == NORTH || d == WEST ? 0 : CELL - 1;
		int x = rx * SIZE + i * CELL + (alongX ? along : edge), z = rz * SIZE + j * CELL + (alongX ? edge : along);
		return !noclipRoll(seed, x, z) && !noclipRoll(seed, x + Level2Plan.DX[d], z + Level2Plan.DZ[d]);
	}

	/** Whether a column is the lowered middle of a trench run. */
	static boolean trench(long seed, int x, int z) {
		return profile(seed, x, z) == Profile.TRENCH && floodedStage(seed, x, z) == 0 && !besideWall(seed, x, z);
	}

	/** For a column of a straight tunnel cell: whether it is off the middle line. */
	static boolean besideWall(long seed, int x, int z) {
		Level2Plan plan = plan(seed, x, z);
		int cell = Level2Plan.cell(Math.floorMod(x, SIZE) / CELL, Math.floorMod(z, SIZE) / CELL);
		return Math.floorMod(plan.straightAxis(cell) == 0 ? z : x, CELL) != 2;
	}

	private static boolean noclipRoll(long seed, int x, int z) {
		return Math.floorMod(hash(seed, x, z, NOCLIP), NOCLIP_ONE_IN) == 0;
	}

	static boolean bankColumn(int bank, int ox, int oz) {
		return switch (bank) {
			case NORTH -> oz == 1;
			case SOUTH -> oz == 3;
			case WEST -> ox == 1;
			default -> ox == 3;
		};
	}

	/**
	 * Which wall of a straight cell carries the pipe bank, or -1. Whole rows (columns) of cells prefer the same
	 * side, so banks run on from cell to cell; a wall with a door or exit in it is kept clear.
	 */
	static int bankSide(long seed, Level2Plan plan, int rx, int rz, int i, int j) {
		int cell = Level2Plan.cell(i, j);
		int axis = plan.straightAxis(cell);
		if (axis < 0 || isRailCell(plan, i, j) || isOfficePatch(seed, rx * SIZE + i * CELL, rz * SIZE + j * CELL)) return -1;
		int line = axis == 0 ? rz * N + j : rx * N + i;
		int a = axis == 0 ? NORTH : WEST, b = Level2Plan.opposite(a);
		int preferred = (hash(seed, line, axis, BANK) & 1) == 0 ? a : b;
		if (plan.feature(cell, preferred) == Feature.NONE) return preferred;
		int other = Level2Plan.opposite(preferred);
		return plan.feature(cell, other) == Feature.NONE ? other : -1;
	}

	/** In a turn, the inside corner farthest from both openings is walled off, so the bend reads as a diagonal. */
	static boolean outerCorner(int open, int ox, int oz) {
		if (Integer.bitCount(open) != 2) return false;
		boolean n = (open & (1 << NORTH)) != 0, e = (open & (1 << EAST)) != 0, s = (open & (1 << SOUTH)) != 0, w = (open & (1 << WEST)) != 0;
		if (n == s || e == w) return false;
		return ox == (e ? 1 : 3) && oz == (n ? 3 : 1);
	}

	private static Tile roomTile(long seed, Level2Plan plan, Room room, int lx, int lz, int x, int z) {
		if (room.kind().hall()) return hallTile(plan, room, lx, lz);
		boolean dark = room.kind() == RoomKind.VOID;
		if (room.kind() == RoomKind.L_ROOM && Level2Plan.cutAway(room, lx - room.x0(), lz - room.z0())) return Tile.WALL;
		boolean ring = lx == room.x0() || lx == room.x1() || lz == room.z0() || lz == room.z1();
		if (ring) {
			if (plan.doorways.contains(lz * SIZE + lx)) return dark ? Tile.VOID : Tile.ROOM;
			return dark ? Tile.VOID_WALL : Tile.WALL;
		}
		if (dark) return Tile.VOID;
		if (nearDoorway(plan, lx, lz)) return Tile.ROOM;
		if (room.kind().utility()) {
			int rx = Math.floorDiv(x, SIZE), rz = Math.floorDiv(z, SIZE);
			return Level2UtilityRooms.tile(seed, plan, room, lx, lz, rx, rz);
		}
		// A room fitted out as a point of interest has its furniture instead of what its kind would put there.
		if (Level2PoiPlan.site(seed, x, z) != null) {
			Level2PoiPlan.Spot poi = Level2PoiPlan.at(seed, x, z);
			return poi != null && poi.thing().solid() ? new Tile(Kind.POI, poi.facing(), null) : Tile.ROOM;
		}
		if (room.kind().renovated()) {
			int rx = Math.floorDiv(x, SIZE), rz = Math.floorDiv(z, SIZE);
			return Level2UtilityRooms.tile(seed, plan, room, lx, lz, rx, rz);
		}
		boolean byWall = lx == room.x0() + 1 || lx == room.x1() - 1 || lz == room.z0() + 1 || lz == room.z1() - 1;
		int roll = (int) Math.floorMod(hash(seed, x, z, ROOM_PROPS), 100);
		return switch (room.kind()) {
			case STORAGE -> !byWall ? Tile.ROOM
					: roll < 26 ? new Tile(Kind.CRATE, 0, null)
					: roll < 42 ? new Tile(Kind.DRUM, 0, null)
					: roll < 54 ? new Tile(Kind.SCRAP, 0, null)
					: roll < 66 ? new Tile(Kind.TOOLBOX, 0, null)
					: roll < 76 ? new Tile(Kind.CABLE_REEL, 0, null)
					: roll < 86 ? new Tile(Kind.LUMBER_STACK, 0, null) : Tile.ROOM;
			case MACHINES -> (lz - room.z0()) % 3 == 2 && lx > room.x0() + 1 && lx < room.x1() - 1
					? new Tile(Kind.CABINET, (lz - room.z0()) % 6 == 2 ? SOUTH : NORTH, null) : Tile.ROOM;
			case EL3A -> !byWall ? Tile.ROOM
					: roll < 20 ? new Tile(Kind.CRATE, 0, null)
					: roll < 35 ? new Tile(Kind.CABINET, lx == room.x0() + 1 ? EAST : lx == room.x1() - 1 ? WEST : lz == room.z0() + 1 ? SOUTH : NORTH, null)
					: roll < 45 ? new Tile(Kind.TOOLBOX, 0, null)
					: roll < 52 ? new Tile(Kind.CABLE_REEL, 0, null)
					: Tile.ROOM;
			case MACCHINA -> !byWall ? Tile.ROOM
					: roll < 28 ? new Tile(Kind.CABINET, lx == room.x0() + 1 ? EAST : lx == room.x1() - 1 ? WEST : lz == room.z0() + 1 ? SOUTH : NORTH, null)
					: roll < 50 ? new Tile(Kind.SCRAP, 0, null) : Tile.ROOM;
			default -> Tile.ROOM;
		};
	}

	private static Tile hallTile(Level2Plan plan, Room room, int lx, int lz) {
		if (room.kind() == RoomKind.BOILER_SHAFT) {
			return Level2Boiler.tile(lx - room.x0(), lz - room.z0(), plan.doorways.contains(lz * SIZE + lx));
		}
		if (plan.doorways.contains(lz * SIZE + lx)) return Tile.ROOM;
		int u = lx - room.x0(), v = lz - room.z0();
		int width = room.x1() - room.x0() + 1, depth = room.z1() - room.z0() + 1;
		boolean alongX = width > depth;
		int along = alongX ? u : v, across = alongX ? v : u, length = Math.max(width, depth);
		if (room.kind() == RoomKind.TRUNK) {
			// No wall of its own down the sides: the tunnel cells next door provide it.
			if (along == 0 || along == length - 1) return Tile.WALL;
			if (across == 0) return new Tile(Kind.LOW_PIPE, alongX ? SOUTH : EAST, null);
			if (across == CELL - 1) return new Tile(Kind.LOW_PIPE, alongX ? NORTH : WEST, null);
			return Tile.ROOM;
		}
		if (u == 0 || v == 0 || u == width - 1 || v == depth - 1) return Tile.WALL;
		switch (room.kind()) {
			case PIPE_HALL -> {
				// Four columns, two blocks square.
				if ((u == 4 || u == 5 || u == 9 || u == 10) && (v == 4 || v == 5 || v == 9 || v == 10)) {
					return new Tile(Kind.PILLAR, 0, null);
				}
			}
			case BOILER_LOOP -> {
				if (u >= 4 && u <= 10 && v >= 4 && v <= 10) {
					if (u == 4) return new Tile(Kind.BOILER, WEST, null);
					if (u == 10) return new Tile(Kind.BOILER, EAST, null);
					if (v == 4) return new Tile(Kind.BOILER, NORTH, null);
					if (v == 10) return new Tile(Kind.BOILER, SOUTH, null);
					return Tile.WALL;
				}
			}
			case TWIN_RUN -> {
				if ((across == 4 || across == 5) && along >= 4 && along <= length - 5) {
					return new Tile(Kind.RAILING, alongX ? (across == 4 ? NORTH : SOUTH) : (across == 4 ? WEST : EAST), null);
				}
			}
			case SUMP -> {
				if (u >= 3 && u <= 11 && v >= 3 && v <= 11) {
					if (u > 3 && u < 11 && v > 3 && v < 11) return new Tile(Kind.PIT, 0, null);
					// The head of the stairs, on two sides.
					if (v != 7 || u != 3 && u != 11) return new Tile(Kind.RIM, 0, null);
				}
			}
			case CATWALK_HALL -> {
				if (u == 1 && v == 2 || u == 2 && v == 13) return new Tile(Kind.LADDER, 0, null);
			}
			default -> {
			}
		}
		return Tile.ROOM;
	}

	/** In a shaft's cell, how far a column is from the way in: 1 to 3 inside the walls. */
	private static int shaftDepth(Level2Plan plan, int cell, int ox, int oz) {
		return switch (Integer.numberOfTrailingZeros(plan.open[cell])) {
			case NORTH -> oz;
			case SOUTH -> CELL - 1 - oz;
			case WEST -> ox;
			default -> CELL - 1 - ox;
		};
	}

	private static int shaftAcross(Level2Plan plan, int cell, int ox, int oz) {
		int way = Integer.numberOfTrailingZeros(plan.open[cell]);
		return way == NORTH || way == SOUTH ? ox : oz;
	}

	/** Heights of the places off the tunnel floor (the floor block itself is at 32). */
	static final int CATWALK_CEILING = 44, DECK_Y = 36, PIT_Y = 29, CRAWL_Y = 26, SHAFT_Y = 20;
	private static final int FLOOR = Level2ChunkGenerator.FLOOR_Y, HEIGHT = Level2ChunkGenerator.HEIGHT;

	/** STAIR: data is the side it climbs to. LADDER and CABINET: data is the way they face. BARS: the sides they join. */
	enum PartKind {
		AIR, FLOOR, WALL, CEILING, STAIR, LADDER, WET_LADDER, WATER, SLAB_WATER, BARS, DECK, RISER, CABINET, PANEL, LAMP, DARK, PIPE, BULB, FIXTURE
	}

	record Part(PartKind kind, int data) {
		/** Whether a body can be in this block. */
		boolean open() {
			return switch (kind) {
				case AIR, LADDER, WET_LADDER, WATER, LAMP, BULB -> true;
				default -> false;
			};
		}
	}

	/**
	 * Where a column differs from an ordinary tunnel or room column because something goes down or up there: by y,
	 * with null for "as usual". Null for most columns. The generator and the there-and-back test both read it.
	 */
	static Part[] parts(long seed, int x, int z) {
		int lx = Math.floorMod(x, SIZE), lz = Math.floorMod(z, SIZE);
		Level2Plan plan = plan(seed, x, z);
		int cell = Level2Plan.cell(lx / CELL, lz / CELL);
		int room = plan.roomOf[cell];
		if (room >= 0) {
			Room r = plan.rooms.get(room);
			return switch (r.kind()) {
				case SUMP -> sumpParts(seed, x, z, lx - r.x0(), lz - r.z0());
				case CATWALK_HALL -> catwalkParts(lx - r.x0(), lz - r.z0());
				case BOILER_SHAFT -> Level2Boiler.parts(lx - r.x0(), lz - r.z0(), plan.doorways.contains(lz * SIZE + lx));
				default -> Level2PoiPlan.hollow(seed, x, z) ? hollowParts(lx - r.x0(), lz - r.z0()) : null;
			};
		}
		Part[] parts = null;
		if (plan.underCell >= 0) parts = crawlParts(seed, x, z, plan, lx, lz);
		if (parts == null && plan.shaftCell >= 0) parts = shaftParts(seed, x, z, plan, lx, lz);
		return parts;
	}

	private static void fill(Part[] parts, int from, int to, PartKind kind, int data) {
		Part part = new Part(kind, data);
		for (int y = from; y <= to; y++) parts[y] = part;
	}

	private static boolean rimBar(int u, int v) {
		return u >= 3 && u <= 11 && v >= 3 && v <= 11 && (u == 3 || u == 11 || v == 3 || v == 11) && !(v == 7 && (u == 3 || u == 11));
	}

	private static Part[] sumpParts(long seed, int x, int z, int u, int v) {
		if (u < 3 || u > 11 || v < 3 || v > 11) return null;
		Part[] parts = new Part[HEIGHT];
		if (u == 3 || u == 11 || v == 3 || v == 11) {
			// The pit's walls, and the railing on top of them except at the head of the stairs.
			fill(parts, PIT_Y, FLOOR - 1, PartKind.WALL, 0);
			if (rimBar(u, v)) {
				int joins = 0;
				for (int d = 0; d < 4; d++) {
					if (rimBar(u + Level2Plan.DX[d], v + Level2Plan.DZ[d])) joins |= 1 << d;
				}
				fill(parts, FLOOR + 1, FLOOR + 1, PartKind.BARS, joins);
			}
			return parts;
		}
		int step = u < 7 ? u - 4 : 10 - u;
		if (v == 7 && step >= 0 && step <= 2) {
			int y = FLOOR - step;
			fill(parts, y, y, PartKind.STAIR, u < 7 ? WEST : EAST);
			fill(parts, y + 1, FLOOR, PartKind.AIR, 0);
			return parts;
		}
		fill(parts, PIT_Y + 1, FLOOR, PartKind.AIR, 0);
		boolean pump = (u == 5 || u == 9) && (v == 5 || v == 9);
		fill(parts, PIT_Y, PIT_Y, !pump && Math.floorMod(hash(seed, x, z, PIT_WATER), 100) < 45 ? PartKind.SLAB_WATER : PartKind.FLOOR, 0);
		if (pump) {
			int facing = u == 5 ? EAST : WEST;
			fill(parts, PIT_Y + 1, PIT_Y + 1, PartKind.CABINET, facing);
			fill(parts, PIT_Y + 2, PIT_Y + 2, PartKind.PANEL, facing);
		}
		return parts;
	}

	/** The emptied warehouse: the catwalk hall's height, with one lamp let down over the middle and four in the corners. */
	private static Part[] hollowParts(int u, int v) {
		int last = 3 * CELL - 1;
		Part[] parts = new Part[HEIGHT];
		fill(parts, CATWALK_CEILING, CATWALK_CEILING, PartKind.CEILING, 0);
		if (u == 0 || v == 0 || u == last || v == last) {
			fill(parts, Level2ChunkGenerator.CEILING_Y, CATWALK_CEILING - 1, PartKind.WALL, 0);
			return parts;
		}
		fill(parts, Level2ChunkGenerator.TOP, CATWALK_CEILING - 1, PartKind.AIR, 0);
		if (hollowLamp(u, v)) {
			fill(parts, Level2ChunkGenerator.CEILING_Y, Level2ChunkGenerator.CEILING_Y, PartKind.LAMP, 0);
			// the cord it hangs by
			fill(parts, Level2ChunkGenerator.CEILING_Y + 1, CATWALK_CEILING - 1, PartKind.BARS, 0);
		}
		return parts;
	}

	private static boolean hollowLamp(int u, int v) {
		int mid = (3 * CELL - 1) / 2;
		return u == mid && v == mid || (u == 3 || u == 11) && (v == 1 || v == 13);
	}

	private static Part[] catwalkParts(int u, int v) {
		int last = 3 * CELL - 1;
		Part[] parts = new Part[HEIGHT];
		fill(parts, CATWALK_CEILING, CATWALK_CEILING, PartKind.CEILING, 0);
		if (u == 0 || v == 0 || u == last || v == last) {
			fill(parts, DECK_Y + 1, CATWALK_CEILING - 1, PartKind.WALL, 0);
			return parts;
		}
		fill(parts, DECK_Y, CATWALK_CEILING - 1, PartKind.AIR, 0);
		// Two decks, wall to wall, crossing in a corner clear of the doorways.
		boolean deck = u == 2 || u == 3 || v == 2 || v == 3;
		if (deck) fill(parts, DECK_Y, DECK_Y, PartKind.DECK, 0);
		if (u % CELL == 2 && v % CELL == 2) {
			// Under a deck the lamp hangs from the deck.
			int y = deck ? DECK_Y - 1 : CATWALK_CEILING - 1;
			fill(parts, y, y, PartKind.LAMP, 0);
		}
		// Each ladder bracketed to the wall behind it, two blocks past the deck: you climb above it and step back onto it.
		if (u == 1 && v == 2) fill(parts, FLOOR + 1, DECK_Y + 2, PartKind.LADDER, EAST);
		if (u == 2 && v == last - 1) fill(parts, FLOOR + 1, DECK_Y + 2, PartKind.LADDER, NORTH);
		return parts;
	}

	private static Part[] crawlParts(long seed, int x, int z, Level2Plan plan, int lx, int lz) {
		int along = plan.underAxis == 0 ? lx : lz, across = plan.underAxis == 0 ? lz : lx;
		int s = along - (plan.underAxis == 0 ? plan.underCell % N : plan.underCell / N) * CELL;
		int t = across - (plan.underAxis == 0 ? plan.underCell / N : plan.underCell % N) * CELL;
		int first = 2, end = (plan.underLength - 1) * CELL + 2;
		if (t < 1 || t > 3 || s < first - 1 || s > end + 1) return null;
		boolean passage = t == 2 && s >= first && s <= end;
		if (!passage && t != 2 && (s < first || s > end)) return null;
		Part[] parts = new Part[HEIGHT];
		if (!passage) {
			fill(parts, CRAWL_Y + 1, CRAWL_Y + 2, PartKind.WALL, 0);
			return parts;
		}
		fill(parts, CRAWL_Y, CRAWL_Y, PartKind.FLOOR, 0);
		if (s == first || s == end) {
			int onward = plan.underAxis == 0 ? EAST : SOUTH;
			fill(parts, CRAWL_Y + 1, FLOOR, PartKind.LADDER, s == first ? onward : Level2Plan.opposite(onward));
		} else {
			fill(parts, CRAWL_Y + 1, CRAWL_Y + 2, PartKind.AIR, 0);
		}
		return parts;
	}

	private static Part[] shaftParts(long seed, int x, int z, Level2Plan plan, int lx, int lz) {
		int cell = plan.shaftCell;
		int ox = lx - cell % N * CELL, oz = lz - cell / N * CELL;
		if (ox < 0 || oz < 0 || ox >= CELL || oz >= CELL) return null;
		int r = shaftDepth(plan, cell, ox, oz), across = shaftAcross(plan, cell, ox, oz);
		boolean inside = across >= 1 && across <= 3;
		Part[] parts = new Part[HEIGHT];
		if (r == 2 && inside) {
			// The mouth: nothing but water below it, whichever way you go over the edge.
			fill(parts, SHAFT_Y, SHAFT_Y, PartKind.FLOOR, 0);
			fill(parts, SHAFT_Y + 2, FLOOR, PartKind.AIR, 0);
			fill(parts, SHAFT_Y + 1, SHAFT_Y + 1, PartKind.WATER, 0);
			if (across == 2) {
				int away = Level2Plan.opposite(Integer.numberOfTrailingZeros(plan.open[cell]));
				fill(parts, SHAFT_Y + 1, FLOOR, PartKind.LADDER, away);
				fill(parts, SHAFT_Y + 1, SHAFT_Y + 1, PartKind.WET_LADDER, away);
			}
		} else if (r == 3 && inside) {
			// The back wall of the shaft is pipes, up into the tunnel; a ledge is let into them at the bottom.
			fill(parts, SHAFT_Y, SHAFT_Y, PartKind.FLOOR, 0);
			fill(parts, SHAFT_Y + 1, FLOOR + 2, PartKind.RISER, 0);
			if (across == 2) {
				fill(parts, SHAFT_Y + 1, SHAFT_Y + 1, PartKind.FLOOR, 0);
				fill(parts, SHAFT_Y + 2, SHAFT_Y + 3, PartKind.AIR, 0);
			}
		} else if (r >= 1 && r <= 4 && across >= 0 && across < CELL && !(r == 4 && !inside)) {
			fill(parts, SHAFT_Y + 1, FLOOR - 1, PartKind.WALL, 0);
		} else {
			return null;
		}
		return parts;
	}

	/** Occasional toolbox, cable reel, lumber stack, or scrap tucked into a bare dead-end corner. */
	private static Tile deadEndDebris(long seed, Level2Plan plan, int i, int j, int ox, int oz, int x, int z) {
		int cell = Level2Plan.cell(i, j);
		if (plan.openings(cell) != 1 || isOfficePatch(seed, x, z)) return null;
		for (int d = 0; d < 4; d++) {
			if (plan.feature(cell, d) != Feature.NONE) return null;
		}
		int openDir = Integer.numberOfTrailingZeros(plan.open[cell] & 0xF);
		int backX = openDir == WEST ? 3 : 1, backZ = openDir == NORTH ? 3 : 1;
		if (ox != backX || oz != backZ) return null;
		int roll = Math.floorMod(hash(seed, x, z, ROOM_PROPS), 100);
		if (roll < 16) return new Tile(Kind.TOOLBOX, 0, null);
		if (roll < 28) return new Tile(Kind.CABLE_REEL, 0, null);
		if (roll < 40) return new Tile(Kind.LUMBER_STACK, 0, null);
		if (roll < 52) return new Tile(Kind.SCRAP, 0, null);
		return null;
	}

	/** Two blocks in from a doorway stay clear, so nothing blocks the way in. */
	static boolean nearDoorway(Level2Plan plan, int lx, int lz) {
		for (int doorway : plan.doorways) {
			if (Math.abs(doorway % SIZE - lx) + Math.abs(doorway / SIZE - lz) <= 2) return true;
		}
		return false;
	}

	/** The finish of the tunnel walls around here, in patches of 4x4 cells. */
	static Finish finish(long seed, int x, int z) {
		if (isOfficePatch(seed, x, z)) return Finish.PAINTED;
		int px = Math.floorDiv(x, CELL * 4), pz = Math.floorDiv(z, CELL * 4);
		int roll = Math.floorMod(hash(seed, px, pz, WALLS), 100);
		Finish finish = roll < 52 ? Finish.CONCRETE : roll < 72 ? Finish.MUDDY_BRICK : roll < 84 ? Finish.PAINTED : Finish.BLACK_BRICK;
		if (finish == Finish.CONCRETE && Math.floorMod(hash(seed, x, z, WALLS), 100) < 22) return Finish.STAINED;
		return finish;
	}

	/** The light hanging over a column, if any: one in the middle of each tunnel cell and each lit room. */
	static Light light(long seed, int x, int z) {
		int lx = Math.floorMod(x, SIZE), lz = Math.floorMod(z, SIZE);
		Level2Plan plan = plan(seed, x, z);
		int room = plan.roomOf[Level2Plan.cell(lx / CELL, lz / CELL)];
		boolean brick = switch (finish(seed, x, z)) {
			case MUDDY_BRICK, BLACK_BRICK -> true;
			default -> false;
		};
		// The boiler's well hangs its own lamps (Level2Boiler), off the circuits.
		if (room >= 0 && plan.rooms.get(room).kind() == RoomKind.BOILER_SHAFT) return Light.NONE;
		if (room >= 0 && Level2PoiPlan.hollow(seed, x, z)) {
			// Only the middle is lit; the corners hold the emergency lamps.
			Room r = plan.rooms.get(room);
			int u = lx - r.x0(), v = lz - r.z0();
			if (!hollowLamp(u, v)) return Light.NONE;
			if (u != 7 || v != 7) return Light.VIOLET;
			if (Level2PoiPlan.deadBattery(seed, x, z) >= 0) return Light.DEAD;
			return brick ? Light.BULB : Light.WHITE;
		}
		if (room >= 0 && !plan.rooms.get(room).kind().hall()) {
			Room r = plan.rooms.get(room);
			int cx = (r.x0() + r.x1()) / 2, cz = (r.z0() + r.z1()) / 2;
			if (r.kind() == RoomKind.L_ROOM) {
				// The middle is wall: the lamp hangs at the bend, in the quarter across from the missing one.
				cx = Level2Plan.cutAway(r, 11, 3) || Level2Plan.cutAway(r, 11, 11) ? r.x0() + 3 : r.x1() - 3;
				cz = Level2Plan.cutAway(r, 3, 11) || Level2Plan.cutAway(r, 11, 11) ? r.z0() + 3 : r.z1() - 3;
			}
			if (r.kind().utility() && !r.lit() && Level2UtilityRooms.isVariant2EmergencyLightSpot(r, lx, lz)) {
				if (Level2PoiPlan.deadBattery(seed, x, z) >= 0) return brick ? Light.DEAD_BULB : Light.DEAD;
				return Light.VIOLET;
			}
			if (lx != cx || lz != cz || r.kind() == RoomKind.VOID) return Light.NONE;
			if (!r.lit()) {
				if (r.kind().renovated() && Level2PoiPlan.site(seed, x, z) == null && Level2PoiPlan.deadBattery(seed, x, z) < 0) {
					return Light.VIOLET;
				}
				return brick ? Light.DEAD_BULB : Light.DEAD;
			}
			if (Level2PoiPlan.deadBattery(seed, x, z) >= 0) return brick ? Light.DEAD_BULB : Light.DEAD;
			return brick ? Light.BULB : Light.WHITE;
		}
		// No lamp inside the great machine.
		if (lx % CELL != 2 || lz % CELL != 2) return Light.NONE;
		if (room >= 0) {
			Kind kind = tile(seed, x, z).kind();
			if (!kind.walkable() && kind != Kind.PIT) return Light.NONE;
		}
		// The battery that took the level down: its whole circuit is dead but for the violet lamp over it.
		int burnt = Level2PoiPlan.deadBattery(seed, x, z);
		if (burnt >= 0) {
			if (room < 0 && Level2Plan.cell(lx / CELL, lz / CELL) == burnt) return Light.VIOLET;
			return brick ? Light.DEAD_BULB : Light.DEAD;
		}
		int gi = Math.floorDiv(x, CELL), gj = Math.floorDiv(z, CELL);
		int ci = Math.floorDiv(gi, CIRCUIT), cj = Math.floorDiv(gj, CIRCUIT);
		int roll = Math.floorMod(hash(seed, ci, cj, LIGHTS), 100);
		boolean hot = hot(seed, x, z);
		if (roll < 30) {
			// A dead circuit; some have a violet emergency light in the middle.
			boolean middle = Math.floorMod(gi, CIRCUIT) == 1 && Math.floorMod(gj, CIRCUIT) == 1;
			if (middle && roll < 12) return Light.VIOLET;
			return brick ? Light.DEAD_BULB : Light.DEAD;
		}
		if (brick) return Light.BULB;
		return hot || roll >= 80 ? Light.WARM : Light.WHITE;
	}

	/** Which way a light hangs: along the tunnel (0 for X, 1 for Z); across X in junctions and rooms. */
	static int lightAxis(long seed, int x, int z) {
		Level2Plan plan = plan(seed, x, z);
		int cell = Level2Plan.cell(Math.floorMod(x, SIZE) / CELL, Math.floorMod(z, SIZE) / CELL);
		int room = plan.roomOf[cell];
		if (room >= 0) return plan.rooms.get(room).kind() == RoomKind.TRUNK && plan.rooms.get(room).w() == 1 ? 1 : 0;
		return plan.straightAxis(cell) == 1 ? 1 : 0;
	}

	/** The block box (min x, min z, max x, max z) of the lighting circuit a column belongs to. */
	static int[] circuit(int x, int z) {
		int ci = Math.floorDiv(Math.floorDiv(x, CELL), CIRCUIT), cj = Math.floorDiv(Math.floorDiv(z, CELL), CIRCUIT);
		int span = CELL * CIRCUIT;
		return new int[] {ci * span, cj * span, ci * span + span - 1, cj * span + span - 1};
	}

	static Ground ground(long seed, int x, int z) {
		if (isOfficePatch(seed, x, z)) return Ground.PLAIN;
		int roll = Math.floorMod(hash(seed, x, z, FLOORS), 100);
		return roll < 14 ? Ground.DEBRIS : roll < 19 ? Ground.DAMP : Ground.PLAIN;
	}

	/** The pipes along a run of tunnel: the same for 20 blocks or so, so a run looks like one installation. */
	static Palette palette(long seed, int x, int z, int axis) {
		int along = axis == 0 ? Math.floorDiv(x, CELL * 4) : Math.floorDiv(z, CELL * 4);
		int across = axis == 0 ? Math.floorDiv(z, CELL) : Math.floorDiv(x, CELL);
		return Math.floorMod(hash(seed, along, across, PALETTE), 100) < 66 ? Palette.INSULATED : Palette.GREEN;
	}

	/** 0..99, for picking which pipe a bank block shows at one height. */
	static int bankRoll(long seed, int x, int y, int z) {
		return Math.floorMod(hash(seed, x * 31 + y, z, BANK_PARTS), 100);
	}

	/** Whether a column is inside a hot zone (Office Area EL3A is always climate-controlled). */
	public static boolean hot(long seed, int x, int z) {
		if (roomKindAt(seed, x, z) == RoomKind.EL3A) return false;
		int rx = Math.floorDiv(x, SIZE), rz = Math.floorDiv(z, SIZE);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				Level2Plan plan = Level2Plan.of(seed, rx + dx, rz + dz);
				if (plan.hotX < 0) continue;
				int hx = (rx + dx) * SIZE + plan.hotX, hz = (rz + dz) * SIZE + plan.hotZ;
				if (Math.abs(x - hx) + Math.abs(z - hz) <= Level2Plan.HOT_RADIUS) return true;
			}
		}
		return false;
	}

	/** Whether a column is on the trail of blue pipe lights leading to the door to 811. */
	static boolean bladeTrail(long seed, int x, int z) {
		int gi = Math.floorDiv(x, CELL), gj = Math.floorDiv(z, CELL);
		int rx = Math.floorDiv(x, SIZE), rz = Math.floorDiv(z, SIZE);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				Level2Plan plan = Level2Plan.of(seed, rx + dx, rz + dz);
				if (plan.bladeCell < 0) continue;
				int bi = (rx + dx) * N + plan.bladeCell % N, bj = (rz + dz) * N + plan.bladeCell / N;
				if (Math.abs(gi - bi) + Math.abs(gj - bj) <= BLADE_TRAIL) return true;
			}
		}
		return false;
	}

	/** A wanderer's spray-painted mark on a tunnel wall: which door it points to, facing out from the wall, arrow right or left. */
	record Mark(Level2Exit exit, int facing, boolean right) {
	}

	/**
	 * The mark on the wall beside this column, at eye height, or null: in straight cells near a standard exit,
	 * on the wall without pipes, one block in from the cell's end (clear of any door in the middle of the wall).
	 */
	static Mark mark(long seed, int x, int z) {
		int lx = Math.floorMod(x, SIZE), lz = Math.floorMod(z, SIZE);
		int rx = Math.floorDiv(x, SIZE), rz = Math.floorDiv(z, SIZE);
		Level2Plan plan = Level2Plan.of(seed, rx, rz);
		int i = lx / CELL, j = lz / CELL, ox = lx % CELL, oz = lz % CELL;
		int cell = Level2Plan.cell(i, j);
		if (plan.roomOf[cell] >= 0 || plan.markTo[cell] < 0) return null;
		int axis = plan.straightAxis(cell);
		if (axis < 0) return null;
		int bank = bankSide(seed, plan, rx, rz, i, j);
		int wall = bank >= 0 ? Level2Plan.opposite(bank) : axis == 0 ? NORTH : WEST;
		int along = axis == 0 ? ox : oz, across = axis == 0 ? oz : ox;
		int beside = wall == NORTH || wall == WEST ? 1 : 3;
		if (along != 1 || across != beside) return null;
		boolean right = plan.markTo[cell] == ((wall + 1) & 3);
		return new Mark(plan.markFor[cell], Level2Plan.opposite(wall), right);
	}

	/** The middle of the nearest tunnel cell to (x, z), as {x, z}: somewhere to stand on arriving. */
	public static int[] landing(long seed, int x, int z) {
		int gi0 = Math.floorDiv(x, CELL), gj0 = Math.floorDiv(z, CELL);
		for (int ring = 0; ring < 40; ring++) {
			for (int gi = gi0 - ring; gi <= gi0 + ring; gi++) {
				for (int gj = gj0 - ring; gj <= gj0 + ring; gj++) {
					if (Math.max(Math.abs(gi - gi0), Math.abs(gj - gj0)) != ring) continue;
					int cx = gi * CELL + 2, cz = gj * CELL + 2;
					if (tile(seed, cx, cz).kind() == Kind.FLOOR && !hot(seed, cx, cz) && !cold(seed, cx, cz)
							&& !gas(seed, cx, cz) && floodedStage(seed, cx, cz) == 0 && profile(seed, cx, cz) == Profile.PLAIN) {
						return new int[] {cx, cz};
					}
				}
			}
		}
		return new int[] {gi0 * CELL + 2, gj0 * CELL + 2};
	}

	/** Office-style corridors: bare painted walls, plain floors, no industrial pipes or machinery. */
	static boolean isOfficePatch(long seed, int x, int z) {
		// Not by way of the plan: it asks this while it is being made.
		if (Level2Boiler.at(seed, Math.floorDiv(x, SIZE), Math.floorDiv(z, SIZE))) return false;
		int px = Math.floorDiv(x, CELL * 4), pz = Math.floorDiv(z, CELL * 4);
		return Math.floorMod(hash(seed, px, pz, OFFICE), 100) < 14;
	}

	/** Whether a column is inside an abnormally cold stretch. */
	public static boolean cold(long seed, int x, int z) {
		if (isSafeZone(seed, x, z)) return false;
		int rx = Math.floorDiv(x, SIZE), rz = Math.floorDiv(z, SIZE);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				Level2Plan plan = Level2Plan.of(seed, rx + dx, rz + dz);
				if (plan.coldX < 0) continue;
				int cx = (rx + dx) * SIZE + plan.coldX, cz = (rz + dz) * SIZE + plan.coldZ;
				if (Math.abs(x - cx) + Math.abs(z - cz) <= Level2Plan.COLD_RADIUS) return true;
			}
		}
		return false;
	}

	/** Whether a column is inside a burst-pipe gas leak zone. */
	public static boolean gas(long seed, int x, int z) {
		if (isSafeZone(seed, x, z)) return false;
		int rx = Math.floorDiv(x, SIZE), rz = Math.floorDiv(z, SIZE);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				Level2Plan plan = Level2Plan.of(seed, rx + dx, rz + dz);
				if (plan.gasX < 0) continue;
				int gx = (rx + dx) * SIZE + plan.gasX, gz = (rz + dz) * SIZE + plan.gasZ;
				if (Math.abs(x - gx) + Math.abs(z - gz) <= Level2Plan.GAS_RADIUS) return true;
			}
		}
		return false;
	}

	static RoomKind roomKindAt(long seed, int x, int z) {
		int lx = Math.floorMod(x, SIZE), lz = Math.floorMod(z, SIZE);
		Level2Plan plan = plan(seed, x, z);
		int room = plan.roomOf[Level2Plan.cell(lx / CELL, lz / CELL)];
		return room >= 0 ? plan.rooms.get(room).kind() : null;
	}

	static boolean isSafeZone(long seed, int x, int z) {
		return roomKindAt(seed, x, z) == RoomKind.EL3A;
	}

	/** Where nothing is spawned: the office, and the old terminus. */
	static boolean noSpawn(long seed, int x, int z) {
		if (isSafeZone(seed, x, z) || roomKindAt(seed, x, z) == RoomKind.BOILER_SHAFT) return true;
		Level2PoiPlan.Site site = Level2PoiPlan.site(seed, x, z);
		return site != null && site.poi() == Level2PoiPlan.Poi.TRAM_TERMINUS;
	}

	/** Straight tunnel cells in an EL3A region that form a run of >= 2 straight cells carry B.N.T.G. narrow-gauge rails. */
	static boolean isRailCell(Level2Plan plan, int i, int j) {
		if (!plan.hasEl3a) return false;
		int axis = plan.straightAxis(Level2Plan.cell(i, j));
		if (axis < 0) return false;
		int dx = axis == 0 ? 1 : 0, dz = axis == 1 ? 1 : 0;
		for (int step : new int[] {-1, 1}) {
			int ni = i + dx * step, nj = j + dz * step;
			if (ni >= 0 && nj >= 0 && ni < N && nj < N) {
				int nc = Level2Plan.cell(ni, nj);
				if (plan.roomOf[nc] < 0 && plan.straightAxis(nc) == axis) return true;
			}
		}
		return false;
	}

	/** Returns 0 (east-west) or 1 (north-south) if a rail track sits at (x, z), or -1. */
	static int railAxis(long seed, int x, int z) {
		int lx = Math.floorMod(x, SIZE), lz = Math.floorMod(z, SIZE);
		Level2Plan plan = plan(seed, x, z);
		int i = lx / CELL, j = lz / CELL;
		int cell = Level2Plan.cell(i, j);
		if (plan.roomOf[cell] >= 0 || !isRailCell(plan, i, j)) return -1;
		int axis = plan.straightAxis(cell);
		int ox = lx % CELL, oz = lz % CELL;
		if ((axis == 0 && oz == 2) || (axis == 1 && ox == 2)) return axis;
		return -1;
	}

	enum WallProp { BREAKER_BOX, PRESSURE_GAUGE, HAZARD_SIGN }
	record WallDetail(WallProp prop, int dir) {}
	enum CeilingProp { VENT, SNAPPED_CABLES }

	private static final int[] WALL_DX = {0, 1, 0, -1};
	private static final int[] WALL_DZ = {-1, 0, 1, 0};

	static WallDetail wallDetail(long seed, int x, int z) {
		if (roomKindAt(seed, x, z) != null || isOfficePatch(seed, x, z)) return null;
		int wallDir = -1;
		for (int d = 0; d < 4; d++) {
			int wx = x + WALL_DX[d], wz = z + WALL_DZ[d];
			if (tile(seed, wx, wz).kind() == Kind.WALL && !isNoclipWall(seed, wx, wz)) {
				wallDir = Level2Plan.opposite(d);
				break;
			}
		}
		if (wallDir < 0) return null;
		int r = Math.floorMod(hash(seed, x, z, 0x41D1), 100);
		if (hot(seed, x, z) || cold(seed, x, z) || gas(seed, x, z)) {
			if (r < 6) return new WallDetail(WallProp.HAZARD_SIGN, wallDir);
			if (r < 9) return new WallDetail(WallProp.PRESSURE_GAUGE, wallDir);
			return null;
		}
		if (r < 2) return new WallDetail(WallProp.BREAKER_BOX, wallDir);
		if (r < 4) return new WallDetail(WallProp.PRESSURE_GAUGE, wallDir);
		if (r < 6) return new WallDetail(WallProp.HAZARD_SIGN, wallDir);
		return null;
	}

	static boolean isDrainGrate(long seed, int x, int z) {
		if (roomKindAt(seed, x, z) != null || isOfficePatch(seed, x, z)) return false;
		if (ground(seed, x, z) != Ground.DAMP) return false;
		return Math.floorMod(hash(seed, x, z, 0x41D2), 100) < 10;
	}

	static int floorCableDuctAxis(long seed, int x, int z) {
		if (roomKindAt(seed, x, z) != null || isOfficePatch(seed, x, z) || railAxis(seed, x, z) >= 0) return -1;
		int lx = Math.floorMod(x, SIZE), lz = Math.floorMod(z, SIZE);
		Level2Plan plan = plan(seed, x, z);
		int i = lx / CELL, j = lz / CELL;
		int cell = Level2Plan.cell(i, j);
		int axis = plan.straightAxis(cell);
		if (axis < 0) return -1;
		int cellHash = Math.floorMod(hash(seed, Math.floorDiv(x, CELL), Math.floorDiv(z, CELL), 0x41D3), 100);
		if (cellHash >= 10) return -1;
		int side = (cellHash & 1) == 0 ? 1 : 3;
		int across = axis == 0 ? lz % CELL : lx % CELL;
		return across == side ? axis : -1;
	}

	static CeilingProp ceilingDetail(long seed, int x, int z) {
		if (roomKindAt(seed, x, z) != null || isOfficePatch(seed, x, z)) return null;
		int r = Math.floorMod(hash(seed, x, z, 0x41D4), 100);
		if (r < 3) return CeilingProp.VENT;
		int cableCutoff = (ground(seed, x, z) == Ground.DEBRIS || hot(seed, x, z) || gas(seed, x, z)) ? 8 : 6;
		return r < cableCutoff ? CeilingProp.SNAPPED_CABLES : null;
	}

	/** 0 = dry, 1 = puddled concrete floor, 2 = shallow ankle-deep water pool. */
	static int floodedStage(long seed, int x, int z) {
		if (roomKindAt(seed, x, z) != null || isOfficePatch(seed, x, z)
				|| hot(seed, x, z) || cold(seed, x, z) || railAxis(seed, x, z) >= 0) {
			return 0;
		}
		Level2Plan plan = plan(seed, x, z);
		int cell = Level2Plan.cell(Math.floorMod(x, SIZE) / CELL, Math.floorMod(z, SIZE) / CELL);
		if (plan.manhole(cell) || cell == plan.shaftCell) return 0;
		int px = Math.floorDiv(x, CELL * 2), pz = Math.floorDiv(z, CELL * 2);
		if (Math.floorMod(hash(seed, px, pz, 0x41D5), 100) >= 9) return 0;
		int ox = Math.floorMod(x, CELL), oz = Math.floorMod(z, CELL);
		boolean inner = ox >= 1 && ox <= 3 && oz >= 1 && oz <= 3;
		if (inner && (ox == 2 || oz == 2) && !isDrainGrate(seed, x, z)
				&& Math.floorMod(hash(seed, x, z, 0x41D6), 100) < 55) {
			return 2;
		}
		return 1;
	}

	/** 0 = none, 1 = bridge X, 2 = bridge Z, 3 = leaking X, 4 = leaking Z. */
	static int overheadPipe(long seed, int x, int z) {
		if (roomKindAt(seed, x, z) != null || isOfficePatch(seed, x, z)) return 0;
		int lx = Math.floorMod(x, SIZE), lz = Math.floorMod(z, SIZE);
		Level2Plan plan = plan(seed, x, z);
		int cell = Level2Plan.cell(lx / CELL, lz / CELL);
		int corridorAxis = plan.straightAxis(cell);
		if (corridorAxis < 0) return 0;
		Profile profile = profile(seed, x, z);
		if (profile == Profile.LOW_PIPES || profile == Profile.CHAMFER) return 0;
		int along = corridorAxis == 0 ? lx % CELL : lz % CELL;
		int across = corridorAxis == 0 ? lz % CELL : lx % CELL;
		if (floodedStage(seed, x, z) > 0 && (across == 1 || across == 3)) {
			int side = Math.floorMod(hash(seed, Math.floorDiv(x, CELL), Math.floorDiv(z, CELL), 0x41D8), 2) == 0 ? 1 : 3;
			if (across == side) return corridorAxis == 0 ? 3 : 4;
		}
		int cellRoll = Math.floorMod(hash(seed, Math.floorDiv(x, CELL), Math.floorDiv(z, CELL), 0x41D7), 100);
		int bridgeRate = gas(seed, x, z) ? 35 : 22;
		if (cellRoll < bridgeRate && along == 0 && across >= 1 && across <= 3) {
			int bridgeAxis = 1 - corridorAxis;
			boolean leaking = (cellRoll & 3) == 0 || floodedStage(seed, x, z) > 0;
			return (leaking ? 3 : 1) + bridgeAxis;
		}
		return 0;
	}

	/** Rare anomalous wall section that lets players walk/noclip into it toward Level 2.1, backed by solid wall. */
	static boolean isNoclipWall(long seed, int x, int z) {
		if (roomKindAt(seed, x, z) != null || isOfficePatch(seed, x, z)) return false;
		if (tile(seed, x, z).kind() != Kind.WALL) return false;
		boolean backed = false;
		for (int d = 0; d < 4; d++) {
			if (tile(seed, x + WALL_DX[d], z + WALL_DZ[d]).kind() == Kind.FLOOR
					&& tile(seed, x - WALL_DX[d], z - WALL_DZ[d]).kind() == Kind.WALL) {
				backed = true;
				break;
			}
		}
		return backed && noclipRoll(seed, x, z);
	}

	/** Each outpost turns its fittings its own way, so no two look stamped from one mould. A 2D data value: 0 south, 1 west, 2 north, 3 east. */
	static int roomTurn(long seed, int x, int z, Room room) {
		return hash(seed, Math.floorDiv(x, SIZE) * 64 + room.i(), Math.floorDiv(z, SIZE) * 64 + room.j(), 0x7A11) & 3;
	}

	/** The EL3A chest turns with its room, but never west: the crafting table stands right there and it would open into it. */
	static int chestTurn(long seed, int x, int z, Room room) {
		int turn = roomTurn(seed, x, z, room);
		return turn == 1 ? 3 : turn;
	}

	static int hash(long seed, int x, int z, int salt) {
		long h = mix(seed + salt);
		h = mix(h ^ x);
		return (int) mix(h ^ z);
	}

	// SplitMix64 finalizer
	private static long mix(long v) {
		v += 0x9E3779B97F4A7C15L;
		v = (v ^ (v >>> 30)) * 0xBF58476D1CE4E5B9L;
		v = (v ^ (v >>> 27)) * 0x94D049BB133111EBL;
		return v ^ (v >>> 31);
	}
}
