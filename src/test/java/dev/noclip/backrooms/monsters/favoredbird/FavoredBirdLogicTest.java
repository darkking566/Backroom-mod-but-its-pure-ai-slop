package dev.noclip.backrooms.monsters.favoredbird;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Unit tests for Favored Bird bottle harvest, player avoidance, and Curabitur Gel moth repellent math. */
class FavoredBirdLogicTest {
	@Test
	void harvestCooldownAndAvoidanceRules() {
		assertTrue(FavoredBird.canHarvestGel(0));
		assertFalse(FavoredBird.canHarvestGel(200));

		assertTrue(FavoredBird.shouldAvoidPlayer(9.0, false));
		assertFalse(FavoredBird.shouldAvoidPlayer(9.0, true));
		assertFalse(FavoredBird.shouldAvoidPlayer(36.0, false));
	}

	@Test
	void curabiturGelCoatTimingAndRepelDistance() {
		assertTrue(CurabiturGel.isCoatActive(1000L, 2800L));
		assertFalse(CurabiturGel.isCoatActive(2800L, 2800L));
		assertFalse(CurabiturGel.isCoatActive(3000L, 2800L));

		assertTrue(CurabiturGel.isRepelledDistance(100.0));
		assertFalse(CurabiturGel.isRepelledDistance(225.0));
	}
}
