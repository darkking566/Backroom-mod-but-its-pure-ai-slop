package dev.noclip.backrooms.level5;

import dev.noclip.backrooms.level5.Level5Plan.CorridorVariant;
import dev.noclip.backrooms.level5.Level5Plan.Edge;
import dev.noclip.backrooms.level5.Level5Plan.PlacedExit;
import dev.noclip.backrooms.level5.Level5Plan.ZoneKind;

/**
 * Pure geometry and query layer for Level 5: turns a {@link Level5Plan} into tile kinds, wall/door slots,
 * variable zone ceiling heights, Boiler Pit/Descent shaft levels, and safe player landing coordinates.
 */
final class Level5Layout {
	static final int FLOOR_Y = 32;
	static final int PIT_FLOOR_Y = 24;
	static final int DESCENT_FLOOR_Y = 10;
	static final int CORRIDOR_HEIGHT = 4;
	static final int COLUMN_HEIGHT = 8;
	static final int CATWALK_HEIGHT = 10;
	static final int BEVERLY_HEIGHT = 12;
	static final int BOILER_WALK_HEIGHT = 3;
	static final int BOILER_MACH_HEIGHT = 7;

	enum Kind {
		AIR,
		WALL,
		DOOR,
		IRON_DOOR,
		EXIT
	}

	record Tile(Kind kind, ZoneKind zone, CorridorVariant variant, int cell, int lx, int lz, int doorDir, PlacedExit exit) {
	}

	private Level5Layout() {
	}

	static long hash(long seed, int x, int z, int salt) {
		long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xBF58476D1CE4E5B9L) ^ (salt * 0x94D049BB133111EBL);
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		return h ^ (h >>> 31);
	}

	static Level5Plan plan(long seed, int x, int z) {
		return Level5Plan.of(seed, Math.floorDiv(x, Level5Plan.SIZE), Math.floorDiv(z, Level5Plan.SIZE));
	}

	static int ceilingHeight(ZoneKind zone) {
		return switch (zone) {
			case BEVERLY -> BEVERLY_HEIGHT;
			case CATWALK -> CATWALK_HEIGHT;
			case COLUMN_LOBBY, DINING, LIBRARY, GRAND_STAIR, PALM_COURT, BANQUET -> COLUMN_HEIGHT;
			case HOTEL_KITCHEN, LAUNDRY_ROOM -> 6;
			case BOILER_MACHINERY, BOILER_PIT, BOILER_ROW, FURNACE_ROOM, HIVE -> BOILER_MACH_HEIGHT;
			case BOILER_WALKWAY, DESCENT -> BOILER_WALK_HEIGHT;
			default -> CORRIDOR_HEIGHT;
		};
	}

	static Tile tile(long seed, int x, int z) {
		Level5Plan plan = plan(seed, x, z);
		int px = Math.floorMod(x, Level5Plan.SIZE), pz = Math.floorMod(z, Level5Plan.SIZE);
		int ci = px / Level5Plan.CELL, cj = pz / Level5Plan.CELL;
		int lx = px % Level5Plan.CELL, lz = pz % Level5Plan.CELL;
		int cell = Level5Plan.cell(ci, cj);
		ZoneKind zone = plan.zones[cell];
		CorridorVariant variant = plan.variants[cell];

		for (PlacedExit pe : plan.exits) {
			if (pe.cell() == cell && isWallSlot(lx, lz, pe.dir())) {
				if (isDoorCenter(lx, lz, pe.dir())) {
					return new Tile(Kind.EXIT, zone, variant, cell, lx, lz, pe.dir(), pe);
				}
				return new Tile(Kind.WALL, zone, variant, cell, lx, lz, -1, null);
			}
		}

		if (zone == ZoneKind.COLUMN_LOBBY || zone == ZoneKind.DINING || zone == ZoneKind.BANQUET) {
			boolean corner = (lx == 0 || lx == Level5Plan.CELL - 1) && (lz == 0 || lz == Level5Plan.CELL - 1);
			if (corner && !touchesOuterRoomWall(plan, cell, ci, cj, lx, lz)) {
				return new Tile(Kind.WALL, zone, variant, cell, lx, lz, -1, null);
			}
		}

		boolean northWall = lz == 0;
		boolean southWall = lz == Level5Plan.CELL - 1;
		boolean westWall = lx == 0;
		boolean eastWall = lx == Level5Plan.CELL - 1;

		if (northWall && !southWall && lx >= 2 && lx <= 4) {
			Tile open = edgePassage(plan, cell, Level5Plan.NORTH, zone, variant, lx, lz, Level5Plan.NORTH);
			if (open != null) return open;
		}
		if (southWall && !northWall && lx >= 2 && lx <= 4) {
			Tile open = edgePassage(plan, cell, Level5Plan.SOUTH, zone, variant, lx, lz, Level5Plan.SOUTH);
			if (open != null) return open;
		}
		if (westWall && !eastWall && lz >= 2 && lz <= 4) {
			Tile open = edgePassage(plan, cell, Level5Plan.WEST, zone, variant, lx, lz, Level5Plan.WEST);
			if (open != null) return open;
		}
		if (eastWall && !westWall && lz >= 2 && lz <= 4) {
			Tile open = edgePassage(plan, cell, Level5Plan.EAST, zone, variant, lx, lz, Level5Plan.EAST);
			if (open != null) return open;
		}

		int rid = plan.roomId[cell];
		if (rid > 0) {
			boolean openN = sameRoom(plan, ci, cj - 1, rid) || plan.edge(cell, Level5Plan.NORTH) == Edge.OPEN;
			boolean openS = sameRoom(plan, ci, cj + 1, rid) || plan.edge(cell, Level5Plan.SOUTH) == Edge.OPEN;
			boolean openW = sameRoom(plan, ci - 1, cj, rid) || plan.edge(cell, Level5Plan.WEST) == Edge.OPEN;
			boolean openE = sameRoom(plan, ci + 1, cj, rid) || plan.edge(cell, Level5Plan.EAST) == Edge.OPEN;

			boolean openOnAllTouchingSides = true;
			if (northWall) openOnAllTouchingSides &= sameRoom(plan, ci, cj - 1, rid) || (openN && lx >= 1 && lx <= 5);
			if (southWall) openOnAllTouchingSides &= sameRoom(plan, ci, cj + 1, rid) || (openS && lx >= 1 && lx <= 5);
			if (westWall) openOnAllTouchingSides &= sameRoom(plan, ci - 1, cj, rid) || (openW && lz >= 1 && lz <= 5);
			if (eastWall) openOnAllTouchingSides &= sameRoom(plan, ci + 1, cj, rid) || (openE && lz >= 1 && lz <= 5);
			if ((northWall || southWall || westWall || eastWall) && openOnAllTouchingSides) {
				if ((northWall && westWall && !sameRoom(plan, ci - 1, cj - 1, rid))
						|| (northWall && eastWall && !sameRoom(plan, ci + 1, cj - 1, rid))
						|| (southWall && westWall && !sameRoom(plan, ci - 1, cj + 1, rid))
						|| (southWall && eastWall && !sameRoom(plan, ci + 1, cj + 1, rid))) {
					return new Tile(Kind.WALL, zone, variant, cell, lx, lz, -1, null);
				}
				return new Tile(Kind.AIR, zone, variant, cell, lx, lz, -1, null);
			}
		}

		if (northWall || southWall || westWall || eastWall) {
			return new Tile(Kind.WALL, zone, variant, cell, lx, lz, -1, null);
		}
		return new Tile(Kind.AIR, zone, variant, cell, lx, lz, -1, null);
	}

	private static Tile edgePassage(Level5Plan plan, int cell, int dir, ZoneKind zone,
			CorridorVariant variant, int lx, int lz, int doorDir) {
		Edge e = plan.edge(cell, dir);
		if (e == Edge.WALL) return null;
		if (e == Edge.OPEN) return new Tile(Kind.AIR, zone, variant, cell, lx, lz, -1, null);
		boolean center = isDoorCenter(lx, lz, dir);
		if (!center) return new Tile(Kind.WALL, zone, variant, cell, lx, lz, -1, null);
		Kind k = e == Edge.IRON_DOOR ? Kind.IRON_DOOR : Kind.DOOR;
		return new Tile(k, zone, variant, cell, lx, lz, doorDir, null);
	}

	/** Library mezzanine railing, in blocks from the room's north-west corner; open where the stairs arrive. */
	static boolean libraryRail(int rx, int rz) {
		boolean ring = (rx == 3 || rx == 17) && rz >= 3 && rz <= 17
				|| (rz == 3 || rz == 17) && rx >= 3 && rx <= 17;
		return ring && !(rx == 10 && rz == 3);
	}

	private static boolean isWallSlot(int lx, int lz, int dir) {
		return switch (dir) {
			case Level5Plan.NORTH -> lz == 0 && lx >= 2 && lx <= 4;
			case Level5Plan.SOUTH -> lz == Level5Plan.CELL - 1 && lx >= 2 && lx <= 4;
			case Level5Plan.WEST -> lx == 0 && lz >= 2 && lz <= 4;
			case Level5Plan.EAST -> lx == Level5Plan.CELL - 1 && lz >= 2 && lz <= 4;
			default -> false;
		};
	}

	private static boolean isDoorCenter(int lx, int lz, int dir) {
		return switch (dir) {
			case Level5Plan.NORTH, Level5Plan.SOUTH -> lx == 3;
			case Level5Plan.WEST, Level5Plan.EAST -> lz == 3;
			default -> false;
		};
	}

	private static boolean sameRoom(Level5Plan plan, int ni, int nj, int rid) {
		if (ni < 0 || ni >= Level5Plan.N || nj < 0 || nj >= Level5Plan.N) return false;
		return plan.roomId[Level5Plan.cell(ni, nj)] == rid;
	}

	private static boolean touchesOuterRoomWall(Level5Plan plan, int cell, int ci, int cj, int lx, int lz) {
		int rid = plan.roomId[cell];
		if (lz == 0 && !sameRoom(plan, ci, cj - 1, rid)) return true;
		if (lz == Level5Plan.CELL - 1 && !sameRoom(plan, ci, cj + 1, rid)) return true;
		if (lx == 0 && !sameRoom(plan, ci - 1, cj, rid)) return true;
		if (lx == Level5Plan.CELL - 1 && !sameRoom(plan, ci + 1, cj, rid)) return true;
		return false;
	}

	/** Whether the cell (world coordinates / 7) hides a hollow wall: about 8 in 100 do. */
	static boolean thinWallCell(long seed, int cellX, int cellZ) {
		return Math.floorMod(hash(seed, cellX, cellZ, 593), 100) < 8;
	}

	/**
	 * Whether the room-number loop can catch someone walking (dx, dz) into this cell: it and the one behind must
	 * be the same plain straight corridor, so that being moved back a cell is hard to notice and never puts anyone in a wall.
	 */
	static boolean loopSpot(long seed, int cellX, int cellZ, int dx, int dz) {
		return plainStraight(seed, cellX, cellZ, dx != 0) && plainStraight(seed, cellX - dx, cellZ - dz, dx != 0);
	}

	static boolean plainStraight(long seed, int cellX, int cellZ, boolean eastWest) {
		int x = cellX * Level5Plan.CELL, z = cellZ * Level5Plan.CELL;
		Level5Plan plan = plan(seed, x, z);
		int c = Level5Plan.cell(Math.floorMod(cellX, Level5Plan.N), Math.floorMod(cellZ, Level5Plan.N));
		if (plan.zones[c] != ZoneKind.MAIN_CORRIDOR || plan.variants[c] != CorridorVariant.NONE
				|| plan.brickedDoorDir[c] >= 0 || Level5PoiPlan.atCell(seed, x, z) != null) return false;
		for (PlacedExit pe : plan.exits) {
			if (pe.cell() == c) return false;
		}
		for (int d = 0; d < 4; d++) {
			boolean along = (d == Level5Plan.EAST || d == Level5Plan.WEST) == eastWest;
			if (plan.edge(c, d) != (along ? Edge.OPEN : Edge.WALL)) return false;
		}
		return true;
	}

	/** Picks a safe unobstructed landing coordinate near (nearX, nearZ) in a plain corridor or Column Lobby. */
	static int[] landing(long seed, int nearX, int nearZ) {
		int rx = Math.floorDiv(nearX, Level5Plan.SIZE), rz = Math.floorDiv(nearZ, Level5Plan.SIZE);
		Level5Plan plan = Level5Plan.of(seed, rx, rz);
		int targetCi = Math.clamp(Math.floorMod(nearX, Level5Plan.SIZE) / Level5Plan.CELL, 0, Level5Plan.N - 1);
		int targetCj = Math.clamp(Math.floorMod(nearZ, Level5Plan.SIZE) / Level5Plan.CELL, 0, Level5Plan.BOILER_START_J - 1);

		int bestCell = -1;
		int bestDist = Integer.MAX_VALUE;
		for (int j = 0; j < Level5Plan.BOILER_START_J; j++) {
			for (int i = 0; i < Level5Plan.N; i++) {
				int c = Level5Plan.cell(i, j);
				ZoneKind z = plan.zones[c];
				if ((z != ZoneKind.MAIN_CORRIDOR && z != ZoneKind.COLUMN_LOBBY)
						|| plan.variants[c] != CorridorVariant.NONE) continue;
				int d = Math.abs(i - targetCi) + Math.abs(j - targetCj);
				if (d < bestDist) {
					bestDist = d;
					bestCell = c;
				}
			}
		}
		if (bestCell < 0) bestCell = Level5Plan.cell(7, 4);
		int ci = bestCell % Level5Plan.N, cj = bestCell / Level5Plan.N;
		return new int[] {
				rx * Level5Plan.SIZE + ci * Level5Plan.CELL + 3,
				rz * Level5Plan.SIZE + cj * Level5Plan.CELL + 3
		};
	}
}
