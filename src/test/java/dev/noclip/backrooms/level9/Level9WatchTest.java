package dev.noclip.backrooms.level9;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The watch's attention (四.2): what each behaviour costs, the stages, the cap. */
class Level9WatchTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void quietWalkingLowersItNoiseRaisesIt() {
		assertEquals(Level9Watch.QUIET, Level9Watch.perSecond(false, 0, false, true), 1e-9);
		assertEquals(Level9Watch.RUN, Level9Watch.perSecond(true, 0, false, false), 1e-9);
		// running and jumping twice with a torch lit: everything adds, and quiet does not cancel noise
		assertEquals(Level9Watch.RUN + 2 * Level9Watch.JUMP + Level9Watch.ELECTRONICS, Level9Watch.perSecond(true, 2, true, true), 1e-9);
		assertEquals(0, Level9Watch.perSecond(false, 0, false, false), 1e-9);
	}

	@Test
	void stagesInOrder() {
		assertEquals(0, Level9Watch.stage(39.9));
		assertEquals(1, Level9Watch.stage(40));
		assertEquals(2, Level9Watch.stage(60));
		assertEquals(3, Level9Watch.stage(80));
		assertEquals(4, Level9Watch.stage(100));
		for (int s = 1; s <= 4; s++) assertEquals(s, Level9Watch.stage(Level9Watch.threshold(s)));
	}

	@Test
	void capped() {
		assertEquals(0, Level9Watch.clamp(-5));
		assertEquals(Level9Watch.MAX, Level9Watch.clamp(250));
	}

	/** Sprinting through the streets fills it in minutes, not seconds; walking it off takes about as long. */
	@Test
	void pace() {
		double v = 0;
		int seconds = 0;
		while (Level9Watch.stage(v) < 4) {
			v = Level9Watch.clamp(v + Level9Watch.perSecond(true, 1, false, false));
			seconds++;
		}
		assertTrue(seconds >= 120 && seconds <= 600, "sprint-jumping fills the watch in " + seconds + " s");
		int calm = 0;
		while (v > 0) {
			v = Level9Watch.clamp(v + Level9Watch.perSecond(false, 0, false, true));
			calm++;
		}
		assertTrue(calm >= 60 && calm <= 400, "walking quietly empties it in " + calm + " s");
	}

	@Test
	void aboutAThirdOfThePostsCarryANotice() {
		long seed = 99;
		int posts = 0, notices = 0;
		for (int x = -800; x < 800; x++) {
			for (int z = -800; z < 800; z += 1) {
				var c = Level9ChunkGenerator.column(seed, x, z, false);
				if (!Level9Streets.lampAt(c)) continue;
				posts++;
				if (Level9Exits.notice(seed, c) != null) notices++;
			}
		}
		assertTrue(posts > 50, "posts " + posts);
		double share = notices / (double) posts;
		assertTrue(share > 0.2 && share < 0.5, "share " + share);
	}
}
