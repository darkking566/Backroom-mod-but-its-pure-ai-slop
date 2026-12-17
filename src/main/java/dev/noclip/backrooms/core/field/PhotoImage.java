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
	/** Levels whose photos come out black and white (Level 9's fog eats colour, docs/5-樓層/016-Level9-黑暗郊區.md 二.2). */
	private static final java.util.Set<String> MONOCHROME = java.util.concurrent.ConcurrentHashMap.newKeySet();

	public static void monochrome(String levelKey) {
		MONOCHROME.add(levelKey);
	}

	public static boolean monochrome(net.minecraft.world.level.Level level) {
		String key = dev.noclip.backrooms.core.BackroomsDimensions.key(level);
		return key != null && MONOCHROME.contains(key);
	}

	/**
	 * Levels that cannot be photographed (Level 12, docs/5-樓層/019-Level12-矩陣.md 四.6): there, a photo or a tape comes
	 * out white and grainy; looked at anywhere else, it is a grey test card.
	 */
	private static final java.util.Set<String> BLANK = java.util.concurrent.ConcurrentHashMap.newKeySet();

	public static void blank(String levelKey) {
		BLANK.add(levelKey);
	}

	public static boolean blank(net.minecraft.world.level.Level level) {
		String key = dev.noclip.backrooms.core.BackroomsDimensions.key(level);
		return key != null && BLANK.contains(key);
	}

	/** Whether a picture taken in level {@code taken} shows as the test card to someone in {@code here}. */
	public static boolean testCard(String taken, @org.jspecify.annotations.Nullable String here) {
		return BLANK.contains(taken) && !taken.equals(here);
	}

	/** White with a fine grain: what a blank level gives the camera. */
	public static byte[] snow(long seed) {
		java.util.Random random = new java.util.Random(seed);
		byte[] out = new byte[BYTES];
		for (int i = 0; i < out.length; i += 3) {
			int l = 236 + random.nextInt(20) - (random.nextInt(40) == 0 ? 30 : 0);
			out[i] = out[i + 1] = out[i + 2] = (byte) l;
		}
		return out;
	}

	/** Seven bars, without their colour (their greys stepping down), over a strip of black, white and grey. */
	public static byte[] bars() {
		int[] greys = {191, 172, 134, 115, 77, 58, 19};
		byte[] out = new byte[BYTES];
		for (int y = 0; y < HEIGHT; y++) {
			for (int x = 0; x < WIDTH; x++) {
				int l = y < HEIGHT * 2 / 3 ? greys[x * greys.length / WIDTH]
						: y < HEIGHT * 3 / 4 ? greys[greys.length - 1 - x * greys.length / WIDTH]
						: x < WIDTH / 4 ? 16 : x < WIDTH / 2 ? 235 : x < WIDTH * 3 / 4 ? 16 : 60;
				int i = (y * WIDTH + x) * 3;
				out[i] = out[i + 1] = out[i + 2] = (byte) l;
			}
		}
		return out;
	}

	/** The same picture in greys (luma), in place. */
	public static byte[] grey(byte[] image) {
		for (int i = 0; i + 2 < image.length; i += 3) {
			int l = (int) Math.round(0.299 * (image[i] & 255) + 0.587 * (image[i + 1] & 255) + 0.114 * (image[i + 2] & 255));
			image[i] = image[i + 1] = image[i + 2] = (byte) l;
		}
		return image;
	}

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

	/** How much a figure that was not there covers what is seen at {@code u, v} of the frame (0..1). */
	public interface Ghost {
		double cover(double u, double v);
	}

	public static byte[] develop(Source screen, int width, int height, long seed, float exposure, Depth depth) {
		return develop(screen, width, height, seed, exposure, depth, null);
	}

	/**
	 * The middle 3:2 of a {@code width}×{@code height} screen, shrunk and developed, {@code exposure} stops brighter or
	 * darker. The flash is strong in the dark and only a touch where the place is already lit. A {@code ghost}, if any,
	 * comes out as a dark shape the flash does not reach.
	 */
	public static byte[] develop(Source screen, int width, int height, long seed, float exposure, Depth depth, Ghost ghost) {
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
				// After the metering: the camera did not see it, so it does not change the exposure.
				if (ghost != null) {
					double dark = 1 - 0.93 * ghost.cover((x + 0.5) / WIDTH, (y + 0.5) / HEIGHT);
					rgb[i] *= dark;
					rgb[i + 1] *= dark;
					rgb[i + 2] *= dark;
				}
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

	/**
	 * A tall thin figure standing in the frame: its middle at {@code centre} across, from {@code top} to {@code feet}
	 * down (0..1 of the frame), {@code distance} blocks away, so hidden behind whatever is nearer.
	 */
	public static Ghost figure(double centre, double top, double feet, double distance, Depth depth) {
		double tall = feet - top;
		if (!(tall > 0.02)) return null;
		double soft = 1.5 / (tall * HEIGHT); // about a pixel and a half of edge
		return (u, v) -> {
			// In figure heights: y down from the top of the head, x out from the middle.
			double y = (v - top) / tall, x = Math.abs(u - centre) * WIDTH / HEIGHT / tall;
			if (y < -0.05 || y > 1.05 || x > 0.2) return 0;
			double head = 0.06 - Math.hypot(x * 0.06 / 0.042, y - 0.07);
			double half = y < 0.28 ? 0.045 + (y - 0.13) / 0.15 * 0.05 : 0.095 - (y - 0.28) / 0.72 * 0.04;
			double body = Math.min(half - x, Math.min(y - 0.12, 1 - y));
			double cover = Math.max(0, Math.min(1, Math.max(head, body) / soft + 0.5));
			if (cover == 0 || depth.blocks(u, v) < distance - 0.3) return 0;
			// The legs thin out into the dark.
			double legs = Math.max(0, Math.min(1, (y - 0.75) / 0.25));
			return cover * (1 - 0.4 * legs * legs * (3 - 2 * legs));
		};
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
