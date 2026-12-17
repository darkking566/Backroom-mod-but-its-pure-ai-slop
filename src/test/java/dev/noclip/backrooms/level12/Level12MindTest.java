package dev.noclip.backrooms.level12;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Level 12's sanity, sounds, small events and the haze after it (docs/5-樓層/019-Level12-矩陣.md 二.1-2, 四.4, 四.7), the pure part. */
final class Level12MindTest {
	@Test
	void sanityGoesFasterFurtherOut() {
		assertEquals(0, Level12Plan.drain(0));
		assertEquals(0, Level12Plan.drain(39.9));
		assertEquals(0.1F, Level12Plan.drain(40));
		assertEquals(0.3F, Level12Plan.drain(120));
		assertEquals(0.5F, Level12Plan.drain(300));
	}

	@Test
	void theHumGivesWayToRinging() {
		assertEquals(1, Level12Plan.hum(0));
		assertEquals(0, Level12Plan.hum(60));
		assertEquals(0, Level12Plan.ring(40));
		assertTrue(Level12Plan.ring(200) > Level12Plan.ring(100));
		assertEquals(0.35F, Level12Plan.ring(1000), 1e-6);
	}

	@Test
	void onlyWhatNobodyLooksAtChanges() {
		Vec3 eye = Vec3.ZERO, north = new Vec3(0, 0, -1);
		assertTrue(Level12Plan.seen(eye, north, new Vec3(0, 0, -10)));
		assertFalse(Level12Plan.seen(eye, north, new Vec3(0, 0, 10)), "behind");
		assertFalse(Level12Plan.seen(eye, north, new Vec3(10, 0, 0)), "to the side");
		assertFalse(Level12Plan.seen(eye, north, new Vec3(0, 0, -100)), "lost in the white");
	}

	@Test
	void theHazeEatsLettersNotSpacesAndLiftsAfterThreeMinutes() {
		String said = "we need to go back the way we came, all of us";
		String heard = Level12Haze.garble(said, 7);
		assertEquals(said.length(), heard.length());
		int lost = 0;
		for (int i = 0; i < said.length(); i++) {
			if (said.charAt(i) == ' ') assertEquals(' ', heard.charAt(i));
			else if (heard.charAt(i) == '□') lost++;
			else assertEquals(said.charAt(i), heard.charAt(i));
		}
		assertTrue(lost > 5 && lost < 30, "lost " + lost);
		assertNotEquals(heard, Level12Haze.garble(said, 8));
		assertEquals(4, Level12Haze.garble("你好世界", 1).length());
		assertFalse(Level12Haze.over(0, 3 * 60 * 20 - 1));
		assertTrue(Level12Haze.over(0, 3 * 60 * 20));
	}
}
