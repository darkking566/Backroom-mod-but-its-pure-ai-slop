package dev.noclip.backrooms.monsters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.monsters.camocrawler.CamoCrawler;
import dev.noclip.backrooms.monsters.dunkling.Dunkling;
import dev.noclip.backrooms.monsters.landshrimp.LandShrimp;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Unit tests for Arm Woodland entities: Camo Crawler acoustics, Dunkling elder taboo/cloning, Land Shrimp mitosis. */
class WoodlandEntitiesLogicTest {
	@Test
	void camoCrawlerDetectsNoiseButAllowsQuietCrouchAndAcceptsDecoys() {
		assertEquals(0.0, CamoCrawler.hearingRange(true, false, true, false));
		assertEquals(10.0, CamoCrawler.hearingRange(false, false, true, false));
		assertEquals(16.0, CamoCrawler.hearingRange(false, true, true, false));
		assertEquals(14.0, CamoCrawler.hearingRange(true, false, false, true));

		assertTrue(CamoCrawler.isDistractionCandidate(144.0, true, 100));
		assertTrue(CamoCrawler.isDistractionCandidate(100.0, false, 10));
		assertFalse(CamoCrawler.isDistractionCandidate(100.0, false, 40));
		assertFalse(CamoCrawler.isDistractionCandidate(400.0, true, 1));
	}

	@Test
	void dunklingRefusesEldersAndRespectsCloneCap() {
		assertTrue(Dunkling.hasElderTag(Set.of("noclip_backrooms_l8_danger_role.old_man")));
		assertTrue(Dunkling.hasElderTag(Set.of("resident.elder")));
		assertFalse(Dunkling.hasElderTag(Set.of("noclip_backrooms_l8_danger_role.exile", "wanderer")));

		assertTrue(Dunkling.canClone(3, 0));
		assertFalse(Dunkling.canClone(3, 120));
		assertFalse(Dunkling.canClone(Dunkling.MAX_LOCAL_CLONES, 0));
	}

	@Test
	void landShrimpCapsAsexualMitosisPopulation() {
		assertTrue(LandShrimp.canMitosis(0));
		assertTrue(LandShrimp.canMitosis(LandShrimp.MAX_LOCAL_SHRIMP - 1));
		assertFalse(LandShrimp.canMitosis(LandShrimp.MAX_LOCAL_SHRIMP));
	}
}
