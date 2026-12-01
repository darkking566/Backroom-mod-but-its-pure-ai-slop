package dev.noclip.backrooms.core.people;

/** What a camp has put by, in portions. Only numbers: nothing here is a real item. */
public final class Stock {
	public enum Good {
		WATER, FOOD, MEDICINE
	}

	public static final int FULL = 6;
	/** Below this someone goes out for more. */
	public static final int LOW = 3;

	private final int[] count = new int[Good.values().length];

	public Stock(int water, int food, int medicine) {
		set(Good.WATER, water);
		set(Good.FOOD, food);
		set(Good.MEDICINE, medicine);
	}

	public int count(Good good) {
		return count[good.ordinal()];
	}

	public void set(Good good, int portions) {
		count[good.ordinal()] = Math.max(0, Math.min(FULL, portions));
	}

	public void add(Good good, int portions) {
		set(good, count(good) + portions);
	}

	/** One portion, if there is one. */
	public boolean take(Good good) {
		if (count(good) == 0) return false;
		count[good.ordinal()]--;
		return true;
	}

	/**
	 * What to go looking for: water or food, whichever is lower and below LOW; failing that, medicine if someone is hurt and
	 * there is none; null if nothing.
	 */
	public Good lacking(boolean someoneHurt) {
		Good worst = count(Good.WATER) <= count(Good.FOOD) ? Good.WATER : Good.FOOD;
		if (count(worst) < LOW) return worst;
		return someoneHurt && count(Good.MEDICINE) == 0 ? Good.MEDICINE : null;
	}
}
