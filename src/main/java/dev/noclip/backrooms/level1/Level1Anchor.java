package dev.noclip.backrooms.level1;

import dev.noclip.backrooms.core.anchor.AnchorFinder;
import net.minecraft.server.level.ServerLevel;

/** Level 1's generator, for finding where its reality anchor core lies (core.anchor.AnchorCores, AnchorFinder): the lower, the deeper. */
public final class Level1Anchor {
	public static final int MIN_Y = 1, MAX_Y = 60, FLOOR_Y = Level1ChunkGenerator.FLOOR_Y;

	private Level1Anchor() {
	}

	public static AnchorFinder.Shape shape(ServerLevel level) {
		long seed = Level1ChunkGenerator.planSeed(level.getChunkSource().randomState());
		return (x, y, z) -> AnchorFinder.cell(Level1ChunkGenerator.blockAt(seed, x, y, z));
	}
}
