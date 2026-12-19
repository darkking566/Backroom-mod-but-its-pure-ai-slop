package dev.noclip.backrooms.level13;

import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.level13.Level13Apathy.Stage;
import dev.noclip.backrooms.level13.Level13Plan.Band;
import dev.noclip.backrooms.level13.Level13Scenes.Scene;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * Pure JUnit checks for Level 13 B07–B09 rules (docs/5-樓層/019b-Level13-溫水煮青蛙.md 四, 五.2):
 * apathy thresholds and rates, 4-stop elevator cycling, canonical exit queries, and spatial
 * separation between B09 hubs and B06 reference scenes.
 */
final class Level13MechanicsTest {
	@Test
	void apathyThresholdsAndRatesBehaveAsDesigned() {
		assertEquals(Stage.WARM_WATER, Level13Apathy.stageFor(0.0));
		assertEquals(Stage.WARM_WATER, Level13Apathy.stageFor(29.9));
		assertEquals(Stage.LETHARGIC, Level13Apathy.stageFor(30.0));
		assertEquals(Stage.ATTACHED, Level13Apathy.stageFor(65.0));
		assertEquals(Stage.VANISHED, Level13Apathy.stageFor(95.0));
		assertEquals(Stage.VANISHED, Level13Apathy.stageFor(100.0));

		double stillApt = Level13Apathy.nextApathy(10.0, true, false, true, false, 10.0);
		double moveApt = Level13Apathy.nextApathy(10.0, true, false, false, false, 10.0);
		assertTrue(stillApt > moveApt && moveApt > 10.0, "standing still inside apartment should raise apathy faster");

		double corridorDecay = Level13Apathy.nextApathy(50.0, false, false, false, true, 10.0);
		double hubDecay = Level13Apathy.nextApathy(50.0, true, true, false, false, 10.0);
		assertTrue(corridorDecay < 50.0, "walking in corridors must reduce apathy");
		assertTrue(hubDecay < corridorDecay, "283F B.N.T.G. hub must recover apathy faster than corridors");

		assertEquals(0.0, Level13Apathy.nextApathy(1.0, false, true, false, false, 100.0));
		assertEquals(100.0, Level13Apathy.nextApathy(99.0, true, false, true, false, 100.0));

		assertFalse(Level13Apathy.shouldDrainAttachmentSanity(64.9, 25.0));
		assertFalse(Level13Apathy.shouldDrainAttachmentSanity(70.0, 15.0));
		assertTrue(Level13Apathy.shouldDrainAttachmentSanity(70.0, 15.5));
	}

	@Test
	void elevatorCyclesCanonicalTowerStops() {
		var s277 = Level13Elevator.TOWER_STOPS.getFirst();
		assertEquals(277, s277.floorNumber());

		var s283 = Level13Elevator.nextStop(s277.band(), s277.story(), false);
		assertEquals(283, s283.floorNumber());

		var s290 = Level13Elevator.nextStop(s283.band(), s283.story(), false);
		assertEquals(290, s290.floorNumber());

		var s144 = Level13Elevator.nextStop(s290.band(), s290.story(), false);
		assertEquals(144, s144.floorNumber());

		var s1 = Level13Elevator.nextStop(s144.band(), s144.story(), false);
		assertEquals(1, s1.floorNumber());

		var loop = Level13Elevator.nextStop(s1.band(), s1.story(), false);
		assertEquals(277, loop.floorNumber());

		var upOne = Level13Elevator.nextStop(Band.HIGH, 2, true);
		assertEquals(Band.HIGH, upOne.band());
		assertEquals(3, upOne.story());
	}

	@Test
	void guaranteedExitsResolveCleanlyAndDoNotOverlapScenes() {
		int y277 = Level13Outpost.Y_277;
		int y283 = Level13Outpost.Y_283;
		long seed = 42L;

		assertEquals("0", Level13Exits.doorExitKey(seed, -21, y277 + 1, 11));
		assertEquals("235", Level13Exits.doorExitKey(seed, -8, y277 + 1, 3));
		assertEquals("275", Level13Exits.doorExitKey(seed, -8, y283 + 1, 3));
		assertEquals("11", Level13Exits.doorExitKey(seed, 39, y283 + 1, 3));

		assertTrue(Level13Exits.isNaturalChessboard(seed, new BlockPos(-10, y277 + 1, 8)));
		assertFalse(Level13Exits.isNaturalChessboard(seed, new BlockPos(5, y277 + 1, 12)));

		assertTrue(Level13Exits.isRealYellowWall(seed, -12, y277 + 1, 3));
		assertFalse(Level13Exits.isRealYellowWall(seed, -13, y277 + 1, 3));

		for (Scene s : Level13Scenes.all()) {
			if (s.band() == Band.HIGH && s.story() == Level13Plan.storyForFloor(Band.HIGH, 283)) {
				boolean overlapOutpost = s.minX() <= Level13Outpost.OUTPOST_MAX_X && Level13Outpost.OUTPOST_MIN_X <= s.maxX()
						&& s.minZ() <= Level13Outpost.OUTPOST_MAX_Z && Level13Outpost.OUTPOST_MIN_Z <= s.maxZ();
				assertFalse(overlapOutpost, "283F Outpost overlaps scene " + s.id());
			}
			if (s.band() == Band.HIGH && s.story() == Level13Plan.storyForFloor(Band.HIGH, 277)) {
				boolean overlapMichael = s.minX() <= 11 && 3 <= s.maxX() && s.minZ() <= -8 && -16 <= s.maxZ();
				assertFalse(overlapMichael, "277F Michael site overlaps scene " + s.id());
			}
		}
	}
}
