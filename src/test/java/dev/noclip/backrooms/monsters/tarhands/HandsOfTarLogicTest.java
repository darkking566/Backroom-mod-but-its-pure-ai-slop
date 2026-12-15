package dev.noclip.backrooms.monsters.tarhands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Unit tests for Hands of Tar emerge/grab distances and recoil pause mechanics. */
class HandsOfTarLogicTest {
	@Test
	void transitionsSubmergedEmergedGrabbingAndRecoversAfterRecoil() {
		double r = 3.0;
		assertEquals(HandsOfTar.STATE_SUBMERGED, HandsOfTar.computeState(8.0, r, 0));
		assertEquals(HandsOfTar.STATE_EMERGED, HandsOfTar.computeState(5.2, r, 0));
		assertEquals(HandsOfTar.STATE_GRABBING, HandsOfTar.computeState(2.8, r, 0));
		// While recoiling, always stays submerged even if victim is right on top of the pool
		assertEquals(HandsOfTar.STATE_SUBMERGED, HandsOfTar.computeState(0.5, r, 40));
	}

	@Test
	void pullsWithinRimReachAndPausesSinkingOnHitRecoil() {
		double r = 2.0;
		assertTrue(HandsOfTar.shouldPull(4.8, r, 0));
		assertFalse(HandsOfTar.shouldPull(5.5, r, 0));
		assertFalse(HandsOfTar.shouldPull(1.5, r, HandsOfTar.RECOIL_TICKS));

		assertTrue(HandsOfTar.blocksSinkWhileRecoiling(10));
		assertFalse(HandsOfTar.blocksSinkWhileRecoiling(0));
	}
}
