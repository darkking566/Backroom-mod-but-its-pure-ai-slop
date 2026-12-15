package dev.noclip.backrooms.level9;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.level9.Level9Layout.Band;
import dev.noclip.backrooms.level9.Level9Monsters.SpawnPick;
import dev.noclip.backrooms.monsters.duller.Duller;
import dev.noclip.backrooms.monsters.hound.Hound;
import dev.noclip.backrooms.monsters.partygoer.Partygoer;
import dev.noclip.backrooms.monsters.smiler.Smiler;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class Level9MonstersTest {

	@Test
	void siteAnchoredPicksAndPlaygroundSafety() {
		assertEquals(SpawnPick.DEATHMOTH_GROUP, Level9Monsters.pick(Band.BACK, Level9Sites.Kind.COCOON, false, 0.2));
		assertEquals(SpawnPick.CLUMP_NEST, Level9Monsters.pick(Band.BACK, Level9Sites.Kind.CLUMP, false, 0.2));
		assertEquals(SpawnPick.DULLER, Level9Monsters.pick(Band.BACK, Level9Sites.Kind.SUNK, false, 0.2));
		assertEquals(SpawnPick.FACELING_PROPERTY, Level9Monsters.pick(Band.FOREST, Level9Sites.Kind.OLD, false, 0.2));

		for (int i = 0; i < 100; i++) {
			SpawnPick p = Level9Monsters.pick(Band.BACK, Level9Sites.Kind.PLAYGROUND, false, i / 100.0);
			assertNotEquals(SpawnPick.WINDOW_LURE, p, "Playground must never spawn trap WindowEntity");
		}
	}

	@Test
	void bandDistributionAndFireMemorySuppression() {
		for (int i = 0; i < 100; i++) {
			assertNotEquals(SpawnPick.SMILER, Level9Monsters.pick(Band.ROAD, null, false, i / 100.0));
			assertNotEquals(SpawnPick.SMILER, Level9Monsters.pick(Band.SIDEWALK, null, false, i / 100.0));
		}

		assertEquals(SpawnPick.SMILER, Level9Monsters.pick(Band.BACK, null, false, 0.05));
		assertNotEquals(SpawnPick.SMILER, Level9Monsters.pick(Band.BACK, null, true, 0.05));

		assertEquals(SpawnPick.SMILER, Level9Monsters.pick(Band.FOREST, null, false, 0.05));
		assertNotEquals(SpawnPick.SMILER, Level9Monsters.pick(Band.FOREST, null, true, 0.05));
	}

	@Test
	void smilerFireScarExpiresAfter24Hours() {
		long start = 1000L;
		List<Smiler.FireScar> scars = List.of(new Smiler.FireScar(100.0, -200.0, start + Smiler.FIRE_MEMORY_TICKS));

		assertTrue(Smiler.isFireScarred(scars, 110.0, -195.0, start + 500));
		assertFalse(Smiler.isFireScarred(scars, 140.0, -200.0, start + 500));
		assertFalse(Smiler.isFireScarred(scars, 110.0, -195.0, start + Smiler.FIRE_MEMORY_TICKS));
	}

	@Test
	void dullerGazeFearRequiresLookingCloseWithLineOfSightDirection() {
		Vec3 eye = new Vec3(0, 1.6, 0);
		Vec3 duller = new Vec3(0, 1.6, 10);

		assertTrue(Duller.isPlayerStaring(eye, new Vec3(0, 0, 1), duller, 20.0));
		assertFalse(Duller.isPlayerStaring(eye, new Vec3(1, 0, 0), duller, 20.0));
		assertFalse(Duller.isPlayerStaring(eye, new Vec3(0, 0, 1), new Vec3(0, 1.6, 25), 20.0));
	}

	@Test
	void houndDetectsLightAndWoundedFarAndLosesDarkStealth() {
		double bright = Hound.l9DetectRange(13, 1.0F, false, false);
		double wounded = Hound.l9DetectRange(5, 0.4F, false, false);
		double darkStealth = Hound.l9DetectRange(1, 1.0F, true, false);

		assertTrue(bright >= 36.0);
		assertTrue(wounded >= 28.0);
		assertEquals(6.5, darkStealth);
	}

	@Test
	void partygoerAcousticDetectionIgnoresSilentCrouch() {
		assertFalse(Partygoer.hearsPlayer(8.0, true, false, false, false, 0.02));
		assertTrue(Partygoer.hearsPlayer(20.0, false, true, false, false, 0.22));
		assertTrue(Partygoer.hearsPlayer(2.0, true, false, false, false, 0.0));
	}
}
