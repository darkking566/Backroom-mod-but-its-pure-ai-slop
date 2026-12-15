package dev.noclip.backrooms.level11;

import dev.noclip.backrooms.level11.Level11Layout.Building;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Level 11's fixed places, each pinned to a cell (主檔第四節 6, 附件〈場景對照〉第四節): the bases, the exit streets, the
 * standard copy of each scene. A site decides its cell's buildings and paints its ground and its own blocks
 * ({@link #paint}). Pure: positions are functions of the seed.
 */
public final class Level11Sites {
	private Level11Sites() {
	}

	/** A special cell. */
	public interface Site {
		String id();

		List<Building> buildings(long seed, int i, int j, int x0, int z0, int x1, int z1);

		/** Writes what is not a building: ground, props, landmarks (clipped by the sink). */
		void paint(long seed, Level11Layout.Cell cell, L11.Sink sink);
	}

	public static @Nullable Site at(long seed, int i, int j) {
		return Level11Places.at(seed, i, j);
	}
}
