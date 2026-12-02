package dev.noclip.backrooms.level1;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** The doors to the headquarters in Level 1's outposts (headquarters.OutpostDoorBlock): First Light and the Trader's Keep only. */
class OutpostDoorPlanTest {
	@Test
	void firstLightAndTheKeepHaveTheirDoorBesideTheRelayBox() {
		for (Level1Layout.Base base : new Level1Layout.Base[] {Level1Layout.Base.FIRST_LIGHT, Level1Layout.Base.TRADERS_KEEP}) {
			assertEquals(BasePlan.Piece.RELAY_BOX, BasePlan.piece(base, 42, 23), base + " relay box");
			assertEquals(BasePlan.Piece.HQ_DOOR, BasePlan.piece(base, 44, 23), base + " door");
			// Open floor in front of and behind the door, so it can be walked up to.
			assertNull(BasePlan.piece(base, 44, 22), base + " north of the door");
			assertNull(BasePlan.piece(base, 44, 24), base + " south of the door");
		}
	}

	@Test
	void noOtherSettlementHasADoor() {
		for (Level1Layout.Base base : Level1Layout.Base.values()) {
			if (base == Level1Layout.Base.FIRST_LIGHT || base == Level1Layout.Base.TRADERS_KEEP) continue;
			for (int lx = 0; lx < Level1Layout.DISTRICT; lx++) {
				for (int lz = 0; lz < Level1Layout.DISTRICT; lz++) {
					assertNotDoor(BasePlan.piece(base, lx, lz), base);
				}
			}
		}
	}

	private static void assertNotDoor(BasePlan.Piece piece, Level1Layout.Base base) {
		if (piece == BasePlan.Piece.HQ_DOOR) throw new AssertionError(base + " has an outpost door");
	}
}
