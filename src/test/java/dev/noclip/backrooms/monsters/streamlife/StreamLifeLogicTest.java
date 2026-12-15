package dev.noclip.backrooms.monsters.streamlife;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Unit tests for Level 8 cave-stream critter foraging and vibration-darting rules. */
final class StreamLifeLogicTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void organicDebrisAcceptsStreamDetritusAndRejectsStoneTools() {
		assertTrue(CaveStreamCritter.isOrganicDebrisItem(Items.BROWN_MUSHROOM));
		assertTrue(CaveStreamCritter.isOrganicDebrisItem(Items.GLOW_LICHEN));
		assertTrue(CaveStreamCritter.isOrganicDebrisItem(Items.SEAGRASS));
		assertTrue(CaveStreamCritter.isOrganicDebrisItem(Items.BONE_MEAL));
		assertFalse(CaveStreamCritter.isOrganicDebrisItem(Items.COBBLESTONE));
		assertFalse(CaveStreamCritter.isOrganicDebrisItem(Items.IRON_SWORD));
	}

	@Test
	void blindDartRespectsCrouchAndDistance() {
		assertTrue(CaveStreamCritter.shouldDartFromPlayer(4.0, false, true));
		assertTrue(CaveStreamCritter.shouldDartFromPlayer(2.6 * 2.6, false, true));
		assertFalse(CaveStreamCritter.shouldDartFromPlayer(4.0, true, true));
		assertFalse(CaveStreamCritter.shouldDartFromPlayer(4.0, false, false));
		assertFalse(CaveStreamCritter.shouldDartFromPlayer(16.0, false, true));
	}
}
