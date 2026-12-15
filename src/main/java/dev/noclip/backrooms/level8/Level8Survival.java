package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.Cold;
import net.minecraft.core.Direction;

/**
 * B08 rules (docs/5-樓層/015-Level8-洞穴系統.md 四.4), free of game objects so unit tests hold them: the caves'
 * 10..15°C chill that builds slowly toward a cap (it makes sleep deadly but neither slows nor kills on its own),
 * water that chills you to death, heat that warms you, bad air, and what sleeping does. Level8Events applies them.
 * All rates are first guesses, tunable once B09 has walked the Ninth Avenue.
 */
public final class Level8Survival {
	/** Cold per second in dry cave air, and how far it goes: ordinary caves, then the cold pools at the bottom. */
	public static final double CAVE_CHILL = 0.1, POOL_BAND_CHILL = 0.25;
	public static final double CAVE_CAP = 45.0, POOL_BAND_CAP = 70.0;
	/** Dry air eases cold above its cap back down to it (after a swim, or arriving cold from Level 7's abyss). */
	public static final double DRYING = 0.5;
	/** Cold per second in water (any water, the caves' still water too), and warmth by a fire or in a hot cave. */
	public static final double WATER_CHILL = 1.5, FIRE_WARMTH = 5.0, HOT_WARMTH = 3.0;
	/** Above this cold, lying down means not waking up (Wikidot: the hypothermic often die in their sleep). */
	public static final double SLEEP_DEADLY = 40.0;
	/** Carbon dioxide: air taken each tick, after vanilla gave back its 4 for breathing (net 1 a tick: 300 lasts 15 s). */
	public static final int CO2_AIR_LOSS = 5;
	/** Hydrogen sulphide: seconds in a row before it starts to hurt (Wikidot's "not over an hour", pressed down). */
	public static final int H2S_SAFE_SECONDS = 180;
	/** Hot caves: extra food exhaustion per second, the thirst of 43°C (the mod has no thirst of its own). */
	public static final float HOT_EXHAUSTION = 0.15F;
	/** Sleeping outside a camp: chance of waking to spiders, and of waking in another lost cave. */
	public static final double SPIDER_CHANCE = 0.25, MOVED_CHANCE = 0.15;

	private Level8Survival() {
	}

	/** Hammotz's caving suit (B13): the cave's chill and its cap are this much of what they are without it. */
	public static final double SUIT = 0.4;
	/** Portable pocket heater warmth per second in dry air, and water chill factor while lit. */
	public static final double HEATER_WARMTH = 2.0, HEATER_WATER = 0.7;

	/** One second of cold. */
	public static double nextCold(double cold, boolean inWater, boolean poolBand, boolean nearFire, Level8Caves.Air air) {
		return nextCold(cold, inWater, poolBand, nearFire, air, false, false);
	}

	/** One second of cold, wearing the caving suit or not (it keeps water out too: half the chill). */
	public static double nextCold(double cold, boolean inWater, boolean poolBand, boolean nearFire, Level8Caves.Air air, boolean suit) {
		return nextCold(cold, inWater, poolBand, nearFire, air, suit, false);
	}

	/** One second of cold, factoring in caving suit and active pocket heater. */
	public static double nextCold(double cold, boolean inWater, boolean poolBand, boolean nearFire, Level8Caves.Air air, boolean suit, boolean heater) {
		if (nearFire) return Math.max(0.0, cold - FIRE_WARMTH);
		// The cold pools at the bottom (寒潭) chill twice as fast as water higher up.
		if (inWater) return Math.min(Cold.MAX, cold + WATER_CHILL * (poolBand ? 2 : 1) * (suit ? 0.5 : 1) * (heater ? HEATER_WATER : 1));
		if (air == Level8Caves.Air.HOT) return Math.max(0.0, cold - HOT_WARMTH);
		if (heater) return Math.max(0.0, cold - HEATER_WARMTH);
		double cap = (poolBand ? POOL_BAND_CAP : CAVE_CAP) * (suit ? SUIT : 1);
		if (cold > cap) return Math.max(cap, cold - DRYING); // the air alone never takes you past its cap
		return Math.min(cap, cold + (poolBand ? POOL_BAND_CHILL : CAVE_CHILL) * (suit ? SUIT : 1));
	}

	/** One tick of breath in a carbon dioxide cave. */
	public static int co2Air(int air) {
		return Math.max(0, air - CO2_AIR_LOSS);
	}

	/** One second of the hydrogen sulphide count: up while inside, back to zero once out. */
	public static int nextH2s(int seconds, boolean inside) {
		return inside ? seconds + 1 : 0;
	}

	public static boolean h2sHurts(int seconds) {
		return seconds > H2S_SAFE_SECONDS;
	}

	public enum Sleep {
		OK, NOT_DOWN, TOO_COLD
	}

	/**
	 * Whether lying down works here: beds only where the floor is down (四.3), and too cold means you won't wake.
	 * shortcut: no bed in Level 8 sleeps yet (beds are "never" in every level); the camp beds of B12 call this.
	 */
	public static Sleep sleep(Direction gravity, double cold) {
		if (gravity != Direction.DOWN) return Sleep.NOT_DOWN;
		return cold >= SLEEP_DEADLY ? Sleep.TOO_COLD : Sleep.OK;
	}

	public enum Waking {
		CALM, SPIDERS, MOVED
	}

	/** What waking up is like for a roll in 0..1 (Wikidot: don't fall asleep); camps are safe. */
	public static Waking waking(double roll, boolean inCamp) {
		if (inCamp) return Waking.CALM;
		if (roll < SPIDER_CHANCE) return Waking.SPIDERS;
		return roll < SPIDER_CHANCE + MOVED_CHANCE ? Waking.MOVED : Waking.CALM;
	}
}
