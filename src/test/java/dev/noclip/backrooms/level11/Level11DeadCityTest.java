package dev.noclip.backrooms.level11;

import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.core.gravity.GravityZones;
import dev.noclip.backrooms.level11.Level11Bases.Base;
import org.junit.jupiter.api.Test;

/** B22: Dead City gravity anomalies, navigation failure, 1-block narrow gaps, and illogical interior twists. */
class Level11DeadCityTest {
	@Test
	void gravityAnomaliesOnlyInDeadCity() {
		long seed = Level11LayoutTest.SEEDS[0];
		for (int i = -10; i <= 10; i++) {
			for (int j = -10; j <= 10; j++) {
				assertNull(Level11DeadCity.gravityAt(seed, i * Level11Layout.P + 32, Level11Layout.GROUND + 1, j * Level11Layout.P + 32),
						"no anomaly in hub at " + i + "," + j);
			}
		}
		for (Base base : Base.values()) {
			Level11Bases.Frame f = Level11Bases.frame(seed, base);
			assertNull(Level11DeadCity.gravityAt(seed, f.x(10, 10), Level11Layout.GROUND + 1, f.z(10, 10)));
		}
		GravityZones.Zone found = null;
		for (int i = 55; i < 85 && found == null; i++) {
			for (int j = 0; j < 25 && found == null; j++) {
				found = Level11DeadCity.gravityAt(seed, i * Level11Layout.P + 32, Level11Layout.GROUND + 1, j * Level11Layout.P + 32);
			}
		}
		assertNotNull(found, "dead city should contain gravity anomaly cells");
		assertFalse(found.flippable());
	}

	@Test
	void lostDepthThreshold() {
		assertFalse(Level11DeadCity.isLost(3500, 0));
		assertTrue(Level11DeadCity.isLost(3801, 0));
		assertTrue(Level11DeadCity.isLost(0, 3801));
	}

	@Test
	void deadCityContainsNarrowGapsBetweenBuildings() {
		long seed = Level11LayoutTest.SEEDS[0];
		boolean found = false;
		for (int x = 3200; x < 3500 && !found; x++) {
			for (int z = 0; z < 200 && !found; z++) {
				if (Level11DeadCity.isNarrowGap(seed, x, Level11Layout.GROUND + 1, z)) found = true;
			}
		}
		assertTrue(found, "dead city should produce 1-block narrow gaps between buildings");
	}
}
