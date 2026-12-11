package dev.noclip.backrooms.level9;

import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.core.Cold;
import dev.noclip.backrooms.level9.Level9Survival.Shelter;
import org.junit.jupiter.api.Test;

/** B04: the 8°C night slows you after a long while outside but never freezes you on its own; roofs and camps warm. */
class Level9SurvivalTest {
	@Test
	void theNightAloneNeverFreezes() {
		double cold = 0;
		int seconds = 0;
		while (cold < Cold.SLOW && seconds < 100_000) {
			cold = Level9Survival.nextCold(cold, Shelter.OUTSIDE, false);
			seconds++;
		}
		assertTrue(seconds > 15 * 60 && seconds < 25 * 60, "slowed after " + seconds + " s outside");
		for (int i = 0; i < 10_000; i++) cold = Level9Survival.nextCold(cold, Shelter.OUTSIDE, false);
		assertEquals(Level9Survival.NIGHT_CAP, cold, 1e-9);
		assertTrue(cold < Cold.FROST, "the night alone must not frost or hurt");
	}

	@Test
	void waterChillsFurtherAndRoofsWarm() {
		double cold = Level9Survival.NIGHT_CAP;
		for (int i = 0; i < 200; i++) cold = Level9Survival.nextCold(cold, Shelter.OUTSIDE, true);
		assertEquals(Level9Survival.WATER_CAP, cold, 1e-9);
		assertTrue(cold >= Cold.FROST);
		// Out of the water the air takes you back down to its cap, a roof further, a camp fastest.
		double outside = Level9Survival.nextCold(cold, Shelter.OUTSIDE, false);
		assertTrue(outside < cold && outside >= Level9Survival.NIGHT_CAP);
		assertTrue(Level9Survival.nextCold(cold, Shelter.CAMP, false) < Level9Survival.nextCold(cold, Shelter.INDOORS, false));
		assertEquals(0, Level9Survival.nextCold(0.2, Shelter.INDOORS, false), 1e-9);
	}

	@Test
	void zonesFollowTheBands() {
		assertEquals(0, Level9Survival.zone(Level9Layout.band(2)));
		assertEquals(0, Level9Survival.zone(Level9Layout.band(6)));
		assertEquals(1, Level9Survival.zone(Level9Layout.band(20)));
		assertEquals(2, Level9Survival.zone(Level9Layout.band(80)));
		assertEquals(3, Level9Survival.zone(Level9Layout.band(200)));
	}

	@Test
	void dampBuildsInWaterAndFogAndDriesIndoors() {
		assertEquals(Level9Survival.DAMP_WATER, Level9Survival.nextDamp(0, true, 0, Shelter.INDOORS, 0), 1e-9);
		assertEquals(Level9Survival.DAMP_FOG * 3, Level9Survival.nextDamp(0, false, 3, Shelter.OUTSIDE, 0), 1e-9);
		assertEquals(0, Level9Survival.nextDamp(0, false, 0, Shelter.OUTSIDE, 0), 1e-9, "the street's thin fog does not soak you");
		assertEquals(9.5, Level9Survival.nextDamp(10, false, 2, Shelter.INDOORS, 0), 1e-9);
		assertEquals(Level9Survival.DAMP_WATER / 2, Level9Survival.nextDamp(0, true, 0, Shelter.OUTSIDE, 0.5), 1e-9, "full leather halves it");
		assertEquals(0, Level9Survival.nextDamp(0, true, 3, Shelter.OUTSIDE, 1.0), 1e-9, "a hazmat suit keeps it out");
		// a minute wading in a lake is enough
		double d = 0;
		int s = 0;
		while (d < Level9Survival.DAMP_FULL) {
			d = Level9Survival.nextDamp(d, true, 1, Shelter.OUTSIDE, 0);
			s++;
		}
		assertEquals(true, s >= 40 && s <= 60, "seconds in water to catch it: " + s);
	}
}
