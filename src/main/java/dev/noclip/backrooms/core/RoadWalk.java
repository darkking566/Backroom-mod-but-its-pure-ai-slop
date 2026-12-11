package dev.noclip.backrooms.core;

import org.jspecify.annotations.Nullable;

/**
 * A walk along a long road that only counts when it is followed (Level 9's signpost highways, Level 10's cart tracks):
 * walking along the road raises your best progress on it; falling back more than {@code slack} below your best,
 * straying more than {@code slack} sideways from its line, or jumping ahead faster than anyone can walk (a teleport, a
 * pearl) starts it again from where you are. You reach the far end when your best passes the road's length <em>and</em>
 * you walked at least {@code share} of the road on this walk, so landing halfway along still has a way but cannot skip
 * the road. Pure, so tests can walk it.
 */
public final class RoadWalk {
	/** No one walks faster than this many blocks a second. */
	public static final double FASTEST = 12;

	private RoadWalk() {
	}

	/** One walk along road {@code key}: where it was joined, the best progress so far, and a free counter for the caller. */
	public record Walk(long key, double joined, double best, long tried) {
		public double walked() {
			return best - joined;
		}
	}

	/**
	 * The walk after {@code seconds} at {@code progress} along road {@code key}, {@code side} blocks off its line; a new
	 * walk starts at {@code progress} whenever the old one breaks. Null when not on the road at all.
	 */
	public static @Nullable Walk next(@Nullable Walk walk, long key, double progress, double side, double seconds, double slack) {
		if (side > slack) return null;
		if (walk == null || walk.key() != key || progress < walk.best() - slack || progress - walk.best() > FASTEST * seconds) {
			return new Walk(key, progress, progress, walk != null && walk.key() == key ? walk.tried() : 0);
		}
		return new Walk(key, walk.joined(), Math.max(walk.best(), progress), walk.tried());
	}

	/** Whether a walk has reached the far end (within its last block) of a road of {@code length}. */
	public static boolean arrived(Walk walk, double length, double share) {
		return walk.best() >= length - 1 && walk.walked() >= length * share;
	}
}
