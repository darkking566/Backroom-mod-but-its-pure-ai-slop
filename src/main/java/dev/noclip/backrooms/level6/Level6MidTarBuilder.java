package dev.noclip.backrooms.level6;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Batch B04: Middle-tier non-grid jogged Tar Pipe Corridors and the first 3 richly furnished rooms:
 * <ul>
 *   <li>#01 {@link Level6Layout.SpaceId#BOILER_AIRLOCK} (9x9 interior, entry buffer &amp; return exits)</li>
 *   <li>#02 {@link Level6Layout.SpaceId#TAR_VALVE_CHAMBER} (10x10 interior, central 2x2x3 separator tank &amp; tar pool)</li>
 *   <li>#03 {@link Level6Layout.SpaceId#FALLEN_LAMP_CROSSING} (11x11 interior, collapsed rubble &amp; 3 low dangling dead lamps)</li>
 * </ul>
 * Uses a pure registry-free {@link Part} voxel query so {@code Level6RichnessGuardTest} audits every exact voxel
 * in headless JUnit without touching frozen Minecraft registries.
 */
final class Level6MidTarBuilder {
	static final int FLOOR_Y = Level6Layout.MID_FLOOR_Y; // 42
	static final int CEIL_Y = Level6Layout.MID_CEIL_Y;   // 46 (air 43..46, ceiling slab at 47)
	static final int ROOF_Y = CEIL_Y + 1;                // 47

	static final int[] R01_BOUNDS = {75, 85, 75, 85};   // 9x9 interior
	static final int[] R02_BOUNDS = {104, 115, 72, 83}; // 10x10 interior
	static final int[] R03_BOUNDS = {44, 56, 74, 86};   // 11x11 interior

	/** Registry-free voxel classification for both worldgen and automated richness auditing. */
	enum Part {
		AIR(false, false),
		ROCK(false, false),
		CORRIDOR_CONCRETE(false, false),
		MOLDY_PLASTER(false, false),
		TAR_SEEP_WALL(false, false),
		CONCRETE_WAINSCOT(false, false),
		RIVETED_SKIRT(false, false),
		OIL_FLOOR(false, false),
		GRATE_FLOOR(false, false),
		DRAIN_GRATE(false, false),
		CEILING_SLAB(false, false),
		FROST_CONCRETE(false, false),
		RETURN_L4(false, false),
		// Non-full-cube 3D relief & structural parts
		CEILING_BEAM(true, false),
		TAR_PIPE_BUNDLE(true, false),
		DANGLING_LAMP(true, false),
		SHATTERED_DEBRIS(true, false),
		CABLE_GUTTER(true, false),
		TAR_SLUDGE(true, false),
		LADDER(true, false),
		// Multi-block 3D industrial props
		PROP_CART(true, true),
		PROP_VALVE(true, true),
		PROP_TANK(true, true),
		PROP_BREAKER(true, true),
		PROP_DRUMS(true, true),
		PROP_RUBBLE(true, true);

		final boolean nonFullCube;
		final boolean multiPartProp;

		Part(boolean nonFullCube, boolean multiPartProp) {
			this.nonFullCube = nonFullCube;
			this.multiPartProp = multiPartProp;
		}
	}

	private record PropCell(Part kind, Direction facing, int partIdx) {
	}

	private static final Map<BlockPos, PropCell> PROP_CELLS = buildPropCells();

	private Level6MidTarBuilder() {
	}

	private static Map<BlockPos, PropCell> buildPropCells() {
		Map<BlockPos, PropCell> map = new HashMap<>();

		// #01 BOILER_AIRLOCK (interior x=76..84, z=76..84) -> 4 multi-block props
		putBig(map, Part.PROP_CART, 1, 2, 1, 77, FLOOR_Y + 1, 78, Direction.NORTH);
		putBig(map, Part.PROP_VALVE, 2, 1, 2, 82, FLOOR_Y + 1, 76, Direction.NORTH);
		putBig(map, Part.PROP_DRUMS, 2, 1, 1, 82, FLOOR_Y + 1, 83, Direction.NORTH);
		putBig(map, Part.PROP_BREAKER, 1, 2, 2, 76, FLOOR_Y + 1, 82, Direction.NORTH);

		// #02 TAR_VALVE_CHAMBER (interior x=105..114, z=73..82) -> 5 multi-block props
		putBig(map, Part.PROP_TANK, 2, 2, 3, 109, FLOOR_Y + 1, 77, Direction.NORTH);
		putBig(map, Part.PROP_VALVE, 2, 1, 2, 107, FLOOR_Y + 1, 73, Direction.NORTH);
		putBig(map, Part.PROP_VALVE, 2, 1, 2, 114, FLOOR_Y + 1, 75, Direction.EAST);
		putBig(map, Part.PROP_DRUMS, 2, 1, 1, 106, FLOOR_Y + 1, 82, Direction.NORTH);
		putBig(map, Part.PROP_CART, 1, 2, 1, 113, FLOOR_Y + 1, 80, Direction.NORTH);

		// #03 FALLEN_LAMP_CROSSING (interior x=45..55, z=75..85) -> 4 multi-block props
		putBig(map, Part.PROP_RUBBLE, 2, 2, 2, 49, FLOOR_Y + 1, 79, Direction.NORTH);
		putBig(map, Part.PROP_BREAKER, 1, 2, 2, 45, FLOOR_Y + 1, 76, Direction.NORTH);
		putBig(map, Part.PROP_CART, 1, 2, 1, 54, FLOOR_Y + 1, 83, Direction.NORTH);
		putBig(map, Part.PROP_DRUMS, 2, 1, 1, 53, FLOOR_Y + 1, 75, Direction.NORTH);

		return map;
	}

	private static void putBig(Map<BlockPos, PropCell> map, Part kind, int w, int d, int h,
			int ox, int oy, int oz, Direction facing) {
		int total = w * d * h;
		for (int p = 0; p < total; p++) {
			int x = p % w;
			int z = (p / w) % d;
			int y = p / (w * d);
			int wx, wz;
			switch (facing) {
				case EAST -> { wx = ox - z; wz = oz + x; }
				case SOUTH -> { wx = ox - x; wz = oz - z; }
				case WEST -> { wx = ox + z; wz = oz - x; }
				default -> { wx = ox + x; wz = oz + z; }
			}
			map.put(new BlockPos(wx, oy + y, wz), new PropCell(kind, facing, p));
		}
	}

	static int ewCorridorCenterZ(int lx) {
		int seg = Math.floorDiv(lx, 10);
		int jog = (seg % 3 == 0) ? 0 : (seg % 3 == 1 ? 2 : -2);
		if ((lx >= 54 && lx <= 58) || (lx >= 73 && lx <= 87) || (lx >= 102 && lx <= 106)) {
			return 80;
		}
		return 80 + jog;
	}

	static int nsCorridorCenterX(int lz) {
		int seg = Math.floorDiv(lz, 10);
		int jog = (seg % 3 == 0) ? 0 : (seg % 3 == 1 ? 2 : -2);
		if ((lz >= 55 && lz <= 58) || (lz >= 73 && lz <= 87) || (lz >= 98 && lz <= 101)) return 79;
		return 80 + jog;
	}

	static boolean inBox(int lx, int lz, int[] b) {
		return lx >= b[0] && lx <= b[1] && lz >= b[2] && lz <= b[3];
	}

	static boolean inCorridor(int lx, int lz) {
		int ewZ = ewCorridorCenterZ(lx);
		if (Math.abs(lz - ewZ) <= 1) return true;
		int ewPrev = ewCorridorCenterZ(lx - 1);
		if (ewPrev != ewZ && lz >= Math.min(ewPrev, ewZ) - 1 && lz <= Math.max(ewPrev, ewZ) + 1) return true;

		int nsX = nsCorridorCenterX(lz);
		if (Math.abs(lx - nsX) <= 1 && (lz < 75 || lz > 85)) return true;
		int nsPrev = nsCorridorCenterX(lz - 1);
		if (nsPrev != nsX && (lz < 75 || lz > 85)
				&& lx >= Math.min(nsPrev, nsX) - 1 && lx <= Math.max(nsPrev, nsX) + 1) return true;
		return false;
	}

	static boolean isWalkableMiddle(int lx, int lz) {
		if ((lz == R01_BOUNDS[2] || lz == R01_BOUNDS[3]) && (lx == 78 || lx == 79)) return true;
		if (lz == R02_BOUNDS[2] && lx >= 109 && lx <= 110) return true;
		if (lz == R03_BOUNDS[2] && lx >= 49 && lx <= 51) return true;
		return (lx > R01_BOUNDS[0] && lx < R01_BOUNDS[1] && lz > R01_BOUNDS[2] && lz < R01_BOUNDS[3])
				|| (lx > R02_BOUNDS[0] && lx < R02_BOUNDS[1] && lz > R02_BOUNDS[2] && lz < R02_BOUNDS[3])
				|| (lx > R03_BOUNDS[0] && lx < R03_BOUNDS[1] && lz > R03_BOUNDS[2] && lz < R03_BOUNDS[3])
				|| inCorridor(lx, lz);
	}

	private static boolean touchesCorridor(int lx, int lz) {
		return inCorridor(lx + 1, lz) || inCorridor(lx - 1, lz)
				|| inCorridor(lx, lz + 1) || inCorridor(lx, lz - 1);
	}

	/** Pure registry-free voxel query used by both {@link #blockAt} and {@code Level6RichnessGuardTest}. */
	static Part partAt(long seed, int x, int y, int z) {
		if (y < FLOOR_Y || y > ROOF_Y + 2) return Part.ROCK;
		int lx = Level6Layout.localCoord(x);
		int lz = Level6Layout.localCoord(z);

		if (inBox(lx, lz, R01_BOUNDS)) return room01Part(seed, lx, y, lz);
		if (inBox(lx, lz, R02_BOUNDS)) return room02Part(seed, lx, y, lz);
		if (inBox(lx, lz, R03_BOUNDS)) return room03Part(seed, lx, y, lz);
		if (inCorridor(lx, lz)) return tarCorridorPart(seed, lx, y, lz);
		if (y >= FLOOR_Y && y <= ROOF_Y && touchesCorridor(lx, lz)) return corridorShellPart(seed, lx, y, lz);
		return Part.ROCK;
	}

	private static Part room01Part(long seed, int lx, int y, int lz) {
		int[] b = R01_BOUNDS;
		boolean onWall = lx == b[0] || lx == b[1] || lz == b[2] || lz == b[3];
		boolean doorway = ((lx == b[0] || lx == b[1]) && Math.abs(lz - 80) <= 1 && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 3)
				|| ((lz == b[2] || lz == b[3]) && (lx == 78 || lx == 79) && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 3);
		if (doorway) return Part.AIR;
		if (y > ROOF_Y) return Part.ROCK;
		if (y == ROOF_Y) return Part.CEILING_SLAB;
		if (y == FLOOR_Y) {
			if (Math.abs(lz - 80) <= 1 || lx == 80) return Part.GRATE_FLOOR;
			if (lx == b[0] + 2 || lx == b[1] - 2) return Part.DRAIN_GRATE;
			return Part.OIL_FLOOR;
		}
		if (onWall) {
			if (y == FLOOR_Y + 1) return Part.RIVETED_SKIRT;
			return Math.floorMod(Level6Layout.hash(seed, lx, lz, y), 4) == 0 ? Part.TAR_SEEP_WALL : Part.MOLDY_PLASTER;
		}
		if (lx == Level6Layout.RETURN_L5_X && lz == Level6Layout.RETURN_L5_Z) return Part.LADDER;
		if (lx == Level6Layout.RETURN_L4_X && lz == Level6Layout.RETURN_L4_Z && y <= FLOOR_Y + 2) return Part.RETURN_L4;

		PropCell prop = PROP_CELLS.get(new BlockPos(lx, y, lz));
		if (prop != null) return prop.kind();

		if (y == CEIL_Y) {
			if (lx == 78 || lx == 82 || lz == 78 || lz == 82) return Part.CEILING_BEAM;
			if (lx == 80 && (lz == 77 || lz == 83)) return Part.DANGLING_LAMP;
		}
		if (y == FLOOR_Y + 3) {
			if ((lx == b[0] + 1 || lx == b[1] - 1) && lz >= 77 && lz <= 83 && lz != 80) return Part.TAR_PIPE_BUNDLE;
			if ((lz == b[2] + 1 || lz == b[3] - 1) && lx >= 77 && lx <= 83 && lx != 80) return Part.TAR_PIPE_BUNDLE;
		}
		if (y == FLOOR_Y + 1) {
			if ((lz == b[3] - 1 || lz == b[2] + 1) && lx >= 78 && lx <= 81 && lx != Level6Layout.RETURN_L4_X && lx != Level6Layout.RETURN_L5_X) {
				return Part.CABLE_GUTTER;
			}
			if ((lx == 78 && lz == 77) || (lx == 81 && lz == 82) || (lx == 83 && lz == 78)
					|| (lx == 79 && lz == 77) || (lx == 81 && lz == 78) || (lx == 82 && lz == 79)) return Part.TAR_SLUDGE;
			if ((lx == 79 && lz == 83) || (lx == 82 && lz == 81) || (lx == 78 && lz == 82)
					|| (lx == 81 && lz == 83) || (lx == 83 && lz == 81)) return Part.SHATTERED_DEBRIS;
		}
		return Part.AIR;
	}

	private static Part room02Part(long seed, int lx, int y, int lz) {
		int[] b = R02_BOUNDS;
		boolean onWall = lx == b[0] || lx == b[1] || lz == b[2] || lz == b[3];
		boolean doorway = ((lx == b[0] || lx == b[1]) && Math.abs(lz - 80) <= 1 && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 3)
				|| (lz == b[2] && lx >= 109 && lx <= 110 && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 3);
		if (doorway) return Part.AIR;
		if (y > ROOF_Y) return Part.ROCK;
		if (y == ROOF_Y) return Part.CEILING_SLAB;

		boolean inPool = lx >= 107 && lx <= 112 && lz >= 75 && lz <= 80;
		if (y == FLOOR_Y) {
			if (inPool) return Part.DRAIN_GRATE;
			if (lx == 106 || lx == 113 || lz == 74 || lz == 81) return Part.GRATE_FLOOR;
			return Part.OIL_FLOOR;
		}
		if (onWall) {
			if (y == FLOOR_Y + 1) return Part.RIVETED_SKIRT;
			return (lx + lz + y) % 3 == 0 ? Part.TAR_SEEP_WALL : Part.MOLDY_PLASTER;
		}

		PropCell prop = PROP_CELLS.get(new BlockPos(lx, y, lz));
		if (prop != null) return prop.kind();

		if (y == CEIL_Y) {
			if (lz == 75 || lz == 80) return Part.CEILING_BEAM;
			if ((lx == 107 || lx == 112) && lz == 77) return Part.DANGLING_LAMP;
		}
		if (y == FLOOR_Y + 3) {
			if ((lz == b[2] + 1 || lz == b[3] - 1) && lx >= 106 && lx <= 113) return Part.TAR_PIPE_BUNDLE;
		}
		if (y == FLOOR_Y + 1) {
			if (inPool && Math.floorMod(lx * 7 + lz * 11, 5) < 3) return Part.TAR_SLUDGE;
			if (lx == b[0] + 1 && lz >= 74 && lz <= 79) return Part.CABLE_GUTTER;
			if ((lx == 113 && lz == 75) || (lx == 106 && lz == 80)) return Part.SHATTERED_DEBRIS;
		}
		return Part.AIR;
	}

	private static Part room03Part(long seed, int lx, int y, int lz) {
		int[] b = R03_BOUNDS;
		boolean onWall = lx == b[0] || lx == b[1] || lz == b[2] || lz == b[3];
		boolean doorway = ((lx == b[0] || lx == b[1]) && Math.abs(lz - 80) <= 1 && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 3)
				|| (lz == b[2] && lx >= 49 && lx <= 51 && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 3);
		if (doorway) return Part.AIR;

		boolean breach = lx >= 49 && lx <= 51 && lz >= 79 && lz <= 81;
		if (y > ROOF_Y) {
			if (breach && y == ROOF_Y + 1) return Part.AIR;
			if (breach && y == ROOF_Y + 2) return Part.FROST_CONCRETE;
			return Part.ROCK;
		}
		if (y == ROOF_Y) return breach ? Part.AIR : Part.CEILING_SLAB;
		if (y == FLOOR_Y) {
			if (lx == 50 || lz == 80) return Part.DRAIN_GRATE;
			if (Math.abs(lx - 50) == 1 || Math.abs(lz - 80) == 1) return Part.GRATE_FLOOR;
			return Part.OIL_FLOOR;
		}
		if (onWall) {
			if (y == FLOOR_Y + 1) return Part.CONCRETE_WAINSCOT;
			if ((lx + lz) % 3 == 0) return Part.MOLDY_PLASTER;
			if ((lx + lz + y) % 5 == 0) return Part.TAR_SEEP_WALL;
			return Part.CORRIDOR_CONCRETE;
		}

		PropCell prop = PROP_CELLS.get(new BlockPos(lx, y, lz));
		if (prop != null) return prop.kind();

		if (y == FLOOR_Y + 3) {
			if ((lx == 47 && lz == 78) || (lx == 53 && lz == 79) || (lx == 48 && lz == 83) || (lx == 52 && lz == 83)) {
				return Part.DANGLING_LAMP;
			}
			if ((lz == b[2] + 1 || lz == b[3] - 1) && lx >= 46 && lx <= 54) {
				return Part.TAR_PIPE_BUNDLE;
			}
		}
		if (y == CEIL_Y) {
			if (lx == 47 || lx == 53 || lz == 77 || lz == 83) return Part.CEILING_BEAM;
			if ((lx == b[0] + 1 || lx == b[1] - 1) && lz >= 76 && lz <= 84 && Math.abs(lz - 80) > 1) {
				return Part.TAR_PIPE_BUNDLE;
			}
		}
		if (y == FLOOR_Y + 1) {
			if ((Math.abs(lx - 50) <= 4 && Math.abs(lz - 80) <= 4 && Math.floorMod(lx * 7 + lz * 13, 5) < 2)
					|| (lx == 47 && lz == 78) || (lx == 53 && lz == 79)) {
				return Part.SHATTERED_DEBRIS;
			}
			if ((lx == 46 && lz == 83) || (lx == 47 && lz == 84) || (lx == 53 && lz == 77)
					|| (lx == 46 && lz == 82) || (lx == 52 && lz == 84) || (lx == 54 && lz == 78)) {
				return Part.TAR_SLUDGE;
			}
			if (lz == b[3] - 1 && lx >= 46 && lx <= 52) return Part.CABLE_GUTTER;
		}
		return Part.AIR;
	}

	private static Part tarCorridorPart(long seed, int lx, int y, int lz) {
		if (y > ROOF_Y) return Part.ROCK;
		if (y == ROOF_Y) return Part.CEILING_SLAB;
		if (y == FLOOR_Y) return (lx + lz) % 6 == 0 ? Part.DRAIN_GRATE : Part.OIL_FLOOR;
		if (y == CEIL_Y) {
			if (Math.floorMod(lx, 6) == 0 || Math.floorMod(lz, 6) == 0) return Part.CEILING_BEAM;
			if (Math.floorMod(lx + lz, 9) == 3) return Part.DANGLING_LAMP;
		}
		if (y == FLOOR_Y + 3) {
			if ((!inCorridor(lx, lz - 1) && Math.floorMod(lx, 3) != 0)
					|| (!inCorridor(lx - 1, lz) && Math.floorMod(lz, 3) != 0)) {
				return Part.TAR_PIPE_BUNDLE;
			}
		}
		if (y == FLOOR_Y + 1) {
			if (!inCorridor(lx, lz + 1) && Math.floorMod(lx, 4) == 1) return Part.CABLE_GUTTER;
			long h = Level6Layout.hash(seed, lx, lz, 404);
			if (Math.floorMod(h, 11) == 0) return Part.TAR_SLUDGE;
			if (Math.floorMod(h, 17) == 0) return Part.SHATTERED_DEBRIS;
		}
		return Part.AIR;
	}

	private static Part corridorShellPart(long seed, int lx, int y, int lz) {
		if (y == FLOOR_Y) return Part.OIL_FLOOR;
		if (y == ROOF_Y) return Part.CEILING_SLAB;
		if (y == FLOOR_Y + 1) return Part.CONCRETE_WAINSCOT;
		int roll = Math.floorMod(Level6Layout.hash(seed, lx, lz, y), 6);
		if (roll == 0) return Part.TAR_SEEP_WALL;
		if (roll <= 2) return Part.MOLDY_PLASTER;
		return Part.CORRIDOR_CONCRETE;
	}

	static BlockState blockAt(long seed, int x, int y, int z) {
		Part part = partAt(seed, x, y, z);
		int lx = Level6Layout.localCoord(x);
		int lz = Level6Layout.localCoord(z);

		if (part.multiPartProp) {
			PropCell cell = PROP_CELLS.get(new BlockPos(lx, y, lz));
			if (cell != null) {
				Level6BigBlock b = switch (cell.kind()) {
					case PROP_CART -> (Level6BigBlock) Level6Blocks.L6_OVERTURNED_SUPPLY_CART;
					case PROP_VALVE -> (Level6BigBlock) Level6Blocks.L6_TAR_VALVE_STATION;
					case PROP_TANK -> (Level6BigBlock) Level6Blocks.L6_TAR_SEPARATOR_TANK;
					case PROP_BREAKER -> (Level6BigBlock) Level6Blocks.L6_BURNT_BREAKER_CABINET;
					case PROP_DRUMS -> (Level6BigBlock) Level6Blocks.L6_TAR_DRUMS;
					default -> (Level6BigBlock) Level6Blocks.L6_RUBBLE_BEAM_PILE;
				};
				return b.defaultBlockState()
						.setValue(Level6FacingBlock.FACING, cell.facing())
						.setValue(Level6BigBlock.PART, cell.partIdx());
			}
		}

		return switch (part) {
			case AIR -> Blocks.AIR.defaultBlockState();
			case ROCK -> Blocks.DEEPSLATE.defaultBlockState();
			case CORRIDOR_CONCRETE -> Level6Blocks.L6_CORRIDOR_CONCRETE.defaultBlockState();
			case MOLDY_PLASTER -> Level6Blocks.L6_MOLDY_PLASTER.defaultBlockState();
			case TAR_SEEP_WALL -> Level6Blocks.L6_TAR_SEEP_WALL.defaultBlockState();
			case CONCRETE_WAINSCOT -> Level6Blocks.L6_CONCRETE_WAINSCOT.defaultBlockState();
			case RIVETED_SKIRT -> Level6Blocks.L6_RIVETED_SKIRT.defaultBlockState();
			case OIL_FLOOR -> Level6Blocks.L6_OIL_STAINED_FLOOR.defaultBlockState();
			case GRATE_FLOOR -> Level6Blocks.L6_ANECHOIC_GRATE_FLOOR.defaultBlockState();
			case DRAIN_GRATE -> Level6Blocks.L6_DRAIN_GRATE.defaultBlockState();
			case CEILING_SLAB -> Level6Blocks.L6_CEILING_SLAB_STAINED.defaultBlockState();
			case FROST_CONCRETE -> Level6Blocks.L6_FROST_CONCRETE.defaultBlockState();
			case RETURN_L4 -> Blocks.POLISHED_BLACKSTONE.defaultBlockState();
			case LADDER -> Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
			case TAR_SLUDGE -> Level6Blocks.L6_TAR_SLUDGE_LAYER.defaultBlockState();
			case SHATTERED_DEBRIS -> Level6Blocks.L6_SHATTERED_LAMP_DEBRIS.defaultBlockState();
			case CEILING_BEAM -> Level6Blocks.L6_CEILING_BEAM.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, (Math.floorMod(lx, 6) == 0 || lx == 78 || lx == 82 || lx == 47 || lx == 53)
							? Direction.EAST : Direction.NORTH);
			case DANGLING_LAMP -> Level6Blocks.L6_DANGLING_FLUORESCENT.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, Direction.NORTH);
			case TAR_PIPE_BUNDLE -> {
				Direction dir = Direction.SOUTH;
				if (lx == R01_BOUNDS[0] + 1) dir = Direction.EAST;
				else if (lx == R01_BOUNDS[1] - 1) dir = Direction.WEST;
				else if (lz == R02_BOUNDS[3] - 1) dir = Direction.NORTH;
				yield Level6Blocks.L6_TAR_PIPE_BUNDLE.defaultBlockState().setValue(Level6FacingBlock.FACING, dir);
			}
			case CABLE_GUTTER -> {
				Direction dir = (lx == R02_BOUNDS[0] + 1) ? Direction.EAST : Direction.NORTH;
				yield Level6Blocks.L6_CABLE_GUTTER.defaultBlockState().setValue(Level6FacingBlock.FACING, dir);
			}
			default -> Blocks.AIR.defaultBlockState();
		};
	}

	/** Count of distinct multi-block prop instances placed in a given B04 room. */
	static int propGroupCount(Level6Layout.SpaceId space) {
		return switch (space) {
			case BOILER_AIRLOCK -> 4;
			case TAR_VALVE_CHAMBER -> 5;
			case FALLEN_LAMP_CROSSING -> 4;
			default -> 0;
		};
	}

	static int[] roomBounds(Level6Layout.SpaceId space) {
		return switch (space) {
			case BOILER_AIRLOCK -> R01_BOUNDS;
			case TAR_VALVE_CHAMBER -> R02_BOUNDS;
			case FALLEN_LAMP_CROSSING -> R03_BOUNDS;
			default -> null;
		};
	}
}
