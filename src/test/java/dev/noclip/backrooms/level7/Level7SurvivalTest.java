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

	@Test
	void thermalPackReducesColdGainAndWarmsOutOfWater() {
		double coldWithPack = Level7Survival.nextCold(20.0, true, Band.MIDNIGHT, false, false, true);
		double coldNoPack = Level7Survival.nextCold(20.0, true, Band.MIDNIGHT, false, false, false);
		assertTrue(coldWithPack < coldNoPack, "thermal pack slows underwater cold gain");
		assertEquals(20.0 + Level7Survival.coldRate(Band.MIDNIGHT) * Level7Survival.THERMAL_PACK_COLD_SCALE, coldWithPack, 1e-9);
		assertTrue(Level7Survival.nextCold(20.0, false, Band.SKY, false, false, true)
				< Level7Survival.nextCold(20.0, false, Band.SKY, false, false, false));
	}

	@Test
	void ballastWeightCancelsBuoyancyAndHelpsDive() {
		double vy = 0.05;
		for (int t = 0; t < 25; t++) vy = Level7Survival.buoyancy(vy, false, true);
		assertTrue(vy < 0.0, "holding ballast weight should sink instead of floating: vy=" + vy);
		assertEquals(Level7Survival.BALLAST_NEUTRAL_SINK, vy, 1e-9);
		double dive = Level7Survival.buoyancy(0.0, true, true);
		assertTrue(dive < 0.0 && dive > Level7Survival.BALLAST_DIVE_SINK);
	}

	@Test
	void divingHelmetLowersPressureAndPreventsAbyssDamage() {
		assertEquals(0, Level7Survival.pressure(Band.TWILIGHT, true));
		assertEquals(1, Level7Survival.pressure(Band.MIDNIGHT, true));
		int abyssWithHelmet = Level7Survival.pressure(Band.ABYSS, true);
		assertEquals(2, abyssWithHelmet);
		assertFalse(Level7Survival.pressureHurts(abyssWithHelmet, 400, 10.0F),
				"diving helmet stops abyss crush damage");
	}

	@Test
	void shaderShadeRespectsFlashlightAndStaysBelowOpaqueCeiling() {
		float unlitAbyss = Level7Visuals.shaderShade(Level7Layout.MIN_Y + 5, 0.0F);
		float litAbyss = Level7Visuals.shaderShade(Level7Layout.MIN_Y + 5, 1.0F);
		assertTrue(unlitAbyss <= 0.76F && unlitAbyss > 0.65F, "abyss shade stays readable: " + unlitAbyss);
		assertTrue(litAbyss < unlitAbyss * 0.5F, "flashlight significantly clears center darkness: " + litAbyss);
	}
}
