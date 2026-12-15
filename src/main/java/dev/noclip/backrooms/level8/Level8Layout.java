package dev.noclip.backrooms.level8;

import java.util.EnumSet;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Level 8 ("Cave System", docs/5-樓層/015-Level8-洞穴系統.md) height bands and the B02 skeleton: solid rock from
 * bedrock to bedrock with one cavern round the entrance pool, where arrivals surface (Wikidot: you come up out of a lake
 * and climb ashore by a cobwebbed M.E.G. sign that welcomes you to the Ninth Avenue).
 * <ul>
 *   <li>Bands: upper {@code 300..383}, settlements {@code 220..299}, danger {@code 140..219}, ancient {@code 60..139},
 *       cold pools {@code 0..59}.</li>
 *   <li>The pool's top water block is {@code y = 340}; its shore is never lower, so the water stays in its bowl.</li>
 * </ul>
 */
public final class Level8Layout {
	public static final int MIN_Y = 0;
	public static final int HEIGHT = 384;
	public static final int MAX_Y = MIN_Y + HEIGHT - 1;

	public static final int UPPER_MIN_Y = 300;
	public static final int SETTLEMENT_MIN_Y = 220;
	public static final int DANGER_MIN_Y = 140;
	public static final int ANCIENT_MIN_Y = 60;

	/** The entrance pool: centre column, top water block, radius and depth at the middle. */
	public static final int POOL_X = 0;
	public static final int POOL_Z = 0;
	public static final int POOL_TOP = 340;
	public static final int POOL_RADIUS = 7;
	static final int POOL_DEPTH = 6;
	/** The cavern round the pool: mean radius and height of the dome over the middle. */
	static final int CAVERN_RADIUS = 20;
	static final int CAVERN_HEIGHT = 14;
	/** Anything this far from the pool is plain rock in B02. */
	static final int CAVERN_REACH = CAVERN_RADIUS + 6;

	/** The welcome sign on the north shore, facing the pool: a 3-wide, 2-high board on two posts. */
	public static final int SIGN_Z = POOL_Z - POOL_RADIUS - 3;
	public static final int SIGN_Y = POOL_TOP + 3;

	public enum Band { UPPER, SETTLEMENT, DANGER, ANCIENT, COLD_POOL }

	/** How Level8RichnessGuardTest audits a landmark: as a cave (rough floor and ceiling) or as a furnished room. */
	public enum Audit { CAVE, ROOM }

	/** The 32 landmarks of docs/5-樓層/015-Level8-洞穴系統（結構與地標）.md, in its numbering (#01..#32). */
	public enum Landmark {
		PHREATIC_TUBE(Audit.CAVE), VADOSE_CAVE(Audit.CAVE), BREAKDOWN_CHAMBER(Audit.CAVE), SPIKE_FOREST(Audit.CAVE),
		SQUEEZE(Audit.CAVE), VERTICAL_SHAFT(Audit.CAVE), RUBBLE_FLOOR(Audit.CAVE),
		ENTRANCE_POOL(Audit.CAVE), NINTH_AVENUE(Audit.CAVE), FACE_ROCK_ROOM(Audit.CAVE), NEAT_CORPSE(Audit.CAVE),
		MULTIDIMENSIONAL_PATH(Audit.CAVE),
		EMPTY_NEST(Audit.ROOM), HAMMOTZ_BASE(Audit.ROOM), CAMPFIRE_COMMUNITY(Audit.ROOM), STONE_INSTRUMENT_CAVE(Audit.CAVE),
		ROTNIS_JUNGLE(Audit.CAVE),
		BARRENS(Audit.ROOM), BNTG_OUTPOST_3(Audit.ROOM), UEC_CORDON(Audit.ROOM), SPIDER_NESTS(Audit.CAVE),
		NEW_MOVILE(Audit.CAVE), TAR_PITS(Audit.CAVE),
		ARM_WOODLAND(Audit.CAVE), MASKED_CHURCH_RUINS(Audit.ROOM), KAVIGOST_TOWN(Audit.ROOM), HIVE(Audit.CAVE),
		HAMMOTZ_CAMP_4(Audit.ROOM),
		COLD_POOLS(Audit.CAVE), AVENUE_END(Audit.CAVE), OLD_CAMPS(Audit.ROOM), FLESH_BOUNDARY(Audit.CAVE);

		public final Audit audit;

		Landmark(Audit audit) {
			this.audit = audit;
		}

		/** Its number in the structures doc. */
		public int number() {
			return ordinal() + 1;
		}
	}

	/**
	 * Landmarks a batch has finished, so Level8RichnessGuardTest holds them to the anti-bareness rules. A batch adds its
	 * landmark here together with its box in {@link #auditBox} (and, for a room, its prop count in {@link #propGroups}).
	 */
	public static Set<Landmark> implementedLandmarks() {
		return EnumSet.of(Landmark.ENTRANCE_POOL, Landmark.EMPTY_NEST, Landmark.HAMMOTZ_BASE, Landmark.CAMPFIRE_COMMUNITY,
				Landmark.FACE_ROCK_ROOM, Landmark.STONE_INSTRUMENT_CAVE, Landmark.MULTIDIMENSIONAL_PATH,
				Landmark.ROTNIS_JUNGLE, Landmark.BARRENS, Landmark.BNTG_OUTPOST_3, Landmark.UEC_CORDON, Landmark.SPIDER_NESTS,
				Landmark.NEW_MOVILE, Landmark.TAR_PITS, Landmark.ARM_WOODLAND, Landmark.MASKED_CHURCH_RUINS, Landmark.KAVIGOST_TOWN,
				Landmark.HIVE, Landmark.HAMMOTZ_CAMP_4, Landmark.COLD_POOLS, Landmark.AVENUE_END, Landmark.OLD_CAMPS);
	}

	/** Box {minX, maxX, minY, maxY, minZ, maxZ} the guard samples, or null before the landmark exists. */
	public static int @Nullable [] auditBox(Landmark landmark) {
		return switch (landmark) {
			case EMPTY_NEST -> new int[] {Level8Outpost.MIN_X, Level8Outpost.MAX_X, Level8Outpost.MIN_Y, Level8Outpost.MAX_Y,
					Level8Outpost.MIN_Z, Level8Outpost.MAX_Z};
			case HAMMOTZ_BASE -> new int[] {Level8Outpost.HAMMOTZ.minX(), Level8Outpost.HAMMOTZ.maxX(), Level8Outpost.HAMMOTZ.minY(),
					Level8Outpost.HAMMOTZ.maxY(), Level8Outpost.HAMMOTZ.minZ(), Level8Outpost.HAMMOTZ.maxZ()};
			case CAMPFIRE_COMMUNITY -> new int[] {Level8Outpost.BONFIRE.minX(), Level8Outpost.BONFIRE.maxX(), Level8Outpost.BONFIRE.minY(),
					Level8Outpost.BONFIRE.maxY(), Level8Outpost.BONFIRE.minZ(), Level8Outpost.BONFIRE.maxZ()};
			case ENTRANCE_POOL -> new int[] {POOL_X - 12, POOL_X + 12, POOL_TOP - POOL_DEPTH - 2, POOL_TOP + CAVERN_HEIGHT + 4,
					POOL_Z - 12, POOL_Z + 12};
			case FACE_ROCK_ROOM -> box(Level8Landmarks.FACE);
			case STONE_INSTRUMENT_CAVE -> box(Level8Landmarks.INSTRUMENTS);
			case MULTIDIMENSIONAL_PATH -> box(Level8Landmarks.PATH);
			case ROTNIS_JUNGLE -> new int[] {Level8Jungle.X0 + 1, Level8Jungle.X0 + Level8Caves.CELL - 2, Level8Jungle.FEET - 3, Level8Jungle.ROOF,
					Level8Jungle.Z0 + 1, Level8Jungle.Z0 + Level8Caves.CELL - 2};
			case BARRENS -> box(Level8SideCaves.BARRENS);
			case BNTG_OUTPOST_3 -> box(Level8SideCaves.MINE);
			case UEC_CORDON -> box(Level8SideCaves.CORDON);
			case SPIDER_NESTS -> box(Level8SideCaves.SPIDERS);
			case NEW_MOVILE -> box(Level8SideCaves.MOVILE);
			case TAR_PITS -> box(Level8SideCaves.TAR);
			case ARM_WOODLAND -> box(Level8SideCaves.WOODLAND);
			case MASKED_CHURCH_RUINS -> box(Level8SideCaves.CHURCH);
			case KAVIGOST_TOWN -> box(Level8SideCaves.TOWN);
			case HIVE -> box(Level8SideCaves.HIVE);
			case HAMMOTZ_CAMP_4 -> box(Level8SideCaves.CAMP4);
			case COLD_POOLS -> box(Level8SideCaves.POOL);
			case AVENUE_END -> box(Level8SideCaves.ROAD);
			case OLD_CAMPS -> box(Level8SideCaves.OLD_CAMP);
			// FLESH_BOUNDARY: the world's edge (Level8ChunkGenerator.flesh), a wall rather than a place: nothing to audit.
			default -> null;
		};
	}

	/** A side cave: its dug cells one block in from their walls (the cordon: its alcove off the walkway). */
	private static int[] box(Level8SideCaves.Side s) {
		int[] a = s.depth() == 0 ? s.world(-5, 3) : s.world(-Level8Caves.CELL / 2 + 1, s.first() + 4);
		int[] b = s.depth() == 0 ? s.world(5, 13) : s.world(Level8Caves.CELL / 2 - 2, s.first() + s.depth() * Level8Caves.CELL - 2);
		return new int[] {Math.min(a[0], b[0]), Math.max(a[0], b[0]), s.feet() - (s == Level8SideCaves.POOL ? 10 : 3), s.feet() + (s.depth() == 0 ? 6 : s == Level8SideCaves.WOODLAND ? 24 : 15),
				Math.min(a[1], b[1]), Math.max(a[1], b[1])};
	}

	private static int[] box(Level8Landmarks.Alcove a) {
		// From the walkway in: a 16-block sample needs more than the dug-in part.
		return new int[] {a.minX(), a.maxX(), a.minY(), a.maxY(), a.cz(), a.maxZ()};
	}

	/** Groups of real-size multi-block or 3D props in a room landmark (rule 4 wants at least 3). */
	public static int propGroups(Landmark landmark) {
		// The Empty Nest: three two-cell cots, two-high headquarters door, and two-cell map table; Hammotz: three bunks,
		// survey map table, and laboratory bench.
		return switch (landmark) {
			case EMPTY_NEST -> 5;
			case HAMMOTZ_BASE -> 5;
			// The bonfire community: four two-cell bunks, hot bath tub, and two canvas tent canopies.
			case CAMPFIRE_COMMUNITY -> 7;
			// The barrens: a dozen-odd tents; the mine: timber frames, a rail line, three machines; the cordon: the wire,
			// two searchlight posts and the guards' booth.
			case BARRENS -> 12;
			case BNTG_OUTPOST_3 -> 6;
			case UEC_CORDON -> 4;
			// The church: the chapel, its pews, the altar, the pens; Kavigost: a dozen huts, the wall, ore heaps; camp 4: two
			// tents, the gear rack, the fire, the 203 door; the old camps: three tents, the bridge, lantern posts.
			case MASKED_CHURCH_RUINS -> 5;
			case KAVIGOST_TOWN -> 12;
			case HAMMOTZ_CAMP_4 -> 5;
			case OLD_CAMPS -> 5;
			default -> 0;
		};
	}

	private Level8Layout() {
	}

	public static Band bandAt(int y) {
		if (y >= UPPER_MIN_Y) return Band.UPPER;
		if (y >= SETTLEMENT_MIN_Y) return Band.SETTLEMENT;
		if (y >= DANGER_MIN_Y) return Band.DANGER;
		if (y >= ANCIENT_MIN_Y) return Band.ANCIENT;
		return Band.COLD_POOL;
	}

	/** Where an arriving player comes up: the middle of the pool, facing the sign. */
	public static double[] arrival() {
		return new double[] {POOL_X + 0.5, POOL_TOP, POOL_Z + 0.5};
	}

	public static final float ARRIVAL_YAW = 180.0F;

	static double distance(int x, int z) {
		return Math.hypot(x - POOL_X, z - POOL_Z);
	}

	static boolean nearPool(int x, int z) {
		return Math.abs(x - POOL_X) <= CAVERN_REACH && Math.abs(z - POOL_Z) <= CAVERN_REACH;
	}

	private static double phase(long seed, int shift) {
		return ((seed >>> shift) & 0xFFFFL) / 65535.0 * Math.PI * 2.0;
	}

	/** Lumpy cavern outline: how far the floor reaches from the pool's middle in the direction of (x, z). */
	static double cavernRadius(long seed, int x, int z) {
		double angle = Math.atan2(z - POOL_Z, x - POOL_X);
		double p = phase(seed, 8);
		return CAVERN_RADIUS + 3.0 * Math.sin(3 * angle + p) + 2.0 * Math.cos(5 * angle - p);
	}

	static boolean inCavern(long seed, int x, int z) {
		return nearPool(x, z) && distance(x, z) < cavernRadius(seed, x, z);
	}

	/** Small bumps of -1..1 so no stretch of floor or ceiling is flat. */
	private static int bumps(long seed, int x, int z, int shift) {
		double p = phase(seed, shift);
		return (int) Math.round(0.7 * Math.sin(x * 0.53 + p) + 0.6 * Math.cos(z * 0.61 - p) + 0.4 * Math.sin((x - z) * 1.3 + p));
	}

	/** Top solid block of the cavern floor (only meaningful inside the cavern). */
	static int floorY(long seed, int x, int z) {
		double d = distance(x, z);
		if (d < POOL_RADIUS) {
			// A gentle bowl: never more than one block deeper per block in, so you can wade out anywhere.
			return POOL_TOP - (int) Math.round(POOL_DEPTH * (1.0 - d / POOL_RADIUS));
		}
		double t = (d - POOL_RADIUS) / Math.max(1.0, cavernRadius(seed, x, z) - POOL_RADIUS);
		int rise = (int) Math.round(3.0 * t * t);
		return POOL_TOP + Math.max(0, rise + bumps(seed, x, z, 16));
	}

	/** Lowest solid block of the cavern ceiling (only meaningful inside the cavern). */
	static int ceilingY(long seed, int x, int z) {
		double t = Math.min(1.0, distance(x, z) / cavernRadius(seed, x, z));
		int dome = (int) Math.round(CAVERN_HEIGHT * Math.sqrt(1.0 - t * t)) + 2 * bumps(seed, x, z, 24);
		return Math.max(floorY(seed, x, z) + 3, POOL_TOP + 1 + Math.max(3, dome));
	}

	static boolean inPool(long seed, int x, int z) {
		return inCavern(seed, x, z) && floorY(seed, x, z) < POOL_TOP;
	}
}
