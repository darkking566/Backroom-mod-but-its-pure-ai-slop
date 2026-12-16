package dev.noclip.backrooms.level11;

import dev.noclip.backrooms.level11.L11.Mat;
import dev.noclip.backrooms.level11.Level11Layout.Arch;
import dev.noclip.backrooms.level11.Level11Layout.Building;
import dev.noclip.backrooms.level11.Level11Layout.Cell;
import dev.noclip.backrooms.level11.Level11Layout.Ring;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

import static dev.noclip.backrooms.core.PlanNoise.below;
import static dev.noclip.backrooms.core.PlanNoise.unit;
import static dev.noclip.backrooms.level11.Level11Layout.GROUND;
import static dev.noclip.backrooms.level11.Level11Layout.P;

/**
 * Level 11's ways out (主檔第五節 2), worked out from the seed, without Minecraft. Each key has a carrier:
 * <ul>
 * <li>{@link Carrier#DOOR}: walking in through a building's front door (the exit street's shops, some shops, factories,
 * hospitals, old churches and building sites elsewhere);</li>
 * <li>{@link Carrier#CLICK}: using a thing on the street (Level11ExitBlock: a lift button, an arcade machine, a
 * recruitment poster, Beta base's Level 115 sign, a timetable, a valve, a bus stop);</li>
 * <li>{@link Carrier#HATCH}: dropping down an open manhole (in the dead city, to Level 2);</li>
 * <li>{@link Carrier#ZONE}: standing a while in a place (some parks' thickets, the dead city's unrendered patches);</li>
 * <li>{@link Carrier#STAY}: staying long inside something (a hospital, a plant floor's old boilers);</li>
 * <li>{@link Carrier#WALK}: walking a long road to its end (the trail back to Level 10, the dead highway);</li>
 * <li>{@link Carrier#PASSIVE}: by chance, after a warning, never in a base (決策 4).</li>
 * </ul>
 * Hints (core.ExitSigns) are written from the same table: graffiti.noclip_backrooms.exit.l11.&lt;key&gt;.
 */
public final class Level11Exits {
	public enum Carrier {
		DOOR, CLICK, HATCH, ZONE, STAY, WALK, PASSIVE
	}

	/** One row of 第五節 2: the key, how it is reached, whether a hint is written by it. */
	public record Exit(String key, Carrier carrier, boolean hint) {
	}

	public static final Map<String, Exit> TABLE = new LinkedHashMap<>();

	private static void add(Carrier carrier, boolean hint, String... keys) {
		for (String k : keys) TABLE.put(carrier.name() + ":" + k, new Exit(k, carrier, hint));
	}

	static {
		add(Carrier.WALK, true, "10", "690");
		add(Carrier.HATCH, true, "2", "34", "218");
		add(Carrier.ZONE, true, "75", "63");
		add(Carrier.DOOR, true, "12", "33", "122", "159", "808", "126", "20", "232", "458", // the exit street
				"213", "214", "304", "370", "900", "55", "179", // shops elsewhere
				"603", "713", "990", "901", "740", // factories, warehouses
				"109", "247", "325");
		add(Carrier.CLICK, true, "998", "25", "49", "115", "158", "119", "147");
		add(Carrier.STAY, false, "511", "141");
		add(Carrier.PASSIVE, false, "164", "178", "470", "402");
	}

	private Level11Exits() {
	}

	// --- the exit street (主檔第四節 4) -------------------------------------------------------------------------------

	/** The capital's exit street: the north-south street on x line {@link #STREET_LINE}, from z line J0 to J1. */
	public static final int STREET_LINE = 4, STREET_J0 = 1, STREET_J1 = 6;
	/** Its shops, in order along it (the window that watches you, malls, an arcade, an exhibition, an amusement hall, antiques, pizza). */
	static final String[] STREET_KEYS = {"33", "808", "126", "12", "122", "20", "232", "159", "458"};

	/** Whether a cell lines the exit street (its east or west side). */
	public static boolean onExitStreet(int i, int j) {
		return (i == STREET_LINE - 1 || i == STREET_LINE) && j >= STREET_J0 && j < STREET_J1;
	}

	/** The exit street's two barricades' z (just past each crossing), and its x range. */
	public static int[] streetBox() {
		int hz0 = Level11Layout.halfWidth(STREET_J0, false, STREET_LINE * P), hz1 = Level11Layout.halfWidth(STREET_J1, false, STREET_LINE * P);
		int hx = Level11Layout.halfWidth(STREET_LINE, true, (STREET_J0 + 1) * P);
		return new int[] {STREET_LINE * P - hx, STREET_J0 * P + hz0 + 1, STREET_LINE * P + hx - 1, STREET_J1 * P - hz1 - 2};
	}

	// mostly pallets and boards, as W09's photo: few solid boxes, which read as big cubes
	private static final String[] BARRICADE = {"construction_barrier", "pallet_leaning", "broken_chair", "plank_stack", "pallet",
			"construction_barrier", "dining_table", "pallet_leaning", "plank_stack", "construction_barrier"};
	private static final String[] MEMORIAL = {"planter", "bedside_lamp", "toy_box", "plant_small", "picture_frame", "bedside_lamp", "withered_plant"};

	/**
	 * The exit street's own things (主檔第四節 4): a barricade of furniture across each end, flowers, lamps, toys and
	 * photographs on the pavement outside the north one, and a painted "safe route" down the middle (one stretch of it
	 * points the wrong way, into a doorway).
	 */
	static void paintStreet(long seed, L11.Sink sink) {
		int[] b = streetBox();
		if (!sink.touches(b[0] - 2, b[1] - 4, b[2] + 2, b[3] + 2)) return;
		for (int z : new int[] {b[1], b[3]}) {
			for (int x = b[0]; x <= b[2]; x++) {
				Level11Props.place(sink, x, GROUND + 1, z, BARRICADE[Math.floorMod(x * 7 + z, BARRICADE.length)], z == b[1] ? L11.NORTH : L11.SOUTH);
			}
		}
		// behind the north barricade, two more rows heaped with pallets and boards (W09)
		String[] heap = {"pallet", "plank_stack", "pallet", "debris_glass", "pallet", "plank_stack", "pallet", "broken_chair"};
		for (int z = b[1] + 1; z <= b[1] + 3; z++) {
			for (int x = b[0]; x <= b[2]; x++) {
				// a loose heap, no solid blocks: one to three pallets and boards piled each turned its own way
				int n = 1 + Math.floorMod(x * 7 + z * 11, 3);
				for (int k = 0; k < n; k++) {
					int r = x * 5 + z * 3 + k * 7;
					// about one pile in three ends in a pallet leant up at 45 degrees, as most in the photo are
					String what = k == n - 1 && Math.floorMod(x * 3 + z * 7, 3) == 0 ? "pallet_leaning" : heap[Math.floorMod(r, heap.length)];
					Level11Props.place(sink, x, GROUND + 1 + k, z, what, Math.floorMod(r * 3 + k, 4));
				}
			}
		}
		// the memorial, on the west pavement just outside the north barricade
		for (int k = 0; k < MEMORIAL.length; k++) {
			int x = b[0] + k % 3, z = b[1] - 1 - k / 3;
			Level11Props.place(sink, x, GROUND + 1, z, MEMORIAL[k], L11.NORTH);
		}
		// the safe route: an arrow every four blocks down the middle; one stretch turns east, toward a door
		int mid = STREET_LINE * P, wrong = b[1] + (b[3] - b[1]) * 2 / 3;
		for (int z = b[1] + 3; z < b[3] - 1; z += 4) {
			boolean off = z >= wrong && z < wrong + 12;
			sink.set(mid + (off ? (z - wrong) / 4 : 0), GROUND, z, L11.of(Mat.ROAD_MARK, off ? L11.EAST : L11.SOUTH));
		}
	}

	// --- doors ------------------------------------------------------------------------------------------------------

	/** The way out through this building's front door, or null for an ordinary building. */
	public static @Nullable String doorKey(long seed, Building b) {
		int i = Level11Layout.cellOf((b.x0() + b.x1()) / 2), j = Level11Layout.cellOf((b.z0() + b.z1()) / 2);
		if (Level11Bases.at(i, j) != null || b.shell()) return null;
		if (onExitStreet(i, j)) {
			// the street's shops in order, west side then east, north to south: each the next key, round again if more
			int n = 0;
			for (int si = STREET_LINE - 1; si <= STREET_LINE; si++) {
				for (int sj = STREET_J0; sj < STREET_J1; sj++) {
					for (Building o : Level11Layout.cell(seed, si, sj).buildings()) {
						if (o.shell()) continue;
						if (o.id() == b.id()) return STREET_KEYS[n % STREET_KEYS.length];
						n++;
					}
				}
			}
			return null;
		}
		if (b.ring() == Ring.DEAD) return null;
		int a = (int) b.id(), c = (int) (b.id() >>> 32);
		double r = unit(seed, a, c, 811);
		return switch (b.arch()) {
			case SHOPS, STRIP_MALL -> r < 0.18 ? pick(seed, a, c, "213", "214", "304", "370", "900", "55", "179") : null;
			case FACTORY, WAREHOUSE -> r < 0.3 ? pick(seed, a, c, "603", "713", "990", "901", "740") : null;
			case HOSPITAL -> r < 0.12 ? "109" : null;
			case CHURCH_OLD -> r < 0.35 ? "247" : null;
			case UNFINISHED -> r < 0.4 ? "325" : null;
			default -> null;
		};
	}

	private static String pick(long seed, int a, int c, String... keys) {
		return keys[below(seed, a, c, 812, keys.length)];
	}

	/** Standing in the doorway: inside the footprint, on the ground floor, within two blocks of the front's middle. */
	public static boolean inDoorway(Building b, int x, int y, int z) {
		if (!b.contains(x, z) || y < GROUND + 1 || y > GROUND + 3) return false;
		int mx = (b.x0() + b.x1()) / 2, mz = (b.z0() + b.z1()) / 2;
		return switch (b.front()) {
			case L11.NORTH -> z - b.z0() <= 2 && Math.abs(x - mx) <= 2;
			case L11.SOUTH -> b.z1() - z <= 2 && Math.abs(x - mx) <= 2;
			case L11.WEST -> x - b.x0() <= 2 && Math.abs(z - mz) <= 2;
			default -> b.x1() - x <= 2 && Math.abs(z - mz) <= 2;
		};
	}

	// --- things to use --------------------------------------------------------------------------------------------

	/** The key of an exit block. */
	public static @Nullable String clickKey(Mat m) {
		return switch (m) {
			case EXIT_BUTTON -> "998";
			case EXIT_ARCADE -> "25";
			case EXIT_POSTER -> "49";
			case EXIT_SIGN -> "115";
			case EXIT_TIMETABLE -> "158";
			case EXIT_VALVE -> "119";
			case EXIT_BUS -> "147";
			default -> null;
		};
	}

	/** What stands at a street-furniture slot instead of the usual (rarely): an exit block, or null. */
	static @Nullable Mat streetThing(long seed, int x, int z, Ring ring, String usual) {
		if (ring == Ring.DEAD) return null;
		double r = unit(seed, x, z, 813);
		if ("bus_stop_sign".equals(usual) && r < 0.25) return Mat.EXIT_BUS;
		if (r < 0.006) return Mat.EXIT_BUTTON;
		if (r < 0.010) return unit(seed, x, z, 818) < 0.5 ? Mat.EXIT_ARCADE : Mat.EXIT_POSTER;
		if (r < 0.013 && Level11Layout.inCapital(x, z)) return Mat.EXIT_TIMETABLE;
		return null;
	}

	/** A valve on the canal's promenade railing, now and then (Level 119's water station). */
	static boolean canalValve(int z) {
		return Math.floorMod(z, 96) == 40;
	}

	// --- manholes ---------------------------------------------------------------------------------------------------

	/**
	 * An open manhole: in the middle of a street, a block short of its crossings, on some streets. The dead city's lead
	 * to Level 2 (Fandom), the rest to 34 or 218.
	 */
	public static @Nullable String manhole(long seed, int x, int z) {
		Level11Streets.Spot s = Level11Streets.spot(x, z);
		if (!s.street() || s.canal() || (s.inX() && s.inZ())) return null;
		boolean along = s.inX();
		int across = along ? s.dx() : s.dz(), half = along ? s.hx() : s.hz();
		if (across != 0 && !(half <= 2 && across == -1)) return null;
		int at = along ? z : x;
		if (Math.floorMod(at, P) != P / 2) return null;
		int line = along ? s.lx() : s.lz(), seg = Level11Layout.cellOf(at);
		Ring ring = Level11Layout.ring(x, z);
		double r = unit(seed, along ? line : seg, along ? seg : line, along ? 814 : 815);
		if (ring == Ring.DEAD) return r < 0.12 ? "2" : null;
		if (Level11Layout.inCapital(x, z)) return null;
		return r < 0.05 ? (r < 0.025 ? "34" : "218") : null;
	}

	/** How deep an open manhole's shaft goes below the street. */
	public static final int SHAFT = 6;

	// --- zones ------------------------------------------------------------------------------------------------------

	/** A park's thicket that swallows people (Level 63): its middle, or null. Not every park has one. */
	public static int @Nullable [] thicket(long seed, Cell c) {
		if (c.use() != Level11Layout.Use.PARK || c.ring() == Ring.DEAD || unit(seed, c.i(), c.j(), 816) >= 0.4) return null;
		return new int[] {(c.x0() + c.x1()) / 2 + 8, (c.z0() + c.z1()) / 2 + 8};
	}

	public static boolean inThicket(int[] t, int x, int z) {
		return Math.abs(x - t[0]) <= 1 && Math.abs(z - t[1]) <= 1;
	}

	/** A dead plaza left unrendered (Level 75): the whole open cell is grey, untextured blocks. */
	public static boolean unrendered(long seed, Cell c) {
		return c.ring() == Ring.DEAD && c.use() == Level11Layout.Use.PLAZA && unit(seed, c.i(), c.j(), 817) < 0.5;
	}

	// --- roads to walk ---------------------------------------------------------------------------------------------

	/** A road walked end to end: on x line {@code line}, from z0 to z1 (z0 its mouth). */
	public record Trail(String key, int line, int z0, int z1) {
		public int length() {
			return Math.abs(z1 - z0);
		}

		/** Blocks walked from the mouth. */
		public double progress(double z) {
			return z1 > z0 ? z - z0 : z0 - z;
		}

		public boolean covers(int z) {
			return z >= Math.min(z0, z1) && z <= Math.max(z0, z1);
		}
	}

	/** The trail back to Level 10 (第五節 2, 原創長度 400): from where Level 10's road comes in, south, asphalt to dirt. */
	public static Trail trailTo10(long seed) {
		int[] in = Level11Places.landing(seed, "10");
		int line = Level11Layout.lineOf(in == null ? 0 : in[0]), z = in == null ? 2816 : in[1];
		int z0 = Level11Layout.cellOf(z) * P + P / 2 + 8;
		return new Trail("10", line, z0, z0 + 400);
	}

	/** The dead highway to Level 690 (F06): a long straight road out through the dead city's edge. */
	public static Trail highway(long seed) {
		int z0 = Level11Layout.DEAD_R + 2 * P;
		return new Trail("690", 0, z0, z0 + 2000);
	}

	/** How a trail's surface looks a share of the way along it: asphalt, then cracked, then gravel, then earth. */
	static Mat trailSurface(Trail t, int z, boolean roadway) {
		double s = t.progress(z) / t.length();
		if (s < 0.15) return roadway ? Mat.ASPHALT_CRACKED : Mat.SIDEWALK;
		if (s < 0.4) return roadway ? Mat.GRAVEL : Mat.DEAD_GRASS;
		return roadway ? Mat.SOIL : Mat.DEAD_GRASS;
	}

	/** The last seed's trails (asked for every street column; one world has one seed). */
	private record Trails(long seed, List<Trail> list) {
	}

	private static volatile Trails trails;

	public static List<Trail> trails(long seed) {
		Trails t = trails;
		if (t == null || t.seed() != seed) trails = t = new Trails(seed, List.of(trailTo10(seed), highway(seed)));
		return t.list();
	}

	// --- passive (決策 4) ------------------------------------------------------------------------------------------

	/** Passive exits never take anyone from inside a base. */
	public static boolean passiveAllowed(int x, int z) {
		return Level11Bases.around(x, z) == null;
	}

	/** A very large plain building (Level 164 waits near it): a tall office tower in the hub. */
	public static boolean plainGiant(Building b) {
		return b.arch() == Arch.OFFICE && b.floors() >= 30 && b.ring() == Ring.HUB && b.style() % 4 == 0 && !b.shell();
	}

	/** Seconds between a passive exit's warning and its taking you (if you are still there). */
	public static final int WARNING_SECONDS = 6;

	/** A passive exit's chance each second while its condition holds. */
	public static double passiveChance(String key, int secondsIndoors) {
		return switch (key) {
			case "164" -> 1 / 400.0;
			case "178" -> 1 / 5400.0;
			case "470" -> secondsIndoors >= 600 ? 1 / 900.0 : 0;
			case "402" -> 1 / 40.0;
			default -> 0;
		};
	}

	/** How long staying inside takes, seconds: a hospital (511), a plant floor's old boilers (141). */
	public static int staySeconds(String key) {
		return key.equals("511") ? 240 : 90;
	}
}
