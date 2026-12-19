package dev.noclip.backrooms.monsters.phyllodoce;

/**
 * Pure Java state-reaction rules for Greenhouse Phyllodoce (zero Minecraft imports so unit tests
 * never trigger entity class initialization / registry bootstrap).
 */
public final class PhyllodoceLogic {
	public static final int WARNING_TICKS = 60; // 3 seconds still warning
	public static final int INTIMIDATE_TICKS = 100; // 5 seconds display
	public static final float SCALE_NORMAL = 1.0F;
	public static final float SCALE_INTIMIDATE = 1.6F;
	public static final float SCALE_HUNT = 3.8F;
	public static final float SEVERE_DAMAGE_THRESHOLD = 3.0F;

	public enum State {
		HIDE_FORAGE(0),
		INTIMIDATE(1),
		STILL_WARNING(2),
		HUNT(3);

		public final int id;

		State(int id) {
			this.id = id;
		}

		public static State byId(int id) {
			for (State s : values()) {
				if (s.id == id) return s;
			}
			return HIDE_FORAGE;
		}
	}

	private PhyllodoceLogic() {
	}

	public static State nextStateOnDamage(State current, boolean intentionalPlayerHit, float amount) {
		if (!intentionalPlayerHit) return current;
		if (current == State.HUNT || current == State.STILL_WARNING) return current;
		return amount >= SEVERE_DAMAGE_THRESHOLD ? State.STILL_WARNING : State.INTIMIDATE;
	}
}
