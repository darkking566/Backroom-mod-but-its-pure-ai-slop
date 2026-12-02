package dev.noclip.backrooms.level5;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level5.Level5Plan.PlacedExit;
import dev.noclip.backrooms.level5.Level5Plan.ZoneKind;
import dev.noclip.backrooms.level5.Level5PoiPlan.PlacedPoi;
import dev.noclip.backrooms.level5.Level5PoiPlan.PoiKind;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

final class Level5PoiPlanTest {
	@Test
	void everyRegionHasFactionAnchorsAndNoInvalidOverlaps() {
		for (long seed = 1; seed <= 12; seed++) {
			for (int rx = -1; rx <= 1; rx++) {
				for (int rz = -1; rz <= 1; rz++) {
					Level5Plan plan = Level5Plan.of(seed, rx, rz);
					Level5PoiPlan poiPlan = Level5PoiPlan.of(seed, rx, rz);
					int[] land = Level5Layout.landing(seed, rx * Level5Plan.SIZE, rz * Level5Plan.SIZE);
					int landCell = Level5Plan.cell(
							Math.floorMod(land[0], Level5Plan.SIZE) / Level5Plan.CELL,
							Math.floorMod(land[1], Level5Plan.SIZE) / Level5Plan.CELL);

					Set<Integer> exitCells = new HashSet<>();
					for (PlacedExit pe : plan.exits) exitCells.add(pe.cell());

					Set<Integer> seenCells = new HashSet<>();
					Set<PoiKind> kinds = EnumSet.noneOf(PoiKind.class);
					for (PlacedPoi poi : poiPlan.pois) {
						int c = poi.cell();
						assertTrue(seenCells.add(c), "duplicate POI cell in seed=" + seed);
						assertTrue(!exitCells.contains(c), "POI overlapped exit cell in seed=" + seed);
						assertNotEquals(landCell, c, "POI overlapped spawn landing in seed=" + seed);
						assertNotEquals(Level5Plan.cell(7, 7), c, "POI overlapped Beverly Mahjong center");
						assertNotEquals(ZoneKind.BOILER_PIT, plan.zones[c], "POI overlapped Boiler Pit");
						assertNotEquals(ZoneKind.DESCENT, plan.zones[c], "POI overlapped Descent shaft");
						kinds.add(poi.kind());
					}
					assertTrue(kinds.contains(PoiKind.MEG_HOUSEKEEPING), "missing MEG_HOUSEKEEPING in seed=" + seed);
					assertTrue(kinds.contains(PoiKind.ORIGINALS_TABLE), "missing ORIGINALS_TABLE in seed=" + seed);
				}
			}
		}
	}

	@Test
	void galleryPortraitAlwaysHasItsWall() {
		for (long seed = 1; seed <= 400; seed++) {
			Level5Plan plan = Level5Plan.of(seed, 0, 0);
			for (PlacedPoi poi : Level5PoiPlan.of(seed, 0, 0).pois) {
				if (poi.kind() != PoiKind.STARING_GALLERY) continue;
				assertEquals(Level5Plan.Edge.WALL, plan.edge(poi.cell(), Level5Plan.WEST), "seed=" + seed);
				// The tile behind the portrait (lx=0, lz=3): large rooms can open a side the plan still calls a wall.
				assertEquals(Level5Layout.Kind.WALL, Level5Layout.tile(seed, poi.cellI() * Level5Plan.CELL,
						poi.cellJ() * Level5Plan.CELL + 3).kind(), "no wall behind the portrait, seed=" + seed);
			}
		}
	}

	@Test
	void roomLoopHasPlacesToHappen() {
		int spots = 0;
		for (int cx = 0; cx < Level5Plan.N * 8; cx++) {
			for (int cz = 0; cz < Level5Plan.N * 8; cz++) {
				if (Level5Layout.loopSpot(7L, cx, cz, 1, 0)) spots++;
				if (Level5Layout.loopSpot(7L, cx, cz, 0, 1)) spots++;
			}
		}
		System.out.println("room loop spots in 64 regions: " + spots);
		assertTrue(spots > 0, "the room-number loop can never trigger");
	}

	@Test
	void all24PoiKindsSpawnAcrossSampledRegions() {
		Set<PoiKind> allSeen = EnumSet.noneOf(PoiKind.class);
		for (long seed = 1; seed <= 12; seed++) {
			for (int rx = -1; rx <= 1; rx++) {
				for (int rz = -1; rz <= 1; rz++) {
					for (PlacedPoi poi : Level5PoiPlan.of(seed, rx, rz).pois) {
						allSeen.add(poi.kind());
					}
				}
			}
		}
		assertEquals(26, PoiKind.values().length);
		for (PoiKind kind : PoiKind.values()) {
			assertTrue(allSeen.contains(kind), "POI kind never spawned across 108 regions: " + kind);
		}
	}

	@Test
	void phase1PoiPlacementInvariantsHold() {
		for (long seed = 1; seed <= 12; seed++) {
			for (int rx = -1; rx <= 1; rx++) {
				for (int rz = -1; rz <= 1; rz++) {
					Level5Plan plan = Level5Plan.of(seed, rx, rz);
					for (PlacedPoi poi : Level5PoiPlan.of(seed, rx, rz).pois) {
						ZoneKind z = plan.zones[poi.cell()];
						if (poi.kind() == PoiKind.LOCKED_LUXURY_SUITE) {
							assertTrue(z == ZoneKind.SUITE_ROOM || z == ZoneKind.GUEST_ROOM,
									"LOCKED_LUXURY_SUITE must not spawn in open corridor: " + z);
						}
						if (poi.kind() == PoiKind.PARTY_WALL || poi.kind() == PoiKind.BEAST_OFFICE) {
							assertEquals(ZoneKind.MAIN_CORRIDOR, z, poi.kind() + " must be in a dead-end corridor");
						}
						if (rx == 0 && rz == 0) {
							assertNotEquals(PoiKind.BEAST_OFFICE, poi.kind(), "no ultra-rare boss in origin region");
							assertNotEquals(PoiKind.MOTH_QUEEN_BOILER, poi.kind(), "no ultra-rare boss in origin region");
						}
					}
				}
			}
		}
	}
}
