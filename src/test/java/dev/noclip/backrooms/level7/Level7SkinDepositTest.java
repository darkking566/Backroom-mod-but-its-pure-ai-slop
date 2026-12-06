package dev.noclip.backrooms.level7;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** B05 skin deposit from the bone fog: builds outside, clears indoors, washes off in the sea, drains sanity when heavy. */
class Level7SkinDepositTest {
	@Test
	void depositBuildsOutsideAndWashesOff() {
		int d = 0;
		for (int s = 0; s < 150; s++) d = Level7SkinDeposit.next(d, false, true);
		assertEquals(Level7SkinDeposit.MAX, d, "100 s on the surface fills it, and it stops there");
		assertEquals(97, Level7SkinDeposit.next(100, false, false), "indoors clears slowly");
		assertEquals(92, Level7SkinDeposit.next(100, true, true), "the sea washes it off fastest");
		assertEquals(0, Level7SkinDeposit.next(3, true, false));
	}

	@Test
	void onlyAHeavyCoatDrainsSanity() {
		assertEquals(0.0F, Level7SkinDeposit.sanityDrain(Level7SkinDeposit.SANITY_THRESHOLD));
		assertTrue(Level7SkinDeposit.sanityDrain(70) > 0.0F && Level7SkinDeposit.sanityDrain(70) < Level7SkinDeposit.sanityDrain(100));
		assertEquals(0.25F, Level7SkinDeposit.sanityDrain(100), 1e-6);
	}
}
