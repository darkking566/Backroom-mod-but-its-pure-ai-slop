package dev.noclip.backrooms.level10;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The family's barn (docs/5-樓層/017-Level10-豐裕麥田.md 四.7): the dog's tracks lead out of its door toward the
 * nearest lake (原創, after the story's last line: the child ran with the dog to the lake). Pure, cached per barn.
 */
final class Level10Story {
	/** How far the tracks run. */
	static final int TRAIL = 44;

	private record Key(long seed, int ox, int oz) {
	}

	private static final Map<Key, double[]> TRAILS = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Key, double[]> eldest) {
			return size() > 64;
		}
	});

	private Level10Story() {
	}

	/**
	 * The trail: start x, z (just outside the doorway), unit direction dx, dz, and a phase for its wander. It sets off
	 * straight out of the door, then bends toward the lake: the direction is the door's, turned up to 60 degrees toward
	 * the most lake-like place in reach.
	 */
	static double[] trail(long seed, Level10Buildings.Building b) {
		return TRAILS.computeIfAbsent(new Key(seed, b.ox(), b.oz()), k -> plan(seed, b));
	}

	private static double[] plan(long seed, Level10Buildings.Building b) {
		int[] door = b.world(6, -1);
		double ox = b.facing().getStepX(), oz = b.facing().getStepZ();
		double outAngle = Math.atan2(oz, ox), best = -1, bestAngle = outAngle;
		for (int k = -4; k <= 4; k++) {
			double a = outAngle + k * Math.PI / 12;
			double lake = 0;
			for (int r = 20; r <= 120; r += 20) {
				lake = Math.max(lake, Level10Layout.lakeness(seed, door[0] + (int) (Math.cos(a) * r), door[1] + (int) (Math.sin(a) * r), 99));
			}
			if (lake > best) {
				best = lake;
				bestAngle = a;
			}
		}
		return new double[] {door[0] + 0.5, door[1] + 0.5, Math.cos(bestAngle), Math.sin(bestAngle),
				dev.noclip.backrooms.core.PlanNoise.unit(seed, b.ox(), b.oz(), 611) * Math.PI * 2};
	}
}
