package dev.noclip.backrooms.core.story;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** One flashlight and one walkie-talkie for every three players, never one each (the user, 2026-11-30). */
final class StartKitTest {
	@Test
	void oneKitForEveryThreePlayers() {
		assertEquals(1, StartKit.kits(0));
		assertEquals(1, StartKit.kits(1));
		assertEquals(1, StartKit.kits(3));
		assertEquals(2, StartKit.kits(4));
		assertEquals(2, StartKit.kits(6));
		assertEquals(3, StartKit.kits(7));
	}
}
