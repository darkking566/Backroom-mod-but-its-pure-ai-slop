package dev.noclip.backrooms.level6;

import dev.noclip.backrooms.level6.Level6MidTarBuilder.Part;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Batch B05: Middle-to-Upper vertical hub and first 2 Anechoic Silent Hall spaces:
 * <ul>
 *   <li>#04 {@link Level6Layout.SpaceId#EERIE_STAIRWELL_UP}: climate-graded switchback stairwell rising from y=42 out onto the tundra (y=76..80).</li>
 *   <li>#05 {@link Level6Layout.SpaceId#BLOCKED_OFF_HALL}: timber &amp; barbed-wire barricade hall ({@code we blocked it off}).</li>
 *   <li>#06 {@link Level6Layout.SpaceId#ANECHOIC_OBSERVATION_ROOM}: 3D acoustic-wedge anechoic chamber with oscilloscope desk &amp; reel-to-reel rack.</li>
 * </ul>
 */
final class Level6MidB05Builder {
	static final int FLOOR_Y = Level6Layout.MID_FLOOR_Y; // 42
	static final int CEIL_Y = Level6Layout.MID_CEIL_Y;   // 46
	static final int ROOF_Y = CEIL_Y + 1;                // 47

	static final int[] R04_BOUNDS = {75, 83, 46, 56};   // 7x9 interior stairwell shaft
	static final int[] R05_BOUNDS = {77, 83, 100, 114}; // 5x13 interior blocked hall
	static final int[] R06_BOUNDS = {89, 98, 102, 111}; // 8x8 interior anechoic observation room

	private record PropCell(BlockKind kind, Direction facing, int partIdx) {
	}

	enum BlockKind {
		BARRICADE,
		RECORDER_DESK,
		REEL_RACK,
		FOAM_BALE,
		EXPEDITION_PACK,
		VALVE_STATION,
		SUPPLY_CART,
		BREAKER_CABINET,
		TAR_DRUMS
	}

	private static final Map<BlockPos, PropCell> PROP_CELLS = buildProps();

	private Level6MidB05Builder() {
	}

	private static Map<BlockPos, PropCell> buildProps() {
		Map<BlockPos, PropCell> map = new HashMap<>();

		// #04 EERIE_STAIRWELL_UP ground & mid landing props (4 groups)
		putBig(map, BlockKind.EXPEDITION_PACK, 1, 2, 1, 76, FLOOR_Y + 1, 48, Direction.NORTH);
		putBig(map, BlockKind.VALVE_STATION, 2, 1, 2, 81, FLOOR_Y + 1, 47, Direction.NORTH);
		putBig(map, BlockKind.SUPPLY_CART, 1, 2, 1, 82, FLOOR_Y + 1, 52, Direction.NORTH);
		putBig(map, BlockKind.EXPEDITION_PACK, 1, 2, 1, 76, FLOOR_Y + 13, 48, Direction.NORTH);

		// #05 BLOCKED_OFF_HALL props (5 groups)
		putBig(map, BlockKind.BARRICADE, 3, 1, 2, 79, FLOOR_Y + 1, 107, Direction.NORTH);
		putBig(map, BlockKind.BREAKER_CABINET, 1, 2, 2, 78, FLOOR_Y + 1, 103, Direction.NORTH);
		putBig(map, BlockKind.EXPEDITION_PACK, 1, 2, 1, 82, FLOOR_Y + 1, 110, Direction.NORTH);
		putBig(map, BlockKind.TAR_DRUMS, 2, 1, 1, 78, FLOOR_Y + 1, 112, Direction.NORTH);
		putBig(map, BlockKind.FOAM_BALE, 2, 1, 1, 80, FLOOR_Y + 1, 113, Direction.NORTH);

		// #06 ANECHOIC_OBSERVATION_ROOM props (4 groups)
		putBig(map, BlockKind.RECORDER_DESK, 3, 1, 2, 92, FLOOR_Y + 1, 103, Direction.NORTH);
		putBig(map, BlockKind.REEL_RACK, 1, 1, 2, 97, FLOOR_Y + 1, 106, Direction.WEST);
		putBig(map, BlockKind.FOAM_BALE, 2, 1, 1, 95, FLOOR_Y + 1, 110, Direction.NORTH);
		putBig(map, BlockKind.EXPEDITION_PACK, 1, 2, 1, 90, FLOOR_Y + 1, 108, Direction.NORTH);

		return map;
	}

	private static void putBig(Map<BlockPos, PropCell> map, BlockKind kind, int w, int d, int h,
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

	static boolean inBox(int lx, int lz, int[] b) {
		return lx >= b[0] && lx <= b[1] && lz >= b[2] && lz <= b[3];
	}

	/** Short branch corridor linking South spine (x=83) east to #06 ANECHOIC_OBSERVATION_ROOM (x=89). */
	static boolean inBranchToRoom06(int lx, int lz) {
		return lx >= 83 && lx <= 89 && lz >= 103 && lz <= 105;
	}

	static boolean ownsColumn(int lx, int y, int lz) {
		if (inBox(lx, lz, R04_BOUNDS) && y >= FLOOR_Y && y <= Level6Layout.UPPER_BASE_Y + 5) return true;
		if (y >= FLOOR_Y && y <= ROOF_Y) {
			return inBox(lx, lz, R05_BOUNDS) || inBox(lx, lz, R06_BOUNDS) || inBranchToRoom06(lx, lz);
		}
		return false;
	}

	static boolean isWalkableMiddle(int lx, int lz) {
		if (lz == R04_BOUNDS[3] && lx >= 78 && lx <= 80) return true;
		if ((lz == R05_BOUNDS[2] || lz == R05_BOUNDS[3]) && lx >= 79 && lx <= 81) return true;
		if ((lx == R05_BOUNDS[0] || lx == R05_BOUNDS[1] || lx == R06_BOUNDS[0]) && lz >= 103 && lz <= 105) return true;
		return (lx > R04_BOUNDS[0] && lx < R04_BOUNDS[1] && lz > R04_BOUNDS[2] && lz < R04_BOUNDS[3])
				|| (lx > R05_BOUNDS[0] && lx < R05_BOUNDS[1] && lz > R05_BOUNDS[2] && lz < R05_BOUNDS[3])
				|| (lx > R06_BOUNDS[0] && lx < R06_BOUNDS[1] && lz > R06_BOUNDS[2] && lz < R06_BOUNDS[3])
				|| inBranchToRoom06(lx, lz);
	}

	static int[] roomBounds(Level6Layout.SpaceId space) {
		return switch (space) {
			case EERIE_STAIRWELL_UP -> R04_BOUNDS;
			case BLOCKED_OFF_HALL -> R05_BOUNDS;
			case ANECHOIC_OBSERVATION_ROOM -> R06_BOUNDS;
			default -> null;
		};
	}

	static int propGroupCount(Level6Layout.SpaceId space) {
		return switch (space) {
			case EERIE_STAIRWELL_UP -> 4;
			case BLOCKED_OFF_HALL -> 5;
			case ANECHOIC_OBSERVATION_ROOM -> 4;
			default -> 0;
		};
	}

	/** Pure registry-free Part query for automated voxel richness auditing. */
	static Part partAt(long seed, int x, int y, int z) {
		int lx = Level6Layout.localCoord(x);
		int lz = Level6Layout.localCoord(z);
		if (inBox(lx, lz, R04_BOUNDS)) return room04Part(seed, lx, y, lz);
		if (inBox(lx, lz, R05_BOUNDS)) return room05Part(seed, lx, y, lz);
		if (inBox(lx, lz, R06_BOUNDS)) return room06Part(seed, lx, y, lz);
		if (inBranchToRoom06(lx, lz)) return branchPart(lx, y, lz);
		return Part.ROCK;
	}

	private static Part room04Part(long seed, int lx, int y, int lz) {
		int[] b = R04_BOUNDS;
		int topY = Level6Layout.UPPER_BASE_Y + 4; // 80 (bunker emerges 4 blocks above tundra base 76)
		if (y < FLOOR_Y || y > topY) return y > topY ? Part.AIR : Part.ROCK;
		boolean onWall = lx == b[0] || lx == b[1] || lz == b[2] || lz == b[3];

		// Ground entrance from South spine (lz == 56) & Tundra bunker exit (lz == 46, y=77..79)
		boolean midDoor = lz == b[3] && lx >= 78 && lx <= 80 && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 3;
		boolean topDoor = lz == b[2] && lx >= 78 && lx <= 80 && y >= Level6Layout.UPPER_BASE_Y + 1 && y <= Level6Layout.UPPER_BASE_Y + 3;
		if (midDoor || topDoor) return Part.AIR;

		if (y == topY) return Part.FROST_CONCRETE;
		if (y == FLOOR_Y) {
			if (lx == 79 || lz == 51) return Part.GRATE_FLOOR;
			if (lx == 77 || lx == 81) return Part.DRAIN_GRATE;
			return Part.OIL_FLOOR;
		}
		if (onWall) {
			// Climate transition: humid tar lower half -> frost-encrusted concrete upper half!
			if (y >= 60) return Part.FROST_CONCRETE;
			if (y == FLOOR_Y + 1) return Part.RIVETED_SKIRT;
			return (lx + lz + y) % 4 == 0 ? Part.TAR_SEEP_WALL : Part.MOLDY_PLASTER;
		}

		PropCell prop = PROP_CELLS.get(new BlockPos(lx, y, lz));
		if (prop != null) return Part.PROP_CART; // non-full-cube multi-part prop classification

		// Switchback perimeter concrete staircase climbing from y=43 to y=76 along inner walls
		int dy = y - FLOOR_Y;
		if (dy >= 1 && dy <= 34) {
			int step = (dy - 1) % 12;
			// East flight (steps 0..5 going north), North landing (step 5), West flight (steps 6..11 going south)
			if (step <= 5 && lx == b[1] - 1 && lz == (b[3] - 2 - step)) return Part.CONCRETE_WAINSCOT;
			if (step == 5 && (lx >= b[0] + 2 && lx <= b[1] - 2) && lz == b[2] + 1) return Part.GRATE_FLOOR;
			if (step >= 6 && lx == b[0] + 1 && lz == (b[2] + 2 + (step - 6))) return Part.CONCRETE_WAINSCOT;
			if (step == 11 && (lx >= b[0] + 2 && lx <= b[1] - 2) && lz == b[3] - 1) return Part.GRATE_FLOOR;
			// Central iron-bar handrail cage around stairwell core
			if ((lx == 78 || lx == 80) && (lz == 49 || lz == 53)) return Part.LADDER;
		}
		// Ground-level 3D relief: beams, pipes, dangling lamp, sludge & cable gutter
		if (y == CEIL_Y) {
			if (lx == 77 || lx == 81) return Part.CEILING_BEAM;
			if (lx == 79 && lz == 51) return Part.DANGLING_LAMP;
		}
		if (y == FLOOR_Y + 3 && (lx == b[0] + 1 || lx == b[1] - 1) && lz >= 49 && lz <= 54) {
			return Part.TAR_PIPE_BUNDLE;
		}
		if (y == FLOOR_Y + 1) {
			if (lz == b[2] + 1 && lx >= 77 && lx <= 80) return Part.CABLE_GUTTER;
			if ((lx == 78 && lz == 52) || (lx == 80 && lz == 50) || (lx == 78 && lz == 54)) return Part.TAR_SLUDGE;
			if ((lx == 80 && lz == 53) || (lx == 77 && lz == 51)) return Part.SHATTERED_DEBRIS;
		}
		return Part.AIR;
	}

	private static Part room05Part(long seed, int lx, int y, int lz) {
		int[] b = R05_BOUNDS;
		boolean onWall = lx == b[0] || lx == b[1] || lz == b[2] || lz == b[3];
		boolean northDoor = lz == b[2] && lx >= 79 && lx <= 81 && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 3;
		boolean southDoor = lz == b[3] && lx >= 79 && lx <= 81 && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 3;
		boolean eastBranch = lx == b[1] && lz >= 103 && lz <= 105 && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 3;
		boolean westBranch = lx == b[0] && lz >= 103 && lz <= 105 && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 3;
		if (northDoor || southDoor || eastBranch || westBranch) return Part.AIR;

		if (y == ROOF_Y) return Part.CEILING_SLAB;
		if (y == FLOOR_Y) {
			if (lx == 80) return Part.GRATE_FLOOR;
			if (lx == 79 || lx == 81) return (lz % 3 == 0) ? Part.DRAIN_GRATE : Part.OIL_FLOOR;
			return Part.OIL_FLOOR;
		}
		if (onWall) {
			if (y == FLOOR_Y + 1) return Part.CONCRETE_WAINSCOT;
			if (y == FLOOR_Y + 2 && (lz % 2 == 0)) return Part.TAR_PIPE_BUNDLE; // 3D acoustic/pipe relief on walls
			return (lx + lz + y) % 5 == 0 ? Part.MOLDY_PLASTER : Part.CORRIDOR_CONCRETE;
		}

		PropCell prop = PROP_CELLS.get(new BlockPos(lx, y, lz));
		if (prop != null) return Part.PROP_CART;

		if (y == CEIL_Y) {
			if (lz % 3 == 0) return Part.CEILING_BEAM;
			if (lx == 80 && (lz == 102 || lz == 106 || lz == 110)) return Part.DANGLING_LAMP;
		}
		if (y == FLOOR_Y + 3 && (lx == b[0] + 1 || lx == b[1] - 1) && lz >= 101 && lz <= 113 && lz != 107) {
			return Part.TAR_PIPE_BUNDLE;
		}
		if (y == FLOOR_Y + 1) {
			if ((lx == b[0] + 1 || lx == b[1] - 1) && lz >= 101 && lz <= 111 && lz != 107) return Part.CABLE_GUTTER;
			if ((lx == 79 && lz == 102) || (lx == 81 && lz == 105) || (lx == 80 && lz == 109) || (lx == 79 && lz == 110)) {
				return Part.SHATTERED_DEBRIS;
			}
			if ((lx == 81 && lz == 102) || (lx == 79 && lz == 106) || (lx == 81 && lz == 109)) return Part.TAR_SLUDGE;
		}
		return Part.AIR;
	}

	private static Part room06Part(long seed, int lx, int y, int lz) {
		int[] b = R06_BOUNDS;
		boolean onWall = lx == b[0] || lx == b[1] || lz == b[2] || lz == b[3];
		boolean westDoor = lx == b[0] && lz >= 103 && lz <= 105 && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 3;
		if (westDoor) return Part.AIR;

		if (y == ROOF_Y) return Part.CEILING_SLAB;
		if (y == FLOOR_Y) {
			if (lx == 93 || lz == 106) return Part.DRAIN_GRATE;
			return Part.GRATE_FLOOR; // Suspended anechoic steel mesh floor across entire chamber
		}
		if (onWall) {
			// Observation window along west wall south of door (z=107..109, y=44..45)
			if (lx == b[0] && lz >= 107 && lz <= 109 && (y == FLOOR_Y + 2 || y == FLOOR_Y + 3)) {
				return Part.LADDER; // rendered as tinted observation glass in blockAt
			}
			// 3D acoustic pyramid wedges lining all 4 walls!
			return Part.TAR_PIPE_BUNDLE; // non-full-cube 3D wedge classification (rendered as L6_ANECHOIC_WEDGE)
		}

		PropCell prop = PROP_CELLS.get(new BlockPos(lx, y, lz));
		if (prop != null) return Part.PROP_CART;

		if (y == CEIL_Y) {
			if (lx == 92 || lx == 95 || lz == 105 || lz == 108) return Part.CEILING_BEAM;
			if (lx == 93 && lz == 106) return Part.DANGLING_LAMP;
		}
		if (y == FLOOR_Y + 1) {
			if (lz == b[3] - 1 && lx >= 91 && lx <= 94) return Part.CABLE_GUTTER;
			if (lx == b[0] + 1 && lz >= 106 && lz <= 107) return Part.CABLE_GUTTER;
			if ((lx == 91 && lz == 105) || (lx == 95 && lz == 107)) return Part.SHATTERED_DEBRIS;
		}
		return Part.AIR;
	}

	private static Part branchPart(int lx, int y, int lz) {
		if (y == ROOF_Y) return Part.CEILING_SLAB;
		if (y == FLOOR_Y) return Part.GRATE_FLOOR;
		if (lz == 103 || lz == 105) {
			// corridor walls are handled by rock/shell, keep interior open on z=104 and walls on 103/105
			return lz == 104 ? Part.AIR : (y == FLOOR_Y + 1 ? Part.CONCRETE_WAINSCOT : Part.CORRIDOR_CONCRETE);
		}
		if (y == CEIL_Y && lx == 86) return Part.CEILING_BEAM;
		if (y == FLOOR_Y + 1 && lx == 85) return Part.CABLE_GUTTER;
		return Part.AIR;
	}

	static BlockState blockAt(long seed, int x, int y, int z) {
		int lx = Level6Layout.localCoord(x);
		int lz = Level6Layout.localCoord(z);

		// Multi-block 3D props
		PropCell prop = PROP_CELLS.get(new BlockPos(lx, y, lz));
		if (prop != null) {
			Level6BigBlock block = switch (prop.kind()) {
				case BARRICADE -> (Level6BigBlock) Level6Blocks.L6_WOOD_WIRE_BARRICADE;
				case RECORDER_DESK -> (Level6BigBlock) Level6Blocks.L6_ANECHOIC_RECORDER_DESK;
				case REEL_RACK -> (Level6BigBlock) Level6Blocks.L6_REEL_TAPE_RACK;
				case FOAM_BALE -> (Level6BigBlock) Level6Blocks.L6_FOAM_BALE_STACK;
				case EXPEDITION_PACK -> (Level6BigBlock) Level6Blocks.L6_EXPEDITION_PACK;
				case VALVE_STATION -> (Level6BigBlock) Level6Blocks.L6_TAR_VALVE_STATION;
				case SUPPLY_CART -> (Level6BigBlock) Level6Blocks.L6_OVERTURNED_SUPPLY_CART;
				case BREAKER_CABINET -> (Level6BigBlock) Level6Blocks.L6_BURNT_BREAKER_CABINET;
				case TAR_DRUMS -> (Level6BigBlock) Level6Blocks.L6_TAR_DRUMS;
			};
			return block.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, prop.facing())
					.setValue(Level6BigBlock.PART, prop.partIdx());
		}

		// Special architectural overrides for #06 Anechoic Chamber walls & observation glass
		if (inBox(lx, lz, R06_BOUNDS) && y >= FLOOR_Y + 1 && y <= CEIL_Y) {
			int[] b = R06_BOUNDS;
			boolean onWall = lx == b[0] || lx == b[1] || lz == b[2] || lz == b[3];
			boolean westDoor = lx == b[0] && lz >= 103 && lz <= 105 && y <= FLOOR_Y + 3;
			if (onWall && !westDoor) {
				// Solid corner pilasters prevent perpendicular 3D acoustic wedges from clipping into each other!
				if ((lx == b[0] || lx == b[1]) && (lz <= b[2] + 1 || lz >= b[3] - 1)) {
					return Level6Blocks.L6_MONOLITH_BASALT.defaultBlockState();
				}
				if ((lz == b[2] || lz == b[3]) && (lx <= b[0] + 1 || lx >= b[1] - 1)) {
					return Level6Blocks.L6_MONOLITH_BASALT.defaultBlockState();
				}
				if (lx == b[0] && lz >= 107 && lz <= 109 && (y == FLOOR_Y + 2 || y == FLOOR_Y + 3)) {
					return Blocks.TINTED_GLASS.defaultBlockState();
				}
				Direction face = Direction.NORTH;
				if (lx == b[0]) face = Direction.EAST;
				else if (lx == b[1]) face = Direction.WEST;
				else if (lz == b[2]) face = Direction.SOUTH;
				return Level6Blocks.L6_ANECHOIC_WEDGE.defaultBlockState().setValue(Level6FacingBlock.FACING, face);
			}
		}
		// #04 Bunker headhouse corner buttresses & dark basalt door frame on Upper Tundra (y >= 76)
		if (inBox(lx, lz, R04_BOUNDS) && y >= Level6Layout.UPPER_BASE_Y + 1 && y <= Level6Layout.UPPER_BASE_Y + 4) {
			int[] b = R04_BOUNDS;
			boolean isCorner = (lx == b[0] || lx == b[1]) && (lz == b[2] || lz == b[3]);
			boolean isDoorFrame = lz == b[2] && (lx == 77 || lx == 81);
			if (isCorner || isDoorFrame) {
				return Level6Blocks.L6_MONOLITH_BASALT.defaultBlockState();
			}
		}

		// #05 Blocked Hall acoustic wedges along walls at mid-height
		if (inBox(lx, lz, R05_BOUNDS) && y == FLOOR_Y + 2 && (lx == R05_BOUNDS[0] || lx == R05_BOUNDS[1]) && (lz % 2 == 0)) {
			Direction face = lx == R05_BOUNDS[0] ? Direction.EAST : Direction.WEST;
			return Level6Blocks.L6_ANECHOIC_WEDGE.defaultBlockState().setValue(Level6FacingBlock.FACING, face);
		}

		// #04 Stairwell switchback stairs + central iron-bar cage
		if (inBox(lx, lz, R04_BOUNDS) && y > FLOOR_Y && y < Level6Layout.UPPER_BASE_Y + 4) {
			int[] b = R04_BOUNDS;
			if ((lx == 78 || lx == 80) && (lz == 49 || lz == 53)) {
				return Blocks.IRON_BARS.defaultBlockState();
			}
			int dy = y - FLOOR_Y;
			if (dy >= 1 && dy <= 34) {
				int step = (dy - 1) % 12;
				if (step <= 5 && lx == b[1] - 1 && lz == (b[3] - 2 - step)) {
					return Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
				}
				if (step >= 6 && lx == b[0] + 1 && lz == (b[2] + 2 + (step - 6))) {
					return Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
				}
			}
		}

		Part part = partAt(seed, x, y, z);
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
			case TAR_SLUDGE -> Level6Blocks.L6_TAR_SLUDGE_LAYER.defaultBlockState();
			case SHATTERED_DEBRIS -> Level6Blocks.L6_SHATTERED_LAMP_DEBRIS.defaultBlockState();
			case CEILING_BEAM -> Level6Blocks.L6_CEILING_BEAM.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, (lx == 77 || lx == 81 || lx == 92 || lx == 95) ? Direction.EAST : Direction.NORTH);
			case DANGLING_LAMP -> Level6Blocks.L6_DANGLING_FLUORESCENT.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, Direction.NORTH);
			case TAR_PIPE_BUNDLE -> Level6Blocks.L6_TAR_PIPE_BUNDLE.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, lx <= 79 ? Direction.EAST : Direction.WEST);
			case CABLE_GUTTER -> Level6Blocks.L6_CABLE_GUTTER.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, Direction.NORTH);
			default -> Blocks.AIR.defaultBlockState();
		};
	}
}
