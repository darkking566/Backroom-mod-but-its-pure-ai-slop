package dev.noclip.backrooms.level8;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** B20: the caravan, the runner and the hunters walk and camp where people can stand. */
class Level8WanderersTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static void standable(long seed, Vec3 feet, String what) {
		// As Level8Wanderers.ground looks: three above down to four below (on a ramp the line runs off the floor).
		int x = (int) Math.floor(feet.x), z = (int) Math.floor(feet.z);
		for (int y = (int) Math.floor(feet.y) + 3; y >= (int) Math.floor(feet.y) - 4; y--) {
			if (Level8ChunkGenerator.blockAt(seed, x, y - 1, z).blocksMotion() && !Level8ChunkGenerator.blockAt(seed, x, y, z).blocksMotion()
					&& !Level8ChunkGenerator.blockAt(seed, x, y + 1, z).blocksMotion()) return;
		}
		throw new AssertionError(what + ": nowhere to stand near " + feet);
	}

	/** Every 4 blocks of the way they are seen on, ends included. */
	private static void along(long seed, Level8Wanderers.Walker w, String what) {
		for (int i = 0; i + 1 < w.way.size(); i++) {
			if (w.turn[i] || w.turn[i + 1]) continue; // out of sight through turn caves
			Vec3 a = w.way.get(i), b = w.way.get(i + 1);
			int n = Math.max(1, (int) (a.distanceTo(b) / 4));
			for (int k = 0; k <= n; k++) standable(seed, a.lerp(b, k / (double) n), what + " leg " + i);
		}
	}

	@Test
	void caravanCallsAtAllThreeSettlements() {
		Level8Wanderers.Walker w = Level8Wanderers.caravan();
		List<String> stops = Arrays.stream(w.stopAt).filter(s -> s != null).toList();
		assertEquals(List.of("nest", "hammotz", "bonfire"), stops);
		assertEquals("nest", w.stopAt[0]);
		assertEquals("bonfire", w.stopAt[w.stopAt.length - 1]);
		for (long seed : new long[] {0, 42}) along(seed, w, "caravan");
	}

	@Test
	void runnerGoesFromHammotzToCampFour() {
		Level8Wanderers.Walker w = Level8Wanderers.runner();
		assertEquals("hammotz", w.stopAt[0]);
		assertEquals("camp4", w.stopAt[w.stopAt.length - 1]);
		assertTrue(w.way.size() > 10, "camp 4 is not far down the avenue");
		along(0, w, "runner");
	}

	@Test
	void huntersCampAboveTheNest() {
		List<Integer> spots = Level8Wanderers.campStops();
		assertTrue(spots.size() >= 5, "only " + spots.size() + " places to camp");
		Vec3 nest = Vec3.atCenterOf(Level8Outpost.NEST.middle());
		for (int i : spots) {
			Vec3 p = Level8Avenue.line().get(i).add(0.5, -2, 0.5);
			assertTrue(p.distanceTo(nest) > 60, "a camp beside the Nest at " + p);
			standable(0, p, "camp");
		}
	}

	@Test
	void theirWordsAreNotOurs() {
		RandomSource random = RandomSource.create(1);
		for (int i = 0; i < 20; i++) {
			String w = Level8Wanderers.words(random);
			assertTrue(w.length() >= 3 && Character.isUpperCase(w.charAt(0)), w);
		}
	}
}
