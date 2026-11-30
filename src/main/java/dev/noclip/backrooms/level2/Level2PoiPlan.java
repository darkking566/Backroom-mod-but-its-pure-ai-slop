package dev.noclip.backrooms.level2;

import static dev.noclip.backrooms.level2.Level2Plan.CELL;
import static dev.noclip.backrooms.level2.Level2Plan.EAST;
import static dev.noclip.backrooms.level2.Level2Plan.N;
import static dev.noclip.backrooms.level2.Level2Plan.NORTH;
import static dev.noclip.backrooms.level2.Level2Plan.SIZE;
import static dev.noclip.backrooms.level2.Level2Plan.SOUTH;
import static dev.noclip.backrooms.level2.Level2Plan.WEST;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;

/**
 * Where the points of interest of one region stand (docs/5-樓層/007-Level2-廢棄維修通道（興趣點）.md). A pure function of
 * seed and region, laid over a finished {@link Level2Plan}: it only takes places the structure left free, and draws
 * from its own random streams so adding one never moves a tunnel.
 */
final class Level2PoiPlan {
	private static final long SALT = 0x504F49L;
	private static final long UNCOMMON_SALT = 0x504F4932L;
	private static final long RARE_SALT = 0x504F4933L;
	private static final long VERY_RARE_SALT = 0x504F4934L;
	/** Chance in a hundred that a region has a rare one. */
	private static final int RARE_CHANCE = 35;
	private static final Map<Level2Plan.Key, Level2PoiPlan> CACHE = new ConcurrentHashMap<>();

	/**
	 * The back row of a dead end; a stretch cut out of a pipe bank; the bare wall across from one; a cut stretch with
	 * track laid beside it; the floor before the door of a void room; a room fitted out.
	 */
	enum Place { DEAD_END, NICHE, WALL, STRIP, DOORSTEP, ROOM }

	/** What stands (solid) or lies or hangs (not) at one height of a column; height 1 is on the floor. */
	enum Thing {
		SPACE(false, 1), TROLLEY(true, 1), LADDER(true, 1), TOOLBOX(true, 1), CHAIR(true, 1), PAPERS(true, 1), CRATE(true, 1),
		DRUM(true, 1), WIRING(false, 2),
		MAP(false, 2), MAP_FEATHER(false, 2), MAP_TOP(false, 3),
		COT(true, 1), SHELF(true, 1), CHEST(true, 1), NOTICE(false, 2),
		PILE(true, 1), RAIL(false, 1), SLEEPERS(false, 1),
		/** Crates piled to the lamps: the same thing at heights 1 to 3. */
		STACK(true, 1), NUMBERED_CRATE(true, 1), TABLE(true, 1), LIST(false, 2),
		DESK(true, 1), TERMINAL(false, 2), TERMINAL_LIT(false, 2), REEL(true, 1),
		/** An old desktop PC on a desk (the Wikidot page: "an abundance of large PC's"). */
		OLD_PC(false, 2),
		ROPE(false, 1), CHALK(false, 2),
		// rare
		LOCO_CAB(true, 1), LOCO_NOSE(true, 1), HOPPER(true, 1), SCRAP(true, 1), BIG_BATTERY(true, 1), MELTED(false, 1),
		BURST(true, 1), VALVE(true, 1), VALVE_CABINET(true, 1), MAT(false, 1), BOARD(false, 2), TIPPED_TABLE(true, 1),
		SCRATCHES(false, 2), LOOSE_BOARDS(false, 1), BARRICADE(true, 1), SATCHEL(true, 1), LANTERN_OUT(true, 1), WIRE(false, 1),
		ACID(false, 1),
		// very rare
		TRAM_CAB(true, 1), TRAM_NOSE(true, 1), TRAM_HOPPER(true, 1), CABLE_CART(true, 1), TIMETABLE(false, 2),
		ARMOR_RACK(true, 1), WORK_NOTES(false, 2), PALLET(false, 1), BIG_CRATE(true, 1);

		private final boolean solid;
		final int height;

		Thing(boolean solid, int height) {
			this.solid = solid;
			this.height = height;
		}

		/** Whether it takes the column (what hangs on a wall or lies flat leaves floor you can still walk on). */
		boolean solid() {
			return solid;
		}
	}

	/** For the places along one wall, the three things are the three columns. */
	enum Poi {
		PARTS_TROLLEY(Place.NICHE, Thing.SPACE, Thing.TROLLEY, Thing.SPACE),
		STRIPPED_WIRING(Place.WALL, Thing.SPACE, Thing.WIRING, Thing.SPACE),
		REPAIR_LADDER(Place.NICHE, Thing.LADDER, Thing.TOOLBOX, Thing.SPACE),
		FOLDING_REST(Place.DEAD_END, Thing.CHAIR, Thing.PAPERS, Thing.CHAIR),
		FLASHLIGHT_CRATE(Place.DEAD_END, Thing.SPACE, Thing.CRATE, Thing.SPACE),
		LIQUID_DRUMS(Place.NICHE, Thing.DRUM, Thing.DRUM, Thing.DRUM),
		// uncommon from here on
		JERRY_MAP(Place.WALL, Thing.MAP, Thing.MAP, Thing.MAP_FEATHER),
		MEG_SUBBASE(Place.ROOM),
		RAIL_PREP(Place.STRIP, Thing.PILE, Thing.SPACE, Thing.SPACE),
		PACKING_ROOM(Place.ROOM),
		PC_NOOK(Place.ROOM),
		VOID_ROPE(Place.DOORSTEP, Thing.CHALK, Thing.ROPE, Thing.SPACE),
		// rare from here on
		DERAILED_TRAIN(Place.ROOM),
		DEAD_BATTERY(Place.DEAD_END, Thing.MELTED, Thing.BIG_BATTERY, Thing.MELTED),
		BURST_MAIN(Place.NICHE, Thing.BURST, Thing.VALVE, Thing.VALVE_CABINET),
		STRAGGLERS_HALL(Place.ROOM),
		SURVIVORS_BARRICADE(Place.ROOM),
		// very rare from here on
		TRAM_TERMINUS(Place.ROOM),
		MACCHINA_HOME(Place.ROOM),
		HOLLOW_WAREHOUSE(Place.ROOM);

		final Place place;
		private final Thing[] things;

		Poi(Place place, Thing... things) {
			this.place = place;
			this.things = things;
		}

		boolean common() {
			return ordinal() < JERRY_MAP.ordinal();
		}

		boolean rare() {
			return ordinal() >= DERAILED_TRAIN.ordinal() && !veryRare();
		}

		boolean veryRare() {
			return ordinal() >= TRAM_TERMINUS.ordinal();
		}

		/**
		 * Chance in a hundred that a region tries for this very rare one. The two that need a three by three room find one
		 * in well under half the regions, so they try more often.
		 */
		private int chance() {
			return this == MACCHINA_HOME ? 11 : 15;
		}

		/** Laid out over the whole floor of a three by three room, not only round its walls. */
		boolean wide() {
			return this == TRAM_TERMINUS || this == HOLLOW_WAREHOUSE;
		}
	}

	/**
	 * side is the wall the things stand against (for a room, unused; cell is then its first cell). pick is the crate
	 * number the packing room's shipping list names.
	 */
	record Site(Poi poi, int cell, int side, int pick) {
	}

	/**
	 * facing is away from the wall, towards where you stand. above is a second thing higher in the same column, or null.
	 * variant tells like things apart: which computer, which crate number.
	 */
	record Spot(Poi poi, Thing thing, int facing, @Nullable Thing above, int variant) {
		/** What is at this height of the column (1 to 3), or null. */
		@Nullable Thing at(int h) {
			if (thing != Thing.SPACE && (h == thing.height || thing == Thing.STACK && h >= 1 && h <= 3)) return thing;
			return above != null && h == above.height ? above : null;
		}
	}

	/**
	 * One entry of a room's furniture, going round the walls; GAP leaves one. front is something on the floor one step in
	 * from the wall, before it.
	 */
	private record Piece(Thing thing, @Nullable Thing above, int variant, @Nullable Thing front) {
		Piece(Thing thing, @Nullable Thing above, int variant) {
			this(thing, above, variant, null);
		}

		static Piece of(Thing thing) {
			return new Piece(thing, null, 0);
		}
	}

	private static final Piece GAP = new Piece(Thing.SPACE, null, 0);

	private final Site[] byCell = new Site[N * N];
	private final Map<Integer, Spot> spots = new HashMap<>();
	final List<Site> sites = new ArrayList<>();

	private Level2PoiPlan(long seed, int rx, int rz) {
		Level2Plan plan = Level2Plan.of(seed, rx, rz);
		// The boiler's region has the boiler and nothing else.
		if (Level2Boiler.at(seed, rx, rz)) return;
		SplittableRandom random = new SplittableRandom(seed ^ rx * 0x9E3779B97F4A7C15L ^ rz * 0xC2B2AE3D27D4EB4FL ^ SALT);
		int want = 2 + random.nextInt(2);
		List<Poi> types = new ArrayList<>(Arrays.stream(Poi.values()).filter(Poi::common).toList());
		while (!types.isEmpty() && sites.size() < want) {
			place(seed, plan, rx, rz, types.remove(random.nextInt(types.size())), random);
		}
		// The very rare ones first of all the rooms: each has its own roll.
		SplittableRandom fourth = new SplittableRandom(seed ^ rx * 0x9E3779B97F4A7C15L ^ rz * 0xC2B2AE3D27D4EB4FL ^ VERY_RARE_SALT);
		List<Poi> finds = new ArrayList<>(Arrays.stream(Poi.values()).filter(Poi::veryRare).toList());
		while (!finds.isEmpty()) {
			Poi poi = finds.remove(fourth.nextInt(finds.size()));
			if (fourth.nextInt(100) < poi.chance() && place(seed, plan, rx, rz, poi, fourth)) break;
		}
		// Now and then a rare one, before the uncommon so that a rare room is not always taken already.
		SplittableRandom third = new SplittableRandom(seed ^ rx * 0x9E3779B97F4A7C15L ^ rz * 0xC2B2AE3D27D4EB4FL ^ RARE_SALT);
		if (third.nextInt(100) < RARE_CHANCE) {
			List<Poi> rare = new ArrayList<>(Arrays.stream(Poi.values()).filter(Poi::rare).toList());
			while (!rare.isEmpty()) {
				if (place(seed, plan, rx, rz, rare.remove(third.nextInt(rare.size())), third)) break;
			}
		}
		// About one uncommon one, from a stream of its own so the common ones stay where they are.
		SplittableRandom second = new SplittableRandom(seed ^ rx * 0x9E3779B97F4A7C15L ^ rz * 0xC2B2AE3D27D4EB4FL ^ UNCOMMON_SALT);
		List<Poi> uncommon = new ArrayList<>(Arrays.stream(Poi.values()).filter(poi -> !poi.common() && !poi.rare() && !poi.veryRare()).toList());
		while (!uncommon.isEmpty()) {
			if (place(seed, plan, rx, rz, uncommon.remove(second.nextInt(uncommon.size())), second)) break;
		}
	}

	private boolean place(long seed, Level2Plan plan, int rx, int rz, Poi poi, SplittableRandom random) {
		if (poi.place == Place.ROOM) return furnish(seed, plan, rx, rz, poi, random);
		List<Site> candidates = new ArrayList<>();
		for (int cell = 0; cell < N * N; cell++) {
			if (byCell[cell] != null) continue;
			int side = poi.place == Place.DOORSTEP ? voidDoor(seed, plan, rx, rz, cell) : side(seed, plan, rx, rz, cell, poi.place);
			if (side >= 0) candidates.add(new Site(poi, cell, side, 0));
		}
		if (candidates.isEmpty()) return false;
		Site site = candidates.get(random.nextInt(candidates.size()));
		byCell[site.cell()] = site;
		sites.add(site);
		int i = site.cell() % N, j = site.cell() / N, side = site.side();
		boolean alongX = side == NORTH || side == SOUTH;
		for (int ox = 1; ox <= 3; ox++) {
			for (int oz = 1; oz <= 3; oz++) {
				int along = alongX ? ox : oz;
				int out = side == NORTH ? oz - 1 : side == SOUTH ? 3 - oz : side == WEST ? ox - 1 : 3 - ox;
				Thing thing;
				if (out == 0) thing = poi.things[along - 1];
				// The track lies in the row beside the cut stretch: two lengths of rail, then sleepers still bare.
				else if (out == 1 && poi.place == Place.STRIP) thing = along == 3 ? Thing.SLEEPERS : Thing.RAIL;
				else continue;
				Thing above = poi == Poi.JERRY_MAP ? Thing.MAP_TOP : null;
				spots.put((j * CELL + oz) * SIZE + i * CELL + ox, new Spot(poi, thing, Level2Plan.opposite(side), above, along - 1));
			}
		}
		return true;
	}

	/** The cell checks every corridor POI shares: nothing under or through its floor, not flooded. */
	private static boolean dry(long seed, Level2Plan plan, int rx, int rz, int cell) {
		if (plan.manhole(cell) || cell == plan.shaftCell) return false;
		for (int k = 0; k < plan.underLength && plan.underCell >= 0; k++) {
			if (cell == plan.underCell + k * (plan.underAxis == 0 ? 1 : N)) return false;
		}
		return Level2Layout.floodedStage(seed, rx * SIZE + cell % N * CELL + 2, rz * SIZE + cell / N * CELL + 2) == 0;
	}

	/** The wall of this cell the POI would stand against, or -1 if it cannot go here. */
	private static int side(long seed, Level2Plan plan, int rx, int rz, int cell, Place place) {
		int i = cell % N, j = cell / N;
		// quiet: no door, window or exit, no red mark, rail or office; calm: no room, hot, cold or gas, not by the edge.
		if (!plan.quiet(seed, rx, rz, cell) || !plan.calm(cell) || !dry(seed, plan, rx, rz, cell)) return -1;
		if (place == Place.DEAD_END) {
			return plan.openings(cell) == 1 ? Level2Plan.opposite(Integer.numberOfTrailingZeros(plan.open[cell] & 0xF)) : -1;
		}
		if (plan.straightAxis(cell) < 0 || Level2Layout.profile(seed, plan, rx, rz, i, j) != Level2Layout.Profile.PLAIN) return -1;
		int bank = Level2Layout.bankSide(seed, plan, rx, rz, i, j);
		if (bank < 0) return -1;
		return place == Place.WALL ? Level2Plan.opposite(bank) : bank;
	}

	/** The side of this tunnel cell that has a door into a void room, or -1. */
	private static int voidDoor(long seed, Level2Plan plan, int rx, int rz, int cell) {
		int i = cell % N, j = cell / N;
		if (plan.roomOf[cell] >= 0 || plan.markTo[cell] >= 0 || Level2Layout.isRailCell(plan, i, j) || !dry(seed, plan, rx, rz, cell)) {
			return -1;
		}
		if (Level2Layout.profile(seed, plan, rx, rz, i, j) != Level2Layout.Profile.PLAIN) return -1;
		int x = i * CELL + 2, z = j * CELL + 2;
		if (inZone(plan, x, z)) return -1;
		int door = -1;
		for (int d = 0; d < 4; d++) {
			Level2Plan.Feature feature = plan.feature(cell, d);
			if (feature == Level2Plan.Feature.EXIT || feature == Level2Plan.Feature.WINDOW) return -1;
			if (feature == Level2Plan.Feature.NONE) continue;
			int a = i + Level2Plan.DX[d], b = j + Level2Plan.DZ[d];
			if (a < 0 || b < 0 || a >= N || b >= N) continue;
			int room = plan.roomOf[Level2Plan.cell(a, b)];
			if (room >= 0 && plan.rooms.get(room).kind() == Level2Plan.RoomKind.VOID) door = d;
		}
		if (door < 0 || Level2Layout.bankSide(seed, plan, rx, rz, i, j) == door) return -1;
		// None of the three columns, nor the floor in front of them, may be a corner walled off in a bend.
		for (int along = 1; along <= 3; along++) {
			for (int out = 0; out <= 1; out++) {
				int ox = door == WEST ? 1 + out : door == EAST ? 3 - out : along, oz = door == NORTH ? 1 + out : door == SOUTH ? 3 - out : along;
				if (Level2Layout.outerCorner(plan.open[cell], ox, oz)) return -1;
			}
		}
		return door;
	}

	private static boolean inZone(Level2Plan plan, int x, int z) {
		return Level2Plan.within(x, z, plan.hotX, plan.hotZ, Level2Plan.HOT_RADIUS)
				|| Level2Plan.within(x, z, plan.coldX, plan.coldZ, Level2Plan.COLD_RADIUS)
				|| Level2Plan.within(x, z, plan.gasX, plan.gasZ, Level2Plan.GAS_RADIUS);
	}

	/** Fits out one bare, storage or machine room that has a door that opens. */
	private boolean furnish(long seed, Level2Plan plan, int rx, int rz, Poi poi, SplittableRandom random) {
		// At most one room of a region is fitted out.
		if (sites.stream().anyMatch(site -> site.poi().place == Place.ROOM)) return false;
		List<Level2Plan.Room> candidates = new ArrayList<>();
		for (Level2Plan.Room room : plan.rooms) {
			switch (room.kind()) {
				case EMPTY, STORAGE, MACHINES -> {
					// The train wants one of the three-cell rooms.
					if (!inZone(plan, (room.x0() + room.x1()) / 2, (room.z0() + room.z1()) / 2) && opens(plan, room)
							&& (poi != Poi.DERAILED_TRAIN || Math.max(room.w(), room.h()) == 3)
							&& (!poi.wide() || room.w() == 3 && room.h() == 3)) {
						candidates.add(room);
					}
				}
				default -> {
				}
			}
		}
		if (candidates.isEmpty()) return false;
		Level2Plan.Room room = candidates.get(random.nextInt(candidates.size()));
		int pick = random.nextInt(3);
		if (poi.wide()) {
			layOut(plan, room, poi);
			claim(poi, room, pick);
			return true;
		}
		// The columns against the walls, clockwise, doorways left out: {x, z, facing into the room}. Each wall starts one
		// column late, so a corner is never shut in between two pieces.
		List<int[]> slots = new ArrayList<>();
		for (int x = room.x0() + 3; x <= room.x1() - 2; x++) slots.add(new int[] {x, room.z0() + 1, SOUTH});
		for (int z = room.z0() + 3; z <= room.z1() - 2; z++) slots.add(new int[] {room.x1() - 1, z, WEST});
		for (int x = room.x1() - 3; x >= room.x0() + 2; x--) slots.add(new int[] {x, room.z1() - 1, NORTH});
		for (int z = room.z1() - 3; z >= room.z0() + 2; z--) slots.add(new int[] {room.x0() + 1, z, EAST});
		slots.removeIf(slot -> Level2Layout.nearDoorway(plan, slot[0], slot[1]));
		Piece[] pieces = pieces(poi, pick);
		if (slots.size() < pieces.length) return false;
		// The first few pieces of a train or a barricade have to stand side by side along one wall.
		int run = poi == Poi.DERAILED_TRAIN || poi == Poi.SURVIVORS_BARRICADE ? 3 : 1;
		List<Integer> starts = new ArrayList<>();
		for (int s = 0; s < slots.size(); s++) {
			if (fits(plan, room, slots, s, pieces, run)) starts.add(s);
		}
		if (starts.isEmpty()) return false;
		int start = starts.get(random.nextInt(starts.size()));
		for (int n = 0; n < pieces.length; n++) {
			Piece piece = pieces[n];
			if (piece == GAP) continue;
			int[] slot = slots.get((start + n) % slots.size());
			spots.put(slot[1] * SIZE + slot[0], new Spot(poi, piece.thing(), slot[2], piece.above(), piece.variant()));
			if (piece.front() != null) {
				spots.put((slot[1] + Level2Plan.DZ[slot[2]]) * SIZE + slot[0] + Level2Plan.DX[slot[2]],
						new Spot(poi, piece.front(), slot[2], null, piece.variant()));
			}
		}
		claim(poi, room, pick);
		return true;
	}

	private void claim(Poi poi, Level2Plan.Room room, int pick) {
		Site site = new Site(poi, Level2Plan.cell(room.i(), room.j()), NORTH, pick);
		sites.add(site);
		for (int i = room.i(); i < room.i() + room.w(); i++) {
			for (int j = room.j(); j < room.j() + room.h(); j++) byCell[Level2Plan.cell(i, j)] = site;
		}
	}

	/**
	 * The two big ones, laid out by where things are in the 15 by 15 room (u east, v south, 0 and 14 the walls). What
	 * stands out in the middle is clear of the doorways by its place; what is by a wall is dropped if a door is there.
	 */
	private void layOut(Level2Plan plan, Level2Plan.Room room, Poi poi) {
		if (poi == Poi.TRAM_TERMINUS) {
			// Three tracks across, a car or two left on each.
			for (int v = 4; v <= 10; v += 3) {
				for (int u = 3; u <= 11; u++) put(plan, room, poi, u, v, Thing.RAIL, null, SOUTH);
			}
			put(plan, room, poi, 4, 4, Thing.TRAM_CAB, null, SOUTH);
			put(plan, room, poi, 5, 4, Thing.TRAM_NOSE, null, SOUTH);
			put(plan, room, poi, 9, 10, Thing.TRAM_CAB, null, SOUTH);
			put(plan, room, poi, 10, 10, Thing.TRAM_NOSE, null, SOUTH);
			put(plan, room, poi, 9, 4, Thing.TRAM_HOPPER, null, SOUTH);
			put(plan, room, poi, 6, 7, Thing.CABLE_CART, null, SOUTH);
			// The timetable by the north wall, in whichever place has no door beside it.
			for (int u : new int[] {7, 4, 10, 3, 11}) {
				if (put(plan, room, poi, u, 1, Thing.SPACE, Thing.TIMETABLE, SOUTH)) break;
			}
			put(plan, room, poi, 1, 4, Thing.REEL, null, EAST);
			put(plan, room, poi, 13, 10, Thing.SCRAP, null, WEST);
		} else {
			put(plan, room, poi, 7, 7, Thing.BIG_CRATE, null, SOUTH);
			for (int v = 3; v <= 11; v += 8) {
				for (int u = 3; u <= 11; u++) {
					if (u != 7 && u != 6 && u != 8) put(plan, room, poi, u, v, Thing.SHELF, null, SOUTH);
				}
			}
			for (int u = 3; u <= 11; u += 2) put(plan, room, poi, u, u % 4 == 3 ? 6 : 9, Thing.PALLET, null, SOUTH);
		}
	}

	private boolean put(Level2Plan plan, Level2Plan.Room room, Poi poi, int u, int v, Thing thing, @Nullable Thing above, int facing) {
		int x = room.x0() + u, z = room.z0() + v;
		if (Level2Layout.nearDoorway(plan, x, z)) return false;
		spots.put(z * SIZE + x, new Spot(poi, thing, facing, above, 0));
		return true;
	}

	/** Whether some door into the room is not locked. */
	private static boolean opens(Level2Plan plan, Level2Plan.Room room) {
		for (int cell = 0; cell < N * N; cell++) {
			for (int d = 0; d < 4; d++) {
				if (plan.feature(cell, d) != Level2Plan.Feature.DOOR) continue;
				int a = cell % N + Level2Plan.DX[d] - room.i(), b = cell / N + Level2Plan.DZ[d] - room.j();
				if (a >= 0 && b >= 0 && a < room.w() && b < room.h()) return true;
			}
		}
		return false;
	}

	/** Whether the pieces can start at this slot: the first run in a straight line, and room for what stands in front. */
	private static boolean fits(Level2Plan plan, Level2Plan.Room room, List<int[]> slots, int start, Piece[] pieces, int run) {
		int[] first = slots.get(start);
		// Along a wall, clockwise.
		int along = (first[2] + 3) & 3;
		for (int n = 0; n < pieces.length; n++) {
			int[] slot = slots.get((start + n) % slots.size());
			if (n < run && (slot[2] != first[2] || slot[0] != first[0] + Level2Plan.DX[along] * n
					|| slot[1] != first[1] + Level2Plan.DZ[along] * n)) {
				return false;
			}
			if (pieces[n].front() == null) continue;
			int x = slot[0] + Level2Plan.DX[slot[2]], z = slot[1] + Level2Plan.DZ[slot[2]];
			if (Level2Layout.nearDoorway(plan, x, z) || x == (room.x0() + room.x1()) / 2 && z == (room.z0() + room.z1()) / 2) return false;
		}
		return true;
	}

	private static Piece[] pieces(Poi poi, int pick) {
		Piece cot = new Piece(Thing.COT, null, 0), shelf = new Piece(Thing.SHELF, null, 0), stack = new Piece(Thing.STACK, null, 0);
		return switch (poi) {
			case MEG_SUBBASE -> new Piece[] {cot, GAP, cot, GAP, cot, GAP, shelf, shelf, GAP, new Piece(Thing.CHEST, null, 0), GAP,
					new Piece(Thing.SPACE, Thing.NOTICE, 0)};
			case PACKING_ROOM -> new Piece[] {stack, stack, shelf, GAP, new Piece(Thing.NUMBERED_CRATE, null, 0), GAP,
					new Piece(Thing.NUMBERED_CRATE, null, 1), GAP, new Piece(Thing.NUMBERED_CRATE, null, 2), GAP,
					new Piece(Thing.TABLE, Thing.LIST, pick), stack};
			case PC_NOOK -> new Piece[] {new Piece(Thing.DESK, Thing.TERMINAL, 0), new Piece(Thing.DESK, Thing.TERMINAL_LIT, 1),
					new Piece(Thing.DESK, Thing.OLD_PC, 2), new Piece(Thing.REEL, null, 0), GAP, shelf};
			// Cab, nose and hopper off the track, then what spilled.
			case DERAILED_TRAIN -> new Piece[] {new Piece(Thing.LOCO_CAB, null, 0, Thing.RAIL), new Piece(Thing.LOCO_NOSE, null, 0, Thing.RAIL),
					new Piece(Thing.HOPPER, null, 0, Thing.RAIL), Piece.of(Thing.SCRAP), GAP, Piece.of(Thing.REEL), Piece.of(Thing.SCRAP)};
			case STRAGGLERS_HALL -> new Piece[] {Piece.of(Thing.MAT), Piece.of(Thing.MAT), GAP, new Piece(Thing.SPACE, Thing.BOARD, 0), GAP,
					Piece.of(Thing.TIPPED_TABLE), Piece.of(Thing.CHAIR), GAP, Piece.of(Thing.MAT), Piece.of(Thing.LOOSE_BOARDS), GAP,
					new Piece(Thing.SPACE, Thing.SCRATCHES, 0)};
			// The satchel is walled in: planks on both sides and one length in front.
			case SURVIVORS_BARRICADE -> new Piece[] {Piece.of(Thing.BARRICADE), new Piece(Thing.SATCHEL, null, 0, Thing.BARRICADE),
					Piece.of(Thing.BARRICADE), GAP, Piece.of(Thing.LANTERN_OUT), Piece.of(Thing.WIRE), GAP, Piece.of(Thing.ACID),
					Piece.of(Thing.WIRE)};
			case MACCHINA_HOME -> new Piece[] {Piece.of(Thing.COT), GAP, new Piece(Thing.TABLE, Thing.WORK_NOTES, 0), Piece.of(Thing.TOOLBOX),
					GAP, Piece.of(Thing.ARMOR_RACK), GAP, Piece.of(Thing.REEL), Piece.of(Thing.SCRAP)};
			default -> throw new IllegalStateException(poi + " is not a room");
		};
	}

	static Level2PoiPlan of(long seed, int rx, int rz) {
		if (CACHE.size() > 512) CACHE.clear();
		return CACHE.computeIfAbsent(new Level2Plan.Key(seed, rx, rz), key -> new Level2PoiPlan(seed, rx, rz));
	}

	/** Whether this column is in the room fitted out as the tall, empty warehouse. */
	static boolean hollow(long seed, int x, int z) {
		Site site = site(seed, x, z);
		return site != null && site.poi() == Poi.HOLLOW_WAREHOUSE;
	}

	/** The cell of the burnt-out battery on this column's lighting circuit, or -1. */
	static int deadBattery(long seed, int x, int z) {
		int[] box = Level2Layout.circuit(x, z);
		int baseX = Math.floorDiv(x, SIZE) * SIZE, baseZ = Math.floorDiv(z, SIZE) * SIZE;
		for (Site site : of(seed, Math.floorDiv(x, SIZE), Math.floorDiv(z, SIZE)).sites) {
			if (site.poi() != Poi.DEAD_BATTERY) continue;
			int bx = baseX + site.cell() % N * CELL + 2, bz = baseZ + site.cell() / N * CELL + 2;
			if (bx >= box[0] && bx <= box[2] && bz >= box[1] && bz <= box[3]) return site.cell();
		}
		return -1;
	}

	/** The POI whose cell (or room) this column is in, or null. */
	static @Nullable Site site(long seed, int x, int z) {
		return of(seed, Math.floorDiv(x, SIZE), Math.floorDiv(z, SIZE))
				.byCell[Level2Plan.cell(Math.floorMod(x, SIZE) / CELL, Math.floorMod(z, SIZE) / CELL)];
	}

	/** What a POI puts in this column, or null if it leaves the column alone. */
	static @Nullable Spot at(long seed, int x, int z) {
		return of(seed, Math.floorDiv(x, SIZE), Math.floorDiv(z, SIZE))
				.spots.get(Math.floorMod(z, SIZE) * SIZE + Math.floorMod(x, SIZE));
	}
}
