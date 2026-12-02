package dev.noclip.backrooms.level6;

import dev.noclip.backrooms.level6.Level6MidTarBuilder.Part;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Batch B06: Hand-drawn map narrative spaces &amp; Level 6.1 tripwire cable exit:
 * <ul>
 *   <li>#07 {@link Level6Layout.SpaceId#LOST_SQUAD_CAMP}: stained sleeping bag, camp stove, expedition pack &amp; blood-smeared walls.</li>
 *   <li>#08 {@link Level6Layout.SpaceId#SHIFTING_DEAD_END}: slide rail tracks, missing mapper's stool &amp; desperate map notes, offset side seam.</li>
 *   <li>#09 {@link Level6Layout.SpaceId#TRIPWIRE_CABLE_HALL}: collapsed ceiling cable bridge, tangled reel/snack clues &amp; floor tripwire cables (accidental trip -&gt; {@code "6.1"}).</li>
 * </ul>
 */
final class Level6MidB06Builder {
	static final int FLOOR_Y = Level6Layout.MID_FLOOR_Y; // 42
	static final int CEIL_Y = Level6Layout.MID_CEIL_Y;   // 46
	static final int ROOF_Y = CEIL_Y + 1;                // 47

	static final int[] R07_BOUNDS = {63, 72, 102, 111}; // 8x8 interior (west off #05)
	static final int[] R08_BOUNDS = {46, 53, 55, 68};   // 6x12 interior (north off #03)
	static final int[] R09_BOUNDS = {107, 112, 55, 66}; // 4x10 interior (north off #02)

	enum PropKind {
		SLEEPING_BAG,
		CAMP_STOVE,
		SLIDE_RAIL,
		MAPPER_STOOL,
		CABLE_TRAY,
		CABLE_REEL,
		EXPEDITION_PACK,
		FOAM_BALE,
		BREAKER_CABINET,
		TAR_DRUMS
	}

	private record PropCell(PropKind kind, Direction facing, int partIdx) {
	}

	private static final Map<BlockPos, PropCell> PROP_CELLS = buildProps();

	private Level6MidB06Builder() {
	}

	private static Map<BlockPos, PropCell> buildProps() {
		Map<BlockPos, PropCell> map = new HashMap<>();

		// #07 LOST_SQUAD_CAMP (interior x=64..71, z=103..110) -> 4 groups
		putBig(map, PropKind.SLEEPING_BAG, 1, 2, 1, 65, FLOOR_Y + 1, 108, Direction.NORTH);
		putBig(map, PropKind.CAMP_STOVE, 1, 2, 1, 67, FLOOR_Y + 1, 107, Direction.NORTH);
		putBig(map, PropKind.EXPEDITION_PACK, 1, 2, 1, 64, FLOOR_Y + 1, 104, Direction.NORTH);
		putBig(map, PropKind.FOAM_BALE, 2, 1, 1, 68, FLOOR_Y + 1, 103, Direction.NORTH);

		// #08 SHIFTING_DEAD_END (interior x=47..52, z=56..67) -> 4 groups
		putBig(map, PropKind.SLIDE_RAIL, 2, 2, 1, 49, FLOOR_Y + 1, 58, Direction.NORTH);
		putBig(map, PropKind.MAPPER_STOOL, 2, 1, 1, 47, FLOOR_Y + 1, 56, Direction.NORTH);
		putBig(map, PropKind.BREAKER_CABINET, 1, 2, 2, 52, FLOOR_Y + 1, 62, Direction.NORTH);
		putBig(map, PropKind.TAR_DRUMS, 2, 1, 1, 47, FLOOR_Y + 1, 65, Direction.NORTH);

		// #09 TRIPWIRE_CABLE_HALL (interior x=108..111, z=56..65) -> 4 groups
		putBig(map, PropKind.CABLE_TRAY, 2, 1, 3, 108, FLOOR_Y + 1, 57, Direction.NORTH);
		putBig(map, PropKind.CABLE_REEL, 2, 2, 1, 110, FLOOR_Y + 1, 56, Direction.NORTH);
		putBig(map, PropKind.BREAKER_CABINET, 1, 2, 2, 108, FLOOR_Y + 1, 62, Direction.NORTH);
		putBig(map, PropKind.EXPEDITION_PACK, 1, 2, 1, 111, FLOOR_Y + 1, 63, Direction.NORTH);

		return map;
	}

	private static void putBig(Map<BlockPos, PropCell> map, PropKind kind, int w, int d, int h,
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

	static boolean inBranchTo07(int lx, int lz) {
		return lx >= 72 && lx <= 77 && lz >= 103 && lz <= 105;
	}

	static boolean inBranchTo08(int lx, int lz) {
		return lx >= 49 && lx <= 51 && lz >= 68 && lz <= 74;
	}

	static boolean inBranchTo09(int lx, int lz) {
		return lx >= 108 && lx <= 111 && lz >= 66 && lz <= 72;
	}

	static boolean ownsColumn(int lx, int y, int lz) {
		if (y < FLOOR_Y || y > ROOF_Y) return false;
		return inBox(lx, lz, R07_BOUNDS) || inBox(lx, lz, R08_BOUNDS) || inBox(lx, lz, R09_BOUNDS)
				|| inBranchTo07(lx, lz) || inBranchTo08(lx, lz) || inBranchTo09(lx, lz);
	}

	static boolean isWalkableMiddle(int lx, int lz) {
		if (lx == R07_BOUNDS[1] && lz >= 103 && lz <= 105) return true;
		if (lz == R08_BOUNDS[3] && lx >= 49 && lx <= 51) return true;
		if (lz == R09_BOUNDS[3] && lx >= 109 && lx <= 110) return true;
		return (lx > R07_BOUNDS[0] && lx < R07_BOUNDS[1] && lz > R07_BOUNDS[2] && lz < R07_BOUNDS[3])
				|| (lx > R08_BOUNDS[0] && lx < R08_BOUNDS[1] && lz > R08_BOUNDS[2] && lz < R08_BOUNDS[3])
				|| (lx > R09_BOUNDS[0] && lx < R09_BOUNDS[1] && lz > R09_BOUNDS[2] && lz < R09_BOUNDS[3])
				|| (inBranchTo07(lx, lz) && lz == 104)
				|| (inBranchTo08(lx, lz) && lx == 50)
				|| (inBranchTo09(lx, lz) && (lx == 109 || lx == 110));
	}

	static int[] roomBounds(Level6Layout.SpaceId space) {
		return switch (space) {
			case LOST_SQUAD_CAMP -> R07_BOUNDS;
			case SHIFTING_DEAD_END -> R08_BOUNDS;
			case TRIPWIRE_CABLE_HALL -> R09_BOUNDS;
			default -> null;
		};
	}

	static int propGroupCount(Level6Layout.SpaceId space) {
		return switch (space) {
			case LOST_SQUAD_CAMP, SHIFTING_DEAD_END, TRIPWIRE_CABLE_HALL -> 4;
			default -> 0;
		};
	}

	static Part partAt(long seed, int x, int y, int z) {
		int lx = Level6Layout.localCoord(x);
		int lz = Level6Layout.localCoord(z);
		if (inBox(lx, lz, R07_BOUNDS)) return room07Part(seed, lx, y, lz);
		if (inBox(lx, lz, R08_BOUNDS)) return room08Part(seed, lx, y, lz);
		if (inBox(lx, lz, R09_BOUNDS)) return room09Part(seed, lx, y, lz);
		if (inBranchTo07(lx, lz)) return ewBranchPart(lx, y, lz, 104);
		if (inBranchTo08(lx, lz)) return nsBranchPart(lx, y, lz, 50, 50);
		if (inBranchTo09(lx, lz)) return nsBranchPart(lx, y, lz, 109, 110);
		return Part.ROCK;
	}

	private static Part room07Part(long seed, int lx, int y, int lz) {
		int[] b = R07_BOUNDS;
		boolean onWall = lx == b[0] || lx == b[1] || lz == b[2] || lz == b[3];
		boolean eastDoor = lx == b[1] && lz >= 103 && lz <= 105 && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 3;
		if (eastDoor) return Part.AIR;

		if (y == ROOF_Y) return Part.CEILING_SLAB;
		if (y == FLOOR_Y) {
			if (lx == 68 || lz == 106) return Part.DRAIN_GRATE;
			if (lx >= 66 && lx <= 70 && lz >= 104 && lz <= 107) return Part.GRATE_FLOOR;
			return Part.OIL_FLOOR;
		}
		if (onWall) {
			if (y == FLOOR_Y + 1) return Part.CONCRETE_WAINSCOT;
			if ((lx + lz + y) % 4 == 0) return Part.TAR_SEEP_WALL;
			return (lx + lz) % 3 == 0 ? Part.MOLDY_PLASTER : Part.CORRIDOR_CONCRETE;
		}

		if (PROP_CELLS.containsKey(new BlockPos(lx, y, lz))) return Part.PROP_CART;

		if (y == CEIL_Y) {
			if (lx == 66 || lx == 70 || lz == 105 || lz == 109) return Part.CEILING_BEAM;
			if (lx == 68 && lz == 107) return Part.DANGLING_LAMP;
		}
		if (y == FLOOR_Y + 3 && (lx == b[0] + 1 || lz == b[3] - 1) && lx >= 64 && lx <= 71 && lz >= 104 && lz <= 110) {
			return Part.TAR_PIPE_BUNDLE;
		}
		if (y == FLOOR_Y + 1) {
			if (lx == b[0] + 1 && lz >= 106 && lz <= 109) return Part.CABLE_GUTTER;
			if ((lx == 69 && lz == 108) || (lx == 70 && lz == 109) || (lx == 66 && lz == 105) || (lx == 70 && lz == 105)) {
				return Part.TAR_SLUDGE;
			}
			if ((lx == 68 && lz == 109) || (lx == 66 && lz == 106) || (lx == 69 && lz == 107) || (lx == 71 && lz == 108)) {
				return Part.SHATTERED_DEBRIS;
			}
		}
		return Part.AIR;
	}

	private static Part room08Part(long seed, int lx, int y, int lz) {
		int[] b = R08_BOUNDS;
		boolean onWall = lx == b[0] || lx == b[1] || lz == b[2] || lz == b[3];
		boolean southDoor = lz == b[3] && lx >= 49 && lx <= 51 && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 3;
		if (southDoor) return Part.AIR;

		if (y == ROOF_Y) return Part.CEILING_SLAB;
		if (y == FLOOR_Y) {
			if (lx == 49 || lx == 50) return Part.GRATE_FLOOR;
			if (lz % 3 == 0) return Part.DRAIN_GRATE;
			return Part.OIL_FLOOR;
		}
		if (onWall) {
			if (y == FLOOR_Y + 1) return Part.RIVETED_SKIRT;
			if (y == FLOOR_Y + 2 && (lz % 2 == 0)) return Part.TAR_PIPE_BUNDLE; // rendered as acoustic wedge/rail relief
			return (lz % 3 == 0) ? Part.CONCRETE_WAINSCOT : Part.CORRIDOR_CONCRETE;
		}

		if (PROP_CELLS.containsKey(new BlockPos(lx, y, lz))) return Part.PROP_CART;

		if (y == CEIL_Y) {
			if (lz % 2 == 0) return Part.CEILING_BEAM; // heavy overhead steel slide-gate tracks!
			if (lx == 50 && (lz == 59 || lz == 65)) return Part.DANGLING_LAMP;
		}
		if (y == FLOOR_Y + 3 && (lx == b[0] + 1 || lx == b[1] - 1) && lz >= 57 && lz <= 66) {
			return Part.CABLE_GUTTER; // upper mechanical guide rail instead of rusty tar pipes!
		}
		if (y == FLOOR_Y + 1) {
			if (lx == b[0] + 1 && lz >= 58 && lz <= 64) return Part.CABLE_GUTTER;
			if ((lx == 48 && lz == 61) || (lx == 51 && lz == 60) || (lx == 49 && lz == 64) || (lx == 51 && lz == 66)) {
				return Part.SHATTERED_DEBRIS;
			}
			if ((lx == 51 && lz == 57) || (lx == 48 && lz == 63)) return Part.TAR_SLUDGE;
		}
		return Part.AIR;
	}

	private static Part room09Part(long seed, int lx, int y, int lz) {
		int[] b = R09_BOUNDS;
		boolean onWall = lx == b[0] || lx == b[1] || lz == b[2] || lz == b[3];
		boolean southDoor = lz == b[3] && lx >= 109 && lx <= 110 && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 3;
		if (southDoor) return Part.AIR;

		if (y == ROOF_Y) return Part.CEILING_SLAB;
		if (y == FLOOR_Y) {
			if (lx == 109 || lx == 110) return (lz % 2 == 0) ? Part.DRAIN_GRATE : Part.GRATE_FLOOR;
			return Part.OIL_FLOOR;
		}
		if (onWall) {
			if (y == FLOOR_Y + 1) return Part.CONCRETE_WAINSCOT;
			if ((lx + lz + y) % 4 == 0) return Part.TAR_SEEP_WALL;
			return (lx + lz) % 3 == 0 ? Part.MOLDY_PLASTER : Part.CORRIDOR_CONCRETE;
		}

		if (PROP_CELLS.containsKey(new BlockPos(lx, y, lz))) return Part.PROP_CART;

		if (y == CEIL_Y) {
			if (lz % 3 == 0) return Part.CEILING_BEAM;
			if (lx == 109 && (lz == 60 || lz == 64)) return Part.DANGLING_LAMP;
		}
		if (y == FLOOR_Y + 3 && (lx == b[0] + 1 || lx == b[1] - 1) && lz >= 58 && lz <= 64) {
			return Part.TAR_PIPE_BUNDLE;
		}
		if (y == FLOOR_Y + 1) {
			// High-density 3D tripwire cables across the corridor floor!
			if (lz >= 58 && lz <= 64 && (lx == 109 || lx == 110)) {
				return Part.SHATTERED_DEBRIS; // non-full-cube floor hazard (rendered as L6_TRIPWIRE_CABLES)
			}
			if (lx == b[1] - 1 && lz >= 58 && lz <= 62) return Part.CABLE_GUTTER;
			if (lx == b[0] + 1 && lz >= 59 && lz <= 61) return Part.CABLE_GUTTER;
		}
		return Part.AIR;
	}

	private static Part ewBranchPart(int lx, int y, int lz, int openZ) {
		if (y == ROOF_Y) return Part.CEILING_SLAB;
		if (y == FLOOR_Y) return Part.GRATE_FLOOR;
		if (lz != openZ) return y == FLOOR_Y + 1 ? Part.CONCRETE_WAINSCOT : Part.CORRIDOR_CONCRETE;
		if (y == CEIL_Y && lx == 74) return Part.CEILING_BEAM;
		if (y == FLOOR_Y + 1 && lx == 75) return Part.CABLE_GUTTER;
		return Part.AIR;
	}

	private static Part nsBranchPart(int lx, int y, int lz, int openMinX, int openMaxX) {
		if (y == ROOF_Y) return Part.CEILING_SLAB;
		if (y == FLOOR_Y) return Part.GRATE_FLOOR;
		if (lx < openMinX || lx > openMaxX) return y == FLOOR_Y + 1 ? Part.CONCRETE_WAINSCOT : Part.CORRIDOR_CONCRETE;
		if (y == CEIL_Y && lz == 70) return Part.CEILING_BEAM;
		if (y == FLOOR_Y + 1 && lz == 71) return Part.CABLE_GUTTER;
		return Part.AIR;
	}

	static BlockState blockAt(long seed, int x, int y, int z) {
		int lx = Level6Layout.localCoord(x);
		int lz = Level6Layout.localCoord(z);

		PropCell prop = PROP_CELLS.get(new BlockPos(lx, y, lz));
		if (prop != null) {
			Level6BigBlock block = switch (prop.kind()) {
				case SLEEPING_BAG -> (Level6BigBlock) Level6Blocks.L6_DIRTY_SLEEPING_BAG;
				case CAMP_STOVE -> (Level6BigBlock) Level6Blocks.L6_CAMP_STOVE_KIT;
				case SLIDE_RAIL -> (Level6BigBlock) Level6Blocks.L6_SLIDE_RAIL_STOP;
				case MAPPER_STOOL -> (Level6BigBlock) Level6Blocks.L6_MAPPER_STOOL_NOTES;
				case CABLE_TRAY -> (Level6BigBlock) Level6Blocks.L6_CABLE_TRAY_COLLAPSE;
				case CABLE_REEL -> (Level6BigBlock) Level6Blocks.L6_CABLE_REEL_BOX;
				case EXPEDITION_PACK -> (Level6BigBlock) Level6Blocks.L6_EXPEDITION_PACK;
				case FOAM_BALE -> (Level6BigBlock) Level6Blocks.L6_FOAM_BALE_STACK;
				case BREAKER_CABINET -> (Level6BigBlock) Level6Blocks.L6_BURNT_BREAKER_CABINET;
				case TAR_DRUMS -> (Level6BigBlock) Level6Blocks.L6_TAR_DRUMS;
			};
			return block.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, prop.facing())
					.setValue(Level6BigBlock.PART, prop.partIdx());
		}

		// #09 Tripwire Cable Hall: stagger 3D tripwire cables erratically across the corridor width (no railroad tracks!)
		if (inBox(lx, lz, R09_BOUNDS) && y == FLOOR_Y + 1 && lz >= 58 && lz <= 64
				&& ((lx == 109 && lz % 2 == 0) || (lx == 110 && lz % 2 == 1) || (lx == 108 && lz == 61))) {
			return Level6Blocks.L6_TRIPWIRE_CABLES.defaultBlockState();
		}

		// #08 Shifting Dead End: heavy monolithic basalt vertical guide ribs + riveted steel skirt (distinct from Tar halls!)
		if (inBox(lx, lz, R08_BOUNDS)) {
			if ((lx == R08_BOUNDS[0] || lx == R08_BOUNDS[1]) && (lz % 3 == 0) && y >= FLOOR_Y + 1 && y <= CEIL_Y) {
				return Level6Blocks.L6_MONOLITH_BASALT.defaultBlockState();
			}
			if (y == FLOOR_Y + 2 && (lx == R08_BOUNDS[0] || lx == R08_BOUNDS[1]) && (lz % 2 == 0)) {
				Direction face = lx == R08_BOUNDS[0] ? Direction.EAST : Direction.WEST;
				return Level6Blocks.L6_ANECHOIC_WEDGE.defaultBlockState().setValue(Level6FacingBlock.FACING, face);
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
			case TAR_SLUDGE -> Level6Blocks.L6_TAR_SLUDGE_LAYER.defaultBlockState();
			case SHATTERED_DEBRIS -> Level6Blocks.L6_SHATTERED_LAMP_DEBRIS.defaultBlockState();
			case CEILING_BEAM -> Level6Blocks.L6_CEILING_BEAM.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, (lx == 66 || lx == 70 || lx == 74) ? Direction.EAST : Direction.NORTH);
			case DANGLING_LAMP -> Level6Blocks.L6_DANGLING_FLUORESCENT.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, Direction.NORTH);
			case TAR_PIPE_BUNDLE -> Level6Blocks.L6_TAR_PIPE_BUNDLE.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, (lx == R07_BOUNDS[0] + 1 || lx == R08_BOUNDS[0] + 1 || lx == R09_BOUNDS[0] + 1)
							? Direction.EAST : Direction.WEST);
			case CABLE_GUTTER -> Level6Blocks.L6_CABLE_GUTTER.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, Direction.NORTH);
			default -> Blocks.AIR.defaultBlockState();
		};
	}
}
