package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.core.Cold;

/**
 * Level 9's weather, free of game objects so unit tests hold it (docs/5-樓層/016-Level9-黑暗郊區.md 二.2): a damp 8°C
 * night that chills you slowly outside, never past a cap on its own (it slows you, it does not kill); water chills
 * faster and further; a roof over your head warms you back, a settlement's fire faster.
 */
public final class Level9Survival {
	/** Cold per second outside, and as far as the air alone takes it (above Cold.SLOW: you are slowed, nothing worse). */
	public static final double NIGHT_CHILL = 0.05, NIGHT_CAP = 60.0;
	/** Standing in water (puddles, the still lakes): faster and further. */
	public static final double WATER_CHILL = 0.8, WATER_CAP = 85.0;
	/** Under a roof, and in a settlement (by its stoves and heaters). */
	public static final double INDOOR_WARMTH = 0.4, CAMP_WARMTH = 1.5;
	/** The flashlight in the fog (二.2: making it brighter does no good): 60% of its reach. */
	public static final double BEAM_SCALE = 0.6;

	public enum Shelter { OUTSIDE, INDOORS, CAMP }

	private Level9Survival() {
	}

	/** One second of cold. */
	public static double nextCold(double cold, Shelter shelter, boolean inWater) {
		if (shelter == Shelter.CAMP) return Math.max(0.0, cold - CAMP_WARMTH);
		if (inWater) return Math.min(WATER_CAP, Math.max(cold, cold + WATER_CHILL));
		if (shelter == Shelter.INDOORS) return Math.max(0.0, cold - INDOOR_WARMTH);
		if (cold > NIGHT_CAP) return Math.max(NIGHT_CAP, cold - INDOOR_WARMTH);
		return Math.min(Math.min(NIGHT_CAP, Cold.MAX), cold + NIGHT_CHILL);
	}

	/** The zone the client's fog and colour follow: 0 street, 1 house lots, 2 the back band, 3 the forest. */
	public static int zone(Level9Layout.Band band) {
		return switch (band) {
			case ROAD, SIDEWALK -> 0;
			case LOTS -> 1;
			case BACK -> 2;
			case FOREST -> 3;
		};
	}
}
