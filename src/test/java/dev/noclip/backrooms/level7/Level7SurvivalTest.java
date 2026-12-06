package dev.noclip.backrooms.level7;

import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.level7.Level7Layout.Band;
import org.junit.jupiter.api.Test;

/** B06 cold, buoyancy, breath and pressure rules. */
class Level7SurvivalTest {
	@Test
	void coldBuildsFasterDeeperAndWarmsOff() {
		assertTrue(Level7Survival.coldRate(Band.DAYLIGHT) < Level7Survival.coldRate(Band.TWILIGHT));
		assertTrue(Level7Survival.coldRate(Band.TWILIGHT) < Level7Survival.coldRate(Band.MIDNIGHT));
		assertTrue(Level7Survival.coldRate(Band.MIDNIGHT) < Level7Survival.coldRate(Band.ABYSS));
		double c = 0;
		for (int s = 0; s < 10; s++) c = Level7Survival.nextCold(c, true, Band.DAYLIGHT, false, false);
		assertTrue(c < 10, "a short swim off the ladder costs little: " + c);
		assertEquals(c, Level7Survival.nextCold(c, true, Band.ABYSS, true, false) + 1.0, 1e-9, "a boat does not chill");
		assertTrue(Level7Survival.nextCold(50, false, Band.SKY, false, true) < Level7Survival.nextCold(50, false, Band.SKY, false, false),
				"indoors warms faster");
		assertEquals(Level7Survival.MAX_COLD, Level7Survival.nextCold(99.5, true, Band.ABYSS, false, false));
	}

	@Test
	void frostShowsButNeverFreezesSolid() {
		assertEquals(0, Level7Survival.frostTicks(Level7Survival.FROST_COLD - 1, 140));
		assertTrue(Level7Survival.frostTicks(Level7Survival.FROST_COLD, 140) > 0);
		assertEquals(139, Level7Survival.frostTicks(Level7Survival.MAX_COLD, 140));
	}

	@Test
	void surfaceAirStretchesBreathTwentyTimes() {
		int refunded = 0;
		for (long t = 0; t < 2000; t++) if (Level7Survival.refundAir(t, true)) refunded++;
		assertEquals(1900, refunded);
		assertFalse(Level7Survival.refundAir(1, false), "no surface air yet, no stretch");
	}

	@Test
	void theWaterLiftsYouUnlessYouDive() {
		double vy = -0.02;
		for (int t = 0; t < 40; t++) vy = Level7Survival.buoyancy(vy, false);
		assertEquals(Level7Survival.MAX_RISE, vy, 1e-9);
		assertEquals(-0.1, Level7Survival.buoyancy(-0.1, true), 1e-9);
	}

	@Test
	void pressureHurtsOnlyInTheAbyssAndNeverKills() {
		assertEquals(0, Level7Survival.pressure(Band.DAYLIGHT));
		assertEquals(1, Level7Survival.pressure(Band.TWILIGHT));
		assertEquals(2, Level7Survival.pressure(Band.MIDNIGHT));
		assertTrue(Level7Survival.pressureHurts(3, 400, 10.0F));
		assertFalse(Level7Survival.pressureHurts(2, 400, 10.0F));
		assertFalse(Level7Survival.pressureHurts(3, 400, Level7Survival.PRESSURE_FLOOR), "stops at the floor");
	}
}
