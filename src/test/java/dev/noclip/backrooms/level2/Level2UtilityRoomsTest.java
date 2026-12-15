package dev.noclip.backrooms.level2;

import static dev.noclip.backrooms.level2.Level2Plan.CELL;
import static dev.noclip.backrooms.level2.Level2Plan.DX;
import static dev.noclip.backrooms.level2.Level2Plan.DZ;
import static dev.noclip.backrooms.level2.Level2Plan.N;
import static dev.noclip.backrooms.level2.Level2Plan.SIZE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.noclip.backrooms.level2.Level2Layout.Kind;
import dev.noclip.backrooms.level2.Level2Plan.Feature;
import dev.noclip.backrooms.level2.Level2Plan.Room;
import dev.noclip.backrooms.level2.Level2Plan.RoomKind;
import dev.noclip.backrooms.level2.Level2UtilityRooms.Piece;
import dev.noclip.backrooms.level2.Level2UtilityRooms.PropKind;
import dev.noclip.backrooms.level2.Level2UtilityRooms.SignSpot;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Pure JUnit 5 verification for Level 2 Phase 1 realistic utility rooms (no MinecraftClient / Bootstrap).
 */
final class Level2UtilityRoomsTest {
	private static final long[] SEEDS = {1L, 42L, 12345L, 20261209L};
	private static final List<String> PHASE1_BLOCK_IDS = List.of(
			"utility_room_sign",
			"concrete_plinth",
			"floor_drain_grate",
			"booster_pump_body",
			"pump_motor_housing",
			"pump_starter_cabinet",
			"pipe_schematic_board",
			"valve_control_console",
			"handwheel_manifold",
			"lockout_valve_tag",
			"filtration_tank_lower",
			"filtration_tank_upper",
			"chemical_dosing_drum",
			"sampling_sink",
			"heavy_workbench",
			"pegboard_tool_rack",
			"parts_drawer_cabinet",
			"gas_cylinder_rack",
			"crew_locker_lower",
			"crew_locker_upper",
			"punch_clock_wall",
			"inspection_log_desk",
			"crew_coffee_table",
			"steam_header_tank",
			"steam_trap_unit",
			"condensate_tank",
			"hot_surface_sign",
			"insulated_pipe_elbow");

	@Test
	void allPhase1To3RoomsAndAllThreeVariantsGenerateCleanly() {
		boolean[] pumpVars = new boolean[3];
		boolean[] valveVars = new boolean[3];
		boolean[] waterVars = new boolean[3];
		boolean[] shopVars = new boolean[3];
		boolean[] crewVars = new boolean[3];
		boolean[] steamVars = new boolean[3];
		boolean[] storageVars = new boolean[3];
		boolean[] machinesVars = new boolean[3];
		boolean[] lRoomVars = new boolean[3];
		boolean[] lRoomTurns = new boolean[4];

		for (long seed : SEEDS) {
			for (int rx = -2; rx <= 2; rx++) {
				for (int rz = -2; rz <= 2; rz++) {
					if (Level2Boiler.at(seed, rx, rz)) continue;
					Level2Plan plan = Level2Plan.of(seed, rx, rz);
					int baseX = rx * SIZE, baseZ = rz * SIZE;
					for (Room room : plan.rooms) {
						boolean utility = room.kind().utility();
						boolean renovated = room.kind().renovated()
								&& Level2PoiPlan.site(seed, baseX + room.x0() + 2, baseZ + room.z0() + 2) == null;
						if (!utility && !renovated) continue;
						int v = Level2UtilityRooms.variant(seed, rx, rz, room);
						assertTrue(v >= 0 && v <= 2);
						if (utility) {
							assertEquals(v != 2, room.lit(), "Variant 2 must be unlit and 0/1 lit");
						}
						switch (room.kind()) {
							case BOOSTER_PUMP_ROOM -> {
								pumpVars[v] = true;
								verifyBoosterRoom(seed, rx, rz, plan, room, v);
							}
							case VALVE_CONTROL_ROOM -> {
								valveVars[v] = true;
								verifyValveControlRoom(seed, rx, rz, plan, room, v);
							}
							case WATER_TREATMENT_ROOM -> {
								waterVars[v] = true;
								verifyWaterTreatmentRoom(seed, rx, rz, plan, room, v);
							}
							case MAINTENANCE_SHOP -> {
								shopVars[v] = true;
								verifyMaintenanceShop(seed, rx, rz, plan, room, v);
							}
							case CREW_BOOTH -> {
								crewVars[v] = true;
								verifyCrewBooth(seed, rx, rz, plan, room, v);
							}
							case STEAM_MANIFOLD_ROOM -> {
								steamVars[v] = true;
								verifySteamManifoldRoom(seed, rx, rz, plan, room, v);
							}
							case STORAGE -> {
								storageVars[v] = true;
								verifyStorageRoom(seed, rx, rz, plan, room, v);
							}
							case MACHINES -> {
								machinesVars[v] = true;
								verifyMachinesRoom(seed, rx, rz, plan, room, v);
							}
							case L_ROOM -> {
								lRoomVars[v] = true;
								lRoomTurns[(room.i() + 2 * room.j()) & 3] = true;
								verifyLRoom(seed, rx, rz, plan, room, v);
							}
							default -> {}
						}
					}
				}
			}
		}

		for (int v = 0; v < 3; v++) {
			assertTrue(pumpVars[v], "Missing BOOSTER_PUMP_ROOM variant " + v);
			assertTrue(valveVars[v], "Missing VALVE_CONTROL_ROOM variant " + v);
			assertTrue(waterVars[v], "Missing WATER_TREATMENT_ROOM variant " + v);
			assertTrue(shopVars[v], "Missing MAINTENANCE_SHOP variant " + v);
			assertTrue(crewVars[v], "Missing CREW_BOOTH variant " + v);
			assertTrue(steamVars[v], "Missing STEAM_MANIFOLD_ROOM variant " + v);
			assertTrue(storageVars[v], "Missing STORAGE variant " + v);
			assertTrue(machinesVars[v], "Missing MACHINES variant " + v);
			assertTrue(lRoomVars[v], "Missing L_ROOM variant " + v);
		}
		for (int turn = 0; turn < 4; turn++) {
			assertTrue(lRoomTurns[turn], "Missing L_ROOM rotation turn " + turn);
		}
	}

	private static void verifyBoosterRoom(long seed, int rx, int rz, Level2Plan plan, Room room, int v) {
		Set<PropKind> props = collectProps(seed, rx, rz, plan, room);
		assertTrue(props.contains(PropKind.BOOSTER_PUMP_BODY), "BOOSTER_PUMP_ROOM v" + v + " missing pump body");
		assertTrue(props.contains(PropKind.PUMP_MOTOR_HOUSING), "BOOSTER_PUMP_ROOM v" + v + " missing motor housing");
		assertTrue(props.contains(PropKind.PUMP_STARTER_CABINET), "BOOSTER_PUMP_ROOM v" + v + " missing starter cabinet");
		assertTrue(hasFloorKind(seed, rx, rz, plan, room, Level2UtilityRooms.FLOOR_PLINTH), "BOOSTER_PUMP_ROOM missing plinth");
		assertTrue(hasFloorKind(seed, rx, rz, plan, room, Level2UtilityRooms.FLOOR_DRAIN), "BOOSTER_PUMP_ROOM missing drain");
		verifyVariant2EmergencyLight(seed, rx, rz, room, v);
	}

	private static void verifyValveControlRoom(long seed, int rx, int rz, Level2Plan plan, Room room, int v) {
		Set<PropKind> props = collectProps(seed, rx, rz, plan, room);
		assertTrue(props.contains(PropKind.PIPE_SCHEMATIC_BOARD), "VALVE_CONTROL_ROOM v" + v + " missing schematic board");
		assertTrue(props.contains(PropKind.VALVE_CONTROL_CONSOLE), "VALVE_CONTROL_ROOM v" + v + " missing console");
		assertTrue(props.contains(PropKind.HANDWHEEL_MANIFOLD) || props.contains(PropKind.LOCKOUT_VALVE_TAG),
				"VALVE_CONTROL_ROOM v" + v + " missing handwheel/LOTO valve");
		assertTrue(hasFloorKind(seed, rx, rz, plan, room, Level2UtilityRooms.FLOOR_PLINTH), "VALVE_CONTROL_ROOM missing plinth");
		verifyVariant2EmergencyLight(seed, rx, rz, room, v);
	}

	private static void verifyWaterTreatmentRoom(long seed, int rx, int rz, Level2Plan plan, Room room, int v) {
		Set<PropKind> props = collectProps(seed, rx, rz, plan, room);
		assertTrue(props.contains(PropKind.FILTRATION_TANK_LOWER), "WATER_TREATMENT_ROOM v" + v + " missing lower tank");
		assertTrue(props.contains(PropKind.FILTRATION_TANK_UPPER), "WATER_TREATMENT_ROOM v" + v + " missing upper tank");
		assertTrue(props.contains(PropKind.CHEMICAL_DOSING_DRUM), "WATER_TREATMENT_ROOM v" + v + " missing dosing drum");
		assertTrue(props.contains(PropKind.SAMPLING_SINK), "WATER_TREATMENT_ROOM v" + v + " missing sampling sink");
		assertTrue(hasFloorKind(seed, rx, rz, plan, room, Level2UtilityRooms.FLOOR_PLINTH), "WATER_TREATMENT_ROOM missing plinth");
		assertTrue(hasFloorKind(seed, rx, rz, plan, room, Level2UtilityRooms.FLOOR_DRAIN), "WATER_TREATMENT_ROOM missing drain");
		verifyVariant2EmergencyLight(seed, rx, rz, room, v);
	}

	private static void verifyMaintenanceShop(long seed, int rx, int rz, Level2Plan plan, Room room, int v) {
		Set<PropKind> props = collectProps(seed, rx, rz, plan, room);
		assertTrue(props.contains(PropKind.HEAVY_WORKBENCH), "MAINTENANCE_SHOP v" + v + " missing workbench");
		assertTrue(props.contains(PropKind.PEGBOARD_TOOL_RACK), "MAINTENANCE_SHOP v" + v + " missing pegboard");
		assertTrue(props.contains(PropKind.PARTS_DRAWER_CABINET), "MAINTENANCE_SHOP v" + v + " missing parts drawer");
		assertTrue(props.contains(PropKind.GAS_CYLINDER_RACK), "MAINTENANCE_SHOP v" + v + " missing gas cylinder rack");
		assertTrue(hasFloorKind(seed, rx, rz, plan, room, Level2UtilityRooms.FLOOR_PLINTH), "MAINTENANCE_SHOP missing plinth");
		assertTrue(hasFloorKind(seed, rx, rz, plan, room, Level2UtilityRooms.FLOOR_DRAIN), "MAINTENANCE_SHOP missing drain");
		verifyVariant2EmergencyLight(seed, rx, rz, room, v);
	}

	private static void verifyCrewBooth(long seed, int rx, int rz, Level2Plan plan, Room room, int v) {
		Set<PropKind> props = collectProps(seed, rx, rz, plan, room);
		assertTrue(props.contains(PropKind.CREW_LOCKER_LOWER), "CREW_BOOTH v" + v + " missing lower locker");
		assertTrue(props.contains(PropKind.CREW_LOCKER_UPPER), "CREW_BOOTH v" + v + " missing upper locker");
		assertTrue(props.contains(PropKind.PUNCH_CLOCK_WALL), "CREW_BOOTH v" + v + " missing punch clock");
		assertTrue(props.contains(PropKind.INSPECTION_LOG_DESK), "CREW_BOOTH v" + v + " missing inspection log desk");
		assertTrue(props.contains(PropKind.CREW_COFFEE_TABLE), "CREW_BOOTH v" + v + " missing coffee table");
		assertTrue(hasFloorKind(seed, rx, rz, plan, room, Level2UtilityRooms.FLOOR_PLINTH), "CREW_BOOTH missing plinth");
		verifyVariant2EmergencyLight(seed, rx, rz, room, v);
	}

	private static void verifySteamManifoldRoom(long seed, int rx, int rz, Level2Plan plan, Room room, int v) {
		Set<PropKind> props = collectProps(seed, rx, rz, plan, room);
		assertTrue(props.contains(PropKind.STEAM_HEADER_TANK), "STEAM_MANIFOLD_ROOM v" + v + " missing steam header");
		assertTrue(props.contains(PropKind.STEAM_TRAP_UNIT), "STEAM_MANIFOLD_ROOM v" + v + " missing steam trap");
		assertTrue(props.contains(PropKind.CONDENSATE_TANK), "STEAM_MANIFOLD_ROOM v" + v + " missing condensate tank");
		assertTrue(props.contains(PropKind.HOT_SURFACE_SIGN), "STEAM_MANIFOLD_ROOM v" + v + " missing hot surface sign");
		assertTrue(props.contains(PropKind.INSULATED_PIPE_ELBOW), "STEAM_MANIFOLD_ROOM v" + v + " missing pipe elbow");
		assertTrue(hasFloorKind(seed, rx, rz, plan, room, Level2UtilityRooms.FLOOR_PLINTH), "STEAM_MANIFOLD_ROOM missing plinth");
		assertTrue(hasFloorKind(seed, rx, rz, plan, room, Level2UtilityRooms.FLOOR_DRAIN), "STEAM_MANIFOLD_ROOM missing drain");
		verifyVariant2EmergencyLight(seed, rx, rz, room, v);
	}

	private static void verifyStorageRoom(long seed, int rx, int rz, Level2Plan plan, Room room, int v) {
		Set<PropKind> props = collectProps(seed, rx, rz, plan, room);
		assertTrue(props.contains(PropKind.WOODEN_CRATE) || props.contains(PropKind.LUMBER_STACK),
				"STORAGE v" + v + " missing storage crate/lumber");
		assertTrue(props.contains(PropKind.CABLE_REEL) || props.contains(PropKind.OIL_DRUM) || props.contains(PropKind.CHEMICAL_DOSING_DRUM),
				"STORAGE v" + v + " missing reel/drum");
		assertTrue(hasFloorKind(seed, rx, rz, plan, room, Level2UtilityRooms.FLOOR_PLINTH), "STORAGE missing plinth");
		assertTrue(hasFloorKind(seed, rx, rz, plan, room, Level2UtilityRooms.FLOOR_DRAIN), "STORAGE missing drain");
		verifyRenovatedUnlitLight(seed, rx, rz, room);
	}

	private static void verifyMachinesRoom(long seed, int rx, int rz, Level2Plan plan, Room room, int v) {
		Set<PropKind> props = collectProps(seed, rx, rz, plan, room);
		assertTrue(props.contains(PropKind.PUMP_STARTER_CABINET), "MACHINES v" + v + " missing starter cabinet");
		assertTrue(props.contains(PropKind.MACHINE_CABINET), "MACHINES v" + v + " missing machine cabinet");
		assertTrue(props.contains(PropKind.MACHINE_PANEL), "MACHINES v" + v + " missing machine panel");
		assertTrue(hasFloorKind(seed, rx, rz, plan, room, Level2UtilityRooms.FLOOR_PLINTH), "MACHINES missing plinth");
		assertTrue(hasFloorKind(seed, rx, rz, plan, room, Level2UtilityRooms.FLOOR_DRAIN), "MACHINES missing drain");
		verifyRenovatedUnlitLight(seed, rx, rz, room);
	}

	private static void verifyLRoom(long seed, int rx, int rz, Level2Plan plan, Room room, int v) {
		Set<PropKind> props = collectProps(seed, rx, rz, plan, room);
		assertTrue(props.contains(PropKind.PUMP_STARTER_CABINET), "L_ROOM v" + v + " missing starter cabinet");
		assertTrue(props.contains(PropKind.INSPECTION_LOG_DESK), "L_ROOM v" + v + " missing log desk");
		assertTrue(hasFloorKind(seed, rx, rz, plan, room, Level2UtilityRooms.FLOOR_PLINTH), "L_ROOM missing plinth");
		assertTrue(hasFloorKind(seed, rx, rz, plan, room, Level2UtilityRooms.FLOOR_DRAIN), "L_ROOM missing drain");
		int baseX = rx * SIZE, baseZ = rz * SIZE;
		for (int u = 0; u < 3 * CELL; u++) {
			for (int vz = 0; vz < 3 * CELL; vz++) {
				if (Level2Plan.cutAway(room, u, vz)) {
					assertEquals(Kind.WALL, Level2Layout.tile(seed, baseX + room.x0() + u, baseZ + room.z0() + vz).kind(),
							"L_ROOM cutAway must remain WALL");
				}
			}
		}
		verifyRenovatedUnlitLight(seed, rx, rz, room);
	}

	private static void verifyRenovatedUnlitLight(long seed, int rx, int rz, Room room) {
		if (room.lit()) return;
		int baseX = rx * SIZE, baseZ = rz * SIZE;
		for (int lx = room.x0() + 1; lx < room.x1(); lx++) {
			for (int lz = room.z0() + 1; lz < room.z1(); lz++) {
				if (!Level2UtilityRooms.isCenterLampSpot(room, lx, lz)) continue;
				int wx = baseX + lx, wz = baseZ + lz;
				Level2Layout.Light light = Level2Layout.light(seed, wx, wz);
				if (Level2PoiPlan.deadBattery(seed, wx, wz) >= 0) {
					assertTrue(light == Level2Layout.Light.DEAD || light == Level2Layout.Light.DEAD_BULB);
				} else {
					assertEquals(Level2Layout.Light.VIOLET, light, "Unlit renovated room must carry violet emergency lamp");
				}
			}
		}
	}

	private static void verifyVariant2EmergencyLight(long seed, int rx, int rz, Room room, int v) {
		if (v != 2) return;
		int baseX = rx * SIZE, baseZ = rz * SIZE;
		boolean sawEmergency = false;
		for (int lx = room.x0() + 1; lx < room.x1(); lx++) {
			for (int lz = room.z0() + 1; lz < room.z1(); lz++) {
				if (!Level2UtilityRooms.isVariant2EmergencyLightSpot(room, lx, lz)) continue;
				int wx = baseX + lx, wz = baseZ + lz;
				Level2Layout.Light light = Level2Layout.light(seed, wx, wz);
				if (Level2PoiPlan.deadBattery(seed, wx, wz) >= 0) {
					assertTrue(light == Level2Layout.Light.DEAD || light == Level2Layout.Light.DEAD_BULB);
				} else {
					assertEquals(Level2Layout.Light.VIOLET, light, "Variant 2 must keep an emergency indicator light");
				}
				sawEmergency = true;
			}
		}
		assertTrue(sawEmergency, "Variant 2 room had no emergency light spot");
	}

	@Test
	void doorwayClearance3x2AndFullInteriorReachability() {
		int checkedRooms = 0;
		for (long seed : SEEDS) {
			for (int rx = -2; rx <= 2; rx++) {
				for (int rz = -2; rz <= 2; rz++) {
					Level2Plan plan = Level2Plan.of(seed, rx, rz);
					int baseX = rx * SIZE, baseZ = rz * SIZE;
					for (Room room : plan.rooms) {
						boolean utility = room.kind().utility();
						boolean renovated = room.kind().renovated()
								&& Level2PoiPlan.site(seed, baseX + room.x0() + 2, baseZ + room.z0() + 2) == null;
						if (!utility && !renovated) continue;
						checkedRooms++;
						Set<Long> reached = new HashSet<>();
						ArrayDeque<int[]> queue = new ArrayDeque<>();
						for (int doorway : plan.doorways) {
							int dx = doorway % SIZE, dz = doorway / SIZE;
							if (dx < room.x0() || dx > room.x1() || dz < room.z0() || dz > room.z1()) continue;
							queue.add(new int[] {dx, dz});
							reached.add(pack(dx, dz));
						}
						assertFalse(queue.isEmpty(), "Phase 1 room has no doorway in region " + rx + "," + rz);
						while (!queue.isEmpty()) {
							int[] cur = queue.poll();
							for (int d = 0; d < 4; d++) {
								int nx = cur[0] + DX[d], nz = cur[1] + DZ[d];
								if (nx < room.x0() || nx > room.x1() || nz < room.z0() || nz > room.z1()) continue;
								Kind k = Level2Layout.tile(seed, baseX + nx, baseZ + nz).kind();
								if (k.walkable() && reached.add(pack(nx, nz))) {
									queue.add(new int[] {nx, nz});
								}
							}
						}

						for (int lx = room.x0() + 1; lx < room.x1(); lx++) {
							for (int lz = room.z0() + 1; lz < room.z1(); lz++) {
								if (room.kind() == RoomKind.L_ROOM && Level2Plan.cutAway(room, lx - room.x0(), lz - room.z0())) {
									continue;
								}
								int wx = baseX + lx, wz = baseZ + lz;
								Kind k = Level2Layout.tile(seed, wx, wz).kind();
								if (Level2UtilityRooms.inDoorwayClearance(plan, room, lx, lz)) {
									assertEquals(Kind.ROOM, k, "Doorway 3x2 clearance blocked at " + wx + "," + wz);
								}
								if (Level2Layout.light(seed, wx, wz) != Level2Layout.Light.NONE) {
									assertTrue(k.walkable(), "Buried lamp under solid prop at " + wx + "," + wz);
								}
								if (k.walkable()) {
									assertTrue(reached.contains(pack(lx, lz)), "Unreachable room tile at " + wx + "," + wz);
								} else if (k != Kind.WALL && k != Kind.VOID_WALL) {
									boolean touchesWalkable = false;
									for (int d = 0; d < 4; d++) {
										if (reached.contains(pack(lx + DX[d], lz + DZ[d]))) touchesWalkable = true;
									}
									assertTrue(touchesWalkable, "Unreachable prop (" + k + ") at " + wx + "," + wz);
								}
							}
						}
					}
				}
			}
		}
		assertTrue(checkedRooms >= 80, "Too few Phase 1 rooms checked: " + checkedRooms);
	}

	@Test
	void doesNotInvadeBoilerEmptyOrPois() {
		int boilers = 0, empty = 0, residential = 0, el3a = 0, macchina = 0, voidRooms = 0;
		for (long seed : SEEDS) {
			for (int rx = -4; rx <= 4; rx++) {
				for (int rz = -4; rz <= 4; rz++) {
					Level2Plan plan = Level2Plan.of(seed, rx, rz);
					if (Level2Boiler.at(seed, rx, rz)) {
						boilers++;
						for (Room r : plan.rooms) {
							assertFalse(r.kind().utility(), "Utility room invaded Zero Boiler region");
						}
						continue;
					}
					for (Room r : plan.rooms) {
						switch (r.kind()) {
							case EMPTY -> {
								empty++;
								int wx = rx * SIZE + r.x0() + 2, wz = rz * SIZE + r.z0() + 2;
								if (Level2Heat.isResidentialAnomalyRoom(seed, wx, wz)) residential++;
								assertEquals(-1, Level2UtilityRooms.signKind(r.kind()), "EMPTY must have no sign");
								assertTrue(collectProps(seed, rx, rz, plan, r).isEmpty(), "EMPTY room modified by utility props");
							}
							case EL3A -> el3a++;
							case MACCHINA -> macchina++;
							case VOID -> voidRooms++;
							default -> {}
						}
					}
					Level2PoiPlan poiPlan = Level2PoiPlan.of(seed, rx, rz);
					for (Level2PoiPlan.Site site : poiPlan.sites) {
						int roomIdx = plan.roomOf[site.cell()];
						if (roomIdx >= 0) {
							assertFalse(plan.rooms.get(roomIdx).kind().utility(),
									"POI " + site.poi() + " invaded utility room");
						}
					}
				}
			}
		}
		assertTrue(boilers > 0);
		assertTrue(empty > 20, "EMPTY rooms dropped too low: " + empty);
		assertTrue(residential > 0, "Level 64 residential EMPTY anomaly room vanished");
		assertTrue(el3a > 10);
		assertTrue(macchina > 5);
		assertTrue(voidRooms > 5);
	}

	@Test
	void utilityRoomSignPlacedOutsideEveryUtilityAndRenovatedDoor() {
		int checkedDoors = 0;
		boolean[] seenSignKinds = new boolean[9];
		for (long seed : SEEDS) {
			for (int rx = -2; rx <= 2; rx++) {
				for (int rz = -2; rz <= 2; rz++) {
					Level2Plan plan = Level2Plan.of(seed, rx, rz);
					int baseX = rx * SIZE, baseZ = rz * SIZE;
					for (int cell = 0; cell < N * N; cell++) {
						if (plan.roomOf[cell] >= 0) continue;
						int i = cell % N, j = cell / N;
						for (int d = 0; d < 4; d++) {
							Feature f = plan.feature(cell, d);
							if (f != Feature.DOOR && f != Feature.LOCKED_DOOR) continue;
							int ri = i + DX[d], rj = j + DZ[d];
							int rIdx = plan.roomOf[Level2Plan.cell(ri, rj)];
							if (rIdx < 0) continue;
							Room target = plan.rooms.get(rIdx);
							boolean isSignedUtility = target.kind().utility()
									|| (target.kind().renovated() && Level2PoiPlan.site(seed, baseX + ri * CELL + 2, baseZ + rj * CELL + 2) == null);
							if (!isSignedUtility) continue;
							checkedDoors++;
							int foundSigns = 0;
							boolean centerBlockedByPoi = false;
							for (int along = 1; along <= 3; along++) {
								int front = (d == Level2Plan.NORTH || d == Level2Plan.WEST) ? 1 : CELL - 2;
								int ox = (d == Level2Plan.NORTH || d == Level2Plan.SOUTH) ? along : front;
								int oz = (d == Level2Plan.NORTH || d == Level2Plan.SOUTH) ? front : along;
								int wx = baseX + i * CELL + ox;
								int wz = baseZ + j * CELL + oz;
								if (along == 2 && Level2PoiPlan.at(seed, wx, wz) != null) centerBlockedByPoi = true;
								for (int h : new int[] {2, 3}) {
									SignSpot spot = Level2UtilityRooms.signAt(seed, wx, wz, h);
									if (spot == null) continue;
									foundSigns++;
									seenSignKinds[spot.signKind()] = true;
									assertEquals(Kind.FLOOR, Level2Layout.tile(seed, wx, wz).kind(), "Sign column not FLOOR");
									int bx = wx - DX[spot.facing()], bz = wz - DZ[spot.facing()];
									Kind back = Level2Layout.tile(seed, bx, bz).kind();
									if (h == 2) {
										assertEquals(Kind.WALL, back, "h=2 sign not backed by solid wall");
									} else {
										assertTrue(back == Kind.DOOR || back == Kind.LOCKED_DOOR, "h=3 lintel sign not over door");
									}
								}
							}
							if (centerBlockedByPoi) {
								assertTrue(foundSigns <= 1);
							} else {
								assertEquals(1, foundSigns, "Expected exactly 1 utility_room_sign outside doorway");
							}
						}
					}
				}
			}
		}
		assertTrue(checkedDoors >= 120, "Too few doorways checked: " + checkedDoors);
		for (int k = 0; k < seenSignKinds.length; k++) {
			assertTrue(seenSignKinds[k], "Missing doorway sign kind " + k);
		}
	}

	@Test
	void sectorTelemetryPureLogic() {
		assertEquals("message.noclip_backrooms.level2.utility.telemetry_gas_here",
				Level2UtilityRooms.sectorTelemetryKey(true, false, true, true, false, true));
		assertEquals("message.noclip_backrooms.level2.utility.telemetry_hot_here",
				Level2UtilityRooms.sectorTelemetryKey(true, false, false, true, true, true));
		assertEquals("message.noclip_backrooms.level2.utility.telemetry_cold_here",
				Level2UtilityRooms.sectorTelemetryKey(false, true, false, false, true, false));
		assertEquals("message.noclip_backrooms.level2.utility.telemetry_gas_region",
				Level2UtilityRooms.sectorTelemetryKey(false, false, false, true, false, true));
		assertEquals("message.noclip_backrooms.level2.utility.telemetry_mixed_region",
				Level2UtilityRooms.sectorTelemetryKey(false, false, false, true, true, false));
		assertEquals("message.noclip_backrooms.level2.utility.telemetry_hot_region",
				Level2UtilityRooms.sectorTelemetryKey(false, false, false, true, false, false));
		assertEquals("message.noclip_backrooms.level2.utility.telemetry_cold_region",
				Level2UtilityRooms.sectorTelemetryKey(false, false, false, false, true, false));
		assertEquals("message.noclip_backrooms.level2.utility.telemetry_nominal",
				Level2UtilityRooms.sectorTelemetryKey(false, false, false, false, false, false));
	}

	@Test
	void phase4MicroAnomaliesAndLandmarkCluePureLogic() {
		assertTrue(Level2UtilityRooms.shouldTriggerPipeKnock(RoomKind.BOOSTER_PUMP_ROOM, true, 1200L, 0));
		assertTrue(Level2UtilityRooms.shouldTriggerPipeKnock(RoomKind.L_ROOM, true, 2400L, 17));
		assertFalse(Level2UtilityRooms.shouldTriggerPipeKnock(RoomKind.BOOSTER_PUMP_ROOM, false, 2400L, 0));
		assertFalse(Level2UtilityRooms.shouldTriggerPipeKnock(RoomKind.BOOSTER_PUMP_ROOM, true, 1199L, 0));
		assertFalse(Level2UtilityRooms.shouldTriggerPipeKnock(RoomKind.BOOSTER_PUMP_ROOM, true, 2400L, 18));
		assertFalse(Level2UtilityRooms.shouldTriggerPipeKnock(RoomKind.CREW_BOOTH, true, 2400L, 0));

		assertTrue(Level2UtilityRooms.shouldTriggerValveHiss(RoomKind.STEAM_MANIFOLD_ROOM, 40L, 10.0, 900L, 0));
		assertTrue(Level2UtilityRooms.shouldTriggerValveHiss(RoomKind.VALVE_CONTROL_ROOM, 1200L, 18.0, 900L, 34));
		assertFalse(Level2UtilityRooms.shouldTriggerValveHiss(RoomKind.STEAM_MANIFOLD_ROOM, 39L, 12.0, 900L, 0));
		assertFalse(Level2UtilityRooms.shouldTriggerValveHiss(RoomKind.STEAM_MANIFOLD_ROOM, 2401L, 12.0, 900L, 0));
		assertFalse(Level2UtilityRooms.shouldTriggerValveHiss(RoomKind.STEAM_MANIFOLD_ROOM, 100L, 9.9, 900L, 0));
		assertFalse(Level2UtilityRooms.shouldTriggerValveHiss(RoomKind.STEAM_MANIFOLD_ROOM, 100L, 12.0, 899L, 0));
		assertFalse(Level2UtilityRooms.shouldTriggerValveHiss(RoomKind.STEAM_MANIFOLD_ROOM, 100L, 12.0, 900L, 35));

		assertTrue(Level2UtilityRooms.shouldTriggerCrewLocker(RoomKind.CREW_BOOTH, true, 5.0, 30L, 1200L, 0));
		assertTrue(Level2UtilityRooms.shouldTriggerCrewLocker(RoomKind.L_ROOM, true, 16.0, 1200L, 1200L, 39));
		assertFalse(Level2UtilityRooms.shouldTriggerCrewLocker(RoomKind.CREW_BOOTH, false, 5.0, 100L, 1200L, 0));
		assertFalse(Level2UtilityRooms.shouldTriggerCrewLocker(RoomKind.CREW_BOOTH, true, 3.4, 100L, 1200L, 0));
		assertFalse(Level2UtilityRooms.shouldTriggerCrewLocker(RoomKind.CREW_BOOTH, true, 16.1, 100L, 1200L, 0));
		assertFalse(Level2UtilityRooms.shouldTriggerCrewLocker(RoomKind.CREW_BOOTH, true, 5.0, 29L, 1200L, 0));
		assertFalse(Level2UtilityRooms.shouldTriggerCrewLocker(RoomKind.CREW_BOOTH, true, 5.0, 100L, 1199L, 0));
		assertFalse(Level2UtilityRooms.shouldTriggerCrewLocker(RoomKind.CREW_BOOTH, true, 5.0, 100L, 1200L, 40));

		assertTrue(Level2UtilityRooms.shouldTriggerGaugeJump(0, 200L, 0));
		assertTrue(Level2UtilityRooms.shouldTriggerGaugeJump(1, 500L, 44));
		assertFalse(Level2UtilityRooms.shouldTriggerGaugeJump(2, 500L, 0));
		assertFalse(Level2UtilityRooms.shouldTriggerGaugeJump(0, 199L, 0));
		assertFalse(Level2UtilityRooms.shouldTriggerGaugeJump(0, 500L, 45));

		boolean foundClue = false;
		for (long seed : SEEDS) {
			for (int rx = -2; rx <= 2 && !foundClue; rx++) {
				for (int rz = -2; rz <= 2 && !foundClue; rz++) {
					Level2UtilityRooms.LandmarkClue clue = Level2UtilityRooms.nearestLandmarkClue(seed, rx * SIZE + 20, rz * SIZE + 20);
					if (clue != null) {
						foundClue = true;
						assertTrue(clue.targetKey().startsWith("message.noclip_backrooms.level2.utility.target_"));
						assertTrue(clue.directionKey().startsWith("message.noclip_backrooms.level2.utility.dir_"));
						assertTrue(clue.bandKey().startsWith("message.noclip_backrooms.level2.utility.band_"));
					}
				}
			}
		}
		assertTrue(foundClue, "Expected at least one nearestLandmarkClue in explored regions");
	}

	@Test
	void allPhase1AssetsModelsBoundsAndTranslationsValid() throws IOException {
		Path assets = Path.of("src/main/resources/assets/noclip_backrooms");
		Path realisticTex = Path.of("src/main/resources/resourcepacks/realistic/assets/noclip_backrooms/textures/block/level2");
		Path lootDir = Path.of("src/main/resources/data/noclip_backrooms/loot_table/blocks");
		JsonObject enUs = JsonParser.parseString(Files.readString(assets.resolve("lang/en_us.json"), StandardCharsets.UTF_8))
				.getAsJsonObject();
		JsonObject zhTw = JsonParser.parseString(Files.readString(assets.resolve("lang/zh_tw.json"), StandardCharsets.UTF_8))
				.getAsJsonObject();

		for (String utilityKey : List.of(
				"sign_stor", "sign_elec", "sign_corn",
				"target_el3a", "target_exit3",
				"dir_n", "dir_ne", "dir_e", "dir_se", "dir_s", "dir_sw", "dir_w", "dir_nw",
				"band_near", "band_mid", "band_far",
				"telemetry_with_clue", "anomaly_pipe_knock", "anomaly_valve_hiss", "anomaly_locker_ajar")) {
			String key = "message.noclip_backrooms.level2.utility." + utilityKey;
			assertTrue(enUs.has(key), "Missing en_us key: " + key);
			assertTrue(zhTw.has(key), "Missing zh_tw key: " + key);
		}
		for (String id : PHASE1_BLOCK_IDS) {
			assertTrue(enUs.has("block.noclip_backrooms." + id), "Missing en_us block name: " + id);
			assertTrue(zhTw.has("block.noclip_backrooms." + id), "Missing zh_tw block name: " + id);
			assertTrue(Files.exists(assets.resolve("items/" + id + ".json")), "Missing item def: " + id);
			assertTrue(Files.exists(assets.resolve("models/item/" + id + ".json")), "Missing item model: " + id);
			assertTrue(Files.exists(lootDir.resolve(id + ".json")), "Missing loot table: " + id);

			Path bsPath = assets.resolve("blockstates/" + id + ".json");
			assertTrue(Files.exists(bsPath), "Missing blockstate: " + id);
			JsonObject bs = JsonParser.parseString(Files.readString(bsPath, StandardCharsets.UTF_8)).getAsJsonObject();
			JsonObject variants = bs.getAsJsonObject("variants");
			assertNotNull(variants, "No variants in blockstate " + id);
			for (String key : variants.keySet()) {
				String modelId = variants.getAsJsonObject(key).get("model").getAsString();
				String rel = modelId.substring("noclip_backrooms:".length()) + ".json";
				Path modelPath = assets.resolve("models/" + rel);
				assertTrue(Files.exists(modelPath), "Missing model " + rel + " referenced by " + id);
				JsonObject model = JsonParser.parseString(Files.readString(modelPath, StandardCharsets.UTF_8)).getAsJsonObject();
				if (model.has("elements")) {
					for (JsonElement elemEl : model.getAsJsonArray("elements")) {
						JsonObject elem = elemEl.getAsJsonObject();
						assertBounds(elem.getAsJsonArray("from"), rel);
						assertBounds(elem.getAsJsonArray("to"), rel);
					}
				}
				if (model.has("textures")) {
					JsonObject texs = model.getAsJsonObject("textures");
					for (String tKey : texs.keySet()) {
						String texId = texs.get(tKey).getAsString();
						if (!texId.startsWith("noclip_backrooms:block/level2/")) continue;
						String fileName = texId.substring("noclip_backrooms:block/level2/".length());
						for (Path dir : List.of(assets.resolve("textures/block/level2"), realisticTex)) {
							assertTrue(Files.exists(dir.resolve(fileName + ".png")), "Missing texture " + fileName + ".png in " + dir);
							assertTrue(Files.exists(dir.resolve(fileName + "_n.png")), "Missing normal " + fileName + "_n.png in " + dir);
							assertTrue(Files.exists(dir.resolve(fileName + "_s.png")), "Missing specular " + fileName + "_s.png in " + dir);
						}
					}
				}
			}
		}
	}

	private static void assertBounds(JsonArray arr, String modelRel) {
		assertEquals(3, arr.size(), "Bad vector in " + modelRel);
		for (int i = 0; i < 3; i++) {
			double v = arr.get(i).getAsDouble();
			assertTrue(v >= 0.0 && v <= 16.0, "Out-of-bounds coordinate " + v + " in " + modelRel);
		}
	}

	private static Set<PropKind> collectProps(long seed, int rx, int rz, Level2Plan plan, Room room) {
		Set<PropKind> props = EnumSet.noneOf(PropKind.class);
		for (int lx = room.x0() + 1; lx < room.x1(); lx++) {
			for (int lz = room.z0() + 1; lz < room.z1(); lz++) {
				for (int h = 1; h <= 4; h++) {
					Piece p = Level2UtilityRooms.pieceAt(seed, rx, rz, plan, room, lx, lz, h);
					if (p != null) props.add(p.prop());
				}
			}
		}
		return props;
	}

	private static boolean hasFloorKind(long seed, int rx, int rz, Level2Plan plan, Room room, int targetKind) {
		for (int lx = room.x0() + 1; lx < room.x1(); lx++) {
			for (int lz = room.z0() + 1; lz < room.z1(); lz++) {
				if (Level2UtilityRooms.floorKind(seed, rx, rz, plan, room, lx, lz) == targetKind) return true;
			}
		}
		return false;
	}

	private static long pack(int x, int z) {
		return (long) x << 32 | z & 0xFFFFFFFFL;
	}
}
