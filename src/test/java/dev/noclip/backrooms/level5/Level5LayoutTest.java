package dev.noclip.backrooms.level5;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level5.Level5Layout.Kind;
import dev.noclip.backrooms.level5.Level5Layout.Tile;
import dev.noclip.backrooms.level5.Level5Plan.CorridorVariant;
import dev.noclip.backrooms.level5.Level5Plan.Edge;
import dev.noclip.backrooms.level5.Level5Plan.PlacedExit;
import dev.noclip.backrooms.level5.Level5Plan.ZoneKind;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

final class Level5LayoutTest {
	@Test
	void everyCellInARegionIsConnected() {
		for (long seed = 1; seed <= 12; seed++) {
			for (int rx = -1; rx <= 1; rx++) {
				for (int rz = -1; rz <= 1; rz++) {
					Level5Plan plan = Level5Plan.of(seed, rx, rz);
					boolean[] seen = new boolean[Level5Plan.N * Level5Plan.N];
					int[] queue = new int[Level5Plan.N * Level5Plan.N];
					int head = 0, tail = 0;
					int start = Level5Plan.cell(7, 7);
					queue[tail++] = start;
					seen[start] = true;
					while (head < tail) {
						int c = queue[head++];
						int i = c % Level5Plan.N, j = c / Level5Plan.N;
						for (int d = 0; d < 4; d++) {
							if (plan.edge(c, d) == Edge.WALL) continue;
							int ni = i + Level5Plan.DX[d], nj = j + Level5Plan.DZ[d];
							if (ni < 0 || ni >= Level5Plan.N || nj < 0 || nj >= Level5Plan.N) continue;
							int nc = Level5Plan.cell(ni, nj);
							if (!seen[nc]) {
								seen[nc] = true;
								queue[tail++] = nc;
							}
						}
					}
					assertEquals(Level5Plan.N * Level5Plan.N, tail,
							"disconnected cell in seed=" + seed + " region " + rx + "," + rz);
				}
			}
		}
	}

	@Test
	void regionBordersAlignAcrossNeighbors() {
		for (long seed = 1; seed <= 8; seed++) {
			for (int rx = -1; rx <= 1; rx++) {
				for (int rz = -1; rz <= 1; rz++) {
					Level5Plan cur = Level5Plan.of(seed, rx, rz);
					Level5Plan east = Level5Plan.of(seed, rx + 1, rz);
					Level5Plan south = Level5Plan.of(seed, rx, rz + 1);
					for (int j = 0; j < Level5Plan.N; j++) {
						assertEquals(cur.edge(Level5Plan.cell(Level5Plan.N - 1, j), Level5Plan.EAST),
								east.edge(Level5Plan.cell(0, j), Level5Plan.WEST),
								"E/W mismatch at seed=" + seed + " j=" + j);
					}
					for (int i = 0; i < Level5Plan.N; i++) {
						assertEquals(cur.edge(Level5Plan.cell(i, Level5Plan.N - 1), Level5Plan.SOUTH),
								south.edge(Level5Plan.cell(i, 0), Level5Plan.NORTH),
								"N/S mismatch at seed=" + seed + " i=" + i);
					}
				}
			}
		}
	}

	@Test
	void fixedZonesAndBothExitsAppearInEveryRegion() {
		Set<ZoneKind> guaranteed = EnumSet.of(
				ZoneKind.BEVERLY, ZoneKind.COLUMN_LOBBY, ZoneKind.LIFT_LOBBY,
				ZoneKind.MAIN_CORRIDOR, ZoneKind.GUEST_ROOM,
				ZoneKind.BOILER_WALKWAY, ZoneKind.BOILER_MACHINERY, ZoneKind.BOILER_PIT,
				ZoneKind.CATWALK, ZoneKind.DESCENT);
		for (long seed = 1; seed <= 12; seed++) {
			for (int rx = -1; rx <= 1; rzForLoop(seed, rx, guaranteed)) {
				rx++;
			}
		}
	}

	private static void rzForLoop(long seed, int rx, Set<ZoneKind> guaranteed) {
		for (int rz = -1; rz <= 1; rz++) {
			Level5Plan plan = Level5Plan.of(seed, rx, rz);
			Set<ZoneKind> zones = EnumSet.noneOf(ZoneKind.class);
			for (ZoneKind z : plan.zones) zones.add(z);
			for (ZoneKind expected : guaranteed) {
				assertTrue(zones.contains(expected),
						"missing fixed zone " + expected + " in seed=" + seed + " region " + rx + "," + rz);
			}
			Set<Level5Exit> exits = EnumSet.noneOf(Level5Exit.class);
			for (PlacedExit pe : plan.exits) exits.add(pe.exit());
			assertTrue(exits.contains(Level5Exit.STAIRS_4), "missing STAIRS_4 in seed=" + seed);
			assertTrue(exits.contains(Level5Exit.ELEVATOR_3), "missing ELEVATOR_3 in seed=" + seed);
		}
	}

	@Test
	void allPhase3VariationsAndAnomaliesSpawnAcrossRegions() {
		Set<ZoneKind> seenZones = EnumSet.noneOf(ZoneKind.class);
		Set<CorridorVariant> seenVariants = EnumSet.noneOf(CorridorVariant.class);
		boolean seenHundredDoors = false;
		boolean seenBrickedDoor = false;
		for (long seed = 1; seed <= 12; seed++) {
			for (int rx = -1; rx <= 1; rx++) {
				for (int rz = -1; rz <= 1; rz++) {
					Level5Plan plan = Level5Plan.of(seed, rx, rz);
					for (ZoneKind z : plan.zones) seenZones.add(z);
					for (CorridorVariant v : plan.variants) seenVariants.add(v);
					if (plan.hundredDoorsBeverly) seenHundredDoors = true;
					for (int d : plan.brickedDoorDir) {
						if (d >= 0) seenBrickedDoor = true;
					}
				}
			}
		}
		for (ZoneKind expected : ZoneKind.values()) {
			assertTrue(seenZones.contains(expected), "Phase 3 ZoneKind never spawned: " + expected);
		}
		for (CorridorVariant expected : CorridorVariant.values()) {
			assertTrue(seenVariants.contains(expected), "Phase 3 CorridorVariant never spawned: " + expected);
		}
		assertTrue(seenHundredDoors, "Hundred-Doors Beverly anomaly never spawned");
		assertTrue(seenBrickedDoor, "Bricked-up door anomaly never spawned");
	}

	@Test
	void landingSpotsAndVerticalStructuresCanClimbBackUp() {
		for (long seed = 1; seed <= 12; seed++) {
			int[] spot = Level5Layout.landing(seed, 0, 0);
			Tile t = Level5Layout.tile(seed, spot[0], spot[1]);
			assertEquals(Kind.AIR, t.kind(), "landing must be open air");
			assertEquals(CorridorVariant.NONE, t.variant(), "landing must have no obstacle variant");
			assertFalse(t.zone().isBoiler(), "landing must be in Main Hall, not Boiler Room");
			assertFalse(t.zone().isRoomLike(), "landing must not be locked inside a guest room");

			Level5Plan plan = Level5Plan.of(seed, 0, 0);
			assertEquals(Edge.OPEN, plan.edge(Level5Plan.cell(plan.pitI, plan.pitJ), Level5Plan.NORTH),
					"north boiler pit ladder opening must be OPEN");
			assertEquals(Edge.OPEN, plan.edge(Level5Plan.cell(plan.pitI + 1, plan.pitJ + 1), Level5Plan.SOUTH),
					"south boiler pit ladder opening must be OPEN");

			int descCell = Level5Plan.cell(plan.descentI, plan.descentJ);
			assertEquals(ZoneKind.DESCENT, plan.zones[descCell]);
			assertEquals(Edge.OPEN, plan.edge(descCell, plan.descentOpenDir),
					"descent shaft top must connect openly to adjacent walkway");
		}
	}

	@Test
	void guestHallsGiveEveryRegionPlentyOfRooms() {
		for (long seed = 1; seed <= 40; seed++) {
			Level5Plan plan = Level5Plan.of(seed, 0, 0);
			int rooms = 0, halls = 0;
			for (int c = 0; c < Level5Plan.N * Level5Plan.N; c++) {
				if (plan.zones[c].isRoomLike()) rooms++;
				if (plan.guestHall[c]) halls++;
			}
			assertTrue(halls >= 5, "expected guest halls in seed=" + seed + ", got " + halls);
			assertTrue(rooms >= 10, "expected many guest rooms in seed=" + seed + ", got " + rooms);
		}
	}

	@Test
	void everyRegionHasAMaintenanceLiftInTheBoilerRow() {
		for (long seed = 1; seed <= 40; seed++) {
			Level5Plan plan = Level5Plan.of(seed, 0, 0);
			assertTrue(plan.exits.stream().anyMatch(pe -> plan.zones[pe.cell()] == ZoneKind.BOILER_ROW
					&& pe.exit() == Level5Exit.ELEVATOR_3), "no maintenance lift in seed=" + seed);
		}
	}

	@Test
	void guestRoomCornersNeverOverlapDoorways() {
		for (long seed = 1; seed <= 12; seed++) {
			Level5Plan plan = Level5Plan.of(seed, 0, 0);
			for (int c = 0; c < Level5Plan.N * Level5Plan.N; c++) {
				if (!plan.zones[c].isRoomLike()) continue;
				int ci = c % Level5Plan.N, cj = c / Level5Plan.N;
				int baseX = ci * Level5Plan.CELL, baseZ = cj * Level5Plan.CELL;
				for (int[] corner : new int[][] {{1, 1}, {5, 1}, {1, 5}, {5, 5}}) {
					Tile t = Level5Layout.tile(seed, baseX + corner[0], baseZ + corner[1]);
					assertEquals(Kind.AIR, t.kind(), "room corner must be interior AIR for furniture");
				}
			}
		}
	}

	@Test
	void libraryMezzanineLeavesRoomPastTheBookcases() {
		// Bookcases stand at 1 and 19; at least one free block must lie between them and the rail.
		for (int along = 1; along <= 19; along++) {
			for (int side : new int[] {2, 18}) {
				assertFalse(Level5Layout.libraryRail(side, along), "rail crowds the bookcases at " + side + "," + along);
				assertFalse(Level5Layout.libraryRail(along, side), "rail crowds the bookcases at " + along + "," + side);
			}
		}
		assertTrue(Level5Layout.libraryRail(3, 3) && Level5Layout.libraryRail(17, 17), "rail corners closed");
		assertFalse(Level5Layout.libraryRail(10, 3), "stairs need a way through");
	}
}
