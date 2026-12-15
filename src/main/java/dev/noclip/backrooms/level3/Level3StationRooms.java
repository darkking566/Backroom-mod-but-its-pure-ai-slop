package dev.noclip.backrooms.level3;

import dev.noclip.backrooms.level3.Level3Halls.Piece;
import dev.noclip.backrooms.level3.Level3Halls.Thing;
import dev.noclip.backrooms.level3.Level3Layout.Kind;
import dev.noclip.backrooms.level3.Level3Layout.Tile;
import dev.noclip.backrooms.level3.Level3Plan.Hall;
import dev.noclip.backrooms.level3.Level3Plan.HallKind;

/**
 * Pure-logic layout and variant planner for Level 3 Phase 1 realistic power-station halls
 * (CONTROL_ROOM, TRANSFORMER_BAY, PUMP_ROOM). Must NOT import any net.minecraft.* classes so JUnit tests run standalone.
 */
final class Level3StationRooms {
	static final int FLOOR_DUSTY = 0;
	static final int FLOOR_CONTROL = 1;
	static final int FLOOR_GRATE = 2;
	static final int FLOOR_HAZARD = 3;
	static final int FLOOR_ACID = 4;
	static final int FLOOR_RUBBER = 5;

	private static final int VARIANT_SALT = 331;
	private static final int CORRIDOR_LOW_SALT = 353;
	private static final int CORRIDOR_HIGH_SALT = 359;

	static final int PROP_NONE = 0;
	static final int PROP_ESTOP = 1;
	static final int PROP_EXTINGUISHER = 2;
	static final int PROP_MIRROR = 3;
	static final int PROP_BREAKER = 4;
	static final int PROP_BEACON = 5;

	private Level3StationRooms() {
	}

	static boolean isPhase1Room(HallKind kind) {
		return kind == HallKind.CONTROL_ROOM || kind == HallKind.TRANSFORMER_BAY || kind == HallKind.PUMP_ROOM;
	}

	static boolean isPhase2Room(HallKind kind) {
		return kind == HallKind.WORKSHOP || kind == HallKind.LOCKER_ROOM || kind == HallKind.BATTERY_ROOM;
	}

	static boolean isStationRoom(HallKind kind) {
		return isPhase1Room(kind) || isPhase2Room(kind);
	}

	static int variant(long seed, int rx, int rz, Hall hall) {
		return Math.floorMod(Level3Layout.hash(seed, rx * 31 + hall.i(), rz * 31 + hall.j(), VARIANT_SALT), 3);
	}

	static int floorKind(long seed, int rx, int rz, Hall hall, int u, int v) {
		if (hall.kind() == HallKind.BOILER && variant(seed, rx, rz, hall) == 1) {
			int w = Level3Halls.width(hall), d = Level3Halls.depth(hall);
			boolean nearFirst = u >= 1 && u <= 4 && v >= 1 && v <= 4;
			boolean nearSecond = u >= w - 5 && u <= w - 2 && v >= d - 5 && v <= d - 2;
			return (nearFirst || nearSecond) ? FLOOR_HAZARD : FLOOR_DUSTY;
		}
		return floorKind(hall, u, v);
	}

	/**
	 * Deterministic wall-mounted corridor detail selector.
	 * Strictly restricted to roomy passages (clearance >= 3) with an adjacent solid wall (against >= 0).
	 */
	static int corridorProp(long seed, int x, int z, int h, int clearance, int against) {
		if (clearance < 3 || against < 0) return PROP_NONE;
		if (h == 2) {
			int r = Math.floorMod(Level3Layout.hash(seed, x, z, CORRIDOR_LOW_SALT), 100);
			if (r < 4) return PROP_BREAKER;
			if (r < 7) return PROP_ESTOP;
			if (r < 10) return PROP_EXTINGUISHER;
			return PROP_NONE;
		}
		if (h == 3) {
			int r = Math.floorMod(Level3Layout.hash(seed, x, z, CORRIDOR_HIGH_SALT), 100);
			if (r < 5) return PROP_MIRROR;
			if (r < 8) return PROP_BEACON;
			return PROP_NONE;
		}
		return PROP_NONE;
	}

	/** Avoid placing wall-mounted props on passage tiles right next to a HALL_GAP doorway lintel. */
	static boolean isNearAnyHallGap(long seed, int x, int z) {
		for (int d = 0; d < 4; d++) {
			if (Level3Layout.tile(seed, x + Level3Plan.DX[d], z + Level3Plan.DZ[d]).kind() == Kind.HALL_GAP) {
				return true;
			}
		}
		return false;
	}

	static int signKind(HallKind kind) {
		return switch (kind) {
			case CONTROL_ROOM -> 0;
			case TRANSFORMER_BAY -> 1;
			case PUMP_ROOM -> 2;
			case GENERATOR -> 3;
			case BOILER -> 4;
			case ASSEMBLY -> 5;
			case WORKSHOP -> 6;
			case LOCKER_ROOM -> 7;
			case BATTERY_ROOM -> 8;
			default -> -1;
		};
	}

	static int floorKind(Hall hall, int u, int v) {
		int w = Level3Halls.width(hall), d = Level3Halls.depth(hall);
		return switch (hall.kind()) {
			case CONTROL_ROOM -> FLOOR_CONTROL;
			case TRANSFORMER_BAY -> {
				int cu = w / 2 - 1, cv = d / 2 - 1;
				if (u >= cu - 1 && u <= cu + 2 && v >= cv - 1 && v <= cv + 2) yield FLOOR_HAZARD;
				if (u == 0 || u == w - 1 || v == 0 || v == d - 1 || u == cu - 2 || u == cu + 3) yield FLOOR_GRATE;
				yield FLOOR_DUSTY;
			}
			case PUMP_ROOM -> {
				boolean onLeftPad = u >= 1 && u <= 5;
				boolean onRightPad = w >= 14 && u >= w - 6 && u <= w - 2;
				boolean padRow = (v >= 1 && v <= 3) || (v >= d - 4 && v <= d - 2);
				if ((onLeftPad || onRightPad) && padRow) yield FLOOR_HAZARD;
				if (v == d / 2 - 1 || v == d / 2 || u == 0 || u == w - 1) yield FLOOR_GRATE;
				yield FLOOR_DUSTY;
			}
			case WORKSHOP -> ((u >= 2 && u <= 5 && v >= 2 && v <= 4) || (u >= w - 4 && u <= w - 2 && v >= d - 4 && v <= d - 2))
					? FLOOR_RUBBER : FLOOR_DUSTY;
			case LOCKER_ROOM -> (u >= 2 && u <= w - 3 && v >= 2 && v <= d - 3) ? FLOOR_CONTROL : FLOOR_DUSTY;
			case BATTERY_ROOM -> {
				if ((u == 3 || u == 6) && v >= 2 && v <= 5) yield FLOOR_RUBBER;
				yield (u == 0 || u == w - 1) ? FLOOR_GRATE : FLOOR_ACID;
			}
			default -> FLOOR_DUSTY;
		};
	}

	/** Picks one non-primary-gap perimeter wall of a CONTROL_ROOM for the wire-glass observation window. */
	static int controlWindowSide(long seed, Level3Plan plan, Hall hall) {
		int northGaps = countSideGaps(plan, hall, Level3Plan.NORTH);
		int boardSide = northGaps == 0 ? Level3Plan.NORTH : Level3Plan.SOUTH;
		int bestSide = Level3Plan.EAST;
		int bestScore = Integer.MIN_VALUE;
		for (int side : new int[] {Level3Plan.EAST, Level3Plan.WEST, Level3Plan.SOUTH, Level3Plan.NORTH}) {
			int gaps = countSideGaps(plan, hall, side);
			int roomy = countSideRoomy(plan, hall, side);
			int score = (gaps == 0 ? 100 : -gaps * 50) + roomy * 10
					+ (side == Level3Plan.EAST || side == Level3Plan.WEST ? 30 : 0)
					- (side == boardSide ? 80 : 0);
			if (score > bestScore) {
				bestScore = score;
				bestSide = side;
			}
		}
		return bestSide;
	}

	private static int countSideGaps(Level3Plan plan, Hall hall, int side) {
		int gaps = 0;
		if (side == Level3Plan.NORTH || side == Level3Plan.SOUTH) {
			int lz = side == Level3Plan.NORTH ? hall.z0() : hall.z1();
			int cj = (lz + Level3Plan.DZ[side]) / Level3Plan.CELL;
			for (int ci = hall.i(); ci < hall.i() + hall.w(); ci++) {
				int mc = Level3Plan.cell(ci, cj);
				if (plan.hallOf[mc] < 0 && plan.edge(mc, Level3Plan.opposite(side)) == Level3Plan.Edge.HALL) gaps++;
			}
		} else {
			int lx = side == Level3Plan.WEST ? hall.x0() : hall.x1();
			int ci = (lx + Level3Plan.DX[side]) / Level3Plan.CELL;
			for (int cj = hall.j(); cj < hall.j() + hall.h(); cj++) {
				int mc = Level3Plan.cell(ci, cj);
				if (plan.hallOf[mc] < 0 && plan.edge(mc, Level3Plan.opposite(side)) == Level3Plan.Edge.HALL) gaps++;
			}
		}
		return gaps;
	}

	private static int countSideRoomy(Level3Plan plan, Hall hall, int side) {
		int roomy = 0;
		if (side == Level3Plan.NORTH || side == Level3Plan.SOUTH) {
			int lz = side == Level3Plan.NORTH ? hall.z0() : hall.z1();
			int cj = (lz + Level3Plan.DZ[side]) / Level3Plan.CELL;
			for (int ci = hall.i(); ci < hall.i() + hall.w(); ci++) {
				int mc = Level3Plan.cell(ci, cj);
				if (plan.hallOf[mc] < 0 && plan.profile(ci, cj).clearance >= 3) roomy++;
			}
		} else {
			int lx = side == Level3Plan.WEST ? hall.x0() : hall.x1();
			int ci = (lx + Level3Plan.DX[side]) / Level3Plan.CELL;
			for (int cj = hall.j(); cj < hall.j() + hall.h(); cj++) {
				int mc = Level3Plan.cell(ci, cj);
				if (plan.hallOf[mc] < 0 && plan.profile(ci, cj).clearance >= 3) roomy++;
			}
		}
		return roomy;
	}

	/** Whether this HALL_WALL column of a CONTROL_ROOM is a wire-glass window block (at h == 2 or 3). */
	static boolean isControlWindowAt(long seed, Hall hall, int x, int z, int outSide) {
		if (hall.kind() != HallKind.CONTROL_ROOM || outSide < 0 || outSide > 3) return false;
		int rx = Math.floorDiv(x, Level3Plan.SIZE), rz = Math.floorDiv(z, Level3Plan.SIZE);
		Level3Plan plan = Level3Plan.of(seed, rx, rz);
		if (controlWindowSide(seed, plan, hall) != outSide) return false;
		int lx = Math.floorMod(x, Level3Plan.SIZE), lz = Math.floorMod(z, Level3Plan.SIZE);
		int along = (outSide == Level3Plan.NORTH || outSide == Level3Plan.SOUTH) ? lx : lz;
		int minAlong = (outSide == Level3Plan.NORTH || outSide == Level3Plan.SOUTH) ? hall.x0() : hall.z0();
		int maxAlong = (outSide == Level3Plan.NORTH || outSide == Level3Plan.SOUTH) ? hall.x1() : hall.z1();
		if (along < minAlong + 2 || along > maxAlong - 2) return false;
		int mod = Math.floorMod(along, Level3Plan.CELL);
		return mod == 2 || mod == 3;
	}

	/**
	 * For a maze Tile.WALL column (x, z), checks whether opening h == 2..3 creates a recessed sightline window
	 * straight into a CONTROL_ROOM's wire-glass observation wall from an adjacent roomy corridor (clearance >= 3).
	 */
	static boolean isControlWindowRecess(long seed, int x, int z) {
		for (int d = 0; d < 4; d++) {
			int gx = x + Level3Plan.DX[d], gz = z + Level3Plan.DZ[d];
			Tile glassCandidate = Level3Layout.tile(seed, gx, gz);
			if (glassCandidate.kind() == Kind.HALL_WALL
					&& glassCandidate.hall() != null
					&& isControlWindowAt(seed, glassCandidate.hall(), gx, gz, glassCandidate.dir())) {
				// Moving opposite d goes into the maze cell: 1 or 2 steps must reach a roomy FLOOR.
				int opp = Level3Plan.opposite(d);
				Tile step1 = Level3Layout.tile(seed, x + Level3Plan.DX[opp], z + Level3Plan.DZ[opp]);
				if (step1.kind() == Kind.FLOOR && step1.clearance() >= 3) return true;
				if (step1.kind() == Kind.WALL) {
					Tile step2 = Level3Layout.tile(seed, x + Level3Plan.DX[opp] * 2, z + Level3Plan.DZ[opp] * 2);
					if (step2.kind() == Kind.FLOOR && step2.clearance() >= 3) return true;
				}
			}
			// Also handle 2-deep recess for NORMAL (2-wide) cells: x is at step1 (between outer wall and floor).
			int gx2 = x + Level3Plan.DX[d] * 2, gz2 = z + Level3Plan.DZ[d] * 2;
			Tile stepOuter = Level3Layout.tile(seed, gx, gz);
			Tile glassCandidate2 = Level3Layout.tile(seed, gx2, gz2);
			if (stepOuter.kind() == Kind.WALL
					&& glassCandidate2.kind() == Kind.HALL_WALL
					&& glassCandidate2.hall() != null
					&& isControlWindowAt(seed, glassCandidate2.hall(), gx2, gz2, glassCandidate2.dir())) {
				int opp = Level3Plan.opposite(d);
				Tile floorTile = Level3Layout.tile(seed, x + Level3Plan.DX[opp], z + Level3Plan.DZ[opp]);
				if (floorTile.kind() == Kind.FLOOR && floorTile.clearance() >= 3) return true;
			}
		}
		return false;
	}

	/** Whether a wall-mounted corridor column sits directly on a CONTROL_ROOM window recess (skip hanging boxes/pipes). */
	static boolean isFacingControlWindow(long seed, int x, int z, int wallDir) {
		if (wallDir < 0) return false;
		return isControlWindowRecess(seed, x + Level3Plan.DX[wallDir], z + Level3Plan.DZ[wallDir]);
	}

	static Piece at(long seed, Hall hall, int u, int v, int h, int x, int z, boolean gap) {
		if (gap && h <= 3) return Piece.AIR;
		int rx = Math.floorDiv(x, Level3Plan.SIZE), rz = Math.floorDiv(z, Level3Plan.SIZE);
		int variant = variant(seed, rx, rz, hall);
		int w = Level3Halls.width(hall), d = Level3Halls.depth(hall);
		int x0 = rx * Level3Plan.SIZE + hall.x0() + 1;
		int z0 = rz * Level3Plan.SIZE + hall.z0() + 1;
		return switch (hall.kind()) {
			case CONTROL_ROOM -> controlRoom(seed, hall, variant, u, v, h, w, d, x0, z0, gap);
			case TRANSFORMER_BAY -> transformerBay(seed, hall, variant, u, v, h, w, d, x0, z0, gap);
			case PUMP_ROOM -> pumpRoom(seed, hall, variant, u, v, h, w, d, x0, z0, gap);
			case WORKSHOP -> workshop(seed, hall, variant, u, v, h, w, d, x0, z0, gap);
			case LOCKER_ROOM -> lockerRoom(seed, hall, variant, u, v, h, w, d, x0, z0, gap);
			case BATTERY_ROOM -> batteryRoom(seed, hall, variant, u, v, h, w, d, x0, z0, gap);
			default -> Piece.AIR;
		};
	}

	private static boolean colGap(long seed, Hall hall, int x0, int z0, int u, int v) {
		return Level3Layout.nearGap(seed, hall, x0 + u, z0 + v);
	}

	private static Piece ceilingLight(int variant, int u, int v, int w, int d) {
		boolean grid = (u == 1 || u == w - 2 || u == w / 2) && (v == 2 || v == d - 2 || v == d / 2);
		if (!grid) return Piece.AIR;
		return switch (variant) {
			case 1 -> Piece.of((u + v) % 2 == 0 ? Thing.FLICKERING_LIGHT : Thing.BRIGHT_LIGHT);
			case 2 -> Piece.of((u == w / 2 && v == d / 2) || (u == 1 && v == 2) ? Thing.BULB : Thing.DIM_LIGHT);
			default -> Piece.of(Thing.BRIGHT_LIGHT);
		};
	}

	private static Piece controlRoom(long seed, Hall hall, int variant, int u, int v, int h, int w, int d,
			int x0, int z0, boolean gap) {
		if (h == Level3Halls.HEIGHT) {
			if (v == 1) return Piece.of(Thing.CABLE_TRAY);
			return ceilingLight(variant, u, v, w, d);
		}

		// Pick north wall (v == 0) for grid board unless blocked by a gap, then fall back to south wall (v == d - 1).
		int cu = w / 2;
		boolean northClear = !colGap(seed, hall, x0, z0, cu - 2, 0)
				&& !colGap(seed, hall, x0, z0, cu - 1, 0)
				&& !colGap(seed, hall, x0, z0, cu, 0)
				&& !colGap(seed, hall, x0, z0, cu + 1, 0);
		int boardV = northClear ? 0 : d - 1;
		int boardFacing = northClear ? Level3Plan.SOUTH : Level3Plan.NORTH;

		if (v == boardV && u >= cu - 2 && u <= cu + 1 && !gap) {
			if (h == 2 || h == 3) {
				int idx = u - (cu - 2);
				int shape = northClear
						? (idx == 0 ? 1 : idx == 3 ? 3 : 2)
						: (idx == 3 ? 1 : idx == 0 ? 3 : 2);
				return new Piece(Thing.STATION_GRID_BOARD, boardFacing, shape + variant * 4);
			}
			if (h == 4 && u == cu) {
				return new Piece(Thing.STATION_ROOM_SIGN, boardFacing, 0);
			}
		}

		// Emergency phone on a guaranteed gap-free wall spot
		int[][] phoneSpots = {{1, 0, Level3Plan.SOUTH}, {w - 2, 0, Level3Plan.SOUTH},
				{1, d - 1, Level3Plan.NORTH}, {w - 2, d - 1, Level3Plan.NORTH}};
		for (int[] spot : phoneSpots) {
			if (!colGap(seed, hall, x0, z0, spot[0], spot[1])) {
				if (u == spot[0] && v == spot[1] && h == 2) {
					return new Piece(Thing.STATION_EMERGENCY_PHONE, spot[2], 0);
				}
				break;
			}
		}

		// L-shaped analog control desk safely inside [2..w-3, 2..d-3]
		int deskV = northClear ? 3 : d - 4;
		int deskFacing = northClear ? Level3Plan.SOUTH : Level3Plan.NORTH;
		int wingV = northClear ? 4 : d - 5;
		if (h == 1 && !gap) {
			if (v == deskV && u >= cu - 2 && u <= cu + 1) {
				int idx = u - (cu - 2);
				int shape = northClear
						? (idx == 0 ? 1 : idx == 3 ? 3 : 2)
						: (idx == 3 ? 1 : idx == 0 ? 3 : 2);
				return new Piece(Thing.STATION_CONTROL_DESK, deskFacing, shape + variant * 4);
			}
			if (v == wingV && u == cu + 1) {
				return new Piece(Thing.STATION_CONTROL_DESK, Level3Plan.WEST, variant * 4);
			}
		}

		// Monitor wall on a gap-free side wall (or safe interior pedestal fallback)
		boolean westClear = !colGap(seed, hall, x0, z0, 0, 3) && !colGap(seed, hall, x0, z0, 0, 4);
		boolean eastClear = !colGap(seed, hall, x0, z0, w - 1, 3) && !colGap(seed, hall, x0, z0, w - 1, 4);
		int monU = westClear ? 0 : eastClear ? w - 1 : 2;
		int monFacing = westClear ? Level3Plan.EAST : eastClear ? Level3Plan.WEST : Level3Plan.EAST;
		if (u == monU && (v == 3 || v == 4) && !gap) {
			if (h == 1) return new Piece(Thing.SWITCHGEAR, monFacing, 0);
			if (h == 2 || (variant == 1 && h == 3)) {
				return new Piece(Thing.STATION_MONITOR_WALL, monFacing, variant);
			}
		}

		// Variant 0/1/2 floor furnishings inside safe interior
		if (!gap && h == 1) {
			if (u == w - 3 && v == d - 3) {
				return Piece.of(variant == 0 ? Thing.TABLE : Thing.CRATE);
			}
			if (variant == 1 && u == 2 && v == d - 3) {
				return Piece.of(Thing.WIRE);
			}
			if (variant == 2 && u == 2 && v == d - 3) {
				return Piece.of(Thing.CRATE);
			}
			if (variant == 2 && u == w - 3 && v == 2) {
				return Piece.of(Thing.TABLE);
			}
		}
		return Piece.AIR;
	}

	private static Piece transformerBay(long seed, Hall hall, int variant, int u, int v, int h, int w, int d,
			int x0, int z0, boolean gap) {
		int cu = w / 2 - 1, cv = d / 2 - 1;
		if (h == Level3Halls.HEIGHT) {
			if (v == cv || v == cv + 1) return Piece.of(Thing.STATION_COPPER_BUSBAR);
			if (u == 1 || u == w - 2 || u == w / 2) {
				if (v == 1 || v == d - 2) {
					return switch (variant) {
						case 1 -> Piece.of((u + v) % 2 == 0 ? Thing.FLICKERING_LIGHT : Thing.BRIGHT_LIGHT);
						case 2 -> Piece.of((u == w / 2 && v == 1) || (u == 1 && v == d - 2) ? Thing.BULB : Thing.DIM_LIGHT);
						default -> Piece.of(Thing.BRIGHT_LIGHT);
					};
				}
			}
			return Piece.AIR;
		}

		// 2x2 central HV transformer core + ceramic bushings on top
		boolean inCore = u >= cu && u <= cu + 1 && v >= cv && v <= cv + 1;
		if (inCore) {
			if (h <= 2) return new Piece(Thing.STATION_TRANSFORMER_CORE, Level3Plan.SOUTH, h - 1);
			if (h == 3 && (v == cv || u == cu)) {
				int damaged = (variant == 1 && u == cu + 1 && v == cv) ? 1 : 0;
				return new Piece(Thing.STATION_HV_BUSHING, 0, damaged);
			}
			return Piece.AIR;
		}

		// Safety HV fence perimeter around core (inside [2..w-3, 2..d-3], never gap)
		if (h <= 2 && isFenceTile(variant, u, v, cu, cv)) {
			int mask = (isFenceTile(variant, u, v - 1, cu, cv) ? 1 : 0)
					| (isFenceTile(variant, u + 1, v, cu, cv) ? 2 : 0)
					| (isFenceTile(variant, u, v + 1, cu, cv) ? 4 : 0)
					| (isFenceTile(variant, u - 1, v, cu, cv) ? 8 : 0);
			return new Piece(Thing.STATION_HV_FENCE, 0, mask);
		}

		// North wall switchgear + room sign (with gap fallback)
		if (!gap) {
			if (v == 0 && (u == 2 || u == 4) && h <= 2) {
				return new Piece(Thing.SWITCHGEAR, Level3Plan.SOUTH, h - 1);
			}
			if (h == 4 && u == w / 2 && (v == 0 || (colGap(seed, hall, x0, z0, w / 2, 0) && v == d - 1))) {
				return new Piece(Thing.STATION_ROOM_SIGN, v == 0 ? Level3Plan.SOUTH : Level3Plan.NORTH, 1);
			}
		}

		// Variant-specific floor hazards or overhaul tools
		if (!gap && h == 1) {
			if (variant == 1 && ((u == cu - 1 && v == cv + 3) || (u == cu + 2 && v == cv + 2))) {
				return Piece.of(Thing.WIRE);
			}
			if (variant == 2) {
				if (u == w - 3 && v == cv) return Piece.of(Thing.TABLE);
				if (u == w - 3 && v == cv + 1) return Piece.of(Thing.CRATE);
			}
		}
		return Piece.AIR;
	}

	private static boolean isFenceTile(int variant, int u, int v, int cu, int cv) {
		int minU = cu - 2, maxU = cu + 3, minV = cv - 2, maxV = cv + 3;
		if (u < minU || u > maxU || v < minV || v > maxV) return false;
		boolean onBorder = u == minU || u == maxU || v == minV || v == maxV;
		if (!onBorder) return false;
		// Service opening on south side
		if (v == maxV && (u == cu || u == cu + 1)) return false;
		// Overhaul variant opens east side for maintenance access
		if (variant == 2 && u == maxU && v > minV && v < maxV) return false;
		return true;
	}

	private static Piece pumpRoom(long seed, Hall hall, int variant, int u, int v, int h, int w, int d,
			int x0, int z0, boolean gap) {
		if (h == Level3Halls.HEIGHT) {
			if (v == 2 || v == d - 3 || v == d / 2) return Piece.of(Thing.SLUDGE_PIPE);
			if (u == 1 || u == w - 2 || u == w / 2) {
				if (v == 1 || v == d - 2) {
					return switch (variant) {
						case 1 -> Piece.of((u + v) % 2 == 0 ? Thing.FLICKERING_LIGHT : Thing.BRIGHT_LIGHT);
						case 2 -> Piece.of((u == w / 2 && v == 1) || (u == 1 && v == d - 2) ? Thing.BULB : Thing.DIM_LIGHT);
						default -> Piece.of(Thing.BRIGHT_LIGHT);
					};
				}
			}
			return Piece.AIR;
		}

		// Parallel centrifugal pumps inside [2..w-3, 2..d-3]
		if (h == 1 && !gap) {
			if (v == 2 && u >= 2 && u <= 4) {
				int shape = u == 2 ? 1 : u == 4 ? 3 : 2;
				return new Piece(Thing.STATION_CENTRIFUGAL_PUMP, Level3Plan.SOUTH, shape);
			}
			if (w >= 14 && v == 2 && u >= w - 5 && u <= w - 3) {
				int shape = u == w - 5 ? 1 : u == w - 3 ? 3 : 2;
				return new Piece(Thing.STATION_CENTRIFUGAL_PUMP, Level3Plan.SOUTH, shape);
			}
			if (v == d - 3) {
				if (variant != 2 && u >= 2 && u <= 4) {
					int shape = u == 4 ? 1 : u == 2 ? 3 : 2;
					return new Piece(Thing.STATION_CENTRIFUGAL_PUMP, Level3Plan.NORTH, shape);
				}
				if (variant == 2) {
					if (u == 2) return new Piece(Thing.STATION_CENTRIFUGAL_PUMP, Level3Plan.NORTH, 0);
					if (u == 4) return Piece.of(Thing.TABLE);
					if (u == 5) return Piece.of(Thing.CRATE);
				}
			}
			if (variant == 1 && u >= w - 3 && u <= w - 2 && v >= d - 3 && v <= d - 2) {
				return Piece.of(Thing.SLUDGE);
			}
		}

		// Wall-mounted red gate valves, pressure gauges, and room sign (gap-aware placement)
		int open = variant == 2 ? 0 : 1;
		int[][] valveSpots = {{3, 0, Level3Plan.SOUTH}, {3, d - 1, Level3Plan.NORTH}, {0, 3, Level3Plan.EAST}};
		for (int[] s : valveSpots) {
			if (!colGap(seed, hall, x0, z0, s[0], s[1])) {
				if (u == s[0] && v == s[1] && h == 2) {
					return new Piece(Thing.STATION_RED_VALVE, s[2], open);
				}
				break;
			}
		}
		int[][] secondValveSpots = {{6, 0, Level3Plan.SOUTH}, {6, d - 1, Level3Plan.NORTH}, {w - 1, 3, Level3Plan.WEST}};
		for (int[] s : secondValveSpots) {
			if (!colGap(seed, hall, x0, z0, s[0], s[1])) {
				if (u == s[0] && v == s[1] && h == 2) {
					return new Piece(Thing.STATION_RED_VALVE, s[2], open);
				}
				break;
			}
		}
		int[][] gaugeSpots = {{4, 0, Level3Plan.SOUTH}, {4, d - 1, Level3Plan.NORTH}, {0, 5, Level3Plan.EAST}};
		for (int[] s : gaugeSpots) {
			if (!colGap(seed, hall, x0, z0, s[0], s[1])) {
				if (u == s[0] && v == s[1] && h == 2) {
					return new Piece(Thing.STATION_PRESSURE_GAUGE, s[2], variant);
				}
				break;
			}
		}
		if (!gap && h == 4 && u == w / 2 && (v == 0 || (colGap(seed, hall, x0, z0, w / 2, 0) && v == d - 1))) {
			return new Piece(Thing.STATION_ROOM_SIGN, v == 0 ? Level3Plan.SOUTH : Level3Plan.NORTH, 2);
		}
		return Piece.AIR;
	}

	private static Piece workshop(long seed, Hall hall, int variant, int u, int v, int h, int w, int d,
			int x0, int z0, boolean gap) {
		if (h == Level3Halls.HEIGHT) {
			if (v == 1) return Piece.of(Thing.CABLE_TRAY);
			return ceilingLight(variant, u, v, w, d);
		}
		if (!gap && h == 4 && u == w / 2 && (v == 0 || (colGap(seed, hall, x0, z0, w / 2, 0) && v == d - 1))) {
			return new Piece(Thing.STATION_ROOM_SIGN, v == 0 ? Level3Plan.SOUTH : Level3Plan.NORTH, 6);
		}
		// Heavy steel workbenches safely inside [2..w-3, 2..d-3]
		if (h == 1 && !gap) {
			if (v == 2 && u >= 3 && u <= 5) {
				int shape = u == 3 ? 1 : u == 5 ? 3 : 2;
				return new Piece(Thing.STATION_WORKBENCH, Level3Plan.SOUTH, shape);
			}
			if (variant == 1 && u == 2 && v == 5) {
				return new Piece(Thing.STATION_WORKBENCH, Level3Plan.EAST, 0);
			}
			if (u == 3 && v == 6) return new Piece(Thing.STATION_CABLE_SPOOL, Level3Plan.SOUTH, 0);
			if (variant == 1 && ((u == 4 && v == 7) || (u == 6 && v == 3))) {
				return new Piece(Thing.STATION_CABLE_SPOOL, Level3Plan.EAST, 0);
			}
			if (variant >= 1 && u == 2 && v == 7) return Piece.of(Thing.CRATE);
			if (variant == 2 && u == 7 && v == 2) return Piece.of(Thing.CRATE);
		}
		// Multi-tier industrial parts rack (2-tall)
		if (h <= 2 && !gap && v == 6 && (u == 6 || u == 7)) {
			return new Piece(Thing.STATION_PARTS_RACK, Level3Plan.NORTH, (h - 1) + variant * 2);
		}
		if (h == 2 && variant == 2 && !gap && u == 2 && v == 7) {
			return Piece.of(Thing.CRATE);
		}
		// Gap-aware pegboard wall
		int[][] pegRows = {{3, 0, Level3Plan.SOUTH}, {3, d - 1, Level3Plan.NORTH}, {0, 3, Level3Plan.EAST}};
		for (int[] base : pegRows) {
			int stepU = base[2] == Level3Plan.EAST ? 0 : 1;
			int stepV = base[2] == Level3Plan.EAST ? 1 : 0;
			boolean clear = true;
			for (int k = 0; k < 3; k++) {
				if (colGap(seed, hall, x0, z0, base[0] + stepU * k, base[1] + stepV * k)) {
					clear = false;
					break;
				}
			}
			if (clear) {
				if (h == 2) {
					for (int k = 0; k < 3; k++) {
						if (u == base[0] + stepU * k && v == base[1] + stepV * k) {
							return new Piece(Thing.STATION_PEGBOARD_WALL, base[2], 0);
						}
					}
				}
				break;
			}
		}
		return Piece.AIR;
	}

	private static Piece lockerRoom(long seed, Hall hall, int variant, int u, int v, int h, int w, int d,
			int x0, int z0, boolean gap) {
		if (h == Level3Halls.HEIGHT) return ceilingLight(variant, u, v, w, d);
		if (!gap && h == 4 && u == w / 2 && (v == 0 || (colGap(seed, hall, x0, z0, w / 2, 0) && v == d - 1))) {
			return new Piece(Thing.STATION_ROOM_SIGN, v == 0 ? Level3Plan.SOUTH : Level3Plan.NORTH, 7);
		}
		// Double-tall linked lockers along safe interior rows
		if (h <= 2 && !gap && v >= 2 && v <= 5 && (u == 2 || u == 7)) {
			boolean open = variant == 1 && (v == 3 || v == 5);
			int facing = u == 2 ? Level3Plan.EAST : Level3Plan.WEST;
			return new Piece(Thing.STATION_LOCKER, facing, (h - 1) + (open ? 2 : 0));
		}
		// Center wooden locker bench
		if (h == 1 && !gap && (u == 4 || u == 5) && (v == 4 || (variant == 0 && v == 6))) {
			return new Piece(Thing.STATION_LOCKER_BENCH, Level3Plan.SOUTH, u == 4 ? 1 : 3);
		}
		// Gap-aware wall fixtures: utility sink (h=1), hardhat rack (h=2), timeclock (h=2), safety board (h=2)
		int running = variant == 2 ? 1 : 0;
		int[][] sinkSpots = {{3, 0, Level3Plan.SOUTH}, {3, d - 1, Level3Plan.NORTH}, {0, 3, Level3Plan.EAST}};
		for (int[] s : sinkSpots) {
			if (!colGap(seed, hall, x0, z0, s[0], s[1])) {
				if (u == s[0] && v == s[1] && h == 1) {
					return new Piece(Thing.STATION_UTILITY_SINK, s[2], running);
				}
				break;
			}
		}
		int[][] hatSpots = {{5, 0, Level3Plan.SOUTH}, {5, d - 1, Level3Plan.NORTH}, {w - 1, 3, Level3Plan.WEST}};
		for (int[] s : hatSpots) {
			if (!colGap(seed, hall, x0, z0, s[0], s[1])) {
				if (u == s[0] && v == s[1] && h == 2) {
					return new Piece(Thing.STATION_HARDHAT_RACK, s[2], 0);
				}
				break;
			}
		}
		int[][] clockSpots = {{7, 0, Level3Plan.SOUTH}, {7, d - 1, Level3Plan.NORTH}, {0, 6, Level3Plan.EAST}};
		for (int[] s : clockSpots) {
			if (!colGap(seed, hall, x0, z0, s[0], s[1])) {
				if (u == s[0] && v == s[1] && h == 2) {
					return new Piece(Thing.STATION_TIMECLOCK, s[2], 0);
				}
				break;
			}
		}
		int[][] boardSpots = {{6, d - 1, Level3Plan.NORTH}, {6, 0, Level3Plan.SOUTH}, {w - 1, 6, Level3Plan.WEST}};
		for (int[] s : boardSpots) {
			if (!colGap(seed, hall, x0, z0, s[0], s[1])) {
				if (u == s[0] && v == s[1] && h == 2) {
					return new Piece(Thing.STATION_SAFETY_BOARD, s[2], 0);
				}
				break;
			}
		}
		return Piece.AIR;
	}

	private static Piece batteryRoom(long seed, Hall hall, int variant, int u, int v, int h, int w, int d,
			int x0, int z0, boolean gap) {
		if (h == Level3Halls.HEIGHT) {
			if (v == 3 || v == 6) return Piece.of(Thing.STATION_COPPER_BUSBAR);
			if ((u == 1 || u == w - 2 || u == w / 2) && (v == 1 || v == d - 2)) {
				return switch (variant) {
					case 1 -> Piece.of((u + v) % 2 == 0 ? Thing.FLICKERING_LIGHT : Thing.BRIGHT_LIGHT);
					case 2 -> Piece.of((u == w / 2 && v == 1) || (u == 1 && v == d - 2) ? Thing.BULB : Thing.DIM_LIGHT);
					default -> Piece.of(Thing.BRIGHT_LIGHT);
				};
			}
			return Piece.AIR;
		}
		if (!gap && h == 4 && u == w / 2 && (v == 0 || (colGap(seed, hall, x0, z0, w / 2, 0) && v == d - 1))) {
			return new Piece(Thing.STATION_ROOM_SIGN, v == 0 ? Level3Plan.SOUTH : Level3Plan.NORTH, 8);
		}
		// Lead-acid battery racks (2-tall, safe interior banks)
		if (h <= 2 && !gap) {
			if ((u == 2 || u == 7) && v >= 2 && v <= 5) {
				int facing = u == 2 ? Level3Plan.EAST : Level3Plan.WEST;
				return new Piece(Thing.STATION_BATTERY_RACK, facing, (h - 1) + variant * 2);
			}
			if (variant < 2 && (u == 4 || u == 5) && (v == 3 || v == 4)) {
				int facing = u == 4 ? Level3Plan.WEST : Level3Plan.EAST;
				return new Piece(Thing.STATION_BATTERY_RACK, facing, (h - 1) + variant * 2);
			}
		}
		// Wall DC panel & exhaust fan (gap-aware)
		int[][] dcSpots = {{4, 0, Level3Plan.SOUTH}, {4, d - 1, Level3Plan.NORTH}, {0, 4, Level3Plan.EAST}};
		for (int[] s : dcSpots) {
			if (!colGap(seed, hall, x0, z0, s[0], s[1])) {
				if (u == s[0] && v == s[1] && h == 2) {
					return new Piece(Thing.STATION_DC_PANEL, s[2], 0);
				}
				break;
			}
		}
		int[][] fanSpots = {{6, 0, Level3Plan.SOUTH}, {6, d - 1, Level3Plan.NORTH}, {w - 1, 4, Level3Plan.WEST}};
		for (int[] s : fanSpots) {
			if (!colGap(seed, hall, x0, z0, s[0], s[1])) {
				if (u == s[0] && v == s[1] && h == 3) {
					return new Piece(Thing.STATION_EXHAUST_FAN, s[2], 0);
				}
				break;
			}
		}
		return Piece.AIR;
	}
}
