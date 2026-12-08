package dev.noclip.backrooms.level7;

import java.util.List;
import net.minecraft.core.Direction;
import dev.noclip.backrooms.level7.Level7Layout.Piece;
import dev.noclip.backrooms.level7.Level7Layout.Placed;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * B22 the Sunken Colossus (docs/5-樓層/014-Level7-深海恐懼症（超巨型沉船）.md): one nameless ocean liner in every 5 x 5
 * block of regions, sunk bow up at about 50 degrees through every band, from a bow standing 20 blocks out of the sea
 * ({@code y ~ 150}) down to its stern on the abyss floor ({@code y ~ 10}). Pure geometry here (region-local
 * coordinates); the generator draws it (Level7ChunkGenerator.ship).
 *
 * <p>The hull runs along an axis from the bow (16, 148) to the stern (132, 10) in x/y, 180 long; across it, {@code n}
 * is the distance from the axis towards the deck ({@code +12}) or keel ({@code -12}), and the beam is 34 (narrower at
 * the keel, pointed at the bow). Inside it is water below the sea and air above; rooms with level floors sit in it at
 * the 12 photo spots, three of them holding air (the banquet hall's dome, the engine room's top gallery, the captain's
 * cabin), each entered from below through a hole in its floor.
 */
public final class Level7Shipwreck {
	public static final int BOW_X = 16, BOW_Y = 148, STERN_X = 132, STERN_Y = 10, CZ = 80;
	public static final double LENGTH = Math.hypot(STERN_X - BOW_X, BOW_Y - STERN_Y);
	static final double DX = (STERN_X - BOW_X) / LENGTH, DY = (STERN_Y - BOW_Y) / LENGTH;
	/** Towards the deck. */
	static final double NX = -DY, NY = DX;
	static final double HALF_DEPTH = 12, BEAM = 17;
	/** Watertight bulkheads every this much along the hull, a door through the middle of each. */
	static final int BULKHEAD = 22;
	/** The gash (#09): along the hull's -z side, this stretch of the axis. */
	static final double GASH_FROM = 92, GASH_TO = 122;
	/** The boarding platform beside the bow, on the sea (#03's way in). */
	static final int BOARD_MIN_X = 27, BOARD_MAX_X = 33, BOARD_MIN_Z = 94, BOARD_MAX_Z = 100, BOARD_DOOR_X = 30;

	public enum Part { OUTSIDE, SHELL, INSIDE }

	/** A room with a level floor inside the hull (walls, floor and roof included); air above {@code waterline}. */
	public record Room(String scene, int minX, int minY, int minZ, int maxX, int maxY, int maxZ, int waterline, boolean hatch) {
		public boolean contains(int x, int y, int z) {
			return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
		}

		public boolean wall(int x, int y, int z) {
			return x == minX || x == maxX || y == minY || y == maxY || z == minZ || z == maxZ;
		}
	}

	/** A photo spot: bounding box plus the hero subject coordinate & tolerance radius players must actually aim at. */
	public record Zone(String id, int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
			double focusX, double focusY, double focusZ, double focusRadius) {
		public boolean contains(double x, double y, double z) {
			return x >= minX && x < maxX + 1 && y >= minY && y < maxY + 1 && z >= minZ && z < maxZ + 1;
		}

		boolean overlaps(Zone o) {
			return minX <= o.maxX && o.minX <= maxX && minY <= o.maxY && o.minY <= maxY && minZ <= o.maxZ && o.minZ <= maxZ;
		}

		/** Whether a sight ray from {@code localEye} along unit {@code dir} (length {@code reach}) frames this zone's subject. */
		public boolean aimedAt(Vec3 localEye, Vec3 dir, double reach) {
			Vec3 focus = new Vec3(focusX, focusY, focusZ);
			Vec3 toFocus = focus.subtract(localEye);
			double dist = toFocus.length();
			if (dist < 1.0E-4) return true;
			double t = toFocus.dot(dir);
			if (dist <= 2.5) return t >= -0.2;
			if (t < 0.5 || t > reach + focusRadius) return false;
			if (dir.dot(toFocus.scale(1.0 / dist)) < 0.50) return false;
			double clampedT = Math.clamp(t, 0.0, reach);
			return localEye.add(dir.scale(clampedT)).distanceTo(focus) <= focusRadius;
		}
	}

	public static final List<Room> ROOMS = List.of(
			new Room("l7_ship_03", 23, 128, 73, 36, 135, 87, 0, false),       // bridge, above the sea
			new Room("l7_ship_04", 34, 112, 69, 49, 124, 91, 117, true),      // banquet hall, its dome holding air
			new Room("l7_ship_05", 43, 104, 67, 60, 110, 72, 200, false),     // promenade under the lifeboat davits
			new Room("l7_ship_06", 53, 92, 76, 61, 106, 84, 200, false),      // the broken grand staircase's well
			new Room("l7_ship_07", 71, 67, 72, 83, 83, 88, 79, true),         // engine room, air in its top gallery
			new Room("l7_ship_08", 86, 56, 72, 96, 68, 88, 200, false),       // cargo hold
			new Room("l7_ship_11", 117, 15, 74, 129, 24, 86, 15, true));      // the captain's cabin, all air

	public static final List<Zone> ZONES = List.of(
			new Zone("l7_ship_01", 0, 136, 58, 24, 164, 102, 12.5, 146.0, 80.0, 14.0),
			new Zone("l7_ship_02", 25, 136, 58, 55, 176, 102, 38.0, 152.0, 80.0, 16.0),
			new Zone("l7_ship_03", 23, 128, 73, 36, 135, 87, 26.5, 130.5, 79.5, 5.5),
			new Zone("l7_ship_04", 34, 112, 69, 49, 124, 91, 42.0, 121.0, 80.0, 6.5),
			new Zone("l7_ship_05", 43, 104, 67, 60, 110, 72, 52.0, 107.0, 69.5, 6.5),
			new Zone("l7_ship_06", 53, 92, 76, 61, 106, 84, 57.0, 99.0, 80.0, 6.0),
			new Zone("l7_ship_07", 71, 67, 72, 83, 83, 88, 77.0, 74.0, 80.0, 7.0),
			new Zone("l7_ship_08", 86, 56, 72, 96, 68, 88, 90.5, 61.5, 79.5, 6.0),
			new Zone("l7_ship_09", 68, 50, 44, 100, 82, 63, 84.0, 64.0, 56.0, 13.0),
			new Zone("l7_ship_10", 136, 8, 62, 154, 40, 98, 146.0, 24.0, 80.0, 11.0),
			new Zone("l7_ship_11", 117, 15, 74, 129, 24, 86, 126.0, 17.5, 80.0, 5.5),
			new Zone("l7_ship_12", 96, 0, 62, 116, 16, 98, 106.0, 8.0, 80.0, 12.0));

	/** The propeller (#10): its hub, and how far its four blades reach. */
	static final int PROP_X = 146, PROP_Y = 24, PROP_R = 8;
	/** The drain valve (#08) on the engine room's aft wall, and the bulkhead door it floods open. */
	static final int VALVE_X = 82, VALVE_Y = 68, VALVE_Z = 80;

	private Level7Shipwreck() {
	}

	/** One wreck in each 5 x 5 block of regions, never the start region nor the Level 9 ring's. */
	public static boolean isShipwreckRegion(long seed, int rx, int rz) {
		if (rx == 0 && rz == 0 || Level7Layout.isRingRegion(rx, rz)) return false;
		int sx = Math.floorDiv(rx, 5), sz = Math.floorDiv(rz, 5);
		int pick = (int) Math.floorMod(Level7Layout.regionHash(seed ^ 0x5419L, sx, sz), 25L);
		int px = pick % 5, pz = pick / 5;
		if (sx * 5 + px == 0 && sz * 5 + pz == 0 || Level7Layout.isRingRegion(sx * 5 + px, sz * 5 + pz)) {
			px = (px + 2) % 5;
			pz = (pz + 1) % 5;
		}
		return Math.floorMod(rx, 5) == px && Math.floorMod(rz, 5) == pz;
	}

	/** The wreck region nearest the start (for /backrooms l7ship): {rx, rz}. */
	public static int[] nearest(long seed) {
		int[] best = null;
		for (int r = 1; r <= 10 && best == null; r++) {
			for (int rx = -r; rx <= r; rx++) {
				for (int rz = -r; rz <= r; rz++) {
					if (Math.max(Math.abs(rx), Math.abs(rz)) == r && isShipwreckRegion(seed, rx, rz)
							&& (best == null || Math.hypot(rx, rz) < Math.hypot(best[0], best[1]))) best = new int[] {rx, rz};
				}
			}
		}
		return best;
	}

	static double along(double lx, double y) {
		return (lx - BOW_X) * DX + (y - BOW_Y) * DY;
	}

	static double across(double lx, double y) {
		return (lx - BOW_X) * NX + (y - BOW_Y) * NY;
	}

	/** Half the beam at this point of the hull: narrow at the keel, pointed at the bow, drawn in at the stern. */
	static double halfBeam(double s, double n) {
		double w = BEAM;
		if (n < -4) w *= 1 - 0.55 * Math.pow((-4 - n) / 8, 2);
		if (s < 30) w *= Math.max(0.1, (s + 2) / 32);
		if (s > LENGTH - 12) w *= Math.max(0.3, 1 - (s - (LENGTH - 12)) / 14);
		return w;
	}

	public static Part part(int lx, int y, int lz) {
		double s = along(lx, y), n = across(lx, y);
		if (s < -2 || s > LENGTH + 2 || Math.abs(n) > HALF_DEPTH) return Part.OUTSIDE;
		double w = halfBeam(s, n), dz = Math.abs(lz - CZ);
		if (dz > w) return Part.OUTSIDE;
		// thick enough that the slanted, stepped plating never leaves a diagonal crack to see the sea through
		boolean skin = Math.abs(n) > HALF_DEPTH - 1.6 || dz > w - 1.8 || s < -1 || s > LENGTH + 1;
		if (skin) return gashed(s, n, lz) || boarding(lx, y, lz) ? Part.INSIDE : Part.SHELL;
		double b = Math.floorMod((int) Math.floor(s), BULKHEAD);
		if (b < 1 && s > 10 && s < LENGTH - 6) {
			boolean door = dz <= 1 && n >= -9 && n <= -5;
			return door ? Part.INSIDE : Part.SHELL;
		}
		return Part.INSIDE;
	}

	/** #09: the Thing's bite, a jagged 30-block tear down the -z side. */
	static boolean gashed(double s, double n, int lz) {
		if (lz >= CZ || s < GASH_FROM || s > GASH_TO) return false;
		double jag = 4 + 3 * Math.sin(s * 0.9) + 2 * Math.sin(s * 2.3 + 1);
		return n > -9 && n < -9 + 2 * jag;
	}

	/** The door in the bow's +z side at sea level, from the boarding platform. */
	static boolean boarding(int lx, int y, int lz) {
		return lz > CZ && lx >= BOARD_DOOR_X - 1 && lx <= BOARD_DOOR_X + 1 && y >= Level7Layout.SURFACE_Y + 1 && y <= Level7Layout.SURFACE_Y + 2;
	}

	public static @Nullable Room room(int lx, int y, int lz) {
		for (Room r : ROOMS) if (r.contains(lx, y, lz)) return r;
		return null;
	}

	public static @Nullable Zone zone(double lx, double y, double lz) {
		for (Zone z : ZONES) if (z.contains(lx, y, lz)) return z;
		return null;
	}

	/** Top of the deck (the shell at n = +12) over this column on the centre line, for what stands on it. */
	static int deckY(int lx) {
		// across(lx, y) = 12  =>  y = BOW_Y + (12 - (lx - BOW_X) * NX) / NY
		return (int) Math.floor(BOW_Y + (HALF_DEPTH - (lx - BOW_X) * NX) / NY);
	}

	/** Multi-cell props in the rooms (region-local); a sunken one in a dry room is drawn dry. */
	public static final List<Placed> ROOM_PIECES = List.of(
			// #03 bridge: the helm and the engine telegraph at the windows, chart table, consoles, the dry crate
			new Placed(Piece.HELM_WHEEL, 26, 129, 80, Direction.WEST),
			new Placed(Piece.ENGINE_TELEGRAPH, 25, 129, 78, Direction.WEST),
			new Placed(Piece.COFFEE_TABLE, 30, 129, 80, Direction.NORTH),
			new Placed(Piece.ELECTRICAL_BOX, 25, 129, 76, Direction.EAST),
			new Placed(Piece.ELECTRICAL_BOX, 25, 129, 83, Direction.EAST),
			new Placed(Piece.SHIP_CRATE, 34, 129, 75, Direction.WEST),
			// #04 the crystal chandelier, banquet tables and red velvet chairs under the air pocket
			new Placed(Piece.CRYSTAL_CHANDELIER, 41, 121, 79, Direction.NORTH),
			new Placed(Piece.BURIED_TABLE, 38, 113, 74, Direction.NORTH),
			new Placed(Piece.BURIED_TABLE, 38, 113, 85, Direction.NORTH),
			new Placed(Piece.BURIED_TABLE, 45, 113, 74, Direction.NORTH),
			new Placed(Piece.VELVET_CHAIR, 38, 113, 72, Direction.SOUTH),
			new Placed(Piece.VELVET_CHAIR, 39, 113, 73, Direction.SOUTH),
			new Placed(Piece.VELVET_CHAIR, 45, 113, 86, Direction.NORTH),
			new Placed(Piece.VELVET_CHAIR, 39, 113, 87, Direction.NORTH),
			new Placed(Piece.VELVET_CHAIR, 46, 113, 76, Direction.NORTH),
			// #05 the empty davits, and the one lifeboat still hanging between them
			new Placed(Piece.LIFEBOAT_DAVIT, 45, 105, 68, Direction.NORTH),
			new Placed(Piece.LIFEBOAT_DAVIT, 48, 105, 68, Direction.NORTH),
			new Placed(Piece.LIFEBOAT_DAVIT, 56, 105, 68, Direction.NORTH),
			new Placed(Piece.LIFEBOAT_DAVIT, 59, 105, 68, Direction.NORTH),
			new Placed(Piece.BROKEN_SKIFF, 51, 107, 69, Direction.NORTH),
			// #06 what fell down the stair well: two chairs and a crate in its corners
			new Placed(Piece.VELVET_CHAIR, 54, 93, 77, Direction.EAST),
			new Placed(Piece.VELVET_CHAIR, 60, 93, 83, Direction.WEST),
			new Placed(Piece.SHIP_CRATE, 54, 93, 83, Direction.EAST),
			// #07 the crate the drain valve uncovers, and the valve on the aft wall
			new Placed(Piece.SHIP_CRATE, 72, 68, 86, Direction.EAST),
			new Placed(Piece.DRAIN_VALVE, VALVE_X, VALVE_Y, VALVE_Z, Direction.WEST),
			// #08 the car hanging in the hold (x 89-91, z 79-80, y 61-62), its containers and crates
			new Placed(Piece.HOLD_CAR, 89, 61, 79, Direction.NORTH),
			new Placed(Piece.SHIPPING_CONTAINER, 92, 57, 74, Direction.NORTH),
			new Placed(Piece.SHIPPING_CONTAINER, 92, 59, 75, Direction.NORTH),
			new Placed(Piece.SHIPPING_CONTAINER, 92, 57, 85, Direction.NORTH),
			new Placed(Piece.SHIPPING_CONTAINER, 88, 57, 74, Direction.NORTH),
			new Placed(Piece.SHIPPING_CONTAINER, 88, 57, 85, Direction.NORTH),
			new Placed(Piece.SHIP_CRATE, 87, 57, 74, Direction.WEST),
			new Placed(Piece.SHIP_CRATE, 87, 57, 86, Direction.EAST),
			// #11 the captain's things
			new Placed(Piece.CAPTAIN_SAFE, 128, 16, 80, Direction.WEST),
			new Placed(Piece.COFFEE_TABLE, 123, 16, 80, Direction.NORTH),
			new Placed(Piece.VELVET_CHAIR, 124, 16, 78, Direction.SOUTH),
			new Placed(Piece.HOUSE_CHAIR, 125, 16, 82, Direction.WEST),
			new Placed(Piece.HOUSE_BOOKCASE, 122, 16, 85, Direction.NORTH));

	/** #07 the pipe runs along the engine room's side walls, under the top gallery. */
	public static final List<Placed> ENGINE_PIPES = java.util.stream.IntStream.rangeClosed(72, 79).boxed()
			.flatMap(x -> java.util.stream.Stream.of(new Placed(Piece.SHIP_PIPE, x, 77, 73, Direction.EAST),
					new Placed(Piece.SHIP_PIPE, x, 78, 73, Direction.EAST), new Placed(Piece.SHIP_PIPE, x, 77, 87, Direction.EAST)))
			.toList();

	/** #09: torn beams and a bone spike hanging out of the gash. */
	public static final List<Placed> GASH_PIECES = List.of(
			new Placed(Piece.TWISTED_I_BEAM, 80, 66, 60, Direction.NORTH),
			new Placed(Piece.TWISTED_I_BEAM, 86, 60, 59, Direction.NORTH),
			new Placed(Piece.FINNED_LEG, 83, 63, 61, Direction.NORTH));

	/** The engine room's grated decks; the drain valve empties the one under the first. */
	public static final int ENGINE_GRATE_Y = 73, ENGINE_TOP_GRATE_Y = 79;

	/** The boarding platform on the sea beside the bow. */
	public static boolean platform(int lx, int y, int lz) {
		return y == Level7Layout.SURFACE_Y && lx >= BOARD_MIN_X && lx <= BOARD_MAX_X && lz >= BOARD_MIN_Z && lz <= BOARD_MAX_Z;
	}

	/** The grating from the boarding door to the bridge's side door, over the water inside the bow. */
	public static boolean walkway(int lx, int y, int lz) {
		return y == Level7Layout.SURFACE_Y && Math.abs(lx - BOARD_DOOR_X) <= 1 && lz > 87;
	}

	/** On the deck (above the shell at n = +12): the two funnels and the mast, null elsewhere; true = their skin. */
	public static @Nullable Boolean onDeck(int lx, int y, int lz) {
		double s = along(lx, y), n = across(lx, y);
		if (n <= HALF_DEPTH - 1) return null;
		double dz = lz - CZ;
		for (int funnel : FUNNELS) {
			double r = Math.hypot(s - funnel, dz);
			if (r <= 2.5 && n <= HALF_DEPTH + 8) return r > 1.5;
		}
		if (Math.abs(s - MAST) < 0.8 && lz == CZ && n <= HALF_DEPTH + 28) return Boolean.TRUE;
		return null;
	}

	static final int[] FUNNELS = {16, 26};
	/** The highest block the wreck puts in a column (the mast top is at about 170). */
	public static final int TOP_Y = 176;
	static final int MAST = 6;

	/** #01 the anchor chain hanging from the bow to the floor. */
	static final int ANCHOR_X = 13, ANCHOR_Z = 84, ANCHOR_TOP = 146;

	// ---------------------------------------------------------------- the refit: cabins, the ship's story, its lamps

	/**
	 * Side cabins in the open hull between the photo rooms, 8 x 5 x 8 (walls included), region-local min corners:
	 * clear of the rooms, the 12 zones and the bulkhead-door passage. The slots are fixed; what each holds is the
	 * wreck's own ({@link #cabinKind}), so no two wrecks are furnished alike.
	 */
	static final int[][] SLOTS = {{38, 126, 66}, {44, 105, 88}, {49, 98, 66}, {50, 98, 88}, {54, 105, 88}, {56, 89, 66},
			{57, 90, 88}, {62, 82, 66}, {66, 89, 66}, {67, 85, 88}, {67, 92, 88}, {85, 70, 66}, {85, 70, 88}, {89, 50, 66},
			{91, 49, 88}, {98, 39, 66}, {99, 40, 88}, {99, 52, 66}, {104, 32, 66}, {105, 33, 88}, {108, 39, 66},
			{109, 40, 88}, {113, 23, 88}, {117, 26, 66}, {123, 24, 88}};
	public static final int CABIN = 8, CABIN_H = 5;
	public static final List<Room> CABINS = java.util.stream.IntStream.range(0, SLOTS.length).mapToObj(i -> new Room("l7_cabin",
			SLOTS[i][0], SLOTS[i][1], SLOTS[i][2], SLOTS[i][0] + CABIN - 1, SLOTS[i][1] + CABIN_H - 1, SLOTS[i][2] + CABIN - 1,
			Level7Layout.SEA_TOP, false)).toList();

	public enum CabinKind { NONE, CREW, MESS, STORE, RADIO, LOUNGE, COLLAPSED }

	/** What this wreck keeps in cabin slot {@code i}; about one in seven is a bare hole in the hull. */
	public static CabinKind cabinKind(long seed, int rx, int rz, int i) {
		int k = (int) Math.floorMod(Level7Layout.regionHash(seed ^ 0xCAB1L ^ (i + 1) * 0x9E3779B97F4A7C15L, rx, rz) >>> 7, 20L);
		return k < 3 ? CabinKind.NONE : k < 8 ? CabinKind.CREW : k < 11 ? CabinKind.MESS : k < 14 ? CabinKind.STORE
				: k < 16 ? CabinKind.RADIO : k < 18 ? CabinKind.LOUNGE : CabinKind.COLLAPSED;
	}

	/** A per-wreck, per-thing roll in 0..n-1. */
	public static int roll(long seed, int rx, int rz, int thing, int n) {
		return (int) Math.floorMod(Level7Layout.regionHash(seed ^ 0x10A7L ^ (thing + 7) * 0xC2B2AE3D27D4EB4FL, rx, rz) >>> 9, (long) n);
	}

	/** The slot whose box holds (lx, y, lz), or -1. */
	public static int slotAt(int lx, int y, int lz) {
		for (int i = 0; i < SLOTS.length; i++) if (CABINS.get(i).contains(lx, y, lz)) return i;
		return -1;
	}

	/** A cabin's door faces the middle of the hull: slots on the -z side open on their max z wall. */
	public static boolean doorHigh(int i) {
		return SLOTS[i][2] < CZ;
	}

	/**
	 * Cabin furnishing in a door-at-z=7 frame (x and z 1..6 inside, y 1 the first layer over the floor); cabins whose
	 * door is on their low side get it turned half round. Everything here keeps its water (sunken pieces).
	 */
	static final java.util.Map<CabinKind, List<Placed>> FURNISHING = java.util.Map.of(
			CabinKind.CREW, List.of(new Placed(Piece.WRECKED_BUNK, 1, 1, 1, Direction.NORTH), new Placed(Piece.WRECKED_BUNK, 6, 1, 1, Direction.NORTH),
					new Placed(Piece.BURIED_CHAIR, 3, 1, 2, Direction.NORTH), new Placed(Piece.SHIP_CRATE, 6, 1, 5, Direction.WEST)),
			CabinKind.MESS, List.of(new Placed(Piece.BURIED_TABLE, 2, 1, 2, Direction.NORTH), new Placed(Piece.BURIED_TABLE, 2, 1, 5, Direction.NORTH),
					new Placed(Piece.BURIED_CHAIR, 1, 1, 2, Direction.EAST), new Placed(Piece.BURIED_CHAIR, 4, 1, 2, Direction.WEST),
					new Placed(Piece.BURIED_CHAIR, 1, 1, 5, Direction.EAST), new Placed(Piece.SHIP_CRATE, 6, 1, 1, Direction.SOUTH)),
			CabinKind.STORE, List.of(new Placed(Piece.SHIPPING_CONTAINER, 1, 1, 1, Direction.NORTH), new Placed(Piece.SHIP_CRATE, 5, 1, 1, Direction.SOUTH),
					new Placed(Piece.SHIP_CRATE, 6, 1, 1, Direction.SOUTH), new Placed(Piece.SHIP_CRATE, 6, 2, 1, Direction.SOUTH),
					new Placed(Piece.SHIP_CRATE, 6, 1, 3, Direction.WEST), new Placed(Piece.ELECTRICAL_BOX, 1, 1, 5, Direction.EAST)),
			CabinKind.RADIO, List.of(new Placed(Piece.ELECTRICAL_BOX, 1, 1, 1, Direction.EAST), new Placed(Piece.ELECTRICAL_BOX, 1, 1, 2, Direction.EAST),
					new Placed(Piece.ELECTRICAL_BOX, 1, 2, 2, Direction.EAST), new Placed(Piece.ELECTRICAL_BOX, 1, 1, 3, Direction.EAST),
					new Placed(Piece.BURIED_CHAIR, 2, 1, 2, Direction.WEST), new Placed(Piece.ENGINE_TELEGRAPH, 5, 1, 1, Direction.SOUTH)),
			CabinKind.LOUNGE, List.of(new Placed(Piece.VELVET_CHAIR, 1, 1, 3, Direction.EAST), new Placed(Piece.VELVET_CHAIR, 1, 1, 4, Direction.EAST),
					new Placed(Piece.VELVET_CHAIR, 4, 1, 1, Direction.SOUTH), new Placed(Piece.BURIED_TABLE, 3, 1, 3, Direction.NORTH),
					new Placed(Piece.SHIP_CRATE, 6, 1, 6, Direction.WEST)),
			CabinKind.COLLAPSED, List.of(new Placed(Piece.TWISTED_I_BEAM, 1, 1, 3, Direction.NORTH), new Placed(Piece.ELECTRICAL_BOX, 5, 1, 5, Direction.NORTH),
					new Placed(Piece.BURIED_CHAIR, 5, 1, 1, Direction.SOUTH), new Placed(Piece.WRECKED_BUNK, 1, 1, 5, Direction.NORTH)));

	/** A cabin's pieces in region-local coordinates. */
	public static List<Placed> furnishing(int i, CabinKind kind) {
		List<Placed> local = FURNISHING.get(kind);
		if (local == null) return List.of();
		int x0 = SLOTS[i][0], y0 = SLOTS[i][1], z0 = SLOTS[i][2];
		boolean high = doorHigh(i);
		return local.stream().map(p -> high ? new Placed(p.piece(), x0 + p.x(), y0 + p.y(), z0 + p.z(), p.facing())
				: new Placed(p.piece(), x0 + CABIN - 1 - p.x(), y0 + p.y(), z0 + CABIN - 1 - p.z(), p.facing().getOpposite())).toList();
	}

	/** A point of a cabin in the door-at-z=7 frame, in region-local coordinates. */
	public static int[] cabinPoint(int i, int x, int y, int z) {
		return doorHigh(i) ? new int[] {SLOTS[i][0] + x, SLOTS[i][1] + y, SLOTS[i][2] + z}
				: new int[] {SLOTS[i][0] + CABIN - 1 - x, SLOTS[i][1] + y, SLOTS[i][2] + CABIN - 1 - z};
	}

	/** Where a cabin keeps its page and its lamp (door-at-z=7 frame); the lamp hangs on the back wall. */
	static final int[] CABIN_LOG = {4, 1, 4}, CABIN_LAMP = {5, 3, 1};

	/** The pages: 0-3 the bridge log, 4-7 the engineer, 8-11 the captain, 12-23 the crew. */
	public static final int LOG_VARIANTS = 24;

	public static String logKind(int variant) {
		return variant < 4 ? "bridge" : variant < 8 ? "engine" : variant < 12 ? "captain" : "crew";
	}

	/** A page fixed in a photo room: where, and which set it comes from (its first variant). */
	public record Page(int x, int y, int z, int first, int count) {
	}

	public static final List<Page> ROOM_PAGES = List.of(new Page(32, 129, 78, 0, 4), new Page(74, 80, 74, 4, 4),
			new Page(124, 16, 78, 8, 4), new Page(88, 57, 75, 12, 12), new Page(58, 105, 70, 12, 12));

	/** An emergency lamp fixed in a photo room: where, facing away from its wall, and its colour. */
	public record Lamp(int x, int y, int z, Direction facing, boolean red) {
	}

	public static final List<Lamp> ROOM_LAMPS = List.of(new Lamp(35, 133, 76, Direction.WEST, true), new Lamp(35, 133, 84, Direction.WEST, true),
			new Lamp(40, 119, 70, Direction.SOUTH, false), new Lamp(44, 119, 90, Direction.NORTH, false),
			new Lamp(47, 109, 71, Direction.NORTH, false), new Lamp(55, 109, 71, Direction.NORTH, true),
			new Lamp(54, 98, 78, Direction.EAST, true), new Lamp(72, 76, 73, Direction.EAST, false),
			new Lamp(72, 82, 86, Direction.EAST, false), new Lamp(82, 71, 74, Direction.WEST, false),
			new Lamp(87, 65, 73, Direction.EAST, true), new Lamp(95, 65, 87, Direction.WEST, true),
			new Lamp(118, 21, 75, Direction.EAST, true));

	/** #12 under the keel: the far bigger skeleton the hull came down on (on the floor, so placed per world). */
	static List<Placed> crypt(long seed, int x0, int z0) {
		return List.of(
				new Placed(Piece.GIANT_RIBCAGE, 104, Level7Layout.seabedY(seed, x0 + 104, z0 + 78) + 1, 78, Direction.EAST),
				new Placed(Piece.JAWED_SKULL, 110, Level7Layout.seabedY(seed, x0 + 110, z0 + 84) + 1, 84, Direction.WEST),
				new Placed(Piece.JAWED_SKULL, 100, Level7Layout.seabedY(seed, x0 + 100, z0 + 72) + 1, 72, Direction.NORTH));
	}
}
