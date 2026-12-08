package dev.noclip.backrooms.level7;

/**
 * B05 water fog by depth (docs/5-樓層/014-Level7-深海恐懼症.md, section 二 3, item 2): visibility shrinks band by band,
 * daylight 22-30 blocks, twilight 10-14, midnight 5-8, abyss 3-5 and pure black. Plain numbers so a unit test can
 * hold the bands apart; the client applies them (Level7Client) only without a shader pack.
 */
public final class Level7Visuals {
	/** {y at the top of the band, fog end there, fog end at the band's floor, r, g, b at the top, r, g, b at the floor}. */
	private static final float[][] BANDS = {
			{Level7Layout.SEA_TOP, 30, 22, 0.075F, 0.137F, 0.169F, 0.060F, 0.112F, 0.140F},
			{Level7Layout.DAYLIGHT_MIN_Y - 1, 14, 10, 0.045F, 0.090F, 0.112F, 0.034F, 0.075F, 0.096F},
			{Level7Layout.TWILIGHT_MIN_Y - 1, 8, 5, 0.027F, 0.067F, 0.086F, 0.014F, 0.034F, 0.044F},
			{Level7Layout.MIDNIGHT_MIN_Y - 1, 5, 3, 0.004F, 0.006F, 0.008F, 0.0F, 0.0F, 0.0F}};
	private static final float[] FLOORS = {Level7Layout.DAYLIGHT_MIN_Y, Level7Layout.TWILIGHT_MIN_Y, Level7Layout.MIDNIGHT_MIN_Y,
			Level7Layout.MIN_Y};

	/** Lightmap brightness at the top and floor of each band (vanilla's sky light is gone 15 blocks down). */
	private static final float[][] BRIGHTNESS = {{0.62F, 0.42F}, {0.24F, 0.14F}, {0.04F, -0.02F}, {-0.08F, -0.14F}};

	private Level7Visuals() {
	}

	/** Underwater fog at camera height y: {start, end, r, g, b}. */
	public static float[] waterFog(double y) {
		int band = band(y);
		float[] b = BANDS[band];
		float t = depthInBand(y, band);
		float end = b[1] + (b[2] - b[1]) * t;
		return new float[] {end * 0.18F, end, b[3] + (b[6] - b[3]) * t, b[4] + (b[7] - b[4]) * t, b[5] + (b[8] - b[5]) * t};
	}

	/** Ambient brightness under water at camera height y: about half of night vision in daylight, darker than dark below. */
	public static float brightness(double y) {
		int band = band(y);
		return BRIGHTNESS[band][0] + (BRIGHTNESS[band][1] - BRIGHTNESS[band][0]) * depthInBand(y, band);
	}

	private static int band(double y) {
		return y >= Level7Layout.DAYLIGHT_MIN_Y ? 0 : y >= Level7Layout.TWILIGHT_MIN_Y ? 1 : y >= Level7Layout.MIDNIGHT_MIN_Y ? 2 : 3;
	}

	private static float depthInBand(double y, int band) {
		return (float) Math.clamp((BANDS[band][0] - y) / (BANDS[band][0] - FLOORS[band]), 0.0, 1.0);
	}

	/** Screen shade under a shader pack, by depth: none in daylight, then a step darker per band, deep but readable in the abyss. */
	public static float shaderShade(double y) {
		return shaderShade(y, 0.0F);
	}

	/** Screen shade under a shader pack, lifting cleanly when holding a lit flashlight so beams & emissives stay clear. */
	public static float shaderShade(double y, float flashlightStrength) {
		float[][] shade = {{0.0F, 0.08F}, {0.24F, 0.36F}, {0.48F, 0.60F}, {0.66F, 0.76F}};
		int band = band(y);
		float base = shade[band][0] + (shade[band][1] - shade[band][0]) * depthInBand(y, band);
		float fl = Math.clamp(flashlightStrength, 0.0F, 1.0F);
		return base * (1.0F - 0.55F * fl);
	}

	/** Apparent scale of the Mirror Sea reflection from below so it stays legible across the 48-block drop. */
	public static float mirrorLensScale(double distance) {
		double t = Math.clamp((distance - 10.0) / 30.0, 0.0, 1.0);
		return (float) (1.30 + (2.25 - 1.30) * t);
	}

	/** Lowest Stage 2 descent height under the Mirror Sea before shattering. */
	public static double mirrorReachTargetY(double anchorY, double playerEyeY) {
		return Math.max(playerEyeY + 4.5, Math.min(anchorY - 0.5, playerEyeY + 8.5));
	}
}
