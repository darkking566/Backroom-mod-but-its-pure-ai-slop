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

	@Test
	void waveBlackoutSortsInwardAndOutwardWithStaggeredDelays() {
		java.util.List<int[]> lamps = java.util.List.of(
				new int[] {5, 70, 0},
				new int[] {30, 70, 0},
				new int[] {15, 70, 0}
		);
		java.util.List<int[]> inward = Level9Watch.orderByWave(lamps, 0, 0, true);
		assertEquals(30, inward.get(0)[0]);
		assertEquals(15, inward.get(1)[0]);
		assertEquals(5, inward.get(2)[0]);
		assertEquals(0, inward.get(0)[3]);
		for (int i = 1; i < inward.size(); i++) {
			int step = inward.get(i)[3] - inward.get(i - 1)[3];
			assertTrue(step >= 4 && step <= 8, "step " + step);
		}
		java.util.List<int[]> outward = Level9Watch.orderByWave(lamps, 0, 0, false);
		assertEquals(5, outward.get(0)[0]);
		assertEquals(15, outward.get(1)[0]);
		assertEquals(30, outward.get(2)[0]);
	}

	@Test
	void bespokeLevel9AudioAssetsPresentAndVanillaSubstitutesRemoved() throws Exception {
		java.nio.file.Path root = java.nio.file.Path.of("src/main/resources/assets/noclip_backrooms/sounds/level9");
		for (String name : new String[] {
				"forest_call_1.ogg", "forest_call_2.ogg",
				"tv_static_1.ogg", "tv_static_2.ogg",
				"sodium_hum.ogg",
				"lamp_snap_off_1.ogg", "lamp_snap_off_2.ogg",
				"suburb_wind_1.ogg", "suburb_wind_2.ogg",
				"house_creak_1.ogg", "house_creak_2.ogg",
				"dawn_party_muffled_1.ogg", "dawn_party_muffled_2.ogg"
		}) {
			assertTrue(java.nio.file.Files.size(root.resolve(name)) > 1000, "Missing or empty " + name);
		}
		String micro = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/dev/noclip/backrooms/level9/Level9Micro.java"));
		assertTrue(!micro.contains("VILLAGER_HURT") && !micro.contains("AMETHYST_BLOCK_RESONATE") && !micro.contains("level5.sconce_hum"),
				"Level9Micro still references replaced audio");
	}
}
