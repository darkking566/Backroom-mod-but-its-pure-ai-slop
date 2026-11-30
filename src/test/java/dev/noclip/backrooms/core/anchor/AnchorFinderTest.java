package dev.noclip.backrooms.core.anchor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.core.anchor.AnchorFinder.Cell;
import dev.noclip.backrooms.core.anchor.AnchorFinder.Shape;
import org.junit.jupiter.api.Test;

final class AnchorFinderTest {
	/** A floor at y 32 everywhere (solid up to 31, air from 32 to 37, solid above). */
	private static final Shape FLAT = (x, y, z) -> y < 32 || y > 37 ? Cell.SOLID : Cell.AIR;

	@Test
	void findsTheFloorWhenThereIsNothingDeeper() {
		int[] at = AnchorFinder.deepFloor(FLAT, 100, 40, 20, 1, 60, 32);
		assertArrayEquals(new int[] {100, 32, 40}, at, "the centre column's floor comes first");
	}

	@Test
	void prefersAPitBelowTheFloorEvenFurtherOut() {
		// A pit 6 wide at x 110..115, z 36..45, its floor at y 22.
		Shape pit = (x, y, z) -> {
			boolean inPit = x >= 110 && x <= 115 && z >= 36 && z <= 45;
			if (inPit && y >= 22 && y <= 37) return Cell.AIR;
			return FLAT.at(x, y, z);
		};
		int[] at = AnchorFinder.deepFloor(pit, 100, 40, 20, 1, 60, 32);
		assertNotNull(at);
		assertEquals(22, at[1], "the pit's floor is deeper than the level's");
		assertTrue(at[0] >= 110 && at[0] <= 115, "x " + at[0] + " is not in the pit");
	}

	@Test
	void aPocketInAWallIsNoPlaceToStand() {
		// Solid everywhere but a single two-block hole at (5, 10..11, 5).
		Shape pocket = (x, y, z) -> x == 5 && z == 5 && (y == 10 || y == 11) ? Cell.AIR : Cell.SOLID;
		assertFalse(AnchorFinder.standable(pocket, 5, 10, 5));
		assertNull(AnchorFinder.deepFloor(pocket, 5, 5, 6, 1, 30, 20));
	}

	@Test
	void somethingInTheWayIsNotAir() {
		Shape table = (x, y, z) -> y == 32 && x == 0 && z == 0 ? Cell.OTHER : FLAT.at(x, y, z);
		assertFalse(AnchorFinder.standable(table, 0, 32, 0));
		assertTrue(AnchorFinder.standable(table, 2, 32, 0));
	}
}
