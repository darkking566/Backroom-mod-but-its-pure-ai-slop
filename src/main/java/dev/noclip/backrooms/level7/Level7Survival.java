package dev.noclip.backrooms.level7;

/**
 * B06 rules (docs/5-樓層/014-Level7-深海恐懼症.md, section 四 1), kept free of game objects so unit tests hold them:
 * hypothermia that builds faster the deeper you are and warms off out of the water, the ultra-pure water's buoyancy,
 * the surface air that lets you hold your breath about 20 times longer, and pressure that hurts in the abyss but
 * never kills. Level7Events and Level7Client apply them.
 */
public final class Level7Survival {
	public static final int MAX_COLD = 100;
	/** Cold above which you move slowly, frost creeps over the view, and the body starts to hurt. */
	public static final int SLOW_COLD = 50, FROST_COLD = 75, HURT_COLD = 90;
	/** Breath: vanilla takes 1 air a tick; after surface air, 1 in {@value} ticks (300 air lasts 5 minutes). */
	public static final int BREATH_STRETCH = 20;
	/** Abyss pressure: half a heart every this many ticks, never below {@value #PRESSURE_FLOOR} health. */
	public static final int PRESSURE_INTERVAL = 200;
	public static final float PRESSURE_FLOOR = 4.0F;
	/** Ultra-pure water: swimming a quarter faster (added to the water movement efficiency attribute). */
	public static final double SWIM_BONUS = 0.33;
	/** Upward push per tick while not diving, and the rising speed it settles at. */
	public static final double LIFT = 0.012, MAX_RISE = 0.07;

	private Level7Survival() {
	}

	/** Cold gained per second in the water at this band; the sea is 4 degrees, colder further down. */
	public static double coldRate(Level7Layout.Band band) {
		return switch (band) {
			case SKY, DAYLIGHT -> 0.6;
			case TWILIGHT -> 1.2;
			case MIDNIGHT -> 2.0;
			case ABYSS -> 2.5;
		};
	}

	/** One second: colder in the water, no change on a boat, warming out of it (faster indoors). */
	public static double nextCold(double cold, boolean inWater, Level7Layout.Band band, boolean inVehicle, boolean indoors) {
		if (inVehicle) return Math.max(0.0, cold - 1.0);
		if (inWater) return Math.min(MAX_COLD, cold + coldRate(band));
		return Math.max(0.0, cold - (indoors ? 6.0 : 3.0));
	}

	/** Ticks of frost to show (vanilla's powder-snow overlay), kept short of the vanilla freeze so it never kills. */
	public static int frostTicks(double cold, int ticksToFreeze) {
		if (cold < FROST_COLD) return 0;
		double t = (cold - FROST_COLD) / (MAX_COLD - FROST_COLD);
		return (int) Math.min(ticksToFreeze - 1, ticksToFreeze * (0.35 + 0.65 * t));
	}

	/** Whether this tick's vanilla air loss is given back (all but one tick in {@link #BREATH_STRETCH}). */
	public static boolean refundAir(long gameTime, boolean breathedSurfaceAir) {
		return breathedSurfaceAir && gameTime % BREATH_STRETCH != 0;
	}

	/** New vertical speed in the water: float up unless diving (sneaking, or swimming nose-down). */
	public static double buoyancy(double vy, boolean diving) {
		if (diving) return vy;
		return Math.min(MAX_RISE, vy + LIFT);
	}

	/** Pressure step for the band: 0 none, 1 slow and shaking (twilight), 2 plus ringing ears (midnight), 3 plus hurt. */
	public static int pressure(Level7Layout.Band band) {
		return switch (band) {
			case SKY, DAYLIGHT -> 0;
			case TWILIGHT -> 1;
			case MIDNIGHT -> 2;
			case ABYSS -> 3;
		};
	}

	public static boolean pressureHurts(int pressure, long gameTime, float health) {
		return pressure >= 3 && gameTime % PRESSURE_INTERVAL == 0 && health > PRESSURE_FLOOR;
	}
}
