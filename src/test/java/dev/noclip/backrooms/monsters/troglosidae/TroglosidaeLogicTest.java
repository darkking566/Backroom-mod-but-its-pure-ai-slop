package dev.noclip.backrooms.monsters.troglosidae;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** Unit tests for Troglosidae venom bleed/cure, native giant web rules, and water avoidance. */
class TroglosidaeLogicTest {
	@Test
	void venomBleedsEverySecondAndClearsImmediatelyOnAlmondWater() {
		int rem = TroglosidaeVenom.DURATION_TICKS;
		int bleedHits = 0;
		while (rem > 0) {
			if (TroglosidaeVenom.shouldDealBleedTick(rem)) {
				bleedHits++;
			}
			rem = TroglosidaeVenom.nextRemainingTicks(rem, false);
		}
		assertEquals(TroglosidaeVenom.DURATION_TICKS / TroglosidaeVenom.BLEED_INTERVAL, bleedHits);
		assertEquals(0, TroglosidaeVenom.nextRemainingTicks(TroglosidaeVenom.DURATION_TICKS, true));
	}

	@Test
	void nestWebSkipsDoorwayWaterAndFloatingAir() {
		BlockPos door = new BlockPos(0, 64, 0);
		BlockPos blockedNearDoor = new BlockPos(2, 66, 1);
		BlockPos validWallWeb = new BlockPos(6, 67, 4);

		assertFalse(TroglosidaeWebs.isAllowedNestWebPos(blockedNearDoor, door, true, true, false));
		assertFalse(TroglosidaeWebs.isAllowedNestWebPos(validWallWeb, door, false, true, false));
		assertFalse(TroglosidaeWebs.isAllowedNestWebPos(validWallWeb, door, true, false, false));
		assertFalse(TroglosidaeWebs.isAllowedNestWebPos(validWallWeb, door, true, true, true));
		assertTrue(TroglosidaeWebs.isAllowedNestWebPos(validWallWeb, door, true, true, false));
		// Spawn-egg / non-native nest has no doorway exclusion
		assertTrue(TroglosidaeWebs.isAllowedNestWebPos(blockedNearDoor, null, true, true, false));

		// Spider-woven cap is independent of pre-existing terrain cobwebs
		assertEquals(30, TroglosidaeWebs.remainingBudget(0, TroglosidaeWebs.MAX_NEST_WEBS, 30));
		assertEquals(10, TroglosidaeWebs.remainingBudget(250, TroglosidaeWebs.MAX_NEST_WEBS, 30));
		assertEquals(0, TroglosidaeWebs.remainingBudget(40, TroglosidaeWebs.SPAWN_EGG_MAX_WEBS, 6));
	}

	@Test
	void abortsChaseWhenPreyEntersWater() {
		assertTrue(Troglosidae.shouldAbortForWater(true));
		assertFalse(Troglosidae.shouldAbortForWater(false));
	}
}
