package dev.noclip.backrooms.level7;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;

class Level7PlacesTest {
	@Test
	void everyPlaceIsFoundNearTheStart() {
		assertEquals(4 + 2 + Level7Layout.ExitKind.values().length, Level7Places.places().size());
		for (long seed : new long[] {1L, 42L, -7L}) {
			for (String place : Level7Places.places()) {
				int[] r = Level7Places.find(seed, place);
				assertNotNull(r, place + " seed " + seed);
				assertNotNull(Level7Places.view(seed, place, r[0], r[1]));
			}
		}
	}
}
