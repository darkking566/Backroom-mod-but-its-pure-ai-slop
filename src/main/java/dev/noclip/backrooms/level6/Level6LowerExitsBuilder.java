package dev.noclip.backrooms.level6;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Batch B12: Lower-tier Dual Exits completing all 18 Level 6 spaces:
 * <ul>
 *   <li>#17 {@link Level6Layout.SpaceId#ABYSSAL_CAVE_RIFT_8}: North end of the catwalk — makeshift steel gangplank
 *       bridging the broken catwalk gap into a stalactite &amp; mycelium-draped limestone cave rift leading to Level 8.</li>
 *   <li>#18 {@link Level6Layout.SpaceId#BRIGHT_OCEAN_EXIT_7}: South end of the catwalk — dark barnacle-encrusted wet
 *       stairs turning 90 degrees East into an anomalously bright (light 15) pure-white tiled corridor ending at a
 *       seawater-foaming wooden door leading to Level 7.</li>
 * </ul>
 */
final class Level6LowerExitsBuilder {
	static final int CX = Level6LowerCatwalkBuilder.RIFT_CX; // 84
	static final int CATWALK_Y = Level6Layout.LOWER_CATWALK_Y; // 22
	static final int WHITE_FLOOR_Y = 16;

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	private enum PropKind {
		GANGPLANK,
		PITON_HELMET,
		GIANT_MOLD,
		SEAWATER_DOOR
	}

	private record PropCell(PropKind kind, Direction facing, int partIdx) {
	}

	private static final Map<BlockPos, PropCell> PROPS = buildProps();

	private Level6LowerExitsBuilder() {
	}

	private static Map<BlockPos, PropCell> buildProps() {
		Map<BlockPos, PropCell> map = new HashMap<>();

		// #17 ABYSSAL_CAVE_RIFT_8 props
		// Makeshift steel gangplank (2x3x1) bridging lz=39..41 at y=22 from catwalk to cave ledge
		putBig(map, PropKind.GANGPLANK, 2, 3, 1, CX - 1, CATWALK_Y, 39, Direction.NORTH);
		// Cracked hard-hat & hammered pitons beside cave mouth
		putBig(map, PropKind.PITON_HELMET, 2, 1, 1, CX - 4, CATWALK_Y + 1, 36, Direction.NORTH);
		// Giant abyssal mold colonies flanking the cave entrance
		putBig(map, PropKind.GIANT_MOLD, 2, 2, 2, CX - 6, CATWALK_Y + 1, 32, Direction.EAST);
		putBig(map, PropKind.GIANT_MOLD, 2, 2, 2, CX + 4, CATWALK_Y + 1, 33, Direction.WEST);

		// #18 BRIGHT_OCEAN_EXIT_7: Seawater-foaming wooden double door at far east end of white corridor (lx=95, lz=131..132)
		// Facing WEST: origin (95, 17, 132) -> part 0 at (95, 17, 132), part 1 at (95, 17, 131), part 2 at (95, 18, 132), part 3 at (95, 18, 131)
		putBig(map, PropKind.SEAWATER_DOOR, 2, 1, 2, 95, WHITE_FLOOR_Y + 1, 132, Direction.WEST);

		return map;
	}

	private static void putBig(Map<BlockPos, PropCell> map, PropKind kind, int w, int d, int h,
			int ox, int oy, int oz, Direction facing) {
		int total = w * d * h;
		for (int p = 0; p < total; p++) {
			int x = p % w;
			int z = (p / w) % d;
			int y = p / (w * d);
			BlockPos off = switch (facing) {
				case EAST -> new BlockPos(-z, y, x);
				case SOUTH -> new BlockPos(-x, y, -z);
				case WEST -> new BlockPos(z, y, -x);
				default -> new BlockPos(x, y, z);
			};
			map.put(new BlockPos(ox, oy, oz).offset(off), new PropCell(kind, facing, p));
		}
	}

	static boolean inCaveRift8(int lx, int y, int lz) {
		return y >= 14 && y <= 32 && lx >= 75 && lx <= 93 && lz >= 24 && lz <= 41;
	}

	static boolean inOceanExit7(int lx, int y, int lz) {
		if (y < 15 || y > 29) return false;
		// Wet barnacle stairwell (lx = 80..88, lz = 123..135)
		if (lx >= 80 && lx <= 88 && lz >= 123 && lz <= 135) return true;
		// Anomalous bright white corridor turning East (lx = 87..97, lz = 128..135, y = 15..21)
		return lx >= 87 && lx <= 97 && lz >= 128 && lz <= 135 && y <= 21;
	}

	static boolean owns(int lx, int y, int lz) {
		return inCaveRift8(lx, y, lz) || inOceanExit7(lx, y, lz);
	}

	/** Pure registry-free bounds for richness audit of #18 BRIGHT_OCEAN_EXIT_7. */
	static int[] roomBounds(Level6Layout.SpaceId space) {
		if (space == Level6Layout.SpaceId.BRIGHT_OCEAN_EXIT_7) {
			return new int[] {82, 96, 129, 134};
		}
		return null;
	}

	static int propGroupCount(Level6Layout.SpaceId space) {
		return space == Level6Layout.SpaceId.BRIGHT_OCEAN_EXIT_7 ? 4 : 0;
	}

	/** Pure registry-free part classifier for richness audit of #18 BRIGHT_OCEAN_EXIT_7. */
	static Level6MidTarBuilder.Part partAt(long seed, int lx, int y, int lz) {
		if (PROPS.containsKey(new BlockPos(lx, y, lz))) return Level6MidTarBuilder.Part.PROP_CART;
		if (lx >= 87 && lx <= 96 && lz >= 129 && lz <= 134 && y >= WHITE_FLOOR_Y && y <= WHITE_FLOOR_Y + 4) {
			if (y == WHITE_FLOOR_Y && (lz == 131 || lz == 132) && (lx == 89 || lx == 91 || lx == 93)) {
				return Level6MidTarBuilder.Part.DRAIN_GRATE;
			}
			if (lx == 96 || lz == 129 || lz == 134 || y == WHITE_FLOOR_Y || y == WHITE_FLOOR_Y + 4) {
				return Level6MidTarBuilder.Part.CORRIDOR_CONCRETE;
			}
			if (y == WHITE_FLOOR_Y + 3 && (lz == 131 || lz == 132) && lx >= 87 && lx <= 95) {
				return Level6MidTarBuilder.Part.DANGLING_LAMP;
			}
			if (y == WHITE_FLOOR_Y + 1 && (lz == 130 || lz == 133) && lx >= 87 && lx <= 94) {
				return Level6MidTarBuilder.Part.CABLE_GUTTER;
			}
			if (y == WHITE_FLOOR_Y + 2 && ((lz == 130 && (lx == 89 || lx == 91 || lx == 93)) || (lz == 133 && (lx == 89 || lx == 91 || lx == 93)))) {
				return Level6MidTarBuilder.Part.PROP_VALVE;
			}
			return Level6MidTarBuilder.Part.AIR;
		}
		if (y <= WHITE_FLOOR_Y) return Level6MidTarBuilder.Part.OIL_FLOOR;
		if (lx == 82 || lz == 129 || lz == 134 || y >= WHITE_FLOOR_Y + 4) {
			return ((lx + y + lz) % 3 == 0) ? Level6MidTarBuilder.Part.MOLDY_PLASTER : Level6MidTarBuilder.Part.CONCRETE_WAINSCOT;
		}
		if (y == WHITE_FLOOR_Y + 1 && lz >= 130 && lz <= 133 && (lx == 82 || lx == 83 || lx == 84)) {
			return Level6MidTarBuilder.Part.TAR_SLUDGE;
		}
		if (y == WHITE_FLOOR_Y + 1 && (lz == 130 || lz == 133) && lx >= 83 && lx <= 86) {
			return Level6MidTarBuilder.Part.TAR_PIPE_BUNDLE;
		}
		return Level6MidTarBuilder.Part.AIR;
	}

	static BlockState blockAt(long seed, int x, int y, int z) {
		int lx = Level6Layout.localCoord(x);
		int lz = Level6Layout.localCoord(z);

		PropCell prop = PROPS.get(new BlockPos(lx, y, lz));
		if (prop != null) {
			Level6BigBlock block = switch (prop.kind()) {
				case GANGPLANK -> (Level6BigBlock) Level6Blocks.L6_RIFT_GANGPLANK;
				case PITON_HELMET -> (Level6BigBlock) Level6Blocks.L6_PITON_HELMET_RELIC;
				case GIANT_MOLD -> (Level6BigBlock) Level6Blocks.L6_GIANT_MOLD_CLUSTER;
				case SEAWATER_DOOR -> (Level6BigBlock) Level6Blocks.L6_SEAWATER_EXIT_DOOR;
			};
			return block.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, prop.facing())
					.setValue(Level6BigBlock.PART, prop.partIdx());
		}

		if (inCaveRift8(lx, y, lz)) {
			return caveRiftBlockAt(seed, lx, y, lz);
		}
		return oceanExitBlockAt(seed, lx, y, lz);
	}

	private static BlockState caveRiftBlockAt(long seed, int lx, int y, int lz) {
		int dx = Math.abs(lx - CX);
		// Narrowing limestone cave funnel toward lz = 26
		int maxHalfW = (lz >= 39) ? 7 : (lz >= 31 ? 6 : 3);
		int ceilY = (lz >= 31) ? (30 - dx / 3) : (26 - dx / 2);

		// Open abyss drop beneath the gangplank (lz = 39..41, y < 22)
		if (lz >= 39 && y < CATWALK_Y && dx <= maxHalfW) {
			return AIR;
		}

		// Solid limestone/mold cavern shell
		if (dx > maxHalfW || y >= ceilY || lz <= 25 || (lz < 39 && y < CATWALK_Y)) {
			int h = Math.floorMod(Level6Layout.hash(seed, lx, y * 31 + lz, 1217), 10);
			return (h < 4)
					? Level6Blocks.L6_CAVERN_MOLD_WALL.defaultBlockState()
					: Level6Blocks.L6_CAVERN_WET_ROCK.defaultBlockState();
		}

		// Floor of limestone cave ledge (y == 22, lz = 26..38)
		if (y == CATWALK_Y && lz <= 38) {
			if (lz <= 28 && dx <= 2) return Level6Blocks.L6_CAVE_RIFT_PORTAL.defaultBlockState();
			return ((lx + lz) % 3 == 0)
					? Level6Blocks.L6_CAVERN_MOLD_WALL.defaultBlockState()
					: Level6Blocks.L6_CAVERN_WET_ROCK.defaultBlockState();
		}

		// Cave fissure portal wall at far north back (lz == 26, y = 23..25, dx <= 2)
		if (lz == 26 && dx <= 2 && y >= CATWALK_Y + 1 && y <= CATWALK_Y + 3) {
			return Level6Blocks.L6_CAVE_RIFT_PORTAL.defaultBlockState();
		}

		// Dense stalactites & black mycelium web curtains draped across the cave mouth arch!
		if (lz >= 30 && lz <= 38 && y >= ceilY - 3 && y < ceilY) {
			if ((lz == 35 || lz == 32) && dx <= 4 && y >= ceilY - 2) {
				return Level6Blocks.L6_MYCELIUM_CURTAIN.defaultBlockState();
			}
			int h = Math.floorMod(Level6Layout.hash(seed, lx, lz, 1218), 8);
			if (h < 3 && y >= ceilY - 2) {
				return Level6Blocks.L6_ICICLE_STALACTITE.defaultBlockState()
						.setValue(Level6FacingBlock.FACING, Direction.NORTH);
			}
		}

		return AIR;
	}

	private static BlockState oceanExitBlockAt(long seed, int lx, int y, int lz) {
		// 1) Anomalous Blinding White Corridor (lx = 87..96, lz = 129..134, y = 16..20)
		if (lx >= 87 && lx <= 97 && lz >= 128 && lz <= 135 && y <= 21) {
			boolean outerShell = (lx == 97 || lz == 128 || lz == 135 || y == 15 || y == 21);
			if (outerShell) return Level6Blocks.L6_CAVERN_WET_ROCK.defaultBlockState();

			if (y == WHITE_FLOOR_Y && (lz == 131 || lz == 132) && (lx == 89 || lx == 91 || lx == 93)) {
				return Level6Blocks.L6_DRAIN_GRATE.defaultBlockState();
			}
			boolean whiteTileWall = (lx == 96 || lz == 129 || lz == 134 || y == WHITE_FLOOR_Y || y == WHITE_FLOOR_Y + 4);
			if (whiteTileWall) {
				return Level6Blocks.L6_BRIGHT_WHITE_TILE.defaultBlockState();
			}
			// Blazing light-15 continuous twin fluorescent light bank along the white ceiling (y = 19)
			if (y == WHITE_FLOOR_Y + 3 && (lz == 131 || lz == 132) && lx >= 87 && lx <= 95) {
				return Level6Blocks.L6_BRIGHT_FLUORESCENT_LIT.defaultBlockState()
						.setValue(Level6FacingBlock.FACING, Direction.NORTH);
			}
			// Clean baseboard conduit trim flush on the white corridor floor edges (y = 17)
			if (y == WHITE_FLOOR_Y + 1 && (lz == 130 || lz == 133) && lx >= 87 && lx <= 94) {
				return Level6Blocks.L6_CABLE_GUTTER.defaultBlockState()
						.setValue(Level6FacingBlock.FACING, lz == 130 ? Direction.NORTH : Direction.SOUTH);
			}
			// Marine lifebuoy racks mounted on north & south glossy white walls (y = 18)
			if (y == WHITE_FLOOR_Y + 2 && lz == 130 && (lx == 89 || lx == 91 || lx == 93)) {
				return Level6Blocks.L6_LIFEBUOY_RACK.defaultBlockState()
						.setValue(Level6FacingBlock.FACING, Direction.NORTH);
			}
			if (y == WHITE_FLOOR_Y + 2 && lz == 133 && (lx == 89 || lx == 91 || lx == 93)) {
				return Level6Blocks.L6_LIFEBUOY_RACK.defaultBlockState()
						.setValue(Level6FacingBlock.FACING, Direction.SOUTH);
			}
			return AIR;
		}

		// 2) Pitch-dark barnacle-encrusted wet stone stairwell descending south (lx = 80..88, lz = 123..135)
		int stepY = Math.max(WHITE_FLOOR_Y, CATWALK_Y - Math.max(0, lz - 123));
		int ceilY = stepY + 6;
		boolean openingToWhite = (lx == 87 || lx == 88) && lz >= 130 && lz <= 133 && y >= WHITE_FLOOR_Y + 1 && y <= WHITE_FLOOR_Y + 3;
		if (openingToWhite) return AIR;

		boolean isWall = (lx <= 81 || lx >= 87 || lz >= 134 || y >= ceilY);
		if (isWall) {
			return ((lx + y + lz) % 3 == 0)
					? Level6Blocks.L6_CAVERN_MOLD_WALL.defaultBlockState()
					: Level6Blocks.L6_BARNACLE_WET_STONE.defaultBlockState();
		}
		if (y <= stepY) {
			return Level6Blocks.L6_BARNACLE_WET_STONE.defaultBlockState();
		}
		// Rusted stairwell handrails along the wet descending steps
		if (y == stepY + 1 && lz >= 123 && lz <= 129 && (lx == 82 || lx == 86)) {
			return Level6Blocks.L6_CATWALK_RAILING.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, lx == 82 ? Direction.WEST : Direction.EAST);
		}
		// Wet barnacle seepage puddle at the dark stairwell bottom corner
		if (y == WHITE_FLOOR_Y + 1 && lz >= 130 && lz <= 133 && (lx == 82 || lx == 83)) {
			return Level6Blocks.L6_TAR_SLUDGE_LAYER.defaultBlockState();
		}
		return AIR;
	}
}
