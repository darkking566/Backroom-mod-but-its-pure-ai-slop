package dev.noclip.backrooms.level2;

import static dev.noclip.backrooms.level2.Level2Plan.CELL;
import static dev.noclip.backrooms.level2.Level2Plan.DX;
import static dev.noclip.backrooms.level2.Level2Plan.DZ;
import static dev.noclip.backrooms.level2.Level2Plan.EAST;
import static dev.noclip.backrooms.level2.Level2Plan.N;
import static dev.noclip.backrooms.level2.Level2Plan.NORTH;
import static dev.noclip.backrooms.level2.Level2Plan.SIZE;
import static dev.noclip.backrooms.level2.Level2Plan.SOUTH;
import static dev.noclip.backrooms.level2.Level2Plan.WEST;

import dev.noclip.backrooms.level2.Level2Layout.Kind;
import dev.noclip.backrooms.level2.Level2Layout.Tile;
import dev.noclip.backrooms.level2.Level2Plan.Feature;
import dev.noclip.backrooms.level2.Level2Plan.Room;
import dev.noclip.backrooms.level2.Level2Plan.RoomKind;

/**
 * Pure-logic layout and variant planner for Level 2 Phase 1 realistic utility rooms
 * (BOOSTER_PUMP_ROOM, VALVE_CONTROL_ROOM, WATER_TREATMENT_ROOM) and corridor room signage.
 * Must NOT import any net.minecraft.* classes so pure JUnit 5 tests run standalone.
 */
final class Level2UtilityRooms {
	static final int VARIANT_SALT = 218;
	static final int SIGN_CODE_SALT = 223;

	static final int FLOOR_DEFAULT = 0;
	static final int FLOOR_PLINTH = 1;
	static final int FLOOR_DRAIN = 2;
	static final int FLOOR_DAMP = 3;
	static final int FLOOR_PUDDLED = 4;
	static final int FLOOR_DEBRIS = 5;

	static final int SIGN_PUMP = 0;
	static final int SIGN_VALVE = 1;
	static final int SIGN_WTP = 2;
	static final int SIGN_SHOP = 3;
	static final int SIGN_CREW = 4;
	static final int SIGN_STEAM = 5;
	static final int SIGN_STOR = 6;
	static final int SIGN_ELEC = 7;
	static final int SIGN_CORN = 8;

	static final int PART_SINGLE = 0;
	static final int PART_LEFT = 1;
	static final int PART_MID = 2;
	static final int PART_RIGHT = 3;

	enum PropKind {
		NONE(false),
		BOOSTER_PUMP_BODY(true),
		PUMP_MOTOR_HOUSING(true),
		PUMP_STARTER_CABINET(true),
		PIPE_SCHEMATIC_BOARD(false),
		VALVE_CONTROL_CONSOLE(true),
		HANDWHEEL_MANIFOLD(true),
		LOCKOUT_VALVE_TAG(true),
		FILTRATION_TANK_LOWER(true),
		FILTRATION_TANK_UPPER(true),
		CHEMICAL_DOSING_DRUM(true),
		SAMPLING_SINK(true),
		PRESSURE_GAUGE(false),
		HAZARD_SIGN(false),
		OIL_DRUM(true),
		TOOLBOX(true),
		SCRAP_HEAP(true),
		CABLE_REEL(true),
		WOODEN_CRATE(true),
		LUMBER_STACK(true),
		MACHINE_CABINET(true),
		MACHINE_PANEL(false),
		OVERHEAD_PIPE(false),
		LEAKING_OVERHEAD_PIPE(false),
		HEAVY_WORKBENCH(true),
		PEGBOARD_TOOL_RACK(false),
		PARTS_DRAWER_CABINET(true),
		GAS_CYLINDER_RACK(true),
		CREW_LOCKER_LOWER(true),
		CREW_LOCKER_UPPER(true),
		PUNCH_CLOCK_WALL(false),
		INSPECTION_LOG_DESK(true),
		CREW_COFFEE_TABLE(true),
		STEAM_HEADER_TANK(true),
		STEAM_TRAP_UNIT(true),
		CONDENSATE_TANK(true),
		HOT_SURFACE_SIGN(false),
		INSULATED_PIPE_ELBOW(true);

		final boolean solid;

		PropKind(boolean solid) {
			this.solid = solid;
		}
	}

	/**
	 * Placement piece inside a room column at height h (1..4).
	 * dir is a Level2Plan direction pointing away from the backing wall into the room.
	 */
	record Piece(PropKind prop, int dir, int style, int part, boolean flag) {
		static Piece solid(PropKind prop, int dir, int style, int part, boolean flag) {
			return new Piece(prop, dir, style, part, flag);
		}

		static Piece wall(PropKind prop, int dir, int style, int part) {
			return new Piece(prop, dir, style, part, false);
		}
	}

	/** Corridor sign plaque beside (or lintel above) a Phase 1 room doorway. */
	record SignSpot(int x, int z, int h, int facing, int signKind, int code) {
	}

	private Level2UtilityRooms() {
	}

	static boolean isPhase1Room(RoomKind kind) {
		return kind == RoomKind.BOOSTER_PUMP_ROOM
				|| kind == RoomKind.VALVE_CONTROL_ROOM
				|| kind == RoomKind.WATER_TREATMENT_ROOM;
	}

	static int variant(long seed, int rx, int rz, int i, int j) {
		return Math.floorMod(Level2Layout.hash(seed, rx * 31 + i, rz * 31 + j, VARIANT_SALT), 3);
	}

	static int variant(long seed, int rx, int rz, Room room) {
		return variant(seed, rx, rz, room.i(), room.j());
	}

	static int signKind(RoomKind kind) {
		if (kind == null) return -1;
		return switch (kind) {
			case BOOSTER_PUMP_ROOM -> SIGN_PUMP;
			case VALVE_CONTROL_ROOM -> SIGN_VALVE;
			case WATER_TREATMENT_ROOM -> SIGN_WTP;
			case MAINTENANCE_SHOP -> SIGN_SHOP;
			case CREW_BOOTH -> SIGN_CREW;
			case STEAM_MANIFOLD_ROOM -> SIGN_STEAM;
			case STORAGE -> SIGN_STOR;
			case MACHINES -> SIGN_ELEC;
			case L_ROOM -> SIGN_CORN;
			default -> -1;
		};
	}

	static int signCode(long seed, int rx, int rz, Room room) {
		return Math.floorMod(Level2Layout.hash(seed, rx * 31 + room.i(), rz * 31 + room.j(), SIGN_CODE_SALT), 3);
	}

	static boolean isCenterLampSpot(Room room, int lx, int lz) {
		int cx = (room.x0() + room.x1()) / 2;
		int cz = (room.z0() + room.z1()) / 2;
		if (room.kind() == RoomKind.L_ROOM) {
			cx = Level2Plan.cutAway(room, 11, 3) || Level2Plan.cutAway(room, 11, 11) ? room.x0() + 3 : room.x1() - 3;
			cz = Level2Plan.cutAway(room, 3, 11) || Level2Plan.cutAway(room, 11, 11) ? room.z0() + 3 : room.z1() - 3;
		}
		return lx == cx && lz == cz;
	}

	static boolean isVariant2EmergencyLightSpot(Room room, int lx, int lz) {
		int cx = (room.x0() + room.x1()) / 2;
		int cz = (room.z0() + room.z1()) / 2;
		if (room.w() >= 2) {
			return lx == cx + 1 && lz == cz;
		}
		return lx == cx && lz == cz + 1;
	}

	/**
	 * Enforces both Level2Layout.nearDoorway and an explicit 3x2 interior clearance box
	 * immediately inside every doorway belonging to this room.
	 */
	static boolean inDoorwayClearance(Level2Plan plan, Room room, int lx, int lz) {
		if (Level2Layout.nearDoorway(plan, lx, lz)) return true;
		for (int doorway : plan.doorways) {
			int dx = doorway % SIZE, dz = doorway / SIZE;
			if (dx < room.x0() || dx > room.x1() || dz < room.z0() || dz > room.z1()) continue;
			if (dz == room.z0() && Math.abs(lx - dx) <= 1 && lz >= room.z0() + 1 && lz <= room.z0() + 2) return true;
			if (dz == room.z1() && Math.abs(lx - dx) <= 1 && lz <= room.z1() - 1 && lz >= room.z1() - 2) return true;
			if (dx == room.x0() && Math.abs(lz - dz) <= 1 && lx >= room.x0() + 1 && lx <= room.x0() + 2) return true;
			if (dx == room.x1() && Math.abs(lz - dz) <= 1 && lx <= room.x1() - 1 && lx >= room.x1() - 2) return true;
		}
		return false;
	}

	private static boolean hasDoorOnSide(Level2Plan plan, Room room, int side) {
		for (int doorway : plan.doorways) {
			int dx = doorway % SIZE, dz = doorway / SIZE;
			if (dx < room.x0() || dx > room.x1() || dz < room.z0() || dz > room.z1()) continue;
			if (side == NORTH && dz == room.z0()) return true;
			if (side == SOUTH && dz == room.z1()) return true;
			if (side == WEST && dx == room.x0()) return true;
			if (side == EAST && dx == room.x1()) return true;
		}
		return false;
	}

	static Tile tile(long seed, Level2Plan plan, Room room, int lx, int lz, int rx, int rz) {
		Piece p = pieceAt(seed, rx, rz, plan, room, lx, lz, 1);
		if (p != null && p.prop().solid) {
			Piece p2 = pieceAt(seed, rx, rz, plan, room, lx, lz, 2);
			Piece p3 = pieceAt(seed, rx, rz, plan, room, lx, lz, 3);
			Piece p4 = pieceAt(seed, rx, rz, plan, room, lx, lz, 4);
			if (p.prop() == PropKind.MACHINE_CABINET && p2 != null && p2.prop() == PropKind.MACHINE_PANEL && p3 == null && p4 == null) {
				return new Tile(Kind.CABINET, p.dir(), null);
			}
			if (p2 == null && p3 == null && p4 == null) {
				Kind nativeKind = switch (p.prop()) {
					case TOOLBOX -> Kind.TOOLBOX;
					case CABLE_REEL -> Kind.CABLE_REEL;
					case LUMBER_STACK -> Kind.LUMBER_STACK;
					case OIL_DRUM -> Kind.DRUM;
					case SCRAP_HEAP -> Kind.SCRAP;
					default -> null;
				};
				if (nativeKind != null) return new Tile(nativeKind, p.dir(), null);
			}
			return new Tile(Kind.UTILITY_PROP, p.dir(), null);
		}
		return Tile.ROOM;
	}

	static int floorKind(long seed, int rx, int rz, Level2Plan plan, Room room, int lx, int lz) {
		int u = lx - room.x0();
		int v = lz - room.z0();
		int w = room.w() * CELL;
		int d = room.h() * CELL;
		int variant = variant(seed, rx, rz, room);
		return switch (room.kind()) {
			case BOOSTER_PUMP_ROOM -> boosterFloor(u, v, variant);
			case VALVE_CONTROL_ROOM -> valveFloor(plan, room, u, v, w, d, variant);
			case WATER_TREATMENT_ROOM -> waterFloor(plan, room, u, v, variant);
			case MAINTENANCE_SHOP -> shopFloor(plan, room, u, v, variant);
			case CREW_BOOTH -> crewFloor(plan, room, u, v, w, d, variant);
			case STEAM_MANIFOLD_ROOM -> steamFloor(u, v, variant);
			case STORAGE -> storageFloor(u, v, w, d, variant);
			case MACHINES -> machinesFloor(u, v, w, d, variant);
			case L_ROOM -> lRoomFloor(room, u, v, variant);
			default -> FLOOR_DEFAULT;
		};
	}

	private static int boosterFloor(int u, int v, int variant) {
		boolean onWestPad = u >= 2 && u <= 3 && v >= 2 && v <= 6;
		boolean onEastPad = u >= 6 && u <= 7 && v >= 2 && v <= 6;
		if (onWestPad || onEastPad) return FLOOR_PLINTH;
		if (u == 4 && v >= 2 && v <= 7) return FLOOR_DRAIN;
		if (variant == 2) {
			if ((u == 5 && (v == 3 || v == 6)) || (u == 3 && v == 7) || (u == 6 && v == 7)) return FLOOR_PUDDLED;
			if ((u == 4 || u == 5) && (v == 2 || v == 5 || v == 7)) return FLOOR_DAMP;
		} else if (variant == 1 && (u == 3 && v == 7 || u == 5 && v == 6)) {
			return FLOOR_DAMP;
		}
		return FLOOR_DEFAULT;
	}

	private static int valveFloor(Level2Plan plan, Room room, int u, int v, int w, int d, int variant) {
		boolean alongX = w >= d;
		int length = alongX ? w : d;
		int width = alongX ? d : w;
		int heroSide = pickValveHeroSide(plan, room, alongX);
		int heroAlongStart = pickValveHeroSpan(plan, room, heroSide, alongX, length);
		int heroAcross = (heroSide == NORTH || heroSide == WEST) ? 1 : width - 2;
		int drainAcross = (heroSide == NORTH || heroSide == WEST) ? 2 : width - 3;

		int along = alongX ? u : v;
		int across = alongX ? v : u;
		if (across == heroAcross && along >= heroAlongStart && along <= heroAlongStart + 2) return FLOOR_PLINTH;
		if (width >= 6 && across == drainAcross && (along == heroAlongStart || along == heroAlongStart + 2)) return FLOOR_DRAIN;
		if (variant == 2) {
			if ((along + across) % 4 == 1 && across > 0 && across < width - 1) return FLOOR_DEBRIS;
			if (across == 2 && along == heroAlongStart + 1) return FLOOR_DAMP;
		}
		return FLOOR_DEFAULT;
	}

	private static int waterFloor(Level2Plan plan, Room room, int u, int v, int variant) {
		boolean flipZ = hasDoorOnSide(plan, room, NORTH) && !hasDoorOnSide(plan, room, SOUTH);
		int tankV = flipZ ? 7 : 2;
		int drainV = flipZ ? 6 : 3;
		int oppV = flipZ ? 1 : 8;
		if (v == tankV && u >= 2 && u <= 7) return FLOOR_PLINTH;
		if (v == drainV && u >= 2 && u <= 7) return FLOOR_DRAIN;
		if (u == 2 && v == oppV) return FLOOR_DRAIN;
		if (variant == 1 && (v == 5 || (u == 3 && v == oppV - (flipZ ? -1 : 1)))) return FLOOR_DAMP;
		if (variant == 2) {
			if ((u == 4 || u == 6) && v == (flipZ ? 5 : 4)) return FLOOR_PUDDLED;
			if (v == 5 && (u == 3 || u == 5 || u == 7)) return FLOOR_DAMP;
		}
		return FLOOR_DEFAULT;
	}

	private static int shopFloor(Level2Plan plan, Room room, int u, int v, int variant) {
		boolean flipZ = hasDoorOnSide(plan, room, NORTH) && !hasDoorOnSide(plan, room, SOUTH);
		int benchV = flipZ ? 8 : 1;
		int oppV = 9 - benchV;
		if ((v == benchV || v == oppV) && (u >= 3 && u <= 6)) return FLOOR_PLINTH;
		if (v == 5 && u >= 2 && u <= 7) return FLOOR_DRAIN;
		if (variant == 2 && (u + v) % 4 == 0 && u >= 2 && u <= 7 && v >= 2 && v <= 7) return FLOOR_DEBRIS;
		if (variant == 1 && u == 3 && v == 4) return FLOOR_DAMP;
		return FLOOR_DEFAULT;
	}

	private static int crewFloor(Level2Plan plan, Room room, int u, int v, int w, int d, int variant) {
		boolean alongX = w >= d;
		int length = alongX ? w : d;
		int width = alongX ? d : w;
		int heroSide = pickValveHeroSide(plan, room, alongX);
		int heroAcross = (heroSide == NORTH || heroSide == WEST) ? 1 : width - 2;
		int along = alongX ? u : v;
		int across = alongX ? v : u;
		if (across == heroAcross && along >= 3 && along <= 5) return FLOOR_PLINTH;
		if (variant == 2 && across == 2 && (along == 3 || along == length - 3)) return FLOOR_DEBRIS;
		if (variant == 1 && across == 2 && along == 6) return FLOOR_DAMP;
		return FLOOR_DEFAULT;
	}

	private static int steamFloor(int u, int v, int variant) {
		if (v == 6 && u >= 3 && u <= 5) return FLOOR_PLINTH;
		if (v == 5 && u >= 2 && u <= 7) return FLOOR_DRAIN;
		if (u == 4 && v == 1) return FLOOR_PLINTH;
		if (variant == 2) {
			if ((u == 3 || u == 6) && (v == 3 || v == 7)) return FLOOR_PUDDLED;
			if ((u == 4 || u == 5) && v == 7) return FLOOR_DAMP;
		} else if (variant == 1 && v == 4 && (u == 3 || u == 6)) {
			return FLOOR_DAMP;
		}
		return FLOOR_DEFAULT;
	}

	private static int storageFloor(int u, int v, int w, int d, int variant) {
		boolean perimeterBay = (v == 1 || v == d - 2) && u >= 2 && u <= w - 3
				|| (u == 1 || u == w - 2) && v >= 3 && v <= d - 4;
		if (perimeterBay) return FLOOR_PLINTH;
		if (v == 3 && u >= 3 && u <= w - 4) return FLOOR_DRAIN;
		if (variant == 2) {
			if ((u == 4 || u == w - 5) && (v == 4 || v == d - 4)) return FLOOR_PUDDLED;
			if ((u + v) % 4 == 0 && u >= 2 && u <= w - 3 && v >= 2 && v <= d - 3) return FLOOR_DEBRIS;
			if (u == w / 2 && (v == 4 || v == d - 4)) return FLOOR_DAMP;
		} else if (variant == 1 && ((u == 3 && v == 5) || (u == w - 4 && v == d - 5))) {
			return FLOOR_DAMP;
		}
		return FLOOR_DEFAULT;
	}

	private static int machinesFloor(int u, int v, int w, int d, int variant) {
		if ((v == 1 || v == d - 2) && u >= 3 && u <= w - 4) return FLOOR_PLINTH;
		if ((v == 3 || (d >= 14 && v == d - 4)) && u >= 3 && u <= w - 4 && u != (w - 1) / 2) return FLOOR_PLINTH;
		if (v == 2 && u >= 3 && u <= w - 4) return FLOOR_DRAIN;
		if (variant == 2) {
			if ((u == 4 || u == w - 5) && (v == 4 || v == d - 5)) return FLOOR_DEBRIS;
			if (u == (w - 1) / 2 && v == 5) return FLOOR_DAMP;
		} else if (variant == 1 && u == 2 && v == 4) {
			return FLOOR_DAMP;
		}
		return FLOOR_DEFAULT;
	}

	private static int lRoomFloor(Room room, int u, int v, int variant) {
		int turn = (room.i() + 2 * room.j()) & 3;
		int cu = (turn & 1) == 0 ? u : 14 - u;
		int cv = (turn & 2) == 0 ? v : 14 - v;
		if (cu >= 7 && cv >= 7) return FLOOR_DEFAULT;
		if ((cv == 1 || cv == 6) && cu >= 8 && cu <= 12) return FLOOR_PLINTH;
		if ((cu == 1 || cu == 6) && cv >= 8 && cv <= 12) return FLOOR_PLINTH;
		if ((cu == 4 && cv >= 2 && cv <= 12) || (cv == 4 && cu >= 4 && cu <= 12)) return FLOOR_DRAIN;
		if (variant == 2) {
			if ((cu == 5 && cv == 3) || (cu == 9 && cv == 4) || (cu == 3 && cv == 9)) return FLOOR_PUDDLED;
			if ((cu == 8 && cv == 3) || (cu == 4 && cv == 8)) return FLOOR_DAMP;
			if (cu == 11 && cv == 4) return FLOOR_DEBRIS;
		} else if (variant == 1 && ((cu == 7 && cv == 3) || (cu == 3 && cv == 8))) {
			return FLOOR_DAMP;
		}
		return FLOOR_DEFAULT;
	}

	static Piece pieceAt(long seed, int rx, int rz, Level2Plan plan, Room room, int lx, int lz, int h) {
		if (h < 1 || h > 4 || (!room.kind().utility() && !room.kind().renovated())) return null;
		int u = lx - room.x0();
		int v = lz - room.z0();
		int w = room.w() * CELL;
		int d = room.h() * CELL;
		if (u <= 0 || v <= 0 || u >= w - 1 || v >= d - 1) return null;
		if (room.kind() == RoomKind.L_ROOM && Level2Plan.cutAway(room, u, v)) return null;

		int variant = variant(seed, rx, rz, room);

		// Ceiling overhead pipes at h=4 stay strictly above walking height (h=1..2 clear).
		if (h == 4) {
			return overheadPiece(plan, room, u, v, w, d, variant);
		}

		// Protect doorway 3x2 landing zones and lamp spots so lamps are never buried and doors never jammed.
		if (inDoorwayClearance(plan, room, lx, lz)) return null;
		if (isCenterLampSpot(room, lx, lz) || (room.kind().utility() && isVariant2EmergencyLightSpot(room, lx, lz))) return null;

		return switch (room.kind()) {
			case BOOSTER_PUMP_ROOM -> boosterPiece(u, v, h, variant);
			case VALVE_CONTROL_ROOM -> valvePiece(plan, room, u, v, w, d, h, variant);
			case WATER_TREATMENT_ROOM -> waterPiece(plan, room, u, v, h, variant);
			case MAINTENANCE_SHOP -> shopPiece(plan, room, u, v, h, variant);
			case CREW_BOOTH -> crewPiece(plan, room, u, v, w, d, h, variant);
			case STEAM_MANIFOLD_ROOM -> steamPiece(u, v, h, variant);
			case STORAGE -> storagePiece(u, v, w, d, h, variant);
			case MACHINES -> machinesPiece(u, v, w, d, h, variant);
			case L_ROOM -> lRoomPiece(room, u, v, h, variant);
			default -> null;
		};
	}

	private static Piece overheadPiece(Level2Plan plan, Room room, int u, int v, int w, int d, int variant) {
		PropKind pipe = variant == 2 ? PropKind.LEAKING_OVERHEAD_PIPE : PropKind.OVERHEAD_PIPE;
		if (room.kind() == RoomKind.BOOSTER_PUMP_ROOM || room.kind() == RoomKind.MAINTENANCE_SHOP) {
			if (u == 2 || u == 7) {
				// Level2ChunkGenerator treats NORTH/SOUTH dir as Z-axis, EAST/WEST as X-axis.
				return Piece.wall(pipe, NORTH, variant, PART_SINGLE);
			}
		} else if (room.kind() == RoomKind.WATER_TREATMENT_ROOM) {
			boolean flipZ = hasDoorOnSide(plan, room, NORTH) && !hasDoorOnSide(plan, room, SOUTH);
			int tankV = flipZ ? 7 : 2;
			if (v == tankV) {
				return Piece.wall(pipe, EAST, variant, PART_SINGLE);
			}
		} else if (room.kind() == RoomKind.STEAM_MANIFOLD_ROOM) {
			if (v == 6 && u >= 2 && u <= 7) {
				return Piece.wall(pipe, EAST, variant, PART_SINGLE);
			}
		} else if (room.kind() == RoomKind.STORAGE || room.kind() == RoomKind.MACHINES) {
			if (v == 2 || v == d - 3) {
				return Piece.wall(pipe, EAST, variant, PART_SINGLE);
			}
		} else if (room.kind() == RoomKind.L_ROOM) {
			int turn = (room.i() + 2 * room.j()) & 3;
			int cu = (turn & 1) == 0 ? u : 14 - u;
			int cv = (turn & 2) == 0 ? v : 14 - v;
			if (cv == 3 && cu >= 3 && cu <= 13) return Piece.wall(pipe, EAST, variant, PART_SINGLE);
			if (cu == 3 && cv >= 4 && cv <= 13) return Piece.wall(pipe, NORTH, variant, PART_SINGLE);
		}
		return null;
	}

	private static Piece storagePiece(int u, int v, int w, int d, int h, int variant) {
		// Leave corners (1,1), (w-2,1), (1,d-2), (w-2,d-2) open so wall-side props never trap a corner or sit unattached.
		boolean onNorth = v == 1 && u >= 2 && u <= w - 3;
		boolean onSouth = v == d - 2 && u >= 2 && u <= w - 3;
		boolean onWest = u == 1 && v >= 2 && v <= d - 3;
		boolean onEast = u == w - 2 && v >= 2 && v <= d - 3;
		// Detached small mid-floor pallet bays in larger rooms (10x15, 15x10, 15x15).
		boolean midBay = false;
		if (w >= 14 && d >= 14) {
			midBay = (u == 5 && (v == 5 || v == 6)) || (u == 9 && (v == 8 || v == 9));
		} else if (w >= 14) {
			midBay = (u == 5 || u == 9) && (v == 4 || v == 5);
		} else if (d >= 14) {
			midBay = (u == 4 || u == 5) && (v == 5 || v == 9);
		}
		if (h == 1) {
			if (onNorth) {
				if (u == 4 || u == 5) {
					return Piece.solid(variant == 1 ? PropKind.HEAVY_WORKBENCH : (variant == 2 ? PropKind.WOODEN_CRATE : PropKind.LUMBER_STACK),
							SOUTH, variant, PART_SINGLE, false);
				}
				if (u == 2 || u == w - 3) {
					return Piece.solid(variant == 0 ? PropKind.WOODEN_CRATE : (variant == 1 ? PropKind.CHEMICAL_DOSING_DRUM : PropKind.SCRAP_HEAP),
							SOUTH, variant, PART_SINGLE, false);
				}
				if (u == 9 || u == 10) {
					return Piece.solid(variant == 0 ? PropKind.PARTS_DRAWER_CABINET : PropKind.OIL_DRUM,
							SOUTH, variant, PART_SINGLE, false);
				}
			}
			if (onSouth) {
				if (u == 4) return Piece.solid(variant == 2 ? PropKind.OIL_DRUM : PropKind.WOODEN_CRATE, NORTH, variant, PART_SINGLE, false);
				if (u == 5) return Piece.solid(variant == 1 ? PropKind.GAS_CYLINDER_RACK : PropKind.CABLE_REEL, NORTH, variant, PART_SINGLE, false);
				if (u == w - 3) return Piece.solid(PropKind.TOOLBOX, NORTH, variant, PART_SINGLE, false);
				if (w >= 14 && (u == 9 || u == 10)) return Piece.solid(variant == 0 ? PropKind.LUMBER_STACK : PropKind.WOODEN_CRATE, NORTH, variant, PART_SINGLE, false);
			}
			if (onWest) {
				if (v == 4) return Piece.solid(variant == 0 ? PropKind.LUMBER_STACK : PropKind.OIL_DRUM, EAST, variant, PART_SINGLE, false);
				if (v == 5) return Piece.solid(variant == 2 ? PropKind.CHEMICAL_DOSING_DRUM : PropKind.WOODEN_CRATE, EAST, variant, PART_SINGLE, false);
				if (d >= 14 && v == 9) return Piece.solid(PropKind.CABLE_REEL, EAST, variant, PART_SINGLE, false);
			}
			if (onEast) {
				if (v == 4) return Piece.solid(variant == 0 ? PropKind.CABLE_REEL : (variant == 1 ? PropKind.PARTS_DRAWER_CABINET : PropKind.SCRAP_HEAP),
						WEST, variant, PART_SINGLE, false);
				if (v == 5) return Piece.solid(variant == 2 ? PropKind.LUMBER_STACK : PropKind.WOODEN_CRATE, WEST, variant, PART_SINGLE, false);
				if (d >= 14 && v == 10) return Piece.solid(PropKind.OIL_DRUM, WEST, variant, PART_SINGLE, false);
			}
			if (midBay) {
				return Piece.solid((u + v) % 2 == 0 ? PropKind.WOODEN_CRATE : (variant == 1 ? PropKind.CHEMICAL_DOSING_DRUM : PropKind.OIL_DRUM),
						NORTH, variant, PART_SINGLE, false);
			}
		} else if (h == 2) {
			if (onNorth && (u == 4 || u == 5) && variant == 1) {
				return Piece.wall(PropKind.PEGBOARD_TOOL_RACK, SOUTH, 1, PART_SINGLE);
			}
			if (onNorth && u == 4 && variant != 1) {
				return Piece.solid(PropKind.WOODEN_CRATE, SOUTH, variant, PART_SINGLE, false);
			}
			if (onWest && v == 4) {
				return Piece.wall(variant == 2 ? PropKind.HOT_SURFACE_SIGN : PropKind.HAZARD_SIGN, EAST, variant, PART_SINGLE);
			}
			if (onSouth && u == 4 && variant == 0) {
				return Piece.solid(PropKind.WOODEN_CRATE, NORTH, 0, PART_SINGLE, false);
			}
		}
		return null;
	}

	private static Piece machinesPiece(int u, int v, int w, int d, int h, int variant) {
		int cxu = (w - 1) / 2;
		boolean onNorth = v == 1 && u >= 3 && u <= w - 4;
		boolean onSouth = v == d - 2 && u >= 3 && u <= w - 4;
		boolean islandRow1 = v == 3 && u >= 3 && u <= w - 4 && u != cxu;
		boolean islandRow2 = d >= 14 && v == d - 4 && u >= 3 && u <= w - 4 && u != cxu;
		if (h == 1) {
			if (onNorth) {
				if (u == 4) return Piece.solid(PropKind.PUMP_STARTER_CABINET, SOUTH, variant, PART_SINGLE, false);
				if (u == 5) {
					return Piece.solid(variant == 1 ? PropKind.HEAVY_WORKBENCH : (variant == 2 ? PropKind.STEAM_TRAP_UNIT : PropKind.PARTS_DRAWER_CABINET),
							SOUTH, variant, PART_SINGLE, false);
				}
				if (w >= 14 && (u == 9 || u == 10)) {
					return Piece.solid(u == 9 ? PropKind.MACHINE_CABINET : PropKind.PUMP_STARTER_CABINET, SOUTH, variant, PART_SINGLE, false);
				}
			}
			if (onSouth) {
				if (u == 4 || u == 5) {
					return Piece.solid(variant == 2 && u == 5 ? PropKind.PUMP_MOTOR_HOUSING : PropKind.MACHINE_CABINET,
							NORTH, variant, PART_SINGLE, variant == 2 && u == 5);
				}
				if (w >= 14 && u == 9) return Piece.solid(PropKind.CABLE_REEL, NORTH, variant, PART_SINGLE, false);
				if (w >= 14 && u == 10) return Piece.solid(PropKind.TOOLBOX, NORTH, variant, PART_SINGLE, false);
			}
			if (islandRow1 || islandRow2) {
				int dir = islandRow1 ? SOUTH : NORTH;
				if (w < 14) {
					if (u == 3) return Piece.solid(PropKind.MACHINE_CABINET, dir, variant, PART_SINGLE, false);
					if (u == 5) return Piece.solid(PropKind.VALVE_CONTROL_CONSOLE, dir, variant, PART_LEFT, false);
					if (u == 6) return Piece.solid(PropKind.VALVE_CONTROL_CONSOLE, dir, variant, PART_RIGHT, false);
				} else {
					if (u == 4 || u == 5 || u == 9 || u == 10) {
						return Piece.solid(variant == 2 && u == 10 ? PropKind.SCRAP_HEAP : PropKind.MACHINE_CABINET, dir, variant, PART_SINGLE, false);
					}
				}
			}
		} else if (h == 2) {
			if (onNorth && u == 5 && variant == 1) {
				return Piece.wall(PropKind.PEGBOARD_TOOL_RACK, SOUTH, 1, PART_SINGLE);
			}
			if (onNorth && (u == 4 || (w >= 14 && u == 9))) {
				return Piece.wall(variant == 2 ? PropKind.HOT_SURFACE_SIGN : PropKind.HAZARD_SIGN, SOUTH, variant, PART_SINGLE);
			}
			if (onSouth && (u == 4 || (u == 5 && variant != 2))) {
				return Piece.solid(PropKind.MACHINE_PANEL, NORTH, variant, PART_SINGLE, false);
			}
			if (islandRow1 || islandRow2) {
				int dir = islandRow1 ? SOUTH : NORTH;
				if (w < 14 && u == 3) {
					return Piece.solid(PropKind.MACHINE_PANEL, dir, variant, PART_SINGLE, false);
				}
				if (w >= 14 && (u == 4 || u == 5 || u == 9 || (u == 10 && variant != 2))) {
					return Piece.solid(PropKind.MACHINE_PANEL, dir, variant, PART_SINGLE, false);
				}
			}
		}
		return null;
	}

	private static Piece lRoomPiece(Room room, int u, int v, int h, int variant) {
		int turn = (room.i() + 2 * room.j()) & 3;
		int cu = (turn & 1) == 0 ? u : 14 - u;
		int cv = (turn & 2) == 0 ? v : 14 - v;
		if (cu >= 7 && cv >= 7) return null;
		// Bend corner monitoring + East wing (cu 8..13, cv 1..6) + South wing (cu 1..6, cv 8..13).
		if (h == 1) {
			if (cu == 5 && cv == 1) return Piece.solid(PropKind.PUMP_STARTER_CABINET, canonToWorldDir(turn, SOUTH), variant, PART_SINGLE, false);
			if (cu == 1 && cv == 5) return Piece.solid(PropKind.INSPECTION_LOG_DESK, canonToWorldDir(turn, EAST), variant, PART_SINGLE, false);
			if (cv == 1) {
				if (cu == 9) return Piece.solid(variant == 1 ? PropKind.HEAVY_WORKBENCH : PropKind.HANDWHEEL_MANIFOLD, canonToWorldDir(turn, SOUTH), variant, PART_SINGLE, true);
				if (cu == 10) return Piece.solid(variant == 1 ? PropKind.HEAVY_WORKBENCH : PropKind.PARTS_DRAWER_CABINET, canonToWorldDir(turn, SOUTH), variant, PART_SINGLE, false);
				if (cu == 12) return Piece.solid(PropKind.INSULATED_PIPE_ELBOW, canonToWorldDir(turn, SOUTH), variant, PART_SINGLE, false);
			}
			if (cv == 6) {
				if (variant == 2) {
					if (cu == 9) return Piece.solid(PropKind.STEAM_HEADER_TANK, canonToWorldDir(turn, NORTH), 2, PART_LEFT, false);
					if (cu == 10) return Piece.solid(PropKind.STEAM_HEADER_TANK, canonToWorldDir(turn, NORTH), 2, PART_MID, false);
					if (cu == 11) return Piece.solid(PropKind.STEAM_HEADER_TANK, canonToWorldDir(turn, NORTH), 2, PART_RIGHT, false);
				} else {
					if (cu == 9) return Piece.solid(variant == 1 ? PropKind.LOCKOUT_VALVE_TAG : PropKind.MACHINE_CABINET, canonToWorldDir(turn, NORTH), variant, PART_SINGLE, false);
					if (cu == 10) return Piece.solid(variant == 1 ? PropKind.CONDENSATE_TANK : PropKind.MACHINE_CABINET, canonToWorldDir(turn, NORTH), variant, PART_SINGLE, false);
					if (cu == 11 && variant == 1) return Piece.solid(PropKind.CONDENSATE_TANK, canonToWorldDir(turn, NORTH), 1, PART_SINGLE, false);
				}
			}
			if (cu == 1) {
				if (cv == 9) {
					return Piece.solid(variant == 0 ? PropKind.CABLE_REEL : (variant == 1 ? PropKind.CREW_LOCKER_LOWER : PropKind.SCRAP_HEAP),
							canonToWorldDir(turn, EAST), variant, PART_SINGLE, false);
				}
				if (cv == 10) {
					return Piece.solid(variant == 1 ? PropKind.CREW_LOCKER_LOWER : (variant == 2 ? PropKind.CHEMICAL_DOSING_DRUM : PropKind.WOODEN_CRATE),
							canonToWorldDir(turn, EAST), variant, PART_SINGLE, variant == 1);
				}
				if (cv == 11 && variant == 0) return Piece.solid(PropKind.TOOLBOX, canonToWorldDir(turn, EAST), 0, PART_SINGLE, false);
			}
			if (cu == 6) {
				if (cv == 9) {
					return Piece.solid(variant == 0 ? PropKind.STEAM_TRAP_UNIT : (variant == 1 ? PropKind.CREW_COFFEE_TABLE : PropKind.GAS_CYLINDER_RACK),
							canonToWorldDir(turn, WEST), variant, PART_SINGLE, false);
				}
				if (cv == 10) {
					return Piece.solid(variant == 0 ? PropKind.GAS_CYLINDER_RACK : (variant == 1 ? PropKind.OIL_DRUM : PropKind.CABLE_REEL),
							canonToWorldDir(turn, WEST), variant, PART_SINGLE, false);
				}
				if (cv == 12 && variant == 2) return Piece.solid(PropKind.PUMP_MOTOR_HOUSING, canonToWorldDir(turn, WEST), 2, PART_SINGLE, true);
			}
		} else if (h == 2) {
			if (cv == 1 && cu == 9 && variant == 1) {
				return Piece.wall(PropKind.PEGBOARD_TOOL_RACK, canonToWorldDir(turn, SOUTH), 1, PART_SINGLE);
			}
			if (cv == 1 && cu == 10 && variant == 1) {
				return Piece.wall(PropKind.PEGBOARD_TOOL_RACK, canonToWorldDir(turn, SOUTH), 1, PART_SINGLE);
			}
			if (cv == 1 && cu == 12 && variant != 1) {
				return Piece.solid(PropKind.INSULATED_PIPE_ELBOW, canonToWorldDir(turn, SOUTH), variant, PART_SINGLE, false);
			}
			if (cv == 1 && cu == 9 && variant != 1) {
				return Piece.wall(variant == 2 ? PropKind.HOT_SURFACE_SIGN : PropKind.PRESSURE_GAUGE, canonToWorldDir(turn, SOUTH), variant, PART_SINGLE);
			}
			if (cv == 6 && variant == 0 && (cu == 9 || cu == 10)) {
				return Piece.solid(PropKind.MACHINE_PANEL, canonToWorldDir(turn, NORTH), 0, PART_SINGLE, false);
			}
			if (cv == 6 && variant == 1 && (cu == 9 || cu == 10)) {
				return Piece.wall(PropKind.PIPE_SCHEMATIC_BOARD, canonToWorldDir(turn, NORTH), 1, cu == 9 ? PART_LEFT : PART_RIGHT);
			}
			if (cv == 6 && variant == 2 && (cu == 9 || cu == 10 || cu == 11)) {
				return Piece.solid(PropKind.STEAM_HEADER_TANK, canonToWorldDir(turn, NORTH), 2, cu == 9 ? PART_LEFT : (cu == 10 ? PART_MID : PART_RIGHT), false);
			}
			if (cu == 1 && cv == 8) {
				return Piece.wall(variant == 1 ? PropKind.PUNCH_CLOCK_WALL : PropKind.HAZARD_SIGN, canonToWorldDir(turn, EAST), variant, PART_SINGLE);
			}
			if (cu == 1 && variant == 1 && (cv == 9 || cv == 10)) {
				return Piece.solid(PropKind.CREW_LOCKER_UPPER, canonToWorldDir(turn, EAST), 1, PART_SINGLE, cv == 10);
			}
		}
		return null;
	}

	private static int canonToWorldDir(int turn, int canonDir) {
		if (canonDir == EAST || canonDir == WEST) {
			return (turn & 1) == 0 ? canonDir : Level2Plan.opposite(canonDir);
		}
		return (turn & 2) == 0 ? canonDir : Level2Plan.opposite(canonDir);
	}

	private static Piece shopPiece(Level2Plan plan, Room room, int u, int v, int h, int variant) {
		boolean flipZ = hasDoorOnSide(plan, room, NORTH) && !hasDoorOnSide(plan, room, SOUTH);
		int benchV = flipZ ? 8 : 1;
		int benchDir = flipZ ? NORTH : SOUTH;
		int oppV = 9 - benchV;
		int oppDir = Level2Plan.opposite(benchDir);

		// u=4,5 on v=1,8 and v=4,5 on u=1,8 are always outside 3x2 doorway clearances in a 2x2 room.
		if (h == 1) {
			if ((u == 4 || u == 5) && v == benchV) {
				return Piece.solid(PropKind.HEAVY_WORKBENCH, benchDir, variant, PART_SINGLE, false);
			}
			if (u == 4 && v == oppV) {
				return Piece.solid(PropKind.PARTS_DRAWER_CABINET, oppDir, variant, PART_SINGLE, false);
			}
			if (u == 5 && v == oppV) {
				return Piece.solid(PropKind.GAS_CYLINDER_RACK, oppDir, variant, PART_SINGLE, false);
			}
			if (u == 1 && v == 4) {
				return Piece.solid(variant == 2 ? PropKind.SCRAP_HEAP : PropKind.TOOLBOX, EAST, variant, PART_SINGLE, false);
			}
			if (u == 1 && v == 5) {
				return Piece.solid(variant == 2 ? PropKind.WOODEN_CRATE : PropKind.CABLE_REEL, EAST, variant, PART_SINGLE, false);
			}
			if (u == 8 && v == 4) {
				return Piece.solid(variant == 0 ? PropKind.PARTS_DRAWER_CABINET : (variant == 1 ? PropKind.CABLE_REEL : PropKind.SCRAP_HEAP),
						WEST, variant, PART_SINGLE, false);
			}
			if (u == 8 && v == 5) {
				return Piece.solid(variant == 0 ? PropKind.OIL_DRUM : PropKind.SCRAP_HEAP, WEST, variant, PART_SINGLE, false);
			}
		} else if (h == 2) {
			if ((u == 4 || u == 5) && v == benchV) {
				return Piece.wall(PropKind.PEGBOARD_TOOL_RACK, benchDir, variant, PART_SINGLE);
			}
			if (u == 1 && v == 5) {
				return Piece.wall(variant == 1 ? PropKind.HOT_SURFACE_SIGN : PropKind.HAZARD_SIGN, EAST, variant, PART_SINGLE);
			}
			if (u == 8 && v == 4 && variant != 0) {
				return Piece.wall(PropKind.PRESSURE_GAUGE, WEST, variant, PART_SINGLE);
			}
		}
		return null;
	}

	private static Piece crewPiece(Level2Plan plan, Room room, int u, int v, int w, int d, int h, int variant) {
		boolean alongX = w >= d;
		int width = alongX ? d : w;
		int heroSide = pickValveHeroSide(plan, room, alongX);
		int heroInward = Level2Plan.opposite(heroSide);
		int oppInward = Level2Plan.opposite(heroInward);
		int heroAcross = (heroSide == NORTH || heroSide == WEST) ? 1 : width - 2;
		int oppAcross = width - 1 - heroAcross;

		int along = alongX ? u : v;
		int across = alongX ? v : u;
		boolean lockerAjar = variant == 2;

		// along=4,5 are strictly outside 3x2 doorway clearances on both 2x1 and 1x2 rooms.
		if (across == heroAcross) {
			if (along == 4 || (along == 3 && isHeroColumnOpen(plan, room, alongX, heroAcross, 3))) {
				if (h == 1) return Piece.solid(PropKind.CREW_LOCKER_LOWER, heroInward, variant, PART_SINGLE, lockerAjar);
				if (h == 2) return Piece.solid(PropKind.CREW_LOCKER_UPPER, heroInward, variant, PART_SINGLE, lockerAjar);
			}
			if (along == 5) {
				if (h == 1) return Piece.solid(PropKind.INSPECTION_LOG_DESK, heroInward, variant, PART_SINGLE, false);
				if (h == 2) return Piece.wall(PropKind.PUNCH_CLOCK_WALL, heroInward, variant, PART_SINGLE);
			}
		}
		if (across == oppAcross) {
			if (h == 1 && along == 4) {
				return Piece.solid(PropKind.CREW_COFFEE_TABLE, oppInward, variant, PART_SINGLE, false);
			}
			if (h == 1 && along == 5 && variant == 2) {
				return Piece.solid(PropKind.SCRAP_HEAP, oppInward, 2, PART_SINGLE, false);
			}
			if (h == 2 && along == 4 && variant == 1) {
				return Piece.wall(PropKind.HAZARD_SIGN, oppInward, 1, PART_SINGLE);
			}
		}
		return null;
	}

	private static Piece steamPiece(int u, int v, int h, int variant) {
		// Central 3-wide steam header manifold at doorway-immune (u=3..5, v=6) facing NORTH
		if (v == 6 && u >= 3 && u <= 5) {
			if (h == 1) {
				if (u == 3) return Piece.solid(PropKind.CONDENSATE_TANK, NORTH, variant, PART_SINGLE, false);
				if (u == 4) return Piece.solid(PropKind.STEAM_TRAP_UNIT, NORTH, variant, PART_SINGLE, false);
				return switch (variant) {
					case 0 -> Piece.solid(PropKind.HANDWHEEL_MANIFOLD, NORTH, 0, PART_SINGLE, true);
					case 1 -> Piece.solid(PropKind.STEAM_TRAP_UNIT, NORTH, 1, PART_SINGLE, false);
					default -> Piece.solid(PropKind.LOCKOUT_VALVE_TAG, NORTH, 2, PART_SINGLE, true);
				};
			}
			if (h == 2) {
				int part = u == 3 ? PART_LEFT : u == 4 ? PART_MID : PART_RIGHT;
				return Piece.solid(PropKind.STEAM_HEADER_TANK, NORTH, variant, part, false);
			}
			if (h == 3 && (u == 3 || u == 5)) {
				return Piece.solid(PropKind.INSULATED_PIPE_ELBOW, NORTH, variant, PART_SINGLE, false);
			}
			return null;
		}
		if (h == 1) {
			if (u == 4 && v == 1) {
				return variant == 2
						? Piece.solid(PropKind.LOCKOUT_VALVE_TAG, SOUTH, 2, PART_SINGLE, true)
						: Piece.solid(PropKind.HANDWHEEL_MANIFOLD, SOUTH, variant, PART_SINGLE, variant == 0);
			}
			if (u == 5 && v == 1) {
				return Piece.solid(PropKind.CONDENSATE_TANK, SOUTH, variant, PART_SINGLE, false);
			}
			if (u == 8 && v == 4) {
				return Piece.solid(variant == 1 ? PropKind.TOOLBOX : (variant == 2 ? PropKind.SCRAP_HEAP : PropKind.WOODEN_CRATE),
						WEST, variant, PART_SINGLE, false);
			}
		} else if (h == 2) {
			if (u == 4 && v == 1) return Piece.wall(PropKind.HOT_SURFACE_SIGN, SOUTH, variant, PART_SINGLE);
			if (u == 5 && v == 1) return Piece.wall(PropKind.PRESSURE_GAUGE, SOUTH, variant, PART_SINGLE);
			if (u == 1 && v == 4) return Piece.wall(PropKind.HOT_SURFACE_SIGN, EAST, variant, PART_SINGLE);
		}
		return null;
	}

	private static Piece boosterPiece(int u, int v, int h, int variant) {
		if (h == 1) {
			// u=4,5 on v=1,8 and v=4,5 on u=1,8 are outside 3x2 doorway clearances in a 2x2 room.
			if (u == 4 && v == 1) return Piece.solid(PropKind.PUMP_STARTER_CABINET, SOUTH, variant, PART_SINGLE, false);
			if (variant == 0) {
				if (u == 2 && (v == 3 || v == 5)) return Piece.solid(PropKind.BOOSTER_PUMP_BODY, EAST, 0, PART_SINGLE, false);
				if (u == 2 && (v == 4 || v == 6)) return Piece.solid(PropKind.PUMP_MOTOR_HOUSING, EAST, 0, PART_SINGLE, false);
				if (u == 7 && (v == 3 || v == 5)) return Piece.solid(PropKind.BOOSTER_PUMP_BODY, WEST, 0, PART_SINGLE, false);
				if (u == 7 && (v == 4 || v == 6)) return Piece.solid(PropKind.PUMP_MOTOR_HOUSING, WEST, 0, PART_SINGLE, false);
				if (u == 6 && v == 1) return Piece.solid(PropKind.PUMP_STARTER_CABINET, SOUTH, 0, PART_SINGLE, false);
				if (u == 5 && v == 8) return Piece.solid(PropKind.HANDWHEEL_MANIFOLD, NORTH, 0, PART_SINGLE, true);
				if (u == 6 && v == 8) return Piece.solid(PropKind.OIL_DRUM, NORTH, 0, PART_SINGLE, false);
			} else if (variant == 1) {
				if (u == 2 && v == 3) return Piece.solid(PropKind.BOOSTER_PUMP_BODY, EAST, 1, PART_SINGLE, false);
				if (u == 2 && v == 4) return Piece.solid(PropKind.PUMP_MOTOR_HOUSING, EAST, 1, PART_SINGLE, true);
				if (u == 3 && v == 3) return Piece.solid(PropKind.CABLE_REEL, EAST, 1, PART_SINGLE, false);
				if (u == 3 && v == 5) return Piece.solid(PropKind.TOOLBOX, EAST, 1, PART_SINGLE, false);
				if (u == 2 && v == 6) return Piece.solid(PropKind.SCRAP_HEAP, EAST, 1, PART_SINGLE, false);
				if (u == 7 && v == 3) return Piece.solid(PropKind.BOOSTER_PUMP_BODY, WEST, 0, PART_SINGLE, false);
				if (u == 7 && v == 4) return Piece.solid(PropKind.PUMP_MOTOR_HOUSING, WEST, 0, PART_SINGLE, false);
				if (u == 7 && v == 6) return Piece.solid(PropKind.OIL_DRUM, WEST, 1, PART_SINGLE, false);
				if (u == 5 && v == 1) return Piece.solid(PropKind.LOCKOUT_VALVE_TAG, SOUTH, 1, PART_SINGLE, true);
				if (u == 5 && v == 8) return Piece.solid(PropKind.HANDWHEEL_MANIFOLD, NORTH, 1, PART_SINGLE, false);
			} else {
				if (u == 2 && v == 3) return Piece.solid(PropKind.BOOSTER_PUMP_BODY, EAST, 2, PART_SINGLE, false);
				if (u == 2 && v == 4) return Piece.solid(PropKind.PUMP_MOTOR_HOUSING, EAST, 2, PART_SINGLE, true);
				if (u == 2 && v == 6) return Piece.solid(PropKind.SCRAP_HEAP, EAST, 2, PART_SINGLE, false);
				if (u == 7 && v == 4) return Piece.solid(PropKind.BOOSTER_PUMP_BODY, WEST, 2, PART_SINGLE, false);
				if (u == 7 && v == 5) return Piece.solid(PropKind.PUMP_MOTOR_HOUSING, WEST, 2, PART_SINGLE, false);
				if (u == 5 && v == 1) return Piece.solid(PropKind.LOCKOUT_VALVE_TAG, SOUTH, 2, PART_SINGLE, true);
				if (u == 5 && v == 8) return Piece.solid(PropKind.HANDWHEEL_MANIFOLD, NORTH, 2, PART_SINGLE, false);
			}
		} else if (h == 2) {
			if (variant == 0 && u == 5 && v == 1) return Piece.wall(PropKind.PRESSURE_GAUGE, SOUTH, 0, PART_SINGLE);
			if (variant == 1 && u == 1 && v == 5) return Piece.wall(PropKind.HAZARD_SIGN, EAST, 1, PART_SINGLE);
			if (variant == 2 && u == 1 && v == 5) return Piece.wall(PropKind.PRESSURE_GAUGE, EAST, 2, PART_SINGLE);
		}
		return null;
	}

	private static int pickValveHeroSide(Level2Plan plan, Room room, boolean alongX) {
		if (alongX) {
			return (hasDoorOnSide(plan, room, NORTH) && !hasDoorOnSide(plan, room, SOUTH)) ? SOUTH : NORTH;
		}
		return (hasDoorOnSide(plan, room, WEST) && !hasDoorOnSide(plan, room, EAST)) ? EAST : WEST;
	}

	private static int pickValveHeroSpan(Level2Plan plan, Room room, int heroSide, boolean alongX, int length) {
		int across = (heroSide == NORTH || heroSide == WEST) ? 1 : ((alongX ? room.h() : room.w()) * CELL) - 2;
		int[] candidates = (alongX ? room.h() : room.w()) <= 1 ? new int[] {3, 4, 2} : new int[] {3, 4, 2, 5};
		int best = 3;
		int bestClear = -1;
		for (int start : candidates) {
			if (start < 1 || start + 2 > length - 2) continue;
			int clear = 0;
			for (int k = 0; k < 3; k++) {
				int lx = room.x0() + (alongX ? start + k : across);
				int lz = room.z0() + (alongX ? across : start + k);
				if (!inDoorwayClearance(plan, room, lx, lz) && !isCenterLampSpot(room, lx, lz)
						&& !isVariant2EmergencyLightSpot(room, lx, lz)) {
					clear++;
				}
			}
			if (clear > bestClear) {
				bestClear = clear;
				best = start;
				if (clear == 3) break;
			}
		}
		return best;
	}

	private static Piece valvePiece(Level2Plan plan, Room room, int u, int v, int w, int d, int h, int variant) {
		boolean alongX = w >= d;
		int length = alongX ? w : d;
		int width = alongX ? d : w;
		int heroSide = pickValveHeroSide(plan, room, alongX);
		int heroInward = Level2Plan.opposite(heroSide);
		int heroAcross = (heroSide == NORTH || heroSide == WEST) ? 1 : width - 2;
		int oppAcross = width - 1 - heroAcross;
		int heroStart = pickValveHeroSpan(plan, room, heroSide, alongX, length);
		int farAlong = length - 2;
		boolean farClear = !isHeroColumnOpen(plan, room, alongX, 2, farAlong) ? false : true;
		boolean nearClear = isHeroColumnOpen(plan, room, alongX, 2, 1);
		int endAlong = farClear ? farAlong : (nearClear ? 1 : -1);
		int otherAlong = endAlong == 1 ? farAlong : 1;
		int endInward = endAlong == 1 ? (alongX ? EAST : SOUTH) : (alongX ? WEST : NORTH);

		int along = alongX ? u : v;
		int across = alongX ? v : u;

		// Hero 3-wide console + schematic board wall
		if (across == heroAcross && along >= heroStart && along <= heroStart + 2) {
			int offset = along - heroStart;
			int part = valvePartForColumn(plan, room, heroSide, alongX, heroAcross, heroStart, offset);
			if (h == 1) {
				return Piece.solid(PropKind.VALVE_CONTROL_CONSOLE, heroInward, variant, part, false);
			}
			if (h == 2) {
				return Piece.wall(PropKind.PIPE_SCHEMATIC_BOARD, heroInward, variant, part);
			}
			return null;
		}

		if (width <= 5) {
			// Compact 2x1 / 1x2 layout: keep center across=2 corridor unobstructed except at door-free end wall.
			if (endAlong >= 0) {
				if (h == 1 && along == endAlong && across == 2) {
					return switch (variant) {
						case 0 -> Piece.solid(PropKind.HANDWHEEL_MANIFOLD, endInward, 0, PART_SINGLE, true);
						case 1 -> Piece.solid(PropKind.HANDWHEEL_MANIFOLD, endInward, 1, PART_SINGLE, false);
						default -> Piece.solid(PropKind.LOCKOUT_VALVE_TAG, endInward, 2, PART_SINGLE, true);
					};
				}
				if (h == 1 && along == endAlong && across == oppAcross) {
					return switch (variant) {
						case 0 -> Piece.solid(PropKind.WOODEN_CRATE, Level2Plan.opposite(heroInward), 0, PART_SINGLE, false);
						case 1 -> Piece.solid(PropKind.LOCKOUT_VALVE_TAG, Level2Plan.opposite(heroInward), 1, PART_SINGLE, true);
						default -> Piece.solid(PropKind.HANDWHEEL_MANIFOLD, Level2Plan.opposite(heroInward), 2, PART_SINGLE, false);
					};
				}
			} else if (h == 1 && along == 4 && across == oppAcross) {
				// Both short ends have doors: mount valve manifold on the door-free middle of oppAcross.
				return variant == 2
						? Piece.solid(PropKind.LOCKOUT_VALVE_TAG, Level2Plan.opposite(heroInward), 2, PART_SINGLE, true)
						: Piece.solid(PropKind.HANDWHEEL_MANIFOLD, Level2Plan.opposite(heroInward), variant, PART_SINGLE, variant == 0);
			}
			if (h == 1 && along == otherAlong && across == heroAcross) {
				return switch (variant) {
					case 0 -> Piece.solid(PropKind.PUMP_STARTER_CABINET, heroInward, 0, PART_SINGLE, false);
					case 1 -> Piece.solid(PropKind.TOOLBOX, heroInward, 1, PART_SINGLE, false);
					default -> Piece.solid(PropKind.SCRAP_HEAP, heroInward, 2, PART_SINGLE, false);
				};
			}
			if (h == 2 && along == 4 && across == heroAcross) {
				return Piece.wall(variant == 1 ? PropKind.HAZARD_SIGN : PropKind.PRESSURE_GAUGE, heroInward, variant, PART_SINGLE);
			}
			return null;
		}

		// 2x2 Valve Control Room layout (across=4,5 and along=4,5 are always outside 3x2 doorway clearances)
		if (h == 1) {
			int valveAlong = endAlong >= 0 ? endAlong : (length - 2);
			if (along == valveAlong && across == 4) {
				return variant == 2
						? Piece.solid(PropKind.LOCKOUT_VALVE_TAG, endInward, 2, PART_SINGLE, true)
						: Piece.solid(PropKind.HANDWHEEL_MANIFOLD, endInward, variant, PART_SINGLE, variant == 0);
			}
			if (along == valveAlong && across == 5) {
				return switch (variant) {
					case 0 -> Piece.solid(PropKind.HANDWHEEL_MANIFOLD, endInward, 0, PART_SINGLE, true);
					case 1 -> Piece.solid(PropKind.LOCKOUT_VALVE_TAG, endInward, 1, PART_SINGLE, true);
					default -> Piece.solid(PropKind.HANDWHEEL_MANIFOLD, endInward, 2, PART_SINGLE, false);
				};
			}
			if (along == 4 && across == oppAcross) {
				return switch (variant) {
					case 0 -> Piece.solid(PropKind.PUMP_STARTER_CABINET, Level2Plan.opposite(heroInward), 0, PART_SINGLE, false);
					case 1 -> Piece.solid(PropKind.TOOLBOX, Level2Plan.opposite(heroInward), 1, PART_SINGLE, false);
					default -> Piece.solid(PropKind.SCRAP_HEAP, Level2Plan.opposite(heroInward), 2, PART_SINGLE, false);
				};
			}
			if (along == 5 && across == oppAcross) {
				return switch (variant) {
					case 0 -> Piece.solid(PropKind.WOODEN_CRATE, Level2Plan.opposite(heroInward), 0, PART_SINGLE, false);
					case 1 -> Piece.solid(PropKind.CABLE_REEL, Level2Plan.opposite(heroInward), 1, PART_SINGLE, false);
					default -> Piece.solid(PropKind.WOODEN_CRATE, Level2Plan.opposite(heroInward), 2, PART_SINGLE, false);
				};
			}
		} else if (h == 2) {
			int gaugeAlong = endAlong >= 0 ? endAlong : (length - 2);
			if (along == gaugeAlong && across == 3) {
				return Piece.wall(PropKind.PRESSURE_GAUGE, endInward, variant, PART_SINGLE);
			}
			if (variant == 1 && along == 4 && across == oppAcross) {
				return Piece.wall(PropKind.HAZARD_SIGN, Level2Plan.opposite(heroInward), 1, PART_SINGLE);
			}
		}
		return null;
	}

	private static int valvePartForColumn(Level2Plan plan, Room room, int heroSide, boolean alongX, int across, int start, int offset) {
		boolean leftOk = isHeroColumnOpen(plan, room, alongX, across, start);
		boolean midOk = isHeroColumnOpen(plan, room, alongX, across, start + 1);
		boolean rightOk = isHeroColumnOpen(plan, room, alongX, across, start + 2);
		boolean flipOrder = (heroSide == SOUTH || heroSide == WEST);
		if (leftOk && midOk && rightOk) {
			if (!flipOrder) {
				return offset == 0 ? PART_LEFT : offset == 1 ? PART_MID : PART_RIGHT;
			}
			return offset == 0 ? PART_RIGHT : offset == 1 ? PART_MID : PART_LEFT;
		}
		return PART_SINGLE;
	}

	private static boolean isHeroColumnOpen(Level2Plan plan, Room room, boolean alongX, int across, int along) {
		int lx = room.x0() + (alongX ? along : across);
		int lz = room.z0() + (alongX ? across : along);
		return !inDoorwayClearance(plan, room, lx, lz) && !isCenterLampSpot(room, lx, lz)
				&& !isVariant2EmergencyLightSpot(room, lx, lz);
	}

	private static Piece waterPiece(Level2Plan plan, Room room, int u, int v, int h, int variant) {
		boolean flipZ = hasDoorOnSide(plan, room, NORTH) && !hasDoorOnSide(plan, room, SOUTH);
		int tankV = flipZ ? 7 : 2;
		int tankDir = flipZ ? NORTH : SOUTH;
		int oppV = flipZ ? 1 : 8;
		int oppDir = flipZ ? SOUTH : NORTH;

		if (v == tankV && (u == 2 || u == 4 || u == 6)) {
			if (h == 1) return Piece.solid(PropKind.FILTRATION_TANK_LOWER, tankDir, variant, PART_SINGLE, false);
			if (h == 2) return Piece.solid(PropKind.FILTRATION_TANK_UPPER, tankDir, variant, PART_SINGLE, false);
			return null;
		}

		if (h == 1) {
			// u=4,5 on oppV and v=4,5 on u=1,8 are always outside 3x2 doorway clearances in a 2x2 room.
			if (u == 5 && v == oppV) {
				return Piece.solid(PropKind.SAMPLING_SINK, oppDir, variant, PART_SINGLE, variant == 1);
			}
			if (u == 4 && v == oppV) {
				return Piece.solid(PropKind.CHEMICAL_DOSING_DRUM, oppDir, variant, PART_SINGLE, false);
			}
			if (variant == 0) {
				if (u == 3 && v == oppV) return Piece.solid(PropKind.HANDWHEEL_MANIFOLD, oppDir, 0, PART_SINGLE, true);
				if (u == 8 && v == 4) return Piece.solid(PropKind.CHEMICAL_DOSING_DRUM, WEST, 0, PART_SINGLE, false);
				if (u == 8 && v == 5) return Piece.solid(PropKind.CHEMICAL_DOSING_DRUM, WEST, 0, PART_SINGLE, false);
			} else if (variant == 1) {
				if (u == 8 && v == 4) return Piece.solid(PropKind.CHEMICAL_DOSING_DRUM, WEST, 1, PART_SINGLE, false);
				if (u == 8 && v == 5) return Piece.solid(PropKind.HANDWHEEL_MANIFOLD, WEST, 1, PART_SINGLE, true);
				if (u == 1 && v == 4) return Piece.solid(PropKind.TOOLBOX, EAST, 1, PART_SINGLE, false);
			} else {
				if (u == 3 && v == oppV) return Piece.solid(PropKind.LOCKOUT_VALVE_TAG, oppDir, 2, PART_SINGLE, true);
				if (u == 8 && v == 4) return Piece.solid(PropKind.CHEMICAL_DOSING_DRUM, WEST, 2, PART_SINGLE, false);
				if (u == 8 && v == 5) return Piece.solid(PropKind.WOODEN_CRATE, WEST, 2, PART_SINGLE, false);
			}
		} else if (h == 2) {
			if (u == 1 && v == 5) {
				return Piece.wall(variant == 1 ? PropKind.HAZARD_SIGN : PropKind.PRESSURE_GAUGE, EAST, variant, PART_SINGLE);
			}
			if (variant == 1 && u == 8 && v == 4) {
				return Piece.wall(PropKind.PRESSURE_GAUGE, WEST, 1, PART_SINGLE);
			}
		}
		return null;
	}

	/**
	 * Resolves whether a corridor column (x, z) carries a wall-mounted utility room plaque
	 * at height h (preferred h=2 beside the steel door, fallback h=3 on the door lintel).
	 */
	static SignSpot signAt(long seed, int x, int z, int h) {
		if (h != 2 && h != 3) return null;
		int rx = Math.floorDiv(x, SIZE), rz = Math.floorDiv(z, SIZE);
		int lx = Math.floorMod(x, SIZE), lz = Math.floorMod(z, SIZE);
		Level2Plan plan = Level2Plan.of(seed, rx, rz);
		int i = lx / CELL, j = lz / CELL;
		int cell = Level2Plan.cell(i, j);
		if (plan.roomOf[cell] >= 0) return null;
		int ox = lx % CELL, oz = lz % CELL;

		for (int d = 0; d < 4; d++) {
			Feature feature = plan.feature(cell, d);
			if (feature != Feature.DOOR && feature != Feature.LOCKED_DOOR) continue;
			int ri = i + DX[d], rj = j + DZ[d];
			if (ri < 0 || rj < 0 || ri >= N || rj >= N) continue;
			int roomIdx = plan.roomOf[Level2Plan.cell(ri, rj)];
			if (roomIdx < 0) continue;
			Room room = plan.rooms.get(roomIdx);
			if (room.kind().renovated()
					&& Level2PoiPlan.site(seed, rx * SIZE + ri * CELL + 2, rz * SIZE + rj * CELL + 2) != null) {
				continue;
			}
			int kind = signKind(room.kind());
			if (kind < 0) continue;

			int front = (d == NORTH || d == WEST) ? 1 : CELL - 2;
			int across = (d == NORTH || d == SOUTH) ? oz : ox;
			if (across != front) continue;
			int along = (d == NORTH || d == SOUTH) ? ox : oz;
			if (along < 1 || along > 3) continue;

			int preferred = chooseDoorSignAlong(seed, plan, rx, rz, i, j, d);
			int expectedH = preferred == 2 ? 3 : 2;
			if (along != preferred || h != expectedH) continue;
			if (Level2PoiPlan.at(seed, x, z) != null) return null;
			return new SignSpot(x, z, expectedH, Level2Plan.opposite(d), kind, signCode(seed, rx, rz, room));
		}
		return null;
	}

	private static int chooseDoorSignAlong(long seed, Level2Plan plan, int rx, int rz, int i, int j, int d) {
		int[] order = {1, 3};
		for (int along : order) {
			if (canMountSideSign(seed, plan, rx, rz, i, j, d, along)) return along;
		}
		return 2;
	}

	private static boolean canMountSideSign(long seed, Level2Plan plan, int rx, int rz, int i, int j, int d, int along) {
		int front = (d == NORTH || d == WEST) ? 1 : CELL - 2;
		int ox = (d == NORTH || d == SOUTH) ? along : front;
		int oz = (d == NORTH || d == SOUTH) ? front : along;
		int x = rx * SIZE + i * CELL + ox;
		int z = rz * SIZE + j * CELL + oz;
		if (Level2Layout.tile(seed, x, z).kind() != Kind.FLOOR) return false;
		if (Level2Layout.mark(seed, x, z) != null) return false;
		if (Level2PoiPlan.at(seed, x, z) != null) return false;
		int bx = x + DX[d], bz = z + DZ[d];
		if (Level2Layout.tile(seed, bx, bz).kind() != Kind.WALL) return false;
		return !Level2Layout.isNoclipWall(seed, bx, bz);
	}

	/** Pure telemetry translation key selector based on real Level 2 climate and gas zones. */
	static String sectorTelemetryKey(boolean hotHere, boolean coldHere, boolean gasHere,
			boolean hasHotInRegion, boolean hasColdInRegion, boolean hasGasInRegion) {
		if (gasHere) return "message.noclip_backrooms.level2.utility.telemetry_gas_here";
		if (hotHere) return "message.noclip_backrooms.level2.utility.telemetry_hot_here";
		if (coldHere) return "message.noclip_backrooms.level2.utility.telemetry_cold_here";
		if (hasGasInRegion) return "message.noclip_backrooms.level2.utility.telemetry_gas_region";
		if (hasHotInRegion && hasColdInRegion) return "message.noclip_backrooms.level2.utility.telemetry_mixed_region";
		if (hasHotInRegion) return "message.noclip_backrooms.level2.utility.telemetry_hot_region";
		if (hasColdInRegion) return "message.noclip_backrooms.level2.utility.telemetry_cold_region";
		return "message.noclip_backrooms.level2.utility.telemetry_nominal";
	}

	/** Phase 4 non-spoilery telemetry clue pointing vaguely toward nearest EL3A or Exit 3. */
	record LandmarkClue(String targetKey, String directionKey, String bandKey) {
	}

	static boolean shouldTriggerPipeKnock(RoomKind kind, boolean aloneInRoom, long ticksSinceLastKnock, int roll100) {
		return (kind == RoomKind.BOOSTER_PUMP_ROOM || kind == RoomKind.L_ROOM)
				&& aloneInRoom
				&& ticksSinceLastKnock >= 1200L
				&& roll100 >= 0 && roll100 < 18;
	}

	static boolean shouldTriggerValveHiss(RoomKind kind, long ticksSinceValveTurn, double distanceFromValve,
			long ticksSinceLastHiss, int roll100) {
		return (kind == RoomKind.STEAM_MANIFOLD_ROOM || kind == RoomKind.VALVE_CONTROL_ROOM)
				&& ticksSinceValveTurn >= 40L && ticksSinceValveTurn <= 2400L
				&& distanceFromValve >= 10.0
				&& ticksSinceLastHiss >= 900L
				&& roll100 >= 0 && roll100 < 35;
	}

	static boolean shouldTriggerCrewLocker(RoomKind kind, boolean lookingAway, double distanceFromLocker,
			long ticksSinceClosed, long ticksSinceLastTrigger, int roll100) {
		return (kind == RoomKind.CREW_BOOTH || kind == RoomKind.L_ROOM)
				&& lookingAway
				&& distanceFromLocker >= 3.5 && distanceFromLocker <= 16.0
				&& ticksSinceClosed >= 30L && ticksSinceClosed <= 1200L
				&& ticksSinceLastTrigger >= 1200L
				&& roll100 >= 0 && roll100 < 40;
	}

	static boolean shouldTriggerGaugeJump(int style, long ticksSinceLastJump, int roll100) {
		return style != 2 && ticksSinceLastJump >= 200L && roll100 >= 0 && roll100 < 45;
	}

	static LandmarkClue nearestLandmarkClue(long seed, int x, int z) {
		int rx = Math.floorDiv(x, SIZE), rz = Math.floorDiv(z, SIZE);
		double bestDist = Double.MAX_VALUE;
		String bestTarget = null;
		int bestDx = 0, bestDz = 0;

		for (int drx = -2; drx <= 2; drx++) {
			for (int drz = -2; drz <= 2; drz++) {
				int crx = rx + drx, crz = rz + drz;
				Level2Plan plan = Level2Plan.of(seed, crx, crz);
				int baseX = crx * SIZE, baseZ = crz * SIZE;
				for (Room room : plan.rooms) {
					if (room.kind() != RoomKind.EL3A) continue;
					int tx = baseX + (room.x0() + room.x1()) / 2;
					int tz = baseZ + (room.z0() + room.z1()) / 2;
					double dist = Math.hypot(tx - x, tz - z);
					if (dist < bestDist) {
						bestDist = dist;
						bestTarget = "message.noclip_backrooms.level2.utility.target_el3a";
						bestDx = tx - x;
						bestDz = tz - z;
					}
				}
				for (int cell = 0; cell < N * N; cell++) {
					for (int d = 0; d < 4; d++) {
						if (plan.exits[cell * 4 + d] != Level2Exit.MARKED_3) continue;
						int tx = baseX + (cell % N) * CELL + 2 + DX[d] * 2;
						int tz = baseZ + (cell / N) * CELL + 2 + DZ[d] * 2;
						double dist = Math.hypot(tx - x, tz - z);
						if (dist < bestDist) {
							bestDist = dist;
							bestTarget = "message.noclip_backrooms.level2.utility.target_exit3";
							bestDx = tx - x;
							bestDz = tz - z;
						}
					}
				}
			}
		}
		if (bestTarget == null) return null;
		return new LandmarkClue(bestTarget, compassDirectionKey(bestDx, bestDz), distanceBandKey(bestDist));
	}

	private static String compassDirectionKey(int dx, int dz) {
		if (dx == 0 && dz == 0) return "message.noclip_backrooms.level2.utility.dir_n";
		double deg = Math.toDegrees(Math.atan2(dx, -dz));
		double norm = ((deg % 360.0) + 360.0) % 360.0;
		int sector = (int) Math.floor((norm + 22.5) / 45.0) & 7;
		String suffix = switch (sector) {
			case 1 -> "ne";
			case 2 -> "e";
			case 3 -> "se";
			case 4 -> "s";
			case 5 -> "sw";
			case 6 -> "w";
			case 7 -> "nw";
			default -> "n";
		};
		return "message.noclip_backrooms.level2.utility." + "dir_" + suffix;
	}

	private static String distanceBandKey(double dist) {
		if (dist <= 64.0) return "message.noclip_backrooms.level2.utility.band_near";
		if (dist <= 140.0) return "message.noclip_backrooms.level2.utility.band_mid";
		return "message.noclip_backrooms.level2.utility.band_far";
	}
}
