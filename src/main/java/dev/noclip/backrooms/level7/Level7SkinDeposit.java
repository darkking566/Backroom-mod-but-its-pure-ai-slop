package dev.noclip.backrooms.level7;

/** B05 rules for the bone dust settling on skin (Level7Events applies them once a second). */
public final class Level7SkinDeposit {
	public static final int MAX = 100;
	/** Above this the bone dust starts to wear on the mind. */
	public static final int SANITY_THRESHOLD = 40;

	private Level7SkinDeposit() {
	}

	/** One second of fog: +1 out on the surface (about 100 s to full), -3 indoors, -8 in the water. */
	static int next(int deposit, boolean inWater, boolean outdoorsAboveSea) {
		if (inWater) return Math.max(0, deposit - 8);
		if (outdoorsAboveSea) return Math.min(MAX, deposit + 1);
		return Math.max(0, deposit - 3);
	}

	/** Sanity per second: none below the threshold, up to 0.25 at a full coat (about 7 minutes to drain 100). */
	static float sanityDrain(int deposit) {
		if (deposit <= SANITY_THRESHOLD) return 0.0F;
		return 0.25F * (deposit - SANITY_THRESHOLD) / (MAX - SANITY_THRESHOLD);
	}
}
