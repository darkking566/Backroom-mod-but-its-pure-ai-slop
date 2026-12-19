package dev.noclip.backrooms.level13;

/**
 * Pure deterministic layout and zoning rules for Level 13 ("The Boiling Frogs",
 * docs/5-樓層/019b-Level13-溫水煮青蛙.md 二.1–2).
 *
 * <p>Simulates the canonical 290-story apartment tower using three horizontal bands separated by
 * 15,984 blocks (exact multiples of {@link #CELL} = 24), each stacking 16 physical walkable stories
 * ({@link #FLOOR_H} = 5 blocks per story: floor slab + 3-block headroom + dedicated ceiling slab)
 * from {@code y = 16} to {@code y = 96}.
 */
public final class Level13Plan {
	public static final int MIN_Y = 0;
	public static final int HEIGHT = 192;
	public static final int FLOOR_BASE = 16;
	public static final int FLOOR_H = 5;
	public static final int STORIES = 16;
	public static final int TOP_CEILING = FLOOR_BASE + STORIES * FLOOR_H;
	public static final int CELL = 24;

	/**
	 * Three horizontal bands representing 1F–16F, 140F–155F, and 275F–290F.
	 * Anchors are exact multiples of {@link #CELL} (666 * 24 = 15,984).
	 */
	public enum Band {
		GROUND(-15_984, 1),
		MID(15_984, 140),
		HIGH(0, 275);

		private final int anchorX;
		private final int baseFloor;

		Band(int anchorX, int baseFloor) {
			this.anchorX = anchorX;
			this.baseFloor = baseFloor;
		}

		public int anchorX() {
			return anchorX;
		}

		public int baseFloor() {
			return baseFloor;
		}

		public int floorNumber(int story) {
			return baseFloor + Math.max(0, Math.min(STORIES - 1, story));
		}
	}

	public enum ElevatorState {
		WORKING,
		OUT_OF_ORDER,
		GLITCHY,
		JAMMED
	}

	public enum RoomTheme {
		VACANT,
		RESIDENT,
		BNTG_283,
		DIM_GREEN
	}

	public enum Damage {
		INTACT,
		DAMAGED,
		DESTROYED
	}

	public enum Zone {
		CORRIDOR,
		STAIRWELL,
		ELEVATOR,
		WEST_APT,
		EAST_APT
	}

	public enum AptLayout {
		STANDARD,
		FOYER_CLOSET,
		CRAMPED_STUDIO,
		WIDE_SUITE
	}

	public enum LifeStage {
		NEWLY_MOVED_IN,
		LANGUISHING,
		DECADE_VANISHED
	}

	public enum PublicSpace {
		NONE,
		LAUNDRY_ROOM,
		ICE_VENDING_ALCOVE,
		JANITOR_CLOSET,
		MAILBOX_LOBBY
	}

	private Level13Plan() {
	}

	public static Band bandAt(int x) {
		if (x < -8_000) return Band.GROUND;
		if (x >= 8_000) return Band.MID;
		return Band.HIGH;
	}

	public static int floorY(int story) {
		int clamped = Math.max(0, Math.min(STORIES - 1, story));
		return FLOOR_BASE + clamped * FLOOR_H;
	}

	public static int storyFromY(int y) {
		if (y < FLOOR_BASE) return 0;
		int s = (y - FLOOR_BASE) / FLOOR_H;
		return Math.max(0, Math.min(STORIES - 1, s));
	}

	public static int floorNumber(int x, int y) {
		return bandAt(x).floorNumber(storyFromY(y));
	}

	public static int storyForFloor(Band band, int floorNumber) {
		return Math.max(0, Math.min(STORIES - 1, floorNumber - band.baseFloor()));
	}

	/** Cell coordinate along one axis. */
	public static int cellOf(int worldCoord) {
		return Math.floorDiv(worldCoord, CELL);
	}

	/** Band-local cell coordinate relative to the band's anchor so all three bands share clean origins. */
	public static int localCellX(Band band, int worldX) {
		return Math.floorDiv(worldX - band.anchorX(), CELL);
	}

	static long hash(long seed, int a, int b, int c) {
		long h = seed ^ (a * 0x9E3779B97F4A7C15L) ^ (b * 0xBF58476D1CE4E5B9L) ^ (c * 0x94D049BB133111EBL);
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		return h ^ (h >>> 31);
	}

	static double unit(long seed, int a, int b, int c) {
		return ((hash(seed, a, b, c) >>> 11) & ((1L << 53) - 1)) / (double) (1L << 53);
	}

	/**
	 * Whether this 24x24 cell contains a full 16-story stairwell. Central band cells always do so
	 * 277F -> 283F -> 290F is guaranteed walkable by stairs.
	 */
	public static boolean hasStairwell(long seed, int cellX, int cellZ) {
		Band band = bandAt(cellX * CELL);
		int lcx = localCellX(band, cellX * CELL);
		if (Math.abs(lcx) <= 1 && Math.abs(cellZ) <= 1) return true;
		return unit(seed, cellX, cellZ, 101) < 0.45;
	}

	/** Whether this corridor segment is blocked to break endless straight grid monotony far from origin. */
	public static boolean isCorridorBlocked(long seed, int cellX, int cellZ, int story, boolean eastWest) {
		Band band = bandAt(cellX * CELL);
		int lcx = localCellX(band, cellX * CELL);
		// Keep a clean >= 48-block crossroad around every band's anchor for S01 perspective.
		if (Math.abs(lcx) <= 2 && Math.abs(cellZ) <= 2) return false;
		return unit(seed, cellX * 3 + (eastWest ? 1 : 0), cellZ * 3, story + 300) < 0.14;
	}

	public static ElevatorState elevatorState(long seed, int cellX, int cellZ) {
		Band band = bandAt(cellX * CELL);
		int lcx = localCellX(band, cellX * CELL);
		if (lcx == 0 && cellZ == 0) return ElevatorState.WORKING;
		double r = unit(seed, cellX, cellZ, 404);
		if (r < 0.45) return ElevatorState.WORKING;
		if (r < 0.70) return ElevatorState.OUT_OF_ORDER;
		if (r < 0.90) return ElevatorState.GLITCHY;
		return ElevatorState.JAMMED;
	}

	/**
	 * Disaster damage distribution for the 2022 appendix: ~12% destroyed, ~41% damaged in the
	 * mid-level disaster zone and outer 283F wings.
	 */
	public static Damage cellDamage(long seed, int cellX, int cellZ, int story) {
		Band band = bandAt(cellX * CELL);
		int lcx = localCellX(band, cellX * CELL);
		// Keep band anchors (including 277F arrival and 283F core hub) intact.
		if (Math.abs(lcx) <= 1 && Math.abs(cellZ) <= 1) return Damage.INTACT;
		int floor = band.floorNumber(story);
		boolean disasterZone = band == Band.MID || floor == 283;
		if (!disasterZone) {
			return unit(seed, cellX, cellZ, story + 500) < 0.08 ? Damage.DAMAGED : Damage.INTACT;
		}
		double r = unit(seed, cellX, cellZ, story + 550);
		if (r < 0.12) return Damage.DESTROYED;
		if (r < 0.53) return Damage.DAMAGED;
		return Damage.INTACT;
	}

	public static RoomTheme roomTheme(long seed, int cellX, int cellZ, int story, boolean eastApt) {
		Band band = bandAt(cellX * CELL);
		int floor = band.floorNumber(story);
		if (floor == 283) return RoomTheme.BNTG_283;
		if (band == Band.MID && unit(seed, cellX, cellZ, story + 610) < 0.25) return RoomTheme.DIM_GREEN;
		double r = unit(seed, cellX * 2 + (eastApt ? 1 : 0), cellZ, story + 700);
		return r < 0.52 ? RoomTheme.VACANT : RoomTheme.RESIDENT;
	}

	public static AptLayout apartmentLayout(long seed, int cellX, int cellZ, int story, boolean eastApt) {
		Band band = bandAt(cellX * CELL);
		int lcx = localCellX(band, cellX * CELL);
		// Pin 277F Cell (1, 0) to standard non-mirrored for Phase 1 reference tests
		if (band == Band.HIGH && story == storyForFloor(Band.HIGH, 277) && lcx == 1 && cellZ == 0) {
			return AptLayout.STANDARD;
		}
		double r = unit(seed, cellX * 3 + (eastApt ? 1 : 0), cellZ, story + 730);
		if (eastApt) {
			if (r < 0.45) return AptLayout.STANDARD;
			if (r < 0.70) return AptLayout.FOYER_CLOSET;
			if (r < 0.85) return AptLayout.CRAMPED_STUDIO;
			return AptLayout.WIDE_SUITE;
		}
		if (r < 0.52) return AptLayout.STANDARD;
		if (r < 0.80) return AptLayout.FOYER_CLOSET;
		return AptLayout.CRAMPED_STUDIO;
	}

	public static boolean apartmentMirrored(long seed, int cellX, int cellZ, int story, boolean eastApt) {
		if (apartmentLayout(seed, cellX, cellZ, story, eastApt) != AptLayout.STANDARD) return false;
		Band band = bandAt(cellX * CELL);
		int lcx = localCellX(band, cellX * CELL);
		if (band == Band.HIGH && story == storyForFloor(Band.HIGH, 277) && lcx == 1 && cellZ == 0) {
			return false;
		}
		return unit(seed, cellX * 3 + (eastApt ? 1 : 0), cellZ, story + 741) < 0.5;
	}

	public static LifeStage lifeStage(long seed, int cellX, int cellZ, int story, boolean eastApt) {
		Band band = bandAt(cellX * CELL);
		int lcx = localCellX(band, cellX * CELL);
		if (band == Band.HIGH && story == storyForFloor(Band.HIGH, 277) && lcx == 1 && cellZ == 0) {
			return LifeStage.NEWLY_MOVED_IN;
		}
		double r = unit(seed, cellX * 5 + (eastApt ? 2 : 0), cellZ, story + 752);
		if (r < 0.35) return LifeStage.NEWLY_MOVED_IN;
		if (r < 0.72) return LifeStage.LANGUISHING;
		return LifeStage.DECADE_VANISHED;
	}

	public static boolean isDimGreenCorridor(long seed, int cellX, int cellZ, int story) {
		Band band = bandAt(cellX * CELL);
		int lcx = localCellX(band, cellX * CELL);
		if (Math.abs(lcx) <= 1 && Math.abs(cellZ) <= 1) return false;
		return unit(seed, cellX, cellZ, story + 810) < (band == Band.MID ? 0.30 : 0.12);
	}

	/**
	 * Replaces ~14% of non-core, non-exit apartment slots with 4 shared utility spaces
	 * (biasing 1F ground & 283F outer wings toward mailbox lobbies).
	 */
	public static PublicSpace publicSpace(long seed, int cellX, int cellZ, int story, boolean eastApt) {
		Band band = bandAt(cellX * CELL);
		int lcx = localCellX(band, cellX * CELL);
		int floor = band.floorNumber(story);
		// Protect origins, 277F/283F core & showcase scenes, S00 (144F), and any procedural exit door slot.
		if (lcx == 0 && cellZ == 0) return PublicSpace.NONE;
		if (band == Band.HIGH && (floor == 277 || floor == 283) && Math.abs(lcx) <= 1 && Math.abs(cellZ) <= 1) {
			return PublicSpace.NONE;
		}
		if (band == Band.MID && story == 4 && Math.abs(lcx) <= 1 && Math.abs(cellZ) <= 1) {
			return PublicSpace.NONE;
		}
		if (eastApt && (Math.abs(lcx) >= 2 || Math.abs(cellZ) >= 2) && unit(seed, cellX, cellZ, story + 901) < 0.08) {
			return PublicSpace.NONE;
		}

		double r = unit(seed, cellX * 7 + (eastApt ? 1 : 0), cellZ, story + 780);
		if ((band == Band.GROUND && story == 0) || floor == 283) {
			if (r < 0.22) return PublicSpace.MAILBOX_LOBBY;
			if (r < 0.26) return PublicSpace.LAUNDRY_ROOM;
			if (r < 0.30) return PublicSpace.ICE_VENDING_ALCOVE;
			if (r < 0.33) return PublicSpace.JANITOR_CLOSET;
			return PublicSpace.NONE;
		}
		if (r >= 0.145) return PublicSpace.NONE;
		double pick = r / 0.145;
		if (pick < 0.30) return PublicSpace.LAUNDRY_ROOM;
		if (pick < 0.60) return PublicSpace.ICE_VENDING_ALCOVE;
		if (pick < 0.85) return PublicSpace.JANITOR_CLOSET;
		return PublicSpace.MAILBOX_LOBBY;
	}

	public static int publicVariant(long seed, int cellX, int cellZ, int story, boolean eastApt) {
		return unit(seed, cellX * 11 + (eastApt ? 3 : 0), cellZ, story + 791) < 0.5 ? 0 : 1;
	}

	/**
	 * De-gridded clustered collapse mask for 2022 disaster zones: forms jagged diagonal breaches
	 * around 1–2 hashed epicenters per cell instead of periodic modulo holes.
	 */
	public static boolean isClusterBreach(long seed, int cellX, int cellZ, int story, int lx, int lz, int dy) {
		long h = hash(seed, cellX * 13 + story, cellZ * 17, 940 + dy);
		int c1x = 4 + (int) Math.floorMod(h, 17);
		int c1z = 4 + (int) Math.floorMod(h >>> 8, 17);
		int c2x = 5 + (int) Math.floorMod(h >>> 16, 15);
		int c2z = 5 + (int) Math.floorMod(h >>> 24, 15);
		int dx1 = lx - c1x, dz1 = lz - c1z;
		int dx2 = lx - c2x, dz2 = lz - c2z;
		int d1 = dx1 * dx1 + dz1 * dz1 + Math.abs(dx1 - dz1);
		int d2 = dx2 * dx2 + dz2 * dz2 + Math.abs(dx2 + dz2);
		int radius = (dy == 0 || dy == 4) ? 5 : 8;
		return Math.min(d1, d2) <= radius;
	}

	/** Deterministic cluster center offset for ground debris/rebar inside damaged or destroyed rooms. */
	public static boolean isClusterDebris(long seed, int cellX, int cellZ, int story, int lx, int lz) {
		long h = hash(seed, cellX * 19 + story, cellZ * 23, 965);
		int cx = 4 + (int) Math.floorMod(h, 17);
		int cz = 5 + (int) Math.floorMod(h >>> 10, 16);
		int dx = lx - cx, dz = lz - cz;
		return (dx * dx + dz * dz) <= 6 && (((h >>> 20) + lx * 3L + lz) & 3L) == 0L;
	}

	public static Zone zoneAt(int lx, int lz) {
		if (lx <= 2 || lz <= 2) return Zone.CORRIDOR;
		if (lx <= 7 && lz <= 7) return Zone.STAIRWELL;
		if (lx >= 8 && lx <= 11 && lz <= 7) return Zone.ELEVATOR;
		if (lx <= 11) return Zone.WEST_APT;
		return Zone.EAST_APT;
	}
}
