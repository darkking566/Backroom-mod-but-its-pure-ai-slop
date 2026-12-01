package dev.noclip.backrooms.level3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level3.GammaLayout.Thing;
import org.junit.jupiter.api.Test;

/** The door to M.E.G.'s headquarters in Base Gamma (headquarters.OutpostDoorBlock): two high, beside the relay box, reachable. */
class OutpostDoorGammaTest {
	@Test
	void theDoorStandsBesideTheRelayBox() {
		int y = GammaLayout.MALL_1 + 1;
		assertEquals(Thing.RELAY_BOX, GammaLayout.at(13, y, 5).thing());
		assertEquals(Thing.HQ_DOOR, GammaLayout.at(11, y, 5).thing());
		assertEquals(0, GammaLayout.at(11, y, 5).part());
		assertEquals(Thing.HQ_DOOR, GammaLayout.at(11, y + 1, 5).thing());
		assertEquals(1, GammaLayout.at(11, y + 1, 5).part());
		// Floor to stand on in front of it (south), and room to stand.
		assertTrue(GammaLayout.at(11, y, 6).thing().open(), "nothing to stand in front of the door: " + GammaLayout.at(11, y, 6).thing());
		assertTrue(GammaLayout.at(11, y - 1, 6).thing().footing(), "no floor in front of the door");
	}
}
