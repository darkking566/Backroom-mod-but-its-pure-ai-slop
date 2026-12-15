package dev.noclip.backrooms.level11;

import static org.junit.jupiter.api.Assertions.*;

import dev.noclip.backrooms.level11.Level11Bases.Base;
import org.junit.jupiter.api.Test;

/** B18: Level 11's spawn rules (no spawns in bases or the dead city, denser near exits and at night) and staring threshold. */
class Level11MonstersTest {
	@Test
	void noSpawnsInBasesOrDeadCity() {
		long seed = Level11LayoutTest.SEEDS[0];
		for (Base base : Base.values()) {
			Level11Bases.Frame f = Level11Bases.frame(seed, base);
			int x = f.x(f.w() / 2, f.d() / 2), z = f.z(f.w() / 2, f.d() / 2);
			assertFalse(Level11Monsters.canSpawnAt(seed, x, z), "must not spawn in " + base);
			assertEquals(0.0, Level11Monsters.spawnWeight(seed, x, z, true));
		}
		assertFalse(Level11Monsters.canSpawnAt(seed, 3500, 0), "must not spawn in the dead city");
		assertTrue(Level11Monsters.canSpawnAt(seed, -8, 128), "hub streets allow spawns");
	}

	@Test
	void exitStreetAndNightRaiseSpawnWeight() {
		long seed = Level11LayoutTest.SEEDS[0];
		int exitX = Level11Exits.STREET_LINE * Level11Layout.P;
		int exitZ = Level11Exits.STREET_J0 * Level11Layout.P + 64;
		int quietX = -20 * Level11Layout.P;
		int quietZ = -20 * Level11Layout.P;

		int exitScore = Level11Monsters.nearbyExitScore(seed, exitX, exitZ);
		int quietScore = Level11Monsters.nearbyExitScore(seed, quietX, quietZ);
		assertTrue(exitScore > quietScore, "exit street score " + exitScore + " should beat quiet block " + quietScore);
		assertTrue(Level11Monsters.spawnWeight(seed, exitX, exitZ, false) > Level11Monsters.spawnWeight(seed, quietX, quietZ, false));
		assertTrue(Level11Monsters.spawnWeight(seed, quietX, quietZ, true) > Level11Monsters.spawnWeight(seed, quietX, quietZ, false));
	}

	@Test
	void staringProvokesOnlyCloseAndLongEnough() {
		assertFalse(Level11Monsters.shouldProvokeByStare(9.0, 0.95, 70), "too brief");
		assertFalse(Level11Monsters.shouldProvokeByStare(25.0, 0.95, 100), "too far (> 4 blocks)");
		assertFalse(Level11Monsters.shouldProvokeByStare(9.0, 0.5, 100), "not looking at it");
		assertTrue(Level11Monsters.shouldProvokeByStare(9.0, 0.95, 80), "close stare for 4s provokes");
	}
}
