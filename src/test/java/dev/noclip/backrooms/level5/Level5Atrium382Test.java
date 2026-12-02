package dev.noclip.backrooms.level5;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level5.Level5Atrium382.Part;
import org.junit.jupiter.api.Test;

final class Level5Atrium382Test {
	@Test
	void spawnsInOuterRegionsOnlyAndNeverInOriginRing() {
		int found = 0;
		for (long seed = 1; seed <= 8; seed++) {
			for (int rx = -1; rx <= 1; rx++) {
				for (int rz = -1; rz <= 1; rz++) {
					assertFalse(Level5Plan.of(seed, rx, rz).hasAtrium382,
							"Atrium 382 must not spawn inside origin 3x3 ring");
				}
			}
			for (int rx = -4; rx <= 4; rx++) {
				for (int rz = -4; rz <= 4; rz++) {
					if (Level5Plan.of(seed, rx, rz).hasAtrium382) found++;
				}
			}
		}
		assertTrue(found >= 5, "expected Atrium 382 to spawn across sampled outer regions, got " + found);
	}

	@Test
	void fiveVerticalTiersStairsAndLandmarksAreIntact() {
		// B1 sunken boiler core & vault safe
		assertEquals(Part.BOILER_CONCRETE, Level5Atrium382.partAt(56, Level5Atrium382.B1_Y, 56));
		assertEquals(Part.SAFE_B1, Level5Atrium382.partAt(56, Level5Atrium382.B1_Y + 1, 56));
		assertEquals(Part.LADDER_NORTH, Level5Atrium382.partAt(17, Level5Atrium382.B1_Y + 2, 95));

		// 1F marble rotunda & plaque + cardinal entrance open
		assertEquals(Part.MARBLE_WHITE, Level5Atrium382.partAt(56, Level5Atrium382.F1_Y, 56));
		assertEquals(Part.PLAQUE_1F, Level5Atrium382.partAt(56, Level5Atrium382.F1_Y + 1, 59));
		assertEquals(Part.AIR, Level5Atrium382.partAt(56, Level5Atrium382.F1_Y + 1, 14));

		// 1F -> 2F staircase on west gallery
		assertEquals(Part.STAIR_SOUTH, Level5Atrium382.partAt(17, Level5Atrium382.F1_Y + 1, 45));
		assertEquals(Part.STAIR_SOUTH, Level5Atrium382.partAt(17, Level5Atrium382.F2_Y, 50));
		// 2F cardinal entrance open to hotel upper mezzanine
		assertEquals(Part.AIR, Level5Atrium382.partAt(56, Level5Atrium382.F2_Y + 1, 14));

		// 2F -> 3F staircase on east gallery & 3F floating banquet dais
		assertEquals(Part.STAIR_NORTH, Level5Atrium382.partAt(95, Level5Atrium382.F2_Y + 1, 63));
		assertEquals(Part.STAIR_NORTH, Level5Atrium382.partAt(95, Level5Atrium382.F3_Y, 48));
		assertEquals(Part.DINING_TABLE, Level5Atrium382.partAt(56, Level5Atrium382.F3_Y + 1, 56));

		// 3F -> 4F staircase on north gallery & 4F observation deck + dome skylight
		assertEquals(Part.STAIR_EAST, Level5Atrium382.partAt(46, Level5Atrium382.F3_Y + 1, 17));
		assertEquals(Part.STAIR_EAST, Level5Atrium382.partAt(65, Level5Atrium382.F4_Y, 17));
		assertEquals(Part.PLAQUE_4F, Level5Atrium382.partAt(56, Level5Atrium382.F4_Y + 1, 59));
		assertEquals(Part.SAFE_4F, Level5Atrium382.partAt(53, Level5Atrium382.F4_Y + 1, 56));
		assertEquals(Part.ELEVATOR_3, Level5Atrium382.partAt(56, Level5Atrium382.F4_Y + 1, 51));
		assertEquals(Part.BEVERLY_SKYLIGHT, Level5Atrium382.partAt(56, Level5Atrium382.DOME_Y, 56));

		// Explorable suspended elevator cages + maintenance catwalks & interior landmarks
		assertEquals(Part.BOILER_GRATE, Level5Atrium382.partAt(28, Level5Atrium382.B1_Y, 34));
		assertEquals(Part.SUITCASE_CAGE, Level5Atrium382.partAt(34, Level5Atrium382.B1_Y + 1, 34));
		assertEquals(Part.PHONOGRAPH, Level5Atrium382.partAt(78, Level5Atrium382.F2_Y + 1, 34));
		assertEquals(Part.SAFE_CAGE, Level5Atrium382.partAt(34, Level5Atrium382.F3_Y + 1, 78));
		assertEquals(Part.PLAQUE_CAGE, Level5Atrium382.partAt(78, Level5Atrium382.F4_Y + 1, 78));
		// Stepped chandelier hanging beneath dome
		assertEquals(Part.CHANDELIER_LIT, Level5Atrium382.partAt(56, 84, 56));
	}
}
