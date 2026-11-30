package dev.noclip.backrooms.level2;

import dev.noclip.backrooms.core.anchor.AnchorFinder;
import net.minecraft.server.level.ServerLevel;

/** Level 2's generator, for finding where its reality anchor core lies (core.anchor.AnchorCores, AnchorFinder): pits and crawlways first. */
public final class Level2Anchor {
	public static final int MIN_Y = 1, MAX_Y = Level2ChunkGenerator.HEIGHT - 2, FLOOR_Y = Level2ChunkGenerator.FLOOR_Y;

	private Level2Anchor() {
	}

	public static AnchorFinder.Shape shape(ServerLevel level) {
		long seed = Level2ChunkGenerator.planSeed(level.getChunkSource().randomState());
		return (x, y, z) -> AnchorFinder.cell(Level2ChunkGenerator.blockAt(seed, x, y, z));
	}
}
