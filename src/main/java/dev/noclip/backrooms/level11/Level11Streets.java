package dev.noclip.backrooms.level11;

import static dev.noclip.backrooms.core.PlanNoise.below;
import static dev.noclip.backrooms.core.PlanNoise.unit;
import static dev.noclip.backrooms.level11.L11.of;
import static dev.noclip.backrooms.level11.Level11Layout.GROUND;
import static dev.noclip.backrooms.level11.Level11Layout.MIN_Y;
import static dev.noclip.backrooms.level11.Level11Layout.P;

import dev.noclip.backrooms.level11.L11.Mat;
import dev.noclip.backrooms.level11.Level11Layout.Cell;
import dev.noclip.backrooms.level11.Level11Layout.Ring;

/**
 * Level 11's ground (主檔二.1, 三.2): under everything, foundation down to bedrock; on top, the streets (lanes and their
 * paint, sidewalks with lamps and street trees, crosswalks, traffic lights on the corners), the canals with their
 * walls, bridges and railings, and each cell's open ground (a plaza's pavers, a park's grass and trees, a car park).
 * Buildings ({@link Level11Towers}) and sites write over this.
 */
public final class Level11Streets {
	/** The canal's water surface and bed. */
	public static final int CANAL_WATER = GROUND - 2, CANAL_BED = GROUND - 7;
	/** Street lamps every this many blocks along a street; pole height. */
	static final int LAMP_EVERY = 16, LAMP_H = 6;

	private Level11Streets() {
	}

	/** Where a column sits: in a north-south street (x line), an east-west one (z line), both, or neither. */
	public record Spot(boolean inX, boolean inZ, int lx, int lz, int dx, int dz, int hx, int hz, boolean canal) {
		public boolean street() {
			return inX || inZ;
		}
	}

	public static Spot spot(int x, int z) {
		int lx = Level11Layout.lineOf(x), lz = Level11Layout.lineOf(z);
		int dx = x - lx * P, dz = z - lz * P;
		int hx = Level11Layout.halfWidth(lx, true, z), hz = Level11Layout.halfWidth(lz, false, x);
		boolean inX = dx >= -hx && dx < hx, inZ = dz >= -hz && dz < hz;
		boolean canal = inX && hx == 11;
		return new Spot(inX, inZ, lx, lz, dx, dz, hx, hz, canal);
	}

	/** One column of ground, up to and including what stands on the street. */
	public static void column(long seed, int x, int z, L11.Sink sink) {
		Spot s = spot(x, z);
		// an open manhole (Level11Exits): its shaft is left empty
		String hole = s.street() && !s.canal() ? Level11Exits.manhole(seed, x, z) : null;
		if (sink.touches(x, z, x, z)) {
			// columns just outside the chunk are only walked for what overhangs (tree crowns)
			sink.set(x, MIN_Y, z, of(Mat.BEDROCK));
			int foundationTop = s.canal() ? CANAL_BED : hole != null ? GROUND - Level11Exits.SHAFT - 1 : GROUND - 1;
			for (int y = MIN_Y + 1; y <= foundationTop; y++) sink.set(x, y, z, of(Mat.FOUNDATION));
		}
		if (hole != null) return;
		Ring ring = Level11Layout.ring(x, z);
		if (s.canal()) {
			canal(seed, x, z, s, ring, sink);
			return;
		}
		if (s.street()) {
			street(seed, x, z, s, ring, sink);
			return;
		}
		Cell cell = Level11Layout.cellAt(seed, x, z);
		if (cell.buildingAt(x, z) != null) {
			sink.set(x, GROUND, z, of(Mat.FOUNDATION));
			return;
		}
		open(seed, x, z, cell, sink);
	}

	// --- streets ---------------------------------------------------------------------------------------------------

	private static boolean cracked(long seed, int x, int z, Ring ring) {
		double r = unit(seed, x, z, 301);
		return r < (ring == Ring.DEAD ? 0.28 : ring == Ring.EDGE ? 0.08 : 0.03);
	}

	private static void street(long seed, int x, int z, Spot s, Ring ring, L11.Sink sink) {
		// across: offset in the street this column runs along; for a crossing, either
		boolean along = s.inX(); // a north-south street: across is dx, along is z
		int across = along ? s.dx() : s.dz(), half = along ? s.hx() : s.hz(), at = along ? z : x;
		int sw = Level11Layout.sidewalk(half);
		boolean walk = across < -half + sw || across >= half - sw;
		// a road walked out of the level (Level11Exits): asphalt giving way to dirt, no lamps, nothing by the kerb
		if (s.inX() && !s.inZ()) {
			for (Level11Exits.Trail t : Level11Exits.trails(seed)) {
				if (t.line() == s.lx() && t.covers(z)) {
					sink.set(x, GROUND, z, of(Level11Exits.trailSurface(t, z, !walk)));
					if (walk && unit(seed, x, z, 331) < 0.08) sink.set(x, GROUND + 1, z, of(Mat.DRY_SHRUB));
					return;
				}
			}
		}
		// traffic cones round an open manhole (not in the dead city: nobody is left to put them out)
		if (ring != Ring.DEAD && !(s.inX() && s.inZ()) && (Level11Exits.manhole(seed, x + 1, z) != null || Level11Exits.manhole(seed, x - 1, z) != null
				|| Level11Exits.manhole(seed, x, z + 1) != null || Level11Exits.manhole(seed, x, z - 1) != null)) {
			Level11Props.place(sink, x, GROUND + 1, z, "traffic_cone", L11.NORTH);
		}
		if (s.inX() && s.inZ()) {
			// a crossing: sidewalk only where both streets' sidewalks meet (the corners)
			int swx = Level11Layout.sidewalk(s.hx()), swz = Level11Layout.sidewalk(s.hz());
			boolean cx = s.dx() < -s.hx() + swx || s.dx() >= s.hx() - swx, cz = s.dz() < -s.hz() + swz || s.dz() >= s.hz() - swz;
			if (cx && cz) {
				sink.set(x, GROUND, z, of(Mat.SIDEWALK));
				corner(seed, x, z, s, ring, sink);
			} else sink.set(x, GROUND, z, of(cracked(seed, x, z, ring) ? Mat.ASPHALT_CRACKED : Mat.ASPHALT));
			return;
		}
		if (walk) {
			boolean curb = across == -half + sw - 1 || across == half - sw;
			sink.set(x, GROUND, z, of(curb ? Mat.CURB : Mat.SIDEWALK));
			if (curb && ring != Ring.DEAD && Math.floorMod(at, LAMP_EVERY) == LAMP_EVERY / 2) lamp(x, z, sink);
			if (!curb && sw >= 3 && across == (across < 0 ? -half + 1 : half - 2) && ring != Ring.DEAD
					&& Math.floorMod(at, LAMP_EVERY) == 0) tree(seed, x, z, ring, sink);
			// the street's furniture, on the sidewalk by the curb, facing the road
			int beside = across < 0 ? -half + sw - 2 : half - sw + 1;
			if (!curb && sw >= 2 && across == beside && toCrossing(s, along) > 2) {
				int face = along ? (across < 0 ? L11.EAST : L11.WEST) : across < 0 ? L11.SOUTH : L11.NORTH;
				String what = furniture(seed, x, z, at, ring);
				Mat exit = what == null ? null : Level11Exits.streetThing(seed, x, z, ring, what);
				if (exit != null) sink.set(x, GROUND + 1, z, L11.of(exit, face));
				else if (what != null) Level11Props.place(sink, x, GROUND + 1, z, what, face);
			}
			return;
		}
		// the roadway
		int road = across + half - sw, width = 2 * (half - sw);
		Mat m = cracked(seed, x, z, ring) ? Mat.ASPHALT_CRACKED : Mat.ASPHALT;
		boolean faded = ring == Ring.DEAD && unit(seed, x, z, 302) < 0.6;
		int toCross = crossDistance(s, along);
		// paint is drawn running north-south; east-west streets turn it
		int face = along ? L11.NORTH : L11.EAST;
		if (!faded && toCross >= 1 && toCross <= 3 && Math.floorMod(road, 2) == 0) m = Mat.CROSSWALK;
		else if (!faded && toCross > 3) {
			if (width >= 12) {
				if (road == width / 2) m = Mat.LANE_YELLOW;
				else if ((road == width / 4 || road == width - 1 - width / 4) && Math.floorMod(at, 6) < 3) m = Mat.LANE_WHITE;
			} else if (width >= 6 && road == width / 2 && Math.floorMod(at, 6) < 3) m = Mat.LANE_YELLOW;
			if (toCross == 4 && m != Mat.LANE_YELLOW) {
				// the stop line, across the road
				m = Mat.LANE_WHITE;
				face = L11.turn(face, 1);
			}
		}
		sink.set(x, GROUND, z, L11.of(m, face));
		// parked cars along non-arterial hub/edge curb lanes (never on crossings, exit street, trails, scenes or bases)
		if (ring != Ring.DEAD && !(s.inX() && s.inZ()) && half == 6 && across == -half + sw && !onExitStreetBox(x, z)
				&& Level11Bases.around(x, z) == null && !Level11Scenes.isSceneCell(s.lx(), s.lz())
				&& !Level11Scenes.isSceneCell(s.lx() - 1, s.lz() - 1)) {
			int seg = Math.floorMod(at, P);
			boolean slot = along ? (seg == 12 || seg == 42) : (seg == 14 || seg == 44);
			if (slot && unit(seed, x, z, 309) < 0.14) {
				placeCar(sink, x, GROUND + 1, z, pickCar(seed, x, z), along ? L11.NORTH : L11.EAST);
			}
		}
	}

	private static boolean onExitStreetBox(int x, int z) {
		int[] b = Level11Exits.streetBox();
		return x >= b[0] - 2 && x <= b[2] + 2 && z >= b[1] - 4 && z <= b[3] + 4;
	}

	static Mat pickCar(long seed, int x, int z) {
		int k = below(seed, x, z, 312, 5);
		return k < 3 ? Mat.CAR_SEDAN : k == 3 ? Mat.CAR_TAXI : Mat.CAR_VAN;
	}

	/** Places a 2x3x2 vehicle (BigPropBlock parts 0..11) at {@code (ox, y, oz)} in a sink. */
	public static void placeCar(L11.Sink sink, int ox, int y, int oz, Mat car, int facing) {
		for (int p = 0; p < 12; p++) {
			int px = p % 2, pz = (p / 2) % 3, py = p / 6;
			int cx = switch (facing) {
				case L11.EAST -> ox - pz;
				case L11.SOUTH -> ox - px;
				case L11.WEST -> ox + pz;
				default -> ox + px;
			};
			int cz = switch (facing) {
				case L11.EAST -> oz + px;
				case L11.SOUTH -> oz - pz;
				case L11.WEST -> oz - px;
				default -> oz + pz;
			};
			sink.set(cx, y + py, cz, L11.of(car, facing, p));
		}
	}

	static final String[] FURNITURE = {"fire_hydrant", "street_bin", "newspaper_box", "bus_stop_sign", "bus_shelter_bench", "mailbox",
			"phone_booth", "planter", "bike_rack", "parking_meter", "utility_box", "street_sign", "park_bench"};

	/** What stands by the curb here (every few blocks between the lamps; fewer and broken in the dead city). */
	static String furniture(long seed, int x, int z, int at, Ring ring) {
		int k = Math.floorMod(at, LAMP_EVERY);
		if (k != 4 && k != 12) return null;
		double r = unit(seed, x, z, 305);
		if (ring == Ring.DEAD) return r < 0.25 ? "debris_paper" : r < 0.35 ? "rubble_pile" : null;
		if (r < 0.12) return null;
		return FURNITURE[below(seed, x, z, 306, FURNITURE.length)];
	}

	/** Along a street, how far from the next crossing's band (0 inside it). */
	private static int toCrossing(Spot s, boolean along) {
		int d = along ? s.dz() : s.dx(), h = along ? s.hz() : s.hx();
		return d >= h ? d - h + 1 : d < -h ? -h - d : 0;
	}

	/** How far a roadway column of a street is from the next crossing's edge (along the street). */
	private static int crossDistance(Spot s, boolean along) {
		// the nearest crossing street's band is [-h, h-1] around its line; 1 = the first block outside it
		int d = along ? s.dz() : s.dx(), h = along ? s.hz() : s.hx();
		return d >= h ? d - h + 1 : -h - d;
	}

	private static void lamp(int x, int z, L11.Sink sink) {
		for (int y = 1; y <= LAMP_H; y++) sink.set(x, GROUND + y, z, of(Mat.STREET_LAMP_POLE));
		sink.set(x, GROUND + LAMP_H + 1, z, of(Mat.STREET_LAMP_HEAD));
	}

	static void tree(long seed, int x, int z, Ring ring, L11.Sink sink) {
		boolean dead = ring == Ring.DEAD;
		int h = 3 + (int) (unit(seed, x, z, 303) * 2);
		for (int y = 1; y <= h; y++) sink.set(x, GROUND + y, z, of(dead ? Mat.DEAD_LOG : Mat.TREE_LOG));
		int leaves = of(dead ? Mat.DEAD_LEAVES : Mat.LEAVES);
		for (int dy = 0; dy <= 2; dy++) {
			int r = dy == 2 ? 0 : 1;
			for (int ax = -r; ax <= r; ax++) {
				for (int az = -r; az <= r; az++) {
					if (ax == 0 && az == 0 && dy < 2) continue;
					sink.set(x + ax, GROUND + h + dy, z + az, leaves);
				}
			}
		}
		sink.set(x, GROUND + h + 1, z, leaves);
	}

	/** On the sidewalk corner nearest a crossing: a traffic light facing the road (dead city's too; they blink there). */
	private static void corner(long seed, int x, int z, Spot s, Ring ring, L11.Sink sink) {
		int swx = Level11Layout.sidewalk(s.hx()), swz = Level11Layout.sidewalk(s.hz());
		boolean innerX = s.dx() == -s.hx() + swx - 1 || s.dx() == s.hx() - swx;
		boolean innerZ = s.dz() == -s.hz() + swz - 1 || s.dz() == s.hz() - swz;
		if (!innerX || !innerZ || swx == 0) return;
		int face = s.dz() < 0 ? (s.dx() < 0 ? L11.EAST : L11.SOUTH) : s.dx() < 0 ? L11.NORTH : L11.WEST;
		for (int y = 1; y <= 4; y++) sink.set(x, GROUND + y, z, of(Mat.TRAFFIC_POLE));
		sink.set(x, GROUND + 5, z, of(Mat.TRAFFIC_LIGHT, face));
	}

	// --- canals ----------------------------------------------------------------------------------------------------

	private static void canal(long seed, int x, int z, Spot s, Ring ring, L11.Sink sink) {
		int a = s.dx(); // -11 .. 10
		// no half bridge where a scene east of the canal has taken the crossing street out (W04)
		boolean bridge = s.inZ() && !Level11Scenes.inSpan(Math.floorDiv(z + P / 2, P), false, Level11Layout.cellOf(x - a + 12));
		if (a < -8 || a > 7) {
			// the promenades
			for (int y = CANAL_BED + 1; y < GROUND; y++) sink.set(x, y, z, of(Mat.FOUNDATION));
			sink.set(x, GROUND, z, of(bridge ? Mat.ASPHALT : Mat.PAVERS));
			if (!bridge && (a == -11 || a == 10) && Math.floorMod(z, LAMP_EVERY) == LAMP_EVERY / 2) lamp(x, z, sink);
			if (!bridge && a == -9 && ring != Ring.DEAD && Level11Exits.canalValve(z)) sink.set(x, GROUND + 1, z, L11.of(Mat.EXIT_VALVE, L11.WEST));
			return;
		}
		if (a == -8 || a == 7) {
			for (int y = CANAL_BED + 1; y <= GROUND; y++) sink.set(x, y, z, of(Mat.CANAL_STONE));
			if (!bridge) sink.set(x, GROUND + 1, z, of(Mat.RAILING, a < 0 ? L11.EAST : L11.WEST));
			return;
		}
		sink.set(x, CANAL_BED, z, of(Mat.CANAL_STONE));
		for (int y = CANAL_BED + 1; y <= CANAL_WATER; y++) sink.set(x, y, z, of(Mat.WATER));
		if (bridge) {
			sink.set(x, GROUND - 1, z, of(Mat.CONCRETE));
			sink.set(x, GROUND, z, of(Mat.ASPHALT));
			int dz = s.dz(), hz = s.hz();
			if (dz == -hz || dz == hz - 1) sink.set(x, GROUND + 1, z, of(Mat.RAILING, dz < 0 ? L11.SOUTH : L11.NORTH));
		}
	}

	// --- the cells' open ground -------------------------------------------------------------------------------------

	private static void open(long seed, int x, int z, Cell cell, L11.Sink sink) {
		Ring ring = cell.ring();
		switch (cell.use()) {
			case PARK -> park(seed, x, z, cell, sink);
			case PARKING -> parking(seed, x, z, cell, sink);
			case LOWRISE -> {
				var b = cell.buildings().isEmpty() ? null : cell.buildings().getFirst();
				if (b != null && b.arch() == Level11Layout.Arch.STRIP_MALL) parking(seed, x, z, cell, sink);
				else if (b != null && (b.arch() == Level11Layout.Arch.HOUSE)) {
					sink.set(x, GROUND, z, of(ring == Ring.DEAD ? Mat.DEAD_GRASS : Mat.GRASS));
					if (unit(seed, x, z, 311) < 0.02) sink.set(x, GROUND + 1, z, of(Mat.TALL_GRASS));
				} else sink.set(x, GROUND, z, of(Mat.PAVERS));
			}
			case MIDRISE -> {
				// the yard behind the rows
				sink.set(x, GROUND, z, of(ring == Ring.DEAD ? Mat.GRAVEL : Mat.GRASS));
				if (ring != Ring.DEAD && Math.floorMod(x, 9) == 4 && Math.floorMod(z, 9) == 4 && clear(cell, x, z, 2)) tree(seed, x, z, ring, sink);
			}
			case SITE -> sink.set(x, GROUND, z, of(Mat.PAVERS));
			default -> {
				if (Level11Exits.unrendered(seed, cell)) {
					// Level 75: grey, untextured, and a few blocks standing up out of it
					sink.set(x, GROUND, z, of(Mat.UNRENDERED));
					if (unit(seed, x, z, 341) < 0.05) for (int y = 1; y <= 1 + below(seed, x, z, 342, 3); y++) sink.set(x, GROUND + y, z, of(Mat.UNRENDERED));
				} else sink.set(x, GROUND, z, of(ring == Ring.DEAD ? Mat.CONCRETE_RAW : Mat.PAVERS));
			}
		}
	}

	/** No building within r blocks (so a crown never pokes into a room). */
	static boolean clear(Cell cell, int x, int z, int r) {
		for (var b : cell.buildings()) {
			if (x >= b.x0() - r && x <= b.x1() + r && z >= b.z0() - r && z <= b.z1() + r) return false;
		}
		return true;
	}

	private static void park(long seed, int x, int z, Cell cell, L11.Sink sink) {
		int cx = (cell.x0() + cell.x1()) / 2, cz = (cell.z0() + cell.z1()) / 2;
		boolean path = Math.abs(x - cx) <= 1 || Math.abs(z - cz) <= 1;
		boolean dead = cell.ring() == Ring.DEAD;
		sink.set(x, GROUND, z, of(path ? Mat.GRAVEL : dead ? Mat.DEAD_GRASS : Mat.GRASS));
		if (path) return;
		int[] thicket = Level11Exits.thicket(seed, cell);
		if (thicket != null && Level11Exits.inThicket(thicket, x, z)) {
			sink.set(x, GROUND + 1, z, of(Mat.SHRUB));
			return;
		}
		double r = unit(seed, x, z, 321);
		boolean edge = x - cell.x0() < 2 || cell.x1() - x < 2 || z - cell.z0() < 2 || cell.z1() - z < 2;
		if (!edge && Math.floorMod(x - cell.x0(), 7) == 3 && Math.floorMod(z - cell.z0(), 7) == 3 && r < 0.7) tree(seed, x, z, cell.ring(), sink);
		else if (r < 0.06) sink.set(x, GROUND + 1, z, of(dead ? Mat.DRY_SHRUB : Mat.TALL_GRASS));
		else if (r < 0.08) sink.set(x, GROUND + 1, z, of(dead ? Mat.DRY_SHRUB : Mat.SHRUB));
	}

	private static void parking(long seed, int x, int z, Cell cell, L11.Sink sink) {
		int u = x - cell.x0(), v = z - cell.z0();
		boolean line = Math.floorMod(u, 3) == 0 && Math.floorMod(v, 12) < 5 && Math.floorMod(v, 12) > 0;
		sink.set(x, GROUND, z, of(line ? Mat.LANE_WHITE : Mat.ASPHALT));
		if (Math.floorMod(u, 6) == 1 && Math.floorMod(v, 12) == 2 && x + 1 <= cell.x1() && z + 2 <= cell.z1()
				&& cell.buildingAt(x, z) == null && cell.buildingAt(x + 1, z + 2) == null && unit(seed, x, z, 310) < 0.22) {
			placeCar(sink, x, GROUND + 1, z, pickCar(seed, x, z), L11.NORTH);
		}
	}
}
