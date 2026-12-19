package dev.noclip.backrooms.level13_fd;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Pure deterministic layout math for Level 13_fd ("The Illusion Greenhouse",
 * docs/5-樓層/019c-Level13_fd-幻境溫室.md).
 *
 * <p>Has zero Minecraft block-registry dependencies so unit tests can inspect layout and
 * staggering guarantees directly.
 */
public final class Level13FdPlan {
	public static final int MIN_Y = 0;
	public static final int HEIGHT = 256;
	public static final int DECK_Y = 128;
	public static final int VOID_Y = 80;
	public static final int CELL = 32;
	public static final int CENTER = 16;
	public static final int CORRIDOR_MIN = 13;
	public static final int CORRIDOR_MAX = 19;
	public static final int STAGGER_MIN_BLOCKS = 300;
	public static final int STAGGER_MAX_BLOCKS = 500;
	/** Macro-region side length in cells (6x6 = 192x192 blocks) housing one 2x2 landmark. */
	public static final int LANDMARK_REGION = 6;

	public enum LandmarkKind {
		/** 64x64 floating wedding glass rotunda with colossal tree & 2-story gallery (dy up to +34). */
		ROTUNDA("rotunda", 34),
		/** 64x64 suspended circular glass sky-ring over fog abyss with northeast breach (dy up to +24). */
		SKY_RING("sky_ring", 24),
		/** 64x64 windowless 2-story warm-wood blank florist galleria refuge (dy up to +18). */
		FLORIST_GALLERIA("galleria", 18);

		public final String id;
		public final int maxDy;

		LandmarkKind(String id, int maxDy) {
			this.id = id;
			this.maxDy = maxDy;
		}

		public static @Nullable LandmarkKind byId(String id) {
			if (id == null) return null;
			for (LandmarkKind kind : values()) {
				if (kind.id.equalsIgnoreCase(id)) return kind;
			}
			return null;
		}
	}

	public record LandmarkPlacement(LandmarkKind kind, int anchorCellX, int anchorCellZ) {
		public int minBlockX() {
			return anchorCellX * CELL;
		}

		public int minBlockZ() {
			return anchorCellZ * CELL;
		}

		public boolean containsCell(int cx, int cz) {
			return cx >= anchorCellX && cx <= anchorCellX + 1 && cz >= anchorCellZ && cz <= anchorCellZ + 1;
		}
	}

	public enum SpaceKind {
		/** Main linear glasshouse corridor (56%). */
		CORRIDOR("corridor"),
		/** Event banquet hall with long tables and leftover plates (15%). */
		BANQUET("banquet"),
		/** Blocked machine chamber with walkable glass wrap-around bypass (10%). */
		MACHINE_WALL("machine"),
		/** Suspended transparent glass sky bridge overlooking fog void (10%). */
		SKY_BRIDGE("bridge"),
		/** Windowless enclosed blank florist shop; suppresses illusions (6%). */
		FLOWER_SHOP("shop"),
		/** Empty unlived-in ghost outpost shell (3%). */
		GHOST_OUTPOST("outpost");

		public final String id;

		SpaceKind(String id) {
			this.id = id;
		}

		public static @Nullable SpaceKind byId(String id) {
			if (id == null) return null;
			for (SpaceKind kind : values()) {
				if (kind.id.equalsIgnoreCase(id)) return kind;
			}
			return null;
		}
	}

	private Level13FdPlan() {
	}

	public static int cellOf(int coord) {
		return Math.floorDiv(coord, CELL);
	}

	public static int localOf(int coord) {
		return Math.floorMod(coord, CELL);
	}

	/** 64-bit SplitMix64 hash for deterministic per-cell variation. */
	public static long cellHash(long seed, int cellX, int cellZ) {
		long z = seed ^ (cellX * 0x9E3779B97F4A7C15L) ^ (cellZ * 0xBF58476D1CE4E5B9L);
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	public static int hashBucket(long seed, int x, int y, int z, int mod) {
		long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xD1B54A32D192ED03L) ^ (z * 0xBF58476D1CE4E5B9L);
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		h = h ^ (h >>> 31);
		return Math.floorMod((int) (h >>> 32), mod);
	}

	/**
	 * Determines which of the six space kinds occupies cell {@code (cellX, cellZ)}.
	 * Origin and its four cardinal neighbors are guaranteed {@link SpaceKind#CORRIDOR}
	 * so arrivals always enjoy at least 64 blocks of unobstructed main glasshouse corridor.
	 */
	public static SpaceKind spaceAt(long seed, int cellX, int cellZ) {
		if (Math.abs(cellX) + Math.abs(cellZ) <= 1) {
			return SpaceKind.CORRIDOR;
		}
		int bucket = Math.floorMod((int) (cellHash(seed, cellX, cellZ) >>> 32), 100);
		if (bucket < 56) return SpaceKind.CORRIDOR;
		if (bucket < 71) return SpaceKind.BANQUET;
		if (bucket < 81) return SpaceKind.MACHINE_WALL;
		if (bucket < 91) return SpaceKind.SKY_BRIDGE;
		if (bucket < 97) return SpaceKind.FLOWER_SHOP;
		return SpaceKind.GHOST_OUTPOST;
	}

	/** Deterministic variant index (0, 1, or 2) for any cell. */
	public static int spaceVariant(long seed, int cellX, int cellZ) {
		return Math.floorMod((int) (cellHash(seed ^ 0x56A1_1A47L, cellX, cellZ) >>> 32), 3);
	}

	/**
	 * Determines whether cell {@code (cellX, cellZ)} belongs to a 2x2-cell (64x64) monumental landmark.
	 * Each {@value #LANDMARK_REGION}x{@value #LANDMARK_REGION} macro-region places exactly one landmark
	 * with local anchor {@code (ox, oz)} in {@code [1..3]}, guaranteeing zero overlap with origin
	 * {@code (0,0)} or its 4 cardinal neighbors for every seed.
	 */
	public static @Nullable LandmarkPlacement landmarkAt(long seed, int cellX, int cellZ) {
		int rx = Math.floorDiv(cellX, LANDMARK_REGION);
		int rz = Math.floorDiv(cellZ, LANDMARK_REGION);
		int ox = 1 + hashBucket(seed ^ 0x13FD_4A1D_0001L, rx, 1, rz, 3);
		int oz = 1 + hashBucket(seed ^ 0x13FD_4A1D_0001L, rx, 2, rz, 3);
		int ax = rx * LANDMARK_REGION + ox;
		int az = rz * LANDMARK_REGION + oz;
		if (cellX >= ax && cellX <= ax + 1 && cellZ >= az && cellZ <= az + 1) {
			int seedShift = Math.floorMod((int) (seed ^ (seed >>> 32)), 3);
			LandmarkKind kind = LandmarkKind.values()[Math.floorMod(rx + 2 * rz + seedShift, 3)];
			return new LandmarkPlacement(kind, ax, az);
		}
		return null;
	}

	/** Maximum world Y generated for a cell (tall landmarks extend above {@code DECK_Y + 9}). */
	public static int maxYForCell(long seed, int cellX, int cellZ) {
		LandmarkPlacement lm = landmarkAt(seed, cellX, cellZ);
		return lm != null ? DECK_Y + lm.kind().maxDy : DECK_Y + 9;
	}

	/** Spiral-searches macro-regions for the nearest landmark matching {@code kind}. */
	public static @Nullable LandmarkPlacement findNearestLandmark(long seed, int fromCellX, int fromCellZ,
			LandmarkKind kind, int maxRegionRadius) {
		int baseRx = Math.floorDiv(fromCellX, LANDMARK_REGION);
		int baseRz = Math.floorDiv(fromCellZ, LANDMARK_REGION);
		for (int r = 0; r <= maxRegionRadius; r++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (r > 0 && Math.abs(dx) != r && Math.abs(dz) != r) continue;
					int rx = baseRx + dx;
					int rz = baseRz + dz;
					int seedShift = Math.floorMod((int) (seed ^ (seed >>> 32)), 3);
					LandmarkKind k = LandmarkKind.values()[Math.floorMod(rx + 2 * rz + seedShift, 3)];
					if (k != kind) continue;
					int ox = 1 + hashBucket(seed ^ 0x13FD_4A1D_0001L, rx, 1, rz, 3);
					int oz = 1 + hashBucket(seed ^ 0x13FD_4A1D_0001L, rx, 2, rz, 3);
					return new LandmarkPlacement(k, rx * LANDMARK_REGION + ox, rz * LANDMARK_REGION + oz);
				}
			}
		}
		return null;
	}

	/** Safe walkable vista standing position facing the focal centerpiece of a 64x64 landmark. */
	public static double[] safeLandmarkVisitPosition(LandmarkPlacement lm) {
		double minX = lm.minBlockX();
		double minZ = lm.minBlockZ();
		double y = DECK_Y + 1.0;
		return switch (lm.kind()) {
			case ROTUNDA -> new double[] {minX + 31.5, y, minZ + 47.5};
			case SKY_RING -> new double[] {minX + 31.5, y, minZ + 49.5};
			case FLORIST_GALLERIA -> new double[] {minX + 31.5, y, minZ + 47.5};
		};
	}

	/** Spiral-searches for the nearest cell matching {@code kind} within {@code maxRadius}. */
	public static int @Nullable [] findNearestSpace(long seed, int fromCellX, int fromCellZ, SpaceKind kind, int maxRadius) {
		return findNearestSpaceVariant(seed, fromCellX, fromCellZ, kind, -1, maxRadius);
	}

	/**
	 * Spiral-searches for the nearest cell matching {@code kind} and optional {@code variant}
	 * ({@code -1} matches any variant).
	 */
	public static int @Nullable [] findNearestSpaceVariant(long seed, int fromCellX, int fromCellZ,
			SpaceKind kind, int variant, int maxRadius) {
		if (matches(seed, fromCellX, fromCellZ, kind, variant)) {
			return new int[] {fromCellX, fromCellZ};
		}
		for (int r = 1; r <= maxRadius; r++) {
			for (int dx = -r; dx <= r; dx++) {
				int dzTop = -r;
				int dzBot = r;
				if (matches(seed, fromCellX + dx, fromCellZ + dzTop, kind, variant)) {
					return new int[] {fromCellX + dx, fromCellZ + dzTop};
				}
				if (matches(seed, fromCellX + dx, fromCellZ + dzBot, kind, variant)) {
					return new int[] {fromCellX + dx, fromCellZ + dzBot};
				}
			}
			for (int dz = -r + 1; dz <= r - 1; dz++) {
				int dxLeft = -r;
				int dxRight = r;
				if (matches(seed, fromCellX + dxLeft, fromCellZ + dz, kind, variant)) {
					return new int[] {fromCellX + dxLeft, fromCellZ + dz};
				}
				if (matches(seed, fromCellX + dxRight, fromCellZ + dz, kind, variant)) {
					return new int[] {fromCellX + dxRight, fromCellZ + dz};
				}
			}
		}
		return null;
	}

	private static boolean matches(long seed, int cx, int cz, SpaceKind kind, int variant) {
		if (landmarkAt(seed, cx, cz) != null) return false;
		if (spaceAt(seed, cx, cz) != kind) return false;
		return variant < 0 || spaceVariant(seed, cx, cz) == variant;
	}

	/** Safe world center standing position on deck for a cell. */
	public static double[] arrivalCenter(int cellX, int cellZ) {
		return new double[] {cellX * CELL + CENTER + 0.5, DECK_Y + 1.0, cellZ * CELL + CENTER + 0.5};
	}

	/** Safe standing position for visiting a specific space kind without spawning inside tables or walls. */
	public static double[] safeVisitPosition(int cellX, int cellZ, SpaceKind kind) {
		double baseX = cellX * CELL;
		double baseZ = cellZ * CELL;
		double y = DECK_Y + 1.0;
		return switch (kind) {
			case CORRIDOR, SKY_BRIDGE -> new double[] {baseX + CENTER + 0.5, y, baseZ + CENTER + 0.5};
			case BANQUET -> new double[] {baseX + CENTER + 0.5, y, baseZ + 9.5};
			case MACHINE_WALL -> new double[] {baseX + CENTER + 0.5, y, baseZ + 10.5};
			case FLOWER_SHOP, GHOST_OUTPOST -> new double[] {baseX + CENTER + 0.5, y, baseZ + 12.5};
		};
	}

	/**
	 * Picks an arrival {@link SpaceKind#CORRIDOR} cell respecting the forced-isolation effect:
	 * first entrant lands at {@code (0, 0)}; later entrants are staggered at least
	 * {@value #STAGGER_MIN_BLOCKS} blocks away from every occupied cell, preferring the
	 * {@value #STAGGER_MIN_BLOCKS}–{@value #STAGGER_MAX_BLOCKS} block ring.
	 */
	public static int[] pickStaggeredCell(long seed, List<int[]> occupiedCells) {
		if (occupiedCells.isEmpty()) {
			return new int[] {0, 0};
		}
		int[] fallback = null;
		int maxRadius = Math.max(48, 24 + occupiedCells.size() * 14);
		for (int r = 10; r <= maxRadius; r++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
					if (landmarkAt(seed, dx, dz) != null) continue;
					if (spaceAt(seed, dx, dz) != SpaceKind.CORRIDOR) continue;
					double minDist = Double.POSITIVE_INFINITY;
					for (int[] occ : occupiedCells) {
						double dist = Math.hypot((dx - occ[0]) * (double) CELL, (dz - occ[1]) * (double) CELL);
						if (dist < minDist) minDist = dist;
					}
					if (minDist >= STAGGER_MIN_BLOCKS) {
						if (minDist <= STAGGER_MAX_BLOCKS) {
							return new int[] {dx, dz};
						}
						if (fallback == null) {
							fallback = new int[] {dx, dz};
						}
					}
				}
			}
			if (fallback != null && r > 20) {
				return fallback;
			}
		}
		if (fallback != null) return fallback;
		int step = occupiedCells.size() * 12;
		return new int[] {step, 0};
	}
}
