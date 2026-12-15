package dev.noclip.backrooms.level11;

import org.jspecify.annotations.Nullable;

/** Where each site sits, and where each way in arrives (filled in by the base, exit-street and scene batches). */
final class Level11Places {
	private Level11Places() {
	}

	static Level11Sites.@Nullable Site at(long seed, int i, int j) {
		return null;
	}

	/** {x, z, yaw} for a player arriving from this level, or null for the default. */
	static int @Nullable [] landing(long seed, @Nullable String from) {
		return null;
	}
}
