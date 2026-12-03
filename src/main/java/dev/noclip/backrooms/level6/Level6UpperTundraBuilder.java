package dev.noclip.backrooms.level6;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Batch B08: Upper-tier "Frigid Dim Tundra" undulating valley terrain, fragile sinkhole shafts dropping into
 * Middle-tier corridors (#12 {@link Level6Layout.SpaceId#TUNDRA_VALLEY_SINKHOLE}), and deterministic natural 3D props
 * (jagged boulders, carved anomalous crystal clusters, gnarled dead stumps, foul dry grass, withered shrubs, patchy snow).
 */
final class Level6UpperTundraBuilder {
	/** 4 guaranteed 3x3 fragile-crust sinkholes per 160x160 region, each directly above a Middle-tier corridor! */
	static final int[][] SINKHOLE_CENTERS = {
			{64, 80},
			{94, 80},
			{80, 64},
			{80, 94}
	};

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	private Level6UpperTundraBuilder() {
	}

	/** Whether local (lx, lz) lies inside one of the 4 fragile-crust 3x3 sinkhole shafts. */
	static boolean inSinkhole(int lx, int lz) {
		for (int[] c : SINKHOLE_CENTERS) {
			if (Math.abs(lx - c[0]) <= 1 && Math.abs(lz - c[1]) <= 1) return true;
		}
		return false;
	}

	/** Whether (lx, lz) is reserved for B05 stairwell bunker or future B09/B10 surface landmarks. */
	static boolean isReservedLandmark(int lx, int lz) {
		// #04 Eerie Stairwell Up apron
		if (lx >= 73 && lx <= 85 && lz >= 44 && lz <= 58) return true;
		// Upward skeleton shaft
		if (Math.abs(lx - Level6Layout.UP_SHAFT_X) <= 3 && Math.abs(lz - Level6Layout.UP_SHAFT_Z) <= 3) return true;
		return false;
	}

	/**
	 * Carves the hollow sinkhole drop shaft between Middle-tier ceiling (y=47) and Upper tundra fragile crust (y=surfaceY).
	 * Returns non-null BlockState when this (x, y, z) belongs to a sinkhole shaft or its fragile cap.
	 */
	static BlockState sinkholeAt(long seed, int x, int y, int z) {
		int lx = Level6Layout.localCoord(x);
		int lz = Level6Layout.localCoord(z);
		if (!inSinkhole(lx, lz)) return null;
		int surfaceY = Level6Layout.tundraSurfaceY(seed, x, z);
		if (y == surfaceY) return Level6Blocks.L6_FRAGILE_CRUST.defaultBlockState();
		if (y > Level6MidTarBuilder.CEIL_Y && y < surfaceY) return AIR;
		return null;
	}

	/** Generates Upper Tundra column (y >= UPPER_MIN_Y = 68). */
	static BlockState blockAt(long seed, int x, int y, int z) {
		int lx = Level6Layout.localCoord(x);
		int lz = Level6Layout.localCoord(z);
		if (Level6UpperLandmarksBuilder.owns(seed, x, z)) {
			return Level6UpperLandmarksBuilder.blockAt(seed, x, y, z);
		}
		int surfaceY = Level6Layout.tundraSurfaceY(seed, x, z);

		if (inSinkhole(lx, lz)) {
			if (y == surfaceY) return Level6Blocks.L6_FRAGILE_CRUST.defaultBlockState();
			if (y < surfaceY) return AIR;
			return AIR;
		}

		// Subsurface & bedrock ridges (use L6_PERMAFROST_ROCK throughout Upper tier so cliff faces never expose vanilla deepslate)
		if (y < surfaceY) {
			return Level6Blocks.L6_PERMAFROST_ROCK.defaultBlockState();
		}
		if (y == surfaceY) {
			// Steep ridges expose dark permafrost bedrock; valleys have barren frosted turf
			int slope = Math.abs(surfaceY - Level6Layout.tundraSurfaceY(seed, x + 1, z))
					+ Math.abs(surfaceY - Level6Layout.tundraSurfaceY(seed, x, z + 1));
			return (slope >= 2 || surfaceY >= Level6Layout.UPPER_BASE_Y + 12)
					? Level6Blocks.L6_PERMAFROST_ROCK.defaultBlockState()
					: Level6Blocks.L6_PERMAFROST_TURF.defaultBlockState();
		}

		// Surface natural 3D multi-block props & ground cover (y > surfaceY)
		if (isReservedLandmark(lx, lz)) return AIR;

		// Check deterministic 2x2 natural multi-block prop placed per 8x8 sub-cell
		BlockState bigProp = naturalBigPropAt(seed, x, y, z);
		if (bigProp != null) return bigProp;

		// Single-block ground cover directly on surfaceY + 1
		if (y == surfaceY + 1) {
			return groundCoverAt(seed, x, z, surfaceY);
		}
		return AIR;
	}

	private static BlockState naturalBigPropAt(long seed, int x, int y, int z) {
		int cellX = Math.floorDiv(x, 8);
		int cellZ = Math.floorDiv(z, 8);
		long h = Level6Layout.hash(seed, cellX, cellZ, 808);
		int roll = Math.floorMod(h, 100);
		if (roll >= 48) return null; // ~48% of 8x8 cells host a multi-block boulder, crystal, or stump -> ~2 per 16x16 chunk!

		int ox = cellX * 8 + 2 + Math.floorMod(h >>> 8, 4);
		int oz = cellZ * 8 + 2 + Math.floorMod(h >>> 16, 4);
		int dx = x - ox;
		int dz = z - oz;
		if (dx < 0 || dx > 1 || dz < 0 || dz > 1) return null;

		int baseSurf = Level6Layout.tundraSurfaceY(seed, ox, oz);
		for (int fx = 0; fx <= 1; fx++) {
			for (int fz = 0; fz <= 1; fz++) {
				int flx = Level6Layout.localCoord(ox + fx);
				int flz = Level6Layout.localCoord(oz + fz);
				if (isReservedLandmark(flx, flz) || inSinkhole(flx, flz)
						|| Level6UpperLandmarksBuilder.owns(seed, ox + fx, oz + fz)
						|| (Level6MonolithAbyss.isInAbyssWorldRegion(seed, ox + fx, oz + fz)
								&& Level6MonolithAbyss.inFootprint(flx, flz))) {
					return null;
				}
				if (Level6Layout.tundraSurfaceY(seed, ox + fx, oz + fz) != baseSurf) {
					return null;
				}
			}
		}

		int baseY = baseSurf + 1;
		int dy = y - baseY;
		int maxH = (roll < 16) ? 3 : 2;
		if (dy < 0 || dy >= maxH) return null;

		Level6BigBlock block;
		if (roll < 16) block = (Level6BigBlock) Level6Blocks.L6_JAGGED_BOULDER_A;
		else if (roll < 30) block = (Level6BigBlock) Level6Blocks.L6_JAGGED_BOULDER_B;
		else if (roll < 40) block = (Level6BigBlock) Level6Blocks.L6_MARKED_CRYSTAL_CLUSTER;
		else block = (Level6BigBlock) Level6Blocks.L6_WITHERED_STUMP;

		int part = (dy * 2 + dz) * 2 + dx;
		return block.defaultBlockState()
				.setValue(Level6FacingBlock.FACING, Direction.NORTH)
				.setValue(Level6BigBlock.PART, part);
	}

	private static BlockState groundCoverAt(long seed, int x, int z, int surfaceY) {
		long h = Level6Layout.hash(seed, x, z, 809);
		int roll = Math.floorMod(h, 100);
		if (roll < 7) return Level6Blocks.L6_FOUL_DRY_GRASS.defaultBlockState();
		if (roll < 11) return Level6Blocks.L6_WITHERED_SHRUB.defaultBlockState();
		if (roll < 22 && surfaceY >= Level6Layout.UPPER_BASE_Y + 2) return Level6Blocks.L6_PATCHY_SNOW.defaultBlockState();
		return AIR;
	}

	/** Pure registry-free count of natural decorations (boulders/crystals/stumps + grass/shrubs/snow) in a 16x16 chunk. */
	static int decorationCountInChunk(long seed, int chunkX, int chunkZ) {
		int count = 0;
		int minX = chunkX * 16;
		int minZ = chunkZ * 16;
		for (int cx = minX / 8; cx < (minX + 16) / 8; cx++) {
			for (int cz = minZ / 8; cz < (minZ + 16) / 8; cz++) {
				if (Math.floorMod(Level6Layout.hash(seed, cx, cz, 808), 100) < 48) count++;
			}
		}
		for (int x = minX; x < minX + 16; x++) {
			for (int z = minZ; z < minZ + 16; z++) {
				int roll = Math.floorMod(Level6Layout.hash(seed, x, z, 809), 100);
				if (roll < 11) count++;
			}
		}
		return count;
	}
}
