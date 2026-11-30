package dev.noclip.backrooms.level0p1;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Where Zenith Station's reality anchor core lies (core.anchor.AnchorCores): at the very middle of the station, on the
 * ring walkway round the thing that is not quite a star, away from where the spokes come in. People land by an
 * airlock in the shell, some 400 blocks out.
 */
public final class ZenithAnchor {
	/** Halfway across the ring walkway (radius 40 to 46 round the centre, at y 0). */
	private static final int RADIUS = 43;

	private ZenithAnchor() {
	}

	public static BlockPos spot(ServerLevel level, double angle) {
		long seed = ZenithChunkGenerator.planSeed(level.getChunkSource().randomState());
		for (int step = 0; step < 360; step++) {
			double a = angle + Math.toRadians(step);
			int x = (int) Math.round(Math.cos(a) * RADIUS), z = (int) Math.round(Math.sin(a) * RADIUS);
			if (x >= -2 && x < ZenithLayout.SPOKE + 2 || z >= -2 && z < ZenithLayout.SPOKE + 2) continue;
			if (ZenithChunkGenerator.blockAt(seed, x, 0, z).isAir()) continue;
			if (!ZenithChunkGenerator.blockAt(seed, x, 1, z).isAir() || !ZenithChunkGenerator.blockAt(seed, x, 2, z).isAir()) continue;
			return new BlockPos(x, 1, z);
		}
		return null;
	}
}
