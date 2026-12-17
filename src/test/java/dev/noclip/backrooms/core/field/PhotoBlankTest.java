package dev.noclip.backrooms.core.field;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** A level nothing can be photographed in (Level 12): white inside, a test card everywhere else. */
final class PhotoBlankTest {
	@Test
	void whiteInsideTestCardOutside() {
		PhotoImage.blank("blank_test");
		assertTrue(PhotoImage.testCard("blank_test", "1"));
		assertTrue(PhotoImage.testCard("blank_test", null));
		assertFalse(PhotoImage.testCard("blank_test", "blank_test"), "seen where it was taken: as it came out");
		assertFalse(PhotoImage.testCard("1", "blank_test"), "other levels' photos are themselves");

		byte[] snow = PhotoImage.snow(3);
		assertEquals(PhotoImage.BYTES, snow.length);
		long sum = 0;
		for (byte b : snow) sum += b & 255;
		assertTrue(sum / snow.length > 220, "near white");
		assertTrue(java.util.stream.IntStream.range(0, 300).map(i -> snow[i * 3] & 255).distinct().count() > 5, "grainy, not flat");

		byte[] bars = PhotoImage.bars();
		assertEquals(PhotoImage.BYTES, bars.length);
		for (int i = 0; i < bars.length; i += 3) assertTrue(bars[i] == bars[i + 1] && bars[i + 1] == bars[i + 2], "grey");
		int left = bars[0] & 255, right = bars[(PhotoImage.WIDTH - 1) * 3] & 255;
		assertTrue(left > right + 100, "the bars step down left to right");
	}
}
