package dev.noclip.backrooms.core.field;

/**
 * The picture on a photo: a small fixed-size RGB888 bitmap (so its size on the wire and on disk is known), with the
 * look of a cheap 35 mm camera with its flash baked in: what is near is lit and what is far falls away, olive shadows,
 * milky highlights, fine grain, dim corners.
 */
public final class PhotoImage {
	public static final int WIDTH = 324, HEIGHT = 216;
	/** Three bytes a pixel; over a plain packet's limit, so the payloads carrying it are registered as large. */
	public static final int BYTES = WIDTH * HEIGHT * 3;
	/** Photos taken before 2026-12: 144 x 108, RGB565. */
	static final int OLD_BYTES = 144 * 108 * 2;

	public static final float MAX_ZOOM = 4, MAX_EXPOSURE = 2;

	private PhotoImage() {
	}

	/** A viewfinder zoom a client claims, kept to what the camera can do. */
	public static float clampZoom(float zoom) {
		return zoom >= 1 ? Math.min(zoom, MAX_ZOOM) : 1; // the comparison also turns NaN away
	}

	/** The cosine a thing's direction must beat to be in a frame {@code degrees} wide each side of the middle at ×1. */
	public static double minDot(double degrees, float zoom) {
		return Math.cos(Math.atan(Math.tan(Math.toRadians(degrees)) / zoom));
	}

	/** Reads a pixel of the screen as 0xRRGGBB (alpha ignored). */
	public interface Source {
		int rgb(int x, int y);
	}

	/** How far, in blocks, what is seen at {@code u, v} of the frame is (0..1, from the top left). */
	public interface Depth {
		double blocks(double u, double v);
	}

	/**
	 * The middle 3:2 of a {@code width}×{@code height} screen, shrunk and developed, {@code exposure} stops brighter or
	 * darker. The flash is strong in the dark and only a touch where the place is already lit.
	 */
	public static byte[] develop(Source screen, int width, int height, long seed, float exposure, Depth depth) {
		double gain = Math.pow(2, exposure);
		int cropW = Math.min(width, height * 3 / 2), cropH = Math.min(height, width * 2 / 3);
		int left = (width - cropW) / 2, top = (height - cropH) / 2;
		// Each pixel is the average of a few points under it: soft rather than speckled.
		double[] rgb = new double[WIDTH * HEIGHT * 3];
		double mean = 0;
		for (int y = 0; y < HEIGHT; y++) {
			for (int x = 0; x < WIDTH; x++) {
				int i = (y * WIDTH + x) * 3;
				for (int sy = 0; sy < 3; sy++) {
					for (int sx = 0; sx < 3; sx++) {
						int p = screen.rgb(left + Math.min(cropW - 1, (x * 3 + sx) * cropW / (WIDTH * 3)),
								top + Math.min(cropH - 1, (y * 3 + sy) * cropH / (HEIGHT * 3)));
						rgb[i] += (p >> 16 & 255) / 2295.0; // 9 samples of 255
						rgb[i + 1] += (p >> 8 & 255) / 2295.0;
						rgb[i + 2] += (p & 255) / 2295.0;
					}
				}
				mean += (0.3 * rgb[i] + 0.6 * rgb[i + 1] + 0.1 * rgb[i + 2]) / (WIDTH * HEIGHT);
			}
		}
		double strength = Math.max(0.2, Math.min(1, (0.7 - mean) / 0.35));
		java.util.Random grain = new java.util.Random(seed);
		byte[] out = new byte[BYTES];
		for (int y = 0; y < HEIGHT; y++) {
			for (int x = 0; x < WIDTH; x++) {
				int i = (y * WIDTH + x) * 3;
				double u = (x + 0.5) / WIDTH, v = (y + 0.5) / HEIGHT;
				double edge = 2 * ((u - 0.5) * (u - 0.5) + (v - 0.5) * (v - 0.5)); // 0 in the middle, 1 in the corners
				double d = depth.blocks(u, v) / 7;
				double flash = strength * 1.5 / (1 + d * d * d * d) * (1 - 0.5 * edge);
				double light = gain * (1 - 0.75 * strength + flash) * (1 - 0.4 * edge * edge);
				double r = shoulder(rgb[i] * light), g = shoulder(rgb[i + 1] * light), b = shoulder(rgb[i + 2] * light);
				// Grain shows in the shadows and middles, hardly in the highlights.
				double noise = (grain.nextDouble() - 0.5) * 20 * (1 - 0.7 * (r + g + b) / 3);
				// Olive shadows, faintly warm whites.
				put(out, x, y, tone(r, 18, 255, noise), tone(g, 20, 250, noise), tone(b, 8, 240, noise));
			}
		}
		return out;
	}

	/** Bright things roll off into white rather than clipping flat. */
	private static double shoulder(double v) {
		return v < 0.7 ? v : 0.7 + 0.3 * (1 - Math.exp((0.7 - v) / 0.3));
	}

	private static int tone(double v, int black, int white, double noise) {
		return (int) Math.max(0, Math.min(255, black + v * (white - black) + noise));
	}

	private static void put(byte[] image, int x, int y, int r, int g, int b) {
		int i = (y * WIDTH + x) * 3;
		image[i] = (byte) r;
		image[i + 1] = (byte) g;
		image[i + 2] = (byte) b;
	}

	/** An old picture in today's format: each of its pixels doubled, with a dark strip left and right (it was 4:3). */
	static byte[] upgrade(byte[] old) {
		byte[] out = new byte[BYTES];
		int margin = (WIDTH - 288) / 2;
		for (int y = 0; y < HEIGHT; y++) {
			for (int x = 0; x < 288; x++) {
				int i = (y / 2 * 144 + x / 2) * 2;
				int packed = (old[i] & 255) << 8 | old[i + 1] & 255;
				int r = packed >> 11, g = packed >> 5 & 63, b = packed & 31;
				put(out, margin + x, y, r << 3 | r >> 2, g << 2 | g >> 4, b << 3 | b >> 2);
			}
		}
		return out;
	}

	/** Pixel {@code x, y} of a developed picture, as 0xAARRGGBB. */
	public static int argb(byte[] image, int x, int y) {
		int i = (y * WIDTH + x) * 3;
		return 0xFF000000 | (image[i] & 255) << 16 | (image[i + 1] & 255) << 8 | image[i + 2] & 255;
	}
}
