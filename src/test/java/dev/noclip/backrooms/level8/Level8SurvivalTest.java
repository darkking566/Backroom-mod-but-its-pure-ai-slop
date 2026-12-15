package dev.noclip.backrooms.level8;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.core.Cold;
import dev.noclip.backrooms.level8.Level8Caves.Air;
import dev.noclip.backrooms.level8.Level8Survival.Sleep;
import dev.noclip.backrooms.level8.Level8Survival.Waking;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class Level8SurvivalTest {
	@Test
	void caveAirChillsSlowlyButNeverKills() {
		double c = 0;
		for (int s = 0; s < 3600; s++) c = Level8Survival.nextCold(c, false, false, false, Air.NORMAL);
		assertEquals(Level8Survival.CAVE_CAP, c, 1e-9, "an hour of cave air stops at the cap");
		assertTrue(c >= Level8Survival.SLEEP_DEADLY && c < Cold.SLOW, "deadly to sleep in, but not slow");
		for (int s = 0; s < 3600; s++) c = Level8Survival.nextCold(c, false, true, false, Air.NORMAL);
		assertEquals(Level8Survival.POOL_BAND_CAP, c, 1e-9, "the cold pools go further");
		assertTrue(c < Cold.HURT, "but still do not hurt");
		assertTrue(Level8Survival.nextCold(0, false, false, false, Air.NORMAL) < Level8Survival.nextCold(0, false, true, false, Air.NORMAL));
	}

	@Test
	void waterChillsToTheEndAndFireWarms() {
		double c = 0;
		for (int s = 0; s < 120; s++) c = Level8Survival.nextCold(c, true, false, false, Air.NORMAL);
		assertEquals(Cold.MAX, c, 1e-9);
		double dry = c;
		for (int s = 0; s < 600; s++) dry = Level8Survival.nextCold(dry, false, false, false, Air.NORMAL);
		assertEquals(Level8Survival.CAVE_CAP, dry, 1e-9, "dry air eases you back to the cave's chill, no lower");
		assertTrue(Level8Survival.nextCold(c, false, false, true, Air.NORMAL) < c, "a fire does");
		assertTrue(Level8Survival.nextCold(c, true, false, true, Air.NORMAL) < c, "a fire beats wet clothes");
		assertTrue(Level8Survival.nextCold(40, false, false, false, Air.HOT) < 40, "hot caves warm");
		assertEquals(0.0, Level8Survival.nextCold(1, false, false, true, Air.NORMAL), 1e-9);
	}

	@Test
	void badAir() {
		int air = 300, ticks = 0;
		while (air > 0) {
			air = Level8Survival.co2Air(Math.min(300, air + 4)); // vanilla gives 4 back each tick out of water
			ticks++;
		}
		assertTrue(ticks > 280 && ticks <= 300, "a full breath lasts about 15 s of carbon dioxide: " + ticks);
		int h = 0;
		for (int s = 0; s < Level8Survival.H2S_SAFE_SECONDS; s++) h = Level8Survival.nextH2s(h, true);
		assertFalse(Level8Survival.h2sHurts(h), "three minutes are safe");
		assertTrue(Level8Survival.h2sHurts(Level8Survival.nextH2s(h, true)));
		assertEquals(0, Level8Survival.nextH2s(h, false), "stepping out resets it");
	}

	@Test
	void sleeping() {
		assertEquals(Sleep.OK, Level8Survival.sleep(Direction.DOWN, 10));
		assertEquals(Sleep.NOT_DOWN, Level8Survival.sleep(Direction.EAST, 0));
		assertEquals(Sleep.NOT_DOWN, Level8Survival.sleep(Direction.UP, 0));
		assertEquals(Sleep.TOO_COLD, Level8Survival.sleep(Direction.DOWN, Level8Survival.CAVE_CAP), "an hour in the caves is too cold to sleep");
		for (double r = 0; r < 1; r += 0.01) assertEquals(Waking.CALM, Level8Survival.waking(r, true), "camps are safe");
		Map<Waking, Integer> n = new EnumMap<>(Waking.class);
		for (int i = 0; i < 1000; i++) n.merge(Level8Survival.waking(i / 1000.0, false), 1, Integer::sum);
		assertEquals(250, n.get(Waking.SPIDERS));
		assertEquals(150, n.get(Waking.MOVED));
	}

	@Test
	void caveAirIsMostlyFineAndFixedPerCave() {
		Map<Air, Integer> n = new EnumMap<>(Air.class);
		long seed = 42;
		for (int cx = -20; cx < 20; cx++) {
			for (int cy = 0; cy < Level8Caves.LAYERS; cy++) {
				for (int cz = -20; cz < 20; cz++) {
					Air a = Level8Caves.air(seed, cx, cy, cz);
					n.merge(a, 1, Integer::sum);
					if (a == Air.CO2) assertTrue(cy * Level8Caves.CELL < Level8Layout.SETTLEMENT_MIN_Y, "no carbon dioxide up in the settlements");
				}
			}
		}
		assertEquals(Air.NORMAL, Level8Caves.air(seed, Level8Caves.FIRST_X, Level8Caves.FIRST_Y, Level8Caves.FIRST_Z));
		assertTrue(n.getOrDefault(Air.CO2, 0) > 100 && n.getOrDefault(Air.HOT, 0) > 100, "some bad and hot caves: " + n);
		assertTrue(n.get(Air.NORMAL) > 15000, "but most are fine: " + n);
		assertEquals(2, n.getOrDefault(Air.H2S, 0), "hydrogen sulphide only in Neo Moville's two caves: " + n);
	}

	@Test
	void theCavingSuitKeepsTheColdBelowWhereSleepKills() {
		double bare = 0, suited = 0;
		for (int s = 0; s < 3600; s++) {
			bare = Level8Survival.nextCold(bare, false, true, false, Air.NORMAL, false);
			suited = Level8Survival.nextCold(suited, false, true, false, Air.NORMAL, true);
		}
		assertTrue(bare > Level8Survival.SLEEP_DEADLY, "the deep band is deadly to sleep in bare: " + bare);
		assertTrue(suited < Level8Survival.SLEEP_DEADLY, "with the suit it is not: " + suited);
		assertTrue(Level8Survival.nextCold(10, true, false, false, Air.NORMAL, true) < Level8Survival.nextCold(10, true, false, false, Air.NORMAL, false),
				"the suit keeps some water out");
	}

	@Test
	void pocketHeaterWarmsDryExplorersAndEasesWaterChill() {
		double c = 60.0;
		for (int s = 0; s < 20; s++) c = Level8Survival.nextCold(c, false, true, false, Air.NORMAL, false, true);
		assertTrue(c < Level8Survival.SLEEP_DEADLY, "active pocket heater should bring cold below sleep-deadly threshold: " + c);
		double waterPlain = Level8Survival.nextCold(10.0, true, false, false, Air.NORMAL, false, false);
		double waterHeated = Level8Survival.nextCold(10.0, true, false, false, Air.NORMAL, false, true);
		assertTrue(waterHeated < waterPlain, "active pocket heater should slow water chill: " + waterHeated + " vs " + waterPlain);
	}
}
