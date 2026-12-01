package dev.noclip.backrooms.core.people;

/** How thirsty, hungry and tired someone is, each 0 (fine) to 100. */
public final class Needs {
	public enum Want {
		NONE, DRINK, EAT, SLEEP
	}

	/** Above this a need is seen to before any work. */
	public static final float URGENT = 70;
	/** Ticks from fine to 100: eight, twelve and sixteen minutes. */
	private static final int THIRST_TICKS = 9600, HUNGER_TICKS = 14400, TIRED_TICKS = 19200;
	/** Ticks of sleep that undo a whole day. */
	private static final int SLEEP_TICKS = 600;

	public float thirst, hunger, tired;

	public Needs(float thirst, float hunger, float tired) {
		this.thirst = thirst;
		this.hunger = hunger;
		this.tired = tired;
	}

	public void tick() {
		thirst = Math.min(100, thirst + 100F / THIRST_TICKS);
		hunger = Math.min(100, hunger + 100F / HUNGER_TICKS);
		tired = Math.min(100, tired + 100F / TIRED_TICKS);
	}

	/** One tick asleep; true once rested. Call instead of letting them tire. */
	public boolean sleepTick() {
		tired = Math.max(0, tired - 100F / SLEEP_TICKS - 100F / TIRED_TICKS);
		return tired <= 0;
	}

	public void satisfy(Want want) {
		if (want == Want.DRINK) thirst = 0;
		if (want == Want.EAT) hunger = 0;
		if (want == Want.SLEEP) tired = 0;
	}

	/** The most pressing need past URGENT, or NONE. */
	public Want urgent() {
		float worst = Math.max(thirst, Math.max(hunger, tired));
		if (worst < URGENT) return Want.NONE;
		return worst == thirst ? Want.DRINK : worst == hunger ? Want.EAT : Want.SLEEP;
	}
}
