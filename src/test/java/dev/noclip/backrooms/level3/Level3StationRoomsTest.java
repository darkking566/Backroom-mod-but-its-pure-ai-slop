package dev.noclip.backrooms.level3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level3.Level3Halls.Piece;
import dev.noclip.backrooms.level3.Level3Halls.Thing;
import dev.noclip.backrooms.level3.Level3Plan.Hall;
import dev.noclip.backrooms.level3.Level3Plan.HallKind;
import org.junit.jupiter.api.Test;

final class Level3StationRoomsTest {
	@Test
	void allNineStationAndUpgradedHallsAndAllThreeVariantsGenerateCleanly() {
		boolean[] controlVars = new boolean[3];
		boolean[] transformerVars = new boolean[3];
		boolean[] pumpVars = new boolean[3];
		boolean[] workshopVars = new boolean[3];
		boolean[] lockerVars = new boolean[3];
		boolean[] batteryVars = new boolean[3];
		boolean[] generatorVars = new boolean[3];
		boolean[] boilerVars = new boolean[3];
		boolean[] assemblyVars = new boolean[3];

		for (long seed = 1; seed <= 16; seed++) {
			for (int rx = -1; rx <= 1; rx++) {
				for (int rz = -1; rz <= 1; rz++) {
					Level3Plan plan = Level3Plan.of(seed, rx, rz);
					for (Hall hall : plan.halls) {
						HallKind kind = hall.kind();
						if (!Level3StationRooms.isStationRoom(kind)
								&& kind != HallKind.GENERATOR && kind != HallKind.BOILER && kind != HallKind.ASSEMBLY) {
							continue;
						}
						int v = Level3StationRooms.variant(seed, rx, rz, hall);
						int x0 = rx * Level3Plan.SIZE + hall.x0() + 1;
						int z0 = rz * Level3Plan.SIZE + hall.z0() + 1;
						int w = Level3Halls.width(hall), d = Level3Halls.depth(hall);
						switch (kind) {
							case CONTROL_ROOM -> {
								controlVars[v] = true;
								verifyControlRoom(seed, rx, rz, plan, hall, v, x0, z0, w, d);
							}
							case TRANSFORMER_BAY -> {
								transformerVars[v] = true;
								verifyTransformerBay(seed, hall, v, x0, z0, w, d);
							}
							case PUMP_ROOM -> {
								pumpVars[v] = true;
								verifyPumpRoom(seed, hall, v, x0, z0, w, d);
							}
							case WORKSHOP -> {
								workshopVars[v] = true;
								verifyWorkshop(seed, hall, v, x0, z0, w, d);
							}
							case LOCKER_ROOM -> {
								lockerVars[v] = true;
								verifyLockerRoom(seed, hall, v, x0, z0, w, d);
							}
							case BATTERY_ROOM -> {
								batteryVars[v] = true;
								verifyBatteryRoom(seed, hall, v, x0, z0, w, d);
							}
							case GENERATOR -> {
								generatorVars[v] = true;
								verifyGeneratorHall(seed, hall, v, x0, z0, w, d);
							}
							case BOILER -> {
								boilerVars[v] = true;
								verifyBoilerHall(seed, rx, rz, hall, v, x0, z0, w, d);
							}
							case ASSEMBLY -> {
								assemblyVars[v] = true;
								verifyAssemblyHall(seed, hall, v, x0, z0, w, d);
							}
							default -> {}
						}
					}
				}
			}
		}

		for (int v = 0; v < 3; v++) {
			assertTrue(controlVars[v], "Missing CONTROL_ROOM variant " + v);
			assertTrue(transformerVars[v], "Missing TRANSFORMER_BAY variant " + v);
			assertTrue(pumpVars[v], "Missing PUMP_ROOM variant " + v);
			assertTrue(workshopVars[v], "Missing WORKSHOP variant " + v);
			assertTrue(lockerVars[v], "Missing LOCKER_ROOM variant " + v);
			assertTrue(batteryVars[v], "Missing BATTERY_ROOM variant " + v);
			assertTrue(generatorVars[v], "Missing GENERATOR variant " + v);
			assertTrue(boilerVars[v], "Missing BOILER variant " + v);
			assertTrue(assemblyVars[v], "Missing ASSEMBLY variant " + v);
		}
	}

	@Test
	void corridorPropsAreRestrictedToRoomyWalls() {
		boolean sawPlacedLow = false;
		boolean sawPlacedHigh = false;
		for (int x = -128; x <= 128; x++) {
			for (int z = -128; z <= 128; z++) {
				assertEquals(Level3StationRooms.PROP_NONE, Level3StationRooms.corridorProp(42L, x, z, 2, 1, 0));
				assertEquals(Level3StationRooms.PROP_NONE, Level3StationRooms.corridorProp(42L, x, z, 2, 2, 0));
				assertEquals(Level3StationRooms.PROP_NONE, Level3StationRooms.corridorProp(42L, x, z, 3, 2, 0));
				assertEquals(Level3StationRooms.PROP_NONE, Level3StationRooms.corridorProp(42L, x, z, 2, 3, -1));
				assertEquals(Level3StationRooms.PROP_NONE, Level3StationRooms.corridorProp(42L, x, z, 3, 3, -1));
				if (Level3StationRooms.corridorProp(42L, x, z, 2, 3, 0) != Level3StationRooms.PROP_NONE) sawPlacedLow = true;
				if (Level3StationRooms.corridorProp(42L, x, z, 3, 3, 0) != Level3StationRooms.PROP_NONE) sawPlacedHigh = true;
			}
		}
		assertTrue(sawPlacedLow, "Expected h=2 corridor props on roomy walls");
		assertTrue(sawPlacedHigh, "Expected h=3 corridor props on roomy walls");
	}

	@Test
	void signKindMappingCoversPhase1Phase2AndExistingHalls() {
		assertEquals(0, Level3StationRooms.signKind(HallKind.CONTROL_ROOM));
		assertEquals(1, Level3StationRooms.signKind(HallKind.TRANSFORMER_BAY));
		assertEquals(2, Level3StationRooms.signKind(HallKind.PUMP_ROOM));
		assertEquals(3, Level3StationRooms.signKind(HallKind.GENERATOR));
		assertEquals(4, Level3StationRooms.signKind(HallKind.BOILER));
		assertEquals(5, Level3StationRooms.signKind(HallKind.ASSEMBLY));
		assertEquals(6, Level3StationRooms.signKind(HallKind.WORKSHOP));
		assertEquals(7, Level3StationRooms.signKind(HallKind.LOCKER_ROOM));
		assertEquals(8, Level3StationRooms.signKind(HallKind.BATTERY_ROOM));
		assertEquals(-1, Level3StationRooms.signKind(HallKind.SANCTUM));
		assertEquals(-1, Level3StationRooms.signKind(HallKind.CAR));
		assertEquals(-1, Level3StationRooms.signKind(HallKind.BASE));
		assertEquals(-1, Level3StationRooms.signKind(HallKind.GAMMA));
	}

	private static void verifyControlRoom(long seed, int rx, int rz, Level3Plan plan, Hall hall, int variant,
			int x0, int z0, int w, int d) {
		boolean hasFloor = false, hasDesk = false, hasGrid = false, hasMon = false, hasPhone = false, hasDim = false;
		for (int u = 0; u < w; u++) {
			for (int v = 0; v < d; v++) {
				int x = x0 + u, z = z0 + v;
				boolean gap = Level3Layout.nearGap(seed, hall, x, z);
				if (Level3StationRooms.floorKind(hall, u, v) == Level3StationRooms.FLOOR_CONTROL) hasFloor = true;
				assertNearGapClear(seed, hall, u, v, x, z, gap);
				for (int h = 1; h <= Level3Halls.HEIGHT; h++) {
					Piece p = Level3Halls.at(seed, hall, u, v, h, x, z, gap);
					switch (p.thing()) {
						case STATION_CONTROL_DESK -> hasDesk = true;
						case STATION_GRID_BOARD -> hasGrid = true;
						case STATION_MONITOR_WALL -> hasMon = true;
						case STATION_EMERGENCY_PHONE -> hasPhone = true;
						case DIM_LIGHT, BULB -> hasDim = true;
						default -> {}
					}
				}
			}
		}
		int winSide = Level3StationRooms.controlWindowSide(seed, plan, hall);
		boolean hasWindow = false;
		int rx0 = rx * Level3Plan.SIZE, rz0 = rz * Level3Plan.SIZE;
		for (int lx = hall.x0(); lx <= hall.x1(); lx++) {
			for (int lz = hall.z0(); lz <= hall.z1(); lz++) {
				if (lx != hall.x0() && lx != hall.x1() && lz != hall.z0() && lz != hall.z1()) continue;
				if (Level3StationRooms.isControlWindowAt(seed, hall, rx0 + lx, rz0 + lz, winSide)) hasWindow = true;
			}
		}
		assertTrue(hasFloor, "CONTROL_ROOM missing control floor");
		assertTrue(hasWindow, "CONTROL_ROOM missing wire-glass window");
		assertTrue(hasDesk, "CONTROL_ROOM missing control desk");
		assertTrue(hasGrid, "CONTROL_ROOM missing grid board");
		assertTrue(hasMon, "CONTROL_ROOM missing monitor wall");
		assertTrue(hasPhone, "CONTROL_ROOM missing emergency phone");
		if (variant == 2) assertTrue(hasDim, "CONTROL_ROOM variant 2 must retain dim/bulb light");
	}

	private static void verifyTransformerBay(long seed, Hall hall, int variant, int x0, int z0, int w, int d) {
		boolean hasGrate = false, hasHazard = false, hasCore = false, hasBushing = false, hasBus = false, hasFence = false, hasDim = false;
		for (int u = 0; u < w; u++) {
			for (int v = 0; v < d; v++) {
				int x = x0 + u, z = z0 + v;
				boolean gap = Level3Layout.nearGap(seed, hall, x, z);
				int fk = Level3StationRooms.floorKind(hall, u, v);
				if (fk == Level3StationRooms.FLOOR_GRATE) hasGrate = true;
				if (fk == Level3StationRooms.FLOOR_HAZARD) hasHazard = true;
				assertNearGapClear(seed, hall, u, v, x, z, gap);
				for (int h = 1; h <= Level3Halls.HEIGHT; h++) {
					Piece p = Level3Halls.at(seed, hall, u, v, h, x, z, gap);
					switch (p.thing()) {
						case STATION_TRANSFORMER_CORE -> hasCore = true;
						case STATION_HV_BUSHING -> hasBushing = true;
						case STATION_COPPER_BUSBAR -> hasBus = true;
						case STATION_HV_FENCE -> hasFence = true;
						case DIM_LIGHT, BULB -> hasDim = true;
						default -> {}
					}
				}
			}
		}
		assertTrue(hasGrate, "TRANSFORMER_BAY missing grate floor");
		assertTrue(hasHazard, "TRANSFORMER_BAY missing hazard floor");
		assertTrue(hasCore, "TRANSFORMER_BAY missing transformer core");
		assertTrue(hasBushing, "TRANSFORMER_BAY missing HV bushing");
		assertTrue(hasBus, "TRANSFORMER_BAY missing copper busbar");
		assertTrue(hasFence, "TRANSFORMER_BAY missing HV fence");
		if (variant == 2) assertTrue(hasDim, "TRANSFORMER_BAY variant 2 must retain dim/bulb light");
	}

	private static void verifyPumpRoom(long seed, Hall hall, int variant, int x0, int z0, int w, int d) {
		boolean hasGrate = false, hasHazard = false, hasPump = false, hasValve = false, hasGauge = false, hasDim = false;
		for (int u = 0; u < w; u++) {
			for (int v = 0; v < d; v++) {
				int x = x0 + u, z = z0 + v;
				boolean gap = Level3Layout.nearGap(seed, hall, x, z);
				int fk = Level3StationRooms.floorKind(hall, u, v);
				if (fk == Level3StationRooms.FLOOR_GRATE) hasGrate = true;
				if (fk == Level3StationRooms.FLOOR_HAZARD) hasHazard = true;
				assertNearGapClear(seed, hall, u, v, x, z, gap);
				for (int h = 1; h <= Level3Halls.HEIGHT; h++) {
					Piece p = Level3Halls.at(seed, hall, u, v, h, x, z, gap);
					switch (p.thing()) {
						case STATION_CENTRIFUGAL_PUMP -> hasPump = true;
						case STATION_RED_VALVE -> hasValve = true;
						case STATION_PRESSURE_GAUGE -> hasGauge = true;
						case DIM_LIGHT, BULB -> hasDim = true;
						default -> {}
					}
				}
			}
		}
		assertTrue(hasGrate, "PUMP_ROOM missing grate floor");
		assertTrue(hasHazard, "PUMP_ROOM missing hazard floor");
		assertTrue(hasPump, "PUMP_ROOM missing centrifugal pump");
		assertTrue(hasValve, "PUMP_ROOM missing red valve");
		assertTrue(hasGauge, "PUMP_ROOM missing pressure gauge");
		if (variant == 2) assertTrue(hasDim, "PUMP_ROOM variant 2 must retain dim/bulb light");
	}

	private static void verifyWorkshop(long seed, Hall hall, int variant, int x0, int z0, int w, int d) {
		boolean hasRubber = false, hasBench = false, hasPeg = false, hasRack = false, hasSpool = false, hasDim = false;
		for (int u = 0; u < w; u++) {
			for (int v = 0; v < d; v++) {
				int x = x0 + u, z = z0 + v;
				boolean gap = Level3Layout.nearGap(seed, hall, x, z);
				if (Level3StationRooms.floorKind(hall, u, v) == Level3StationRooms.FLOOR_RUBBER) hasRubber = true;
				assertNearGapClear(seed, hall, u, v, x, z, gap);
				for (int h = 1; h <= Level3Halls.HEIGHT; h++) {
					Piece p = Level3Halls.at(seed, hall, u, v, h, x, z, gap);
					switch (p.thing()) {
						case STATION_WORKBENCH -> hasBench = true;
						case STATION_PEGBOARD_WALL -> hasPeg = true;
						case STATION_PARTS_RACK -> hasRack = true;
						case STATION_CABLE_SPOOL -> hasSpool = true;
						case DIM_LIGHT, BULB -> hasDim = true;
						default -> {}
					}
				}
			}
		}
		assertTrue(hasRubber, "WORKSHOP missing insulating rubber mat floor");
		assertTrue(hasBench, "WORKSHOP missing workbench");
		assertTrue(hasPeg, "WORKSHOP missing pegboard wall");
		assertTrue(hasRack, "WORKSHOP missing parts rack");
		assertTrue(hasSpool, "WORKSHOP missing cable spool");
		if (variant == 2) assertTrue(hasDim, "WORKSHOP variant 2 must retain dim/bulb light");
	}

	private static void verifyLockerRoom(long seed, Hall hall, int variant, int x0, int z0, int w, int d) {
		boolean hasLocker = false, hasBench = false, hasHardhat = false, hasSink = false, hasTimeclock = false, hasBoard = false, hasDim = false;
		for (int u = 0; u < w; u++) {
			for (int v = 0; v < d; v++) {
				int x = x0 + u, z = z0 + v;
				boolean gap = Level3Layout.nearGap(seed, hall, x, z);
				assertNearGapClear(seed, hall, u, v, x, z, gap);
				for (int h = 1; h <= Level3Halls.HEIGHT; h++) {
					Piece p = Level3Halls.at(seed, hall, u, v, h, x, z, gap);
					switch (p.thing()) {
						case STATION_LOCKER -> hasLocker = true;
						case STATION_LOCKER_BENCH -> hasBench = true;
						case STATION_HARDHAT_RACK -> hasHardhat = true;
						case STATION_UTILITY_SINK -> hasSink = true;
						case STATION_TIMECLOCK -> hasTimeclock = true;
						case STATION_SAFETY_BOARD -> hasBoard = true;
						case DIM_LIGHT, BULB -> hasDim = true;
						default -> {}
					}
				}
			}
		}
		assertTrue(hasLocker, "LOCKER_ROOM missing locker");
		assertTrue(hasBench, "LOCKER_ROOM missing locker bench");
		assertTrue(hasHardhat, "LOCKER_ROOM missing hardhat rack");
		assertTrue(hasSink, "LOCKER_ROOM missing utility sink");
		assertTrue(hasTimeclock, "LOCKER_ROOM missing timeclock");
		assertTrue(hasBoard, "LOCKER_ROOM missing safety board");
		if (variant == 2) assertTrue(hasDim, "LOCKER_ROOM variant 2 must retain dim/bulb light");
	}

	private static void verifyBatteryRoom(long seed, Hall hall, int variant, int x0, int z0, int w, int d) {
		boolean hasAcid = false, hasRubber = false, hasRack = false, hasDc = false, hasFan = false, hasDim = false;
		for (int u = 0; u < w; u++) {
			for (int v = 0; v < d; v++) {
				int x = x0 + u, z = z0 + v;
				boolean gap = Level3Layout.nearGap(seed, hall, x, z);
				int fk = Level3StationRooms.floorKind(hall, u, v);
				if (fk == Level3StationRooms.FLOOR_ACID) hasAcid = true;
				if (fk == Level3StationRooms.FLOOR_RUBBER) hasRubber = true;
				assertNearGapClear(seed, hall, u, v, x, z, gap);
				for (int h = 1; h <= Level3Halls.HEIGHT; h++) {
					Piece p = Level3Halls.at(seed, hall, u, v, h, x, z, gap);
					switch (p.thing()) {
						case STATION_BATTERY_RACK -> hasRack = true;
						case STATION_DC_PANEL -> hasDc = true;
						case STATION_EXHAUST_FAN -> hasFan = true;
						case DIM_LIGHT, BULB -> hasDim = true;
						default -> {}
					}
				}
			}
		}
		assertTrue(hasAcid, "BATTERY_ROOM missing acid tile floor");
		assertTrue(hasRubber, "BATTERY_ROOM missing rubber mat floor");
		assertTrue(hasRack, "BATTERY_ROOM missing battery rack");
		assertTrue(hasDc, "BATTERY_ROOM missing DC panel");
		assertTrue(hasFan, "BATTERY_ROOM missing exhaust fan");
		if (variant == 2) assertTrue(hasDim, "BATTERY_ROOM variant 2 must retain dim/bulb light");
	}

	private static void verifyGeneratorHall(long seed, Hall hall, int variant, int x0, int z0, int w, int d) {
		int cu = w / 2 - 1, cv = d / 2 - 1;
		assertEquals(Thing.GENERATOR, Level3Halls.at(seed, hall, cu, cv, 1, x0 + cu, z0 + cv, false).thing(),
				"GENERATOR core at (cu, cv, 1) must remain GENERATOR for Level3Events.overloadNear compatibility");
		boolean hasBusbar = false, hasFence = false, hasBench = false, hasWire = false, hasDim = false;
		for (int u = 0; u < w; u++) {
			for (int v = 0; v < d; v++) {
				int x = x0 + u, z = z0 + v;
				boolean gap = Level3Layout.nearGap(seed, hall, x, z);
				assertNearGapClear(seed, hall, u, v, x, z, gap);
				for (int h = 1; h <= Level3Halls.HEIGHT; h++) {
					Thing t = Level3Halls.at(seed, hall, u, v, h, x, z, gap).thing();
					switch (t) {
						case STATION_COPPER_BUSBAR -> hasBusbar = true;
						case STATION_HV_FENCE -> hasFence = true;
						case STATION_WORKBENCH -> hasBench = true;
						case WIRE -> hasWire = true;
						case DIM_LIGHT, BULB -> hasDim = true;
						default -> {}
					}
				}
			}
		}
		if (variant == 0) assertTrue(hasBusbar, "GENERATOR v0 missing busbar");
		if (variant == 1) {
			assertTrue(hasFence, "GENERATOR v1 missing HV fence");
			assertTrue(hasBench, "GENERATOR v1 missing repair workbench");
		}
		if (variant == 2) {
			assertTrue(hasWire, "GENERATOR v2 missing overload wire");
			assertTrue(hasDim, "GENERATOR v2 must retain dim/bulb light");
		}
	}

	private static void verifyBoilerHall(long seed, int rx, int rz, Hall hall, int variant, int x0, int z0, int w, int d) {
		boolean hasBoiler = false, hasHazard = false, hasBench = false, hasDim = false;
		for (int u = 0; u < w; u++) {
			for (int v = 0; v < d; v++) {
				int x = x0 + u, z = z0 + v;
				boolean gap = Level3Layout.nearGap(seed, hall, x, z);
				if (Level3StationRooms.floorKind(seed, rx, rz, hall, u, v) == Level3StationRooms.FLOOR_HAZARD) {
					hasHazard = true;
				}
				assertNearGapClear(seed, hall, u, v, x, z, gap);
				for (int h = 1; h <= Level3Halls.HEIGHT; h++) {
					Thing t = Level3Halls.at(seed, hall, u, v, h, x, z, gap).thing();
					switch (t) {
						case BOILER -> hasBoiler = true;
						case STATION_WORKBENCH -> hasBench = true;
						case DIM_LIGHT, BULB -> hasDim = true;
						default -> {}
					}
				}
			}
		}
		assertTrue(hasBoiler, "BOILER hall missing boiler");
		if (variant == 1) assertTrue(hasHazard, "BOILER v1 missing hazard floor");
		if (variant == 2) {
			assertTrue(hasBench, "BOILER v2 missing maintenance workbench");
			assertTrue(hasDim, "BOILER v2 must retain dim/bulb light");
		}
	}

	private static void verifyAssemblyHall(long seed, Hall hall, int variant, int x0, int z0, int w, int d) {
		boolean hasConveyor = false, hasPartsRack = false, hasHook = false, hasDim = false;
		for (int u = 0; u < w; u++) {
			for (int v = 0; v < d; v++) {
				int x = x0 + u, z = z0 + v;
				boolean gap = Level3Layout.nearGap(seed, hall, x, z);
				assertNearGapClear(seed, hall, u, v, x, z, gap);
				for (int h = 1; h <= Level3Halls.HEIGHT; h++) {
					Thing t = Level3Halls.at(seed, hall, u, v, h, x, z, gap).thing();
					switch (t) {
						case CONVEYOR -> hasConveyor = true;
						case STATION_PARTS_RACK -> hasPartsRack = true;
						case HOOK -> hasHook = true;
						case DIM_LIGHT, BULB -> hasDim = true;
						default -> {}
					}
				}
			}
		}
		assertTrue(hasConveyor, "ASSEMBLY hall missing conveyor");
		if (variant == 1) assertTrue(hasPartsRack, "ASSEMBLY v1 missing jammed parts rack");
		if (variant == 2) {
			assertTrue(hasHook, "ASSEMBLY v2 missing dangling hook");
			assertTrue(hasDim, "ASSEMBLY v2 must retain dim/bulb light");
		}
	}

	private static void assertNearGapClear(long seed, Hall hall, int u, int v, int x, int z, boolean gap) {
		if (!gap) return;
		for (int h = 1; h <= 3; h++) {
			Piece p = Level3Halls.at(seed, hall, u, v, h, x, z, true);
			assertEquals(Thing.AIR, p.thing(),
					"nearGap blocked at h=" + h + " in " + hall.kind() + " (" + u + "," + v + ") by " + p.thing());
		}
	}
}
