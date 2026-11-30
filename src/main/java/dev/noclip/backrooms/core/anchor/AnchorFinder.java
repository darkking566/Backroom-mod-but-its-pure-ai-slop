package dev.noclip.backrooms.core.anchor;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Finding where a reality anchor core can lie (AnchorCores), from a level's generator alone: pure, so it runs off the
 * server thread and in unit tests.
 */
public final class AnchorFinder {
	/** What a block of a level's generator is, as far as standing on it goes. */
	public enum Cell { SOLID, AIR, OTHER }

	/** A level's generator, block by block. */
	public interface Shape {
		Cell at(int x, int y, int z);
	}

	private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

	private AnchorFinder() {
	}

	/** How a generator's block counts for standing on. */
	public static Cell cell(BlockState state) {
		if (state.isAir()) return Cell.AIR;
		if (!state.getFluidState().isEmpty()) return Cell.OTHER;
		return state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) ? Cell.SOLID : Cell.OTHER;
	}

	/**
	 * The lowest place to stand near (cx, cz): solid floor, two blocks of air, and open to at least one side (not a
	 * pocket in a wall). Columns are tried ring by ring outwards, every other block; the first one with a floor under
	 * {@code deepBelow} wins, else the first one with any floor at all. Null if there is none within {@code radius}.
	 */
	public static int[] deepFloor(Shape shape, int cx, int cz, int radius, int minY, int maxY, int deepBelow) {
		int[] fallback = null;
		for (int r = 0; r <= radius; r += 2) {
			for (int i = -r; i <= r; i += 2) {
				for (int j = -r; j <= r; j += 2) {
					if (Math.max(Math.abs(i), Math.abs(j)) != r) continue;
					int x = cx + i, z = cz + j;
					int y = lowestStand(shape, x, z, minY, maxY);
					if (y == Integer.MIN_VALUE) continue;
					if (y < deepBelow) return new int[] {x, y, z};
					if (fallback == null) fallback = new int[] {x, y, z};
				}
			}
		}
		return fallback;
	}

	private static int lowestStand(Shape shape, int x, int z, int minY, int maxY) {
		for (int y = minY + 1; y < maxY - 1; y++) {
			if (standable(shape, x, y, z)) return y;
		}
		return Integer.MIN_VALUE;
	}

	public static boolean standable(Shape shape, int x, int y, int z) {
		if (shape.at(x, y - 1, z) != Cell.SOLID || shape.at(x, y, z) != Cell.AIR || shape.at(x, y + 1, z) != Cell.AIR) return false;
		for (int[] side : SIDES) {
			int nx = x + side[0], nz = z + side[1];
			if (shape.at(nx, y, nz) == Cell.AIR && shape.at(nx, y + 1, nz) == Cell.AIR) return true;
		}
		return false;
	}
}
