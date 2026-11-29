package dev.noclip.backrooms.core.field;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class TapeEffectTest {
	@Test
	void smearsColourToTheRightAndRepeatsTheSameWay() {
		int w = 64, h = 48;
		// A red patch on grey.
		int[] pixels = new int[w * h];
		Arrays.fill(pixels, 0xFF606060);
		for (int y = 0; y < h; y++) Arrays.fill(pixels, y * w + 20, y * w + 32, 0xFFC02020);
		int[] out = TapeEffect.apply(pixels, null, w, h, 1);
		assertArrayEquals(out, TapeEffect.apply(pixels, null, w, h, 1));
		int left = 0, right = 0;
		for (int y = 0; y < h / 2; y++) {
			left += redness(out[y * w + 14]);
			right += redness(out[y * w + 37]);
		}
		assertTrue(right > left + 100, "colour should trail right: " + left + " / " + right);
	}

	private static int redness(int c) {
		return (c >> 16 & 255) - (c & 255);
	}
}
