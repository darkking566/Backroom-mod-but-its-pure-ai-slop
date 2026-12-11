package dev.noclip.backrooms.skybreak;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class SkybreakLayoutTest {
	@Test
	void spawnStandsInShadowedMeadowAndSunlitPatchSitsAhead() {
		assertEquals(SkybreakLayout.TurfZone.SHADOW,
				SkybreakLayout.turfZone((int) Math.floor(SkybreakLayout.SPAWN_X), (int) Math.floor(SkybreakLayout.SPAWN_Z)));
		assertEquals(SkybreakLayout.TurfZone.SUNLIT,
				SkybreakLayout.turfZone((int) SkybreakLayout.SUN_CENTER_X, (int) SkybreakLayout.SUN_CENTER_Z));
		// Secondary far-left sunlit sliver matches the reference composition
		assertEquals(SkybreakLayout.TurfZone.SUNLIT, SkybreakLayout.turfZone(-114, -74));
	}

	@Test
	void allFiveRightHorizonPylonsHaveColossalLegsMastAndCrossarms() {
		assertEquals(5, SkybreakLayout.PYLONS.length);
		for (SkybreakLayout.PylonSpec p : SkybreakLayout.PYLONS) {
			assertEquals(SkybreakLayout.PylonPart.LATTICE,
					SkybreakLayout.pylonPartAt(p.x() + 5, SkybreakLayout.GROUND_Y + 1, p.z() + 5),
					"Pylon splayed base leg missing for " + p);
			assertEquals(SkybreakLayout.PylonPart.LATTICE,
					SkybreakLayout.pylonPartAt(p.x() + 1, SkybreakLayout.GROUND_Y + 46, p.z()),
					"Pylon upper mast missing for " + p);
			assertEquals(SkybreakLayout.PylonPart.CROSSARM,
					SkybreakLayout.pylonPartAt(p.x() + 15, SkybreakLayout.GROUND_Y + 1 + 45, p.z()),
					"Pylon wide middle crossarm missing for " + p);
			assertNotEquals(SkybreakLayout.PylonPart.NONE,
					SkybreakLayout.pylonPartAt(p.x(), SkybreakLayout.GROUND_Y + p.height(), p.z()),
					"Pylon top lightning spire missing for " + p);
		}
	}
}
