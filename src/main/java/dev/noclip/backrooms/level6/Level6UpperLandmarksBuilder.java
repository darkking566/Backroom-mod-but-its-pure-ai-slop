package dev.noclip.backrooms.level6;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Batch B09: Upper Tundra Landmarks:
 * <ul>
 *   <li>#13 {@link Level6Layout.SpaceId#FROZEN_ALMOND_LAKE}: sunken elliptical almond-water ice lake with chisel-able thin ice,
 *       ice-chisel &amp; bucket rig, boulder windbreaks &amp; frozen reeds.</li>
 *   <li>#14 {@link Level6Layout.SpaceId#SNOW_PICNIC_OUTPOST}: snow-covered wobbling picnic table, half-collapsed windbreak tarp tent,
 *       extinguished stone firepit, expedition pack &amp; fallen dead branches (accidental trip -&gt; {@code "6.1"}).</li>
 * </ul>
 */
final class Level6UpperLandmarksBuilder {
	static final int LAKE_CX = 31;
	static final int LAKE_CZ = 31;
	static final int LAKE_Y = Level6Layout.UPPER_BASE_Y - 1; // 75

	static final int CAMP_CX = 120;
	static final int CAMP_CZ = 30;
	static final int CAMP_Y = Level6Layout.UPPER_BASE_Y; // 76

	static final int MONOLITH_CX = 80;
	static final int MONOLITH_CZ = 124;
	static final int MONOLITH_Y = Level6Layout.UPPER_BASE_Y; // 76

	enum PropKind {
		ICE_CHISEL_RIG,
		BOULDER_B,
		EXPEDITION_PACK,
		PICNIC_TABLE,
		TARP_TENT,
		FIRE_RING,
		WITHERED_STUMP,
		MONOLITH_APEX,
		CRYSTAL_PILLAR,
		SURVEY_TRIPOD
	}

	private record PropCell(PropKind kind, Direction facing, int partIdx) {
	}

	private static final Map<BlockPos, PropCell> PROPS = buildProps();

	private Level6UpperLandmarksBuilder() {
	}

	private static Map<BlockPos, PropCell> buildProps() {
		Map<BlockPos, PropCell> map = new HashMap<>();

		// #13 FROZEN_ALMOND_LAKE shoreline props
		putBig(map, PropKind.ICE_CHISEL_RIG, 2, 2, 1, 29, LAKE_Y + 1, 25, Direction.NORTH);
		putBig(map, PropKind.BOULDER_B, 2, 2, 2, 22, LAKE_Y + 1, 29, Direction.NORTH);
		putBig(map, PropKind.BOULDER_B, 2, 2, 2, 38, LAKE_Y + 1, 33, Direction.NORTH);
		putBig(map, PropKind.EXPEDITION_PACK, 1, 2, 1, 32, LAKE_Y + 1, 22, Direction.NORTH);

		// #14 SNOW_PICNIC_OUTPOST props (5 groups)
		putBig(map, PropKind.PICNIC_TABLE, 3, 2, 1, 118, CAMP_Y + 1, 29, Direction.NORTH);
		putBig(map, PropKind.TARP_TENT, 3, 2, 2, 122, CAMP_Y + 1, 26, Direction.NORTH);
		putBig(map, PropKind.FIRE_RING, 2, 2, 1, 116, CAMP_Y + 1, 32, Direction.NORTH);
		putBig(map, PropKind.EXPEDITION_PACK, 1, 2, 1, 115, CAMP_Y + 1, 27, Direction.NORTH);
		putBig(map, PropKind.WITHERED_STUMP, 2, 2, 2, 114, CAMP_Y + 1, 23, Direction.NORTH);
		putBig(map, PropKind.WITHERED_STUMP, 2, 2, 2, 125, CAMP_Y + 1, 33, Direction.NORTH);

		// #15 MONOLITH_CLEARING props (14-block carved monolith apex, 4 corner crystal pillars, dead M.E.G. survey tripod)
		putBig(map, PropKind.MONOLITH_APEX, 3, 3, 1, MONOLITH_CX - 1, MONOLITH_Y + 13, MONOLITH_CZ - 1, Direction.NORTH);
		putBig(map, PropKind.CRYSTAL_PILLAR, 2, 2, 3, MONOLITH_CX - 7, MONOLITH_Y + 1, MONOLITH_CZ - 7, Direction.NORTH);
		putBig(map, PropKind.CRYSTAL_PILLAR, 2, 2, 3, MONOLITH_CX + 5, MONOLITH_Y + 1, MONOLITH_CZ - 7, Direction.EAST);
		putBig(map, PropKind.CRYSTAL_PILLAR, 2, 2, 3, MONOLITH_CX - 7, MONOLITH_Y + 1, MONOLITH_CZ + 5, Direction.WEST);
		putBig(map, PropKind.CRYSTAL_PILLAR, 2, 2, 3, MONOLITH_CX + 5, MONOLITH_Y + 1, MONOLITH_CZ + 5, Direction.SOUTH);
		putBig(map, PropKind.SURVEY_TRIPOD, 2, 2, 2, MONOLITH_CX - 1, MONOLITH_Y + 1, MONOLITH_CZ - 7, Direction.NORTH);
		putBig(map, PropKind.EXPEDITION_PACK, 1, 2, 1, MONOLITH_CX + 2, MONOLITH_Y + 1, MONOLITH_CZ - 6, Direction.NORTH);

		return map;
	}

	private static void putBig(Map<BlockPos, PropCell> map, PropKind kind, int w, int d, int h,
			int ox, int oy, int oz, Direction facing) {
		int total = w * d * h;
		for (int p = 0; p < total; p++) {
			int x = p % w;
			int z = (p / w) % d;
			int y = p / (w * d);
			map.put(new BlockPos(ox + x, oy + y, oz + z), new PropCell(kind, facing, p));
		}
	}

	static boolean inLakeArea(int lx, int lz) {
		return lx >= 19 && lx <= 43 && lz >= 18 && lz <= 44;
	}

	static boolean inCampArea(int lx, int lz) {
		return lx >= 112 && lx <= 128 && lz >= 22 && lz <= 38;
	}

	static boolean inMonolithArea(int lx, int lz) {
		return lx >= 67 && lx <= 93 && lz >= 111 && lz <= 137;
	}

	static boolean owns(long seed, int x, int z) {
		int rx = Level6Layout.regionCoord(x);
		int rz = Level6Layout.regionCoord(z);
		if (Level6MonolithAbyss.isAbyssRegion(seed, rx, rz)) return false;
		int lx = Level6Layout.localCoord(x);
		int lz = Level6Layout.localCoord(z);
		if (inLakeArea(lx, lz) || inCampArea(lx, lz)) return true;
		return inMonolithArea(lx, lz) && Level6MonolithAbyss.hasSatelliteMonolith(seed, rx, rz);
	}

	static boolean owns(int lx, int lz) {
		return inLakeArea(lx, lz) || inCampArea(lx, lz) || inMonolithArea(lx, lz);
	}

	static BlockState blockAt(long seed, int x, int y, int z) {
		int lx = Level6Layout.localCoord(x);
		int lz = Level6Layout.localCoord(z);

		PropCell prop = PROPS.get(new BlockPos(lx, y, lz));
		if (prop != null) {
			Level6BigBlock block = switch (prop.kind()) {
				case ICE_CHISEL_RIG -> (Level6BigBlock) Level6Blocks.L6_ICE_CHISEL_RIG;
				case BOULDER_B -> (Level6BigBlock) Level6Blocks.L6_JAGGED_BOULDER_B;
				case EXPEDITION_PACK -> (Level6BigBlock) Level6Blocks.L6_EXPEDITION_PACK;
				case PICNIC_TABLE -> (Level6BigBlock) Level6Blocks.L6_SNOW_PICNIC_TABLE;
				case TARP_TENT -> (Level6BigBlock) Level6Blocks.L6_COLLAPSED_TARP_TENT;
				case FIRE_RING -> (Level6BigBlock) Level6Blocks.L6_CAMP_FIRE_RING;
				case WITHERED_STUMP -> (Level6BigBlock) Level6Blocks.L6_WITHERED_STUMP;
				case MONOLITH_APEX -> (Level6BigBlock) Level6Blocks.L6_MONOLITH_APEX;
				case CRYSTAL_PILLAR -> (Level6BigBlock) Level6Blocks.L6_CRYSTAL_PILLAR_BROKEN;
				case SURVEY_TRIPOD -> (Level6BigBlock) Level6Blocks.L6_SURVEY_TRIPOD_DEAD;
			};
			return block.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, prop.facing())
					.setValue(Level6BigBlock.PART, prop.partIdx());
		}

		if (inLakeArea(lx, lz)) {
			double dx = (lx - LAKE_CX) / 8.5;
			double dz = (lz - LAKE_CZ) / 10.5;
			double r2 = dx * dx + dz * dz;
			if (y < LAKE_Y) return Level6Blocks.L6_PERMAFROST_ROCK.defaultBlockState();
			if (y == LAKE_Y) {
				if (r2 <= 1.0) {
					if (lx == 31 && lz == 28) return Level6Blocks.L6_ALMOND_ICE_HOLE.defaultBlockState();
					if ((lx == 28 && lz == 31) || (lx == 34 && lz == 33)) return Level6Blocks.L6_ALMOND_ICE_THIN.defaultBlockState();
					return Level6Blocks.L6_ALMOND_ICE_THICK.defaultBlockState();
				}
				return r2 <= 1.35 ? Level6Blocks.L6_PERMAFROST_ROCK.defaultBlockState()
						: Level6Blocks.L6_PERMAFROST_TURF.defaultBlockState();
			}
			if (y == LAKE_Y + 1 && r2 > 1.0 && r2 <= 1.45) {
				int roll = Math.floorMod(Level6Layout.hash(seed, lx, lz, 920), 10);
				if (roll < 3) return Level6Blocks.L6_FOUL_DRY_GRASS.defaultBlockState();
				if (roll == 4) return Level6Blocks.L6_PATCHY_SNOW.defaultBlockState();
			}
			return Blocks.AIR.defaultBlockState();
		}

		if (inMonolithArea(lx, lz)) {
			return monolithBlockAt(seed, lx, y, lz);
		}

		// #14 SNOW_PICNIC_OUTPOST
		if (y < CAMP_Y) return Level6Blocks.L6_PERMAFROST_ROCK.defaultBlockState();
		if (y == CAMP_Y) return Level6Blocks.L6_PERMAFROST_TURF.defaultBlockState();
		if (y == CAMP_Y + 1) {
			double dist = Math.hypot(lx - CAMP_CX, lz - CAMP_CZ);
			int roll = Math.floorMod(Level6Layout.hash(seed, lx, lz, 929), 12);
			// Ring of fallen dead branches (accidental trip -> 6.1) around the clearing perimeter
			if (dist >= 4.2 && dist <= 7.5 && roll < 3) return Level6Blocks.L6_FALLEN_BRANCH_PILE.defaultBlockState();
			if (roll == 4 || roll == 5) return Level6Blocks.L6_PATCHY_SNOW.defaultBlockState();
			if (dist >= 5.5 && roll == 6) return Level6Blocks.L6_WITHERED_SHRUB.defaultBlockState();
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static BlockState monolithBlockAt(long seed, int lx, int y, int lz) {
		int dx = lx - MONOLITH_CX;
		int dz = lz - MONOLITH_CZ;
		int adx = Math.abs(dx);
		int adz = Math.abs(dz);
		double dist = Math.hypot(dx, dz);

		if (y < MONOLITH_Y) return Level6Blocks.L6_PERMAFROST_ROCK.defaultBlockState();
		if (y == MONOLITH_Y) {
			if (dist <= 9.2) {
				// Radial fracture lines converging toward the central 5x5 monolith base
				boolean radialSpoke = (adx == 0 || adz == 0 || Math.abs(adx - adz) <= 1) && dist >= 2.8;
				if (radialSpoke && ((adx + adz) % 2 == 0)) {
					return Level6Blocks.L6_MONOLITH_CARVED.defaultBlockState();
				}
				return (dist > 7.6 && Math.floorMod(Level6Layout.hash(seed, lx, lz, 1011), 3) == 0)
						? Level6Blocks.L6_PERMAFROST_ROCK.defaultBlockState()
						: Level6Blocks.L6_MONOLITH_BASALT.defaultBlockState();
			}
			return Level6Blocks.L6_PERMAFROST_TURF.defaultBlockState();
		}

		// 14-block tall stepped carved monolith (y = MONOLITH_Y + 1 .. MONOLITH_Y + 12; apex prop caps +13..+14)
		int dy = y - MONOLITH_Y;
		if (dy == 1 && adx <= 2 && adz <= 2) {
			return (adx == 2 && adz == 2)
					? Level6Blocks.L6_MONOLITH_CARVED.defaultBlockState()
					: Level6Blocks.L6_MONOLITH_BASALT.defaultBlockState();
		}
		if (dy == 2 && adx <= 2 && adz <= 2 && !(adx == 2 && adz == 2)) {
			return (adx == 2 || adz == 2)
					? Level6Blocks.L6_MONOLITH_CARVED.defaultBlockState()
					: Level6Blocks.L6_MONOLITH_BASALT.defaultBlockState();
		}
		if (dy >= 3 && dy <= 12 && adx <= 1 && adz <= 1) {
			boolean carvedFace = (adx == 0 || adz == 0) && dy >= 4 && dy <= 11 && dy != 7;
			return carvedFace
					? Level6Blocks.L6_MONOLITH_CARVED.defaultBlockState()
					: Level6Blocks.L6_MONOLITH_BASALT.defaultBlockState();
		}

		// Ground surface ring: rubble slabs near plinth, foul dry grass & withered shrubs around outer clearing
		if (dy == 1) {
			int roll = Math.floorMod(Level6Layout.hash(seed, lx, lz, 1012), 12);
			if (dist >= 3.1 && dist <= 5.4 && roll < 3) {
				return Level6Blocks.L6_MONOLITH_RUBBLE_SLAB.defaultBlockState();
			}
			if (dist >= 9.0 && dist <= 13.0) {
				if (roll < 5) return Level6Blocks.L6_FOUL_DRY_GRASS.defaultBlockState();
				if (roll == 6) return Level6Blocks.L6_WITHERED_SHRUB.defaultBlockState();
				if (roll == 7 || roll == 8) return Level6Blocks.L6_PATCHY_SNOW.defaultBlockState();
			} else if (dist > 5.4 && dist < 9.0 && roll == 9) {
				return Level6Blocks.L6_PATCHY_SNOW.defaultBlockState();
			}
		}
		return Blocks.AIR.defaultBlockState();
	}
}
