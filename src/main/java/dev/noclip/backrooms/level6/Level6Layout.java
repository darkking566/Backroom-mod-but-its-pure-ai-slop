package dev.noclip.backrooms.level6;

import java.util.EnumSet;
import java.util.Set;

/**
 * Three-tier vertical height skeleton and deterministic region layout for Level 6 ("Lights Out").
 * <p>
 * Batch B01 establishes the vertical coordinate system, region grid (160x160), safe middle-tier entry buffer
 * coordinates (with return access to Level 4 &amp; Level 5), upper-tier undulating tundra surface math, and the
 * 18-space richness-audit registry checked by {@code Level6RichnessGuardTest}.
 */
public final class Level6Layout {
	public static final int MIN_Y = 0;
	public static final int HEIGHT = 128;
	public static final int MAX_Y = MIN_Y + HEIGHT - 1;

	/** Region cell size (160x160 blocks per spec). */
	public static final int REGION_SIZE = 160;

	// Lower tier: Abyssal Mold Caverns (y = 6 .. 34)
	public static final int LOWER_MIN_Y = 6;
	public static final int LOWER_FLOOR_Y = 8;
	public static final int LOWER_CATWALK_Y = 22;
	public static final int LOWER_MAX_Y = 34;

	// Middle tier: Beneath the Tundra - Lights Out Corridors (y = 36 .. 64)
	public static final int MID_MIN_Y = 36;
	public static final int MID_FLOOR_Y = 42;
	public static final int MID_CEIL_Y = 46;
	public static final int MID_MAX_Y = 64;

	// Upper tier: Frigid Dim Tundra (y = 68 .. 116)
	public static final int UPPER_MIN_Y = 68;
	public static final int UPPER_BASE_Y = 76;
	public static final int UPPER_RIDGE_MAX_Y = 102;
	public static final int UPPER_MAX_Y = 116;

	// B01 Middle-tier entry buffer room local coordinates within each 160x160 region
	public static final int BUFFER_MIN_X = 75;
	public static final int BUFFER_MAX_X = 85;
	public static final int BUFFER_MIN_Z = 75;
	public static final int BUFFER_MAX_Z = 85;
	public static final int BUFFER_CENTER_X = 80;
	public static final int BUFFER_CENTER_Z = 80;

	/** Return ladder back to Level 5 (warm iron ladder at north wall of buffer room). */
	public static final int RETURN_L5_X = 80;
	public static final int RETURN_L5_Z = 76;

	/** Return dark stairwell door back to Level 4 (south wall of buffer room). */
	public static final int RETURN_L4_X = 80;
	public static final int RETURN_L4_Z = 84;

	/** Vertical skeleton stairwell shaft connecting Middle tier (y=42) to Upper tundra (y=surface). */
	public static final int UP_SHAFT_X = 76;
	public static final int UP_SHAFT_Z = 80;

	/** Vertical skeleton descent shaft connecting Middle tier (y=42) down to Lower catwalk (y=22). */
	public static final int DOWN_SHAFT_X = 84;
	public static final int DOWN_SHAFT_Z = 80;

	public enum Tier {
		LOWER,
		MIDDLE,
		UPPER
	}

	/**
	 * All 18 planned spaces and landmarks across the 3 tiers (docs/5-樓層/012-Level6-熄燈（結構與地標）.md).
	 * Each batch B04..B12 adds its finished spaces to {@link #IMPLEMENTED_SPACES}, which immediately puts them under
	 * automated anti-bareness enforcement in {@code Level6RichnessGuardTest}.
	 */
	public enum SpaceId {
		// Middle tier - Tar Pipe Corridors (B04..B05)
		BOILER_AIRLOCK(Tier.MIDDLE, 42, true),
		TAR_VALVE_CHAMBER(Tier.MIDDLE, 40, true),
		FALLEN_LAMP_CROSSING(Tier.MIDDLE, 45, true),
		EERIE_STAIRWELL_UP(Tier.MIDDLE, 38, true),
		// Middle tier - Anechoic Silent Halls (B05..B07)
		BLOCKED_OFF_HALL(Tier.MIDDLE, 44, true),
		ANECHOIC_OBSERVATION_ROOM(Tier.MIDDLE, 42, true),
		LOST_SQUAD_CAMP(Tier.MIDDLE, 45, true),
		SHIFTING_DEAD_END(Tier.MIDDLE, 46, true),
		TRIPWIRE_CABLE_HALL(Tier.MIDDLE, 40, true),
		QUIETEST_ROOM(Tier.MIDDLE, 45, true),
		FROZEN_BLAST_DOOR_HALL(Tier.MIDDLE, 42, true),
		// Upper tier - Frigid Dim Tundra (B08..B10)
		TUNDRA_VALLEY_SINKHOLE(Tier.UPPER, 100, false),
		FROZEN_ALMOND_LAKE(Tier.UPPER, 100, false),
		SNOW_PICNIC_OUTPOST(Tier.UPPER, 100, false),
		MONOLITH_CLEARING(Tier.UPPER, 100, false),
		// Lower tier - Abyssal Mold Caverns (B11..B12)
		RICKETY_MOLD_CATWALK(Tier.LOWER, 100, false),
		ABYSSAL_CAVE_RIFT_8(Tier.LOWER, 100, false),
		BRIGHT_OCEAN_EXIT_7(Tier.LOWER, 48, true);

		public final Tier tier;
		public final int maxBareFloorPercent;
		public final boolean indoor;

		SpaceId(Tier tier, int maxBareFloorPercent, boolean indoor) {
			this.tier = tier;
			this.maxBareFloorPercent = maxBareFloorPercent;
			this.indoor = indoor;
		}
	}

	/** Spaces that have completed full interior/landmark furnishing (populated progressively across B04..B12). */
	private static final Set<SpaceId> IMPLEMENTED_SPACES = EnumSet.of(
			SpaceId.BOILER_AIRLOCK,
			SpaceId.TAR_VALVE_CHAMBER,
			SpaceId.FALLEN_LAMP_CROSSING,
			SpaceId.EERIE_STAIRWELL_UP,
			SpaceId.BLOCKED_OFF_HALL,
			SpaceId.ANECHOIC_OBSERVATION_ROOM,
			SpaceId.LOST_SQUAD_CAMP,
			SpaceId.SHIFTING_DEAD_END,
			SpaceId.TRIPWIRE_CABLE_HALL,
			SpaceId.QUIETEST_ROOM,
			SpaceId.FROZEN_BLAST_DOOR_HALL,
			SpaceId.TUNDRA_VALLEY_SINKHOLE,
			SpaceId.FROZEN_ALMOND_LAKE,
			SpaceId.SNOW_PICNIC_OUTPOST,
			SpaceId.MONOLITH_CLEARING,
			SpaceId.RICKETY_MOLD_CATWALK,
			SpaceId.ABYSSAL_CAVE_RIFT_8,
			SpaceId.BRIGHT_OCEAN_EXIT_7);

	private Level6Layout() {
	}

	public static Set<SpaceId> implementedSpaces() {
		return Set.copyOf(IMPLEMENTED_SPACES);
	}

	public static Tier tierAt(int y) {
		if (y >= UPPER_MIN_Y) return Tier.UPPER;
		if (y >= MID_MIN_Y) return Tier.MIDDLE;
		return Tier.LOWER;
	}

	public static int regionCoord(int worldCoord) {
		return Math.floorDiv(worldCoord, REGION_SIZE);
	}

	public static int regionOrigin(int worldCoord) {
		return regionCoord(worldCoord) * REGION_SIZE;
	}

	public static boolean inEntryBuffer(int lx, int lz) {
		return lx >= BUFFER_MIN_X && lx <= BUFFER_MAX_X && lz >= BUFFER_MIN_Z && lz <= BUFFER_MAX_Z;
	}

	public static int localCoord(int worldCoord) {
		return Math.floorMod(worldCoord, REGION_SIZE);
	}

	/** Deterministic landing position in the Middle-tier entry buffer room for the region containing (x, z). */
	public static int[] landing(long seed, int x, int z) {
		int rx = regionCoord(x);
		int rz = regionCoord(z);
		if (Level6MonolithAbyss.isAbyssRegion(seed, rx, rz)) {
			return new int[] {
					rx * REGION_SIZE + Level6MonolithAbyss.LANDING_LOCAL_X,
					rz * REGION_SIZE + Level6MonolithAbyss.LANDING_LOCAL_Z
			};
		}
		return new int[] {rx * REGION_SIZE + BUFFER_CENTER_X, rz * REGION_SIZE + BUFFER_CENTER_Z};
	}

	/**
	 * Deterministic undulating ridge-and-valley height for the Upper Tundra tier (y = 70 .. 102).
	 * Guarantees strong relief (never flat plains) with > 3-block local relief per 16x16 chunk.
	 */
	public static int tundraSurfaceY(long seed, int x, int z) {
		int rx = regionCoord(x);
		int rz = regionCoord(z);
		int lx = localCoord(x);
		int lz = localCoord(z);
		double phaseA = ((seed & 0xFFFFL) / 65535.0) * Math.PI * 2.0;
		double phaseB = (((seed >>> 16) & 0xFFFFL) / 65535.0) * Math.PI * 2.0;
		double ridge = Math.sin(x * 0.055 + phaseA) * 7.5
				+ Math.cos(z * 0.048 + phaseB) * 6.5
				+ Math.sin((x + z) * 0.11 + phaseA * 0.5) * 3.5
				+ Math.cos((x - z) * 0.19 - phaseB * 0.5) * 2.2;
		double rawY = Math.clamp(UPPER_BASE_Y + 4.0 + ridge, UPPER_MIN_Y + 2, UPPER_RIDGE_MAX_Y);

		if (Level6MonolithAbyss.isAbyssRegion(seed, rx, rz)) {
			rawY = blendLandmarkBasin(rawY, lx, lz, Level6MonolithAbyss.CENTER_X, Level6MonolithAbyss.CENTER_Z,
					Level6MonolithAbyss.OUTER_RADIUS, Level6MonolithAbyss.OUTER_RADIUS + 14.0,
					Level6MonolithAbyss.UPPER_RIM_Y);
			return (int) Math.round(rawY);
		}

		// Smoothly blend surrounding ridges down into surface landmarks so there are zero sheer rectangular cliff cuts!
		rawY = blendLandmarkBasin(rawY, lx, lz, UP_SHAFT_X, UP_SHAFT_Z, 2.5, 9.0, UPPER_BASE_Y);
		rawY = blendLandmarkBasin(rawY, lx, lz, 79, 51, 7.5, 16.0, UPPER_BASE_Y);   // #04 Eerie Stairwell bunker
		rawY = blendLandmarkBasin(rawY, lx, lz, 31, 31, 13.0, 23.0, UPPER_BASE_Y - 1); // #13 Frozen Almond Lake
		rawY = blendLandmarkBasin(rawY, lx, lz, 120, 30, 8.5, 18.0, UPPER_BASE_Y);  // #14 Snow Picnic Outpost
		if (Level6MonolithAbyss.hasSatelliteMonolith(seed, rx, rz)) {
			rawY = blendLandmarkBasin(rawY, lx, lz, 80, 124, 13.5, 23.0, UPPER_BASE_Y); // #15 Satellite Monolith Clearing
		}
		return (int) Math.round(rawY);
	}

	private static double blendLandmarkBasin(double rawY, int lx, int lz, int cx, int cz,
			double innerRadius, double outerRadius, double targetY) {
		// Only blend when outside pure terrain sampling patch (or smoothly within collar)
		double dist = Math.hypot(lx - cx, lz - cz);
		if (dist >= outerRadius) return rawY;
		if (dist <= innerRadius) return targetY;
		double t = (dist - innerRadius) / (outerRadius - innerRadius);
		double smooth = t * t * (3.0 - 2.0 * t);
		return targetY + (rawY - targetY) * smooth;
	}

	/** Whether (x, z) is the warm return-to-Level-5 ladder inside its region's Middle buffer room. */
	public static boolean isReturnToLevel5Pos(int x, int y, int z) {
		return localCoord(x) == RETURN_L5_X
				&& localCoord(z) == RETURN_L5_Z
				&& y >= MID_FLOOR_Y + 1 && y <= MID_CEIL_Y;
	}

	/** Whether (x, z) is the dark return-to-Level-4 stairwell marker inside its region's Middle buffer room. */
	public static boolean isReturnToLevel4Pos(int x, int y, int z) {
		return localCoord(x) == RETURN_L4_X
				&& localCoord(z) == RETURN_L4_Z
				&& y >= MID_FLOOR_Y + 1 && y <= MID_FLOOR_Y + 2;
	}

	public static long hash(long seed, int a, int b, int salt) {
		long h = seed ^ (a * 0x9E3779B97F4A7C15L) ^ (b * 0xBF58476D1CE4E5B9L) ^ (salt * 0x94D049BB133111EBL);
		h ^= (h >>> 30);
		h *= 0xBF58476D1CE4E5B9L;
		h ^= (h >>> 27);
		h *= 0x94D049BB133111EBL;
		return h ^ (h >>> 31);
	}
}
