package dev.noclip.backrooms.core.field;

import java.util.Random;

/** What a worn VHS tape does to a picture on playback. Pure pixels, so it needs no shader and no shader pack can drop it. */
public final class TapeEffect {
	private TapeEffect() {
	}

	/**
	 * Soft luma, colour smeared to the right, jittering lines, a trace of the frame before, grain, scanlines, a rolling
	 * tracking bar and the torn head-switching strip along the bottom.
	 *
	 * @param pixels   {@code w * h} ARGB pixels of this frame
	 * @param previous the frame before, or null
	 * @param frame    which frame this is (the same frame always degrades the same way)
	 */
	public static int[] apply(int[] pixels, int[] previous, int w, int h, int frame) {
		Random random = new Random(frame * 341873128712L);
		int[] out = new int[w * h];
		int bar = h - 1 - Math.floorMod(frame * 3, h * 3);
		for (int y = 0; y < h; y++) {
			boolean torn = y >= h - h / 40;
			boolean tracking = Math.abs(y - bar) < h / 30;
			int jitter = random.nextInt(24) == 0 ? random.nextInt(3) - 1 : 0;
			if (torn) jitter = 6 + random.nextInt(10);
			else if (tracking) jitter += random.nextInt(5) - 2;
			for (int x = 0; x < w; x++) {
				int sx = x + jitter;
				float light = (luma(at(pixels, w, sx - 1, y)) + 2 * luma(at(pixels, w, sx, y)) + luma(at(pixels, w, sx + 1, y))) / 4;
				float blue = 0, red = 0;
				for (int k = 2; k <= 10; k += 2) {
					int c = at(pixels, w, sx - k, y);
					float l = luma(c);
					blue += (c & 255) - l;
					red += (c >> 16 & 255) - l;
				}
				// Colour washed out and warm, blacks lifted.
				float r = light + red / 5 * 0.9F + 2, g = light - (red * 0.35F + blue * 0.12F) / 5, b = light + blue / 5 * 0.75F - 3;
				float noise = (random.nextFloat() - 0.5F) * (tracking || torn ? 70 : 16);
				if (tracking && random.nextInt(40) == 0) noise += 120;
				float line = (y & 1) == 0 ? 1.0F : 0.93F;
				r = (12 + r * 0.94F) * line + noise;
				g = (12 + g * 0.94F) * line + noise;
				b = (13 + b * 0.94F) * line + noise;
				if (previous != null) {
					int p = previous[y * w + x];
					r = r * 0.78F + (p >> 16 & 255) * 0.22F;
					g = g * 0.78F + (p >> 8 & 255) * 0.22F;
					b = b * 0.78F + (p & 255) * 0.22F;
				}
				out[y * w + x] = 0xFF000000 | clamp(r) << 16 | clamp(g) << 8 | clamp(b);
			}
		}
		return out;
	}

	private static int at(int[] pixels, int w, int x, int y) {
		return pixels[y * w + Math.max(0, Math.min(w - 1, x))];
	}

	private static float luma(int c) {
		return 0.299F * (c >> 16 & 255) + 0.587F * (c >> 8 & 255) + 0.114F * (c & 255);
	}

	private static int clamp(float v) {
		return v < 0 ? 0 : v > 255 ? 255 : (int) v;
	}
}
