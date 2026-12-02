package dev.noclip.backrooms.level6;

import dev.noclip.backrooms.level6.Level6MidTarBuilder.Part;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Batch B07: The two iconic Middle-tier centerpiece rooms:
 * <ul>
 *   <li>#10 {@link Level6Layout.SpaceId#QUIETEST_ROOM}: full 3D acoustic-wedge chamber, sole light switch on south wall,
 *       central hanging bare bulb trap, occupant nest &amp; eerie fake-lamp shrine.</li>
 *   <li>#11 {@link Level6Layout.SpaceId#FROZEN_BLAST_DOOR_HALL}: 6-block-high frost-encrusted vault hall with hanging icicles,
 *       frozen wheel lock, winter supply crates &amp; towering 3x4 frost-sealed iron vault door -&gt; Level 129.</li>
 * </ul>
 */
final class Level6MidB07Builder {
	static final int FLOOR_Y = Level6Layout.MID_FLOOR_Y; // 42
	static final int CEIL_Y = Level6Layout.MID_CEIL_Y;   // 46
	static final int ROOF_Y = CEIL_Y + 1;                // 47
	static final int VAULT_CEIL_Y = FLOOR_Y + 6;         // 48 (6-block vaulted headroom for #11)
	static final int VAULT_ROOF_Y = VAULT_CEIL_Y + 1;    // 49

	static final int[] R10_BOUNDS = {75, 85, 120, 130}; // 9x9 interior (south of #05 via airlock)
	static final int[] R11_BOUNDS = {120, 130, 74, 86}; // 9x11 interior, 6 blocks high (east of #02)

	enum PropKind {
		OCCUPANT_NEST,
		FAKE_LAMP_SHRINE,
		FOAM_BALE,
		RECORDER_DESK,
		FROZEN_BLAST_DOOR,
		FROZEN_WHEEL_LOCK,
		FROZEN_SUPPLY_CRATES,
		EXPEDITION_PACK
	}

	private record PropCell(PropKind kind, Direction facing, int partIdx) {
	}

	private static final Map<BlockPos, PropCell> PROP_CELLS = buildProps();

	private Level6MidB07Builder() {
	}

	private static Map<BlockPos, PropCell> buildProps() {
		Map<BlockPos, PropCell> map = new HashMap<>();

		// #10 QUIETEST_ROOM (interior x=76..84, z=121..129) -> 4 groups
		putBig(map, PropKind.OCCUPANT_NEST, 2, 2, 1, 77, FLOOR_Y + 1, 127, Direction.NORTH);
		putBig(map, PropKind.FAKE_LAMP_SHRINE, 2, 2, 1, 82, FLOOR_Y + 1, 127, Direction.NORTH);
		putBig(map, PropKind.FOAM_BALE, 2, 1, 1, 76, FLOOR_Y + 1, 122, Direction.NORTH);
		putBig(map, PropKind.RECORDER_DESK, 3, 1, 2, 84, FLOOR_Y + 1, 122, Direction.EAST);

		// #11 FROZEN_BLAST_DOOR_HALL (interior x=121..129, z=75..85) -> 4 groups
		// Towering 3x1x4 frost-sealed iron vault door at east end (x=129, z=79..81, y=43..46, facing WEST toward the room!)
		putBig(map, PropKind.FROZEN_BLAST_DOOR, 3, 1, 4, 129, FLOOR_Y + 1, 81, Direction.WEST);
		// Frozen wheel lock mechanism right beside the vault door (north side, facing WEST toward the room)
		putBig(map, PropKind.FROZEN_WHEEL_LOCK, 2, 1, 2, 129, FLOOR_Y + 1, 77, Direction.WEST);
		// Frozen winter supply crates stacked along south & north walls
		putBig(map, PropKind.FROZEN_SUPPLY_CRATES, 2, 2, 2, 125, FLOOR_Y + 1, 83, Direction.NORTH);
		putBig(map, PropKind.EXPEDITION_PACK, 1, 2, 1, 124, FLOOR_Y + 1, 76, Direction.NORTH);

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

	static boolean inAirlockTo10(int lx, int lz) {
		return lx >= 78 && lx <= 82 && lz >= 114 && lz <= 120;
	}

	static boolean inConnectorTo11(int lx, int lz) {
		return lx >= 115 && lx <= 120 && lz >= 78 && lz <= 82;
	}

	static boolean ownsColumn(int lx, int y, int lz) {
		if (inBox(lx, lz, R11_BOUNDS) && y >= FLOOR_Y && y <= VAULT_ROOF_Y) return true;
		if (y >= FLOOR_Y && y <= ROOF_Y) {
			return inBox(lx, lz, R10_BOUNDS) || inAirlockTo10(lx, lz) || inConnectorTo11(lx, lz);
		}
		return false;
	}

	static boolean isWalkableMiddle(int lx, int lz) {
		if (lz == R10_BOUNDS[2] && lx >= 79 && lx <= 81) return true;
		if (lx == R11_BOUNDS[0] && lz >= 79 && lz <= 81) return true;
		return (lx > R10_BOUNDS[0] && lx < R10_BOUNDS[1] && lz > R10_BOUNDS[2] && lz < R10_BOUNDS[3])
				|| (lx > R11_BOUNDS[0] && lx < R11_BOUNDS[1] && lz > R11_BOUNDS[2] && lz < R11_BOUNDS[3])
				|| (inAirlockTo10(lx, lz) && lx >= 79 && lx <= 81)
				|| (inConnectorTo11(lx, lz) && lz >= 79 && lz <= 81);
	}

	static int[] roomBounds(Level6Layout.SpaceId space) {
		return switch (space) {
			case QUIETEST_ROOM -> R10_BOUNDS;
			case FROZEN_BLAST_DOOR_HALL -> R11_BOUNDS;
			default -> null;
		};
	}

	static int propGroupCount(Level6Layout.SpaceId space) {
		return switch (space) {
			case QUIETEST_ROOM, FROZEN_BLAST_DOOR_HALL -> 4;
			default -> 0;
		};
	}

	static Part partAt(long seed, int x, int y, int z) {
		int lx = Level6Layout.localCoord(x);
		int lz = Level6Layout.localCoord(z);
		if (inBox(lx, lz, R10_BOUNDS)) return room10Part(lx, y, lz);
		if (inBox(lx, lz, R11_BOUNDS)) return room11Part(lx, y, lz);
		if (inAirlockTo10(lx, lz)) return airlockPart(lx, y, lz);
		if (inConnectorTo11(lx, lz)) return connector11Part(lx, y, lz);
		return Part.ROCK;
	}

	private static Part room10Part(int lx, int y, int lz) {
		int[] b = R10_BOUNDS;
		boolean onWall = lx == b[0] || lx == b[1] || lz == b[2] || lz == b[3];
		boolean northDoor = lz == b[2] && lx >= 79 && lx <= 81 && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 3;
		if (northDoor) return Part.AIR;
		if (y == ROOF_Y) return Part.CEILING_SLAB;
		if (y == FLOOR_Y) {
			if (lx == 80 || lz == 125) return Part.DRAIN_GRATE;
			return Part.GRATE_FLOOR;
		}
		if (onWall) {
			// The sole light switch in all of Level 6 on the south wall center!
			if (lz == b[3] && lx == 80 && y == FLOOR_Y + 2) return Part.CONCRETE_WAINSCOT; // rendered as L6_QUIET_SWITCH_WALL
			return Part.TAR_PIPE_BUNDLE; // 3D acoustic pyramid wedges on all 4 walls!
		}
		if (PROP_CELLS.containsKey(new BlockPos(lx, y, lz))) return Part.PROP_CART;
		if (y == CEIL_Y) {
			if (lx == 80 && lz == 125) return Part.DANGLING_LAMP; // rendered as L6_QUIET_BARE_BULB
			if (lx == 78 || lx == 82 || lz == 123 || lz == 127) return Part.CEILING_BEAM;
		}
		if (y == FLOOR_Y + 1) {
			if (lx == b[0] + 1 && lz >= 124 && lz <= 126) return Part.CABLE_GUTTER;
			if ((lx == 79 && lz == 125) || (lx == 81 && lz == 125)) return Part.SHATTERED_DEBRIS;
		}
		return Part.AIR;
	}

	private static Part room11Part(int lx, int y, int lz) {
		int[] b = R11_BOUNDS;
		boolean onWall = lx == b[0] || lx == b[1] || lz == b[2] || lz == b[3];
		boolean westDoor = lx == b[0] && lz >= 79 && lz <= 81 && y >= FLOOR_Y + 1 && y <= FLOOR_Y + 3;
		if (westDoor) return Part.AIR;
		if (y == VAULT_ROOF_Y) return Part.FROST_CONCRETE;
		if (y == FLOOR_Y) {
			if (lz == 80 || lx == 125) return Part.DRAIN_GRATE;
			if ((lx + lz) % 3 == 0) return Part.FROST_CONCRETE;
			return Part.GRATE_FLOOR;
		}
		if (onWall) {
			if (y == FLOOR_Y + 1) return Part.RIVETED_SKIRT;
			return Part.FROST_CONCRETE;
		}
		if (PROP_CELLS.containsKey(new BlockPos(lx, y, lz))) return Part.PROP_CART;

		// Vaulted ceiling beams & hanging 3D icicle clusters
		if (y == VAULT_CEIL_Y) {
			if (lx == 123 || lx == 127 || lz == 77 || lz == 83) return Part.CEILING_BEAM;
			if ((lx == 122 || lx == 125 || lx == 128) && (lz == 76 || lz == 80 || lz == 84)) return Part.DANGLING_LAMP; // icicles
		}
		if (y == VAULT_CEIL_Y - 1 && (lx == 124 || lx == 126) && (lz == 78 || lz == 82)) {
			return Part.DANGLING_LAMP; // lower icicle tips
		}
		if (y == FLOOR_Y + 3 && (lz == b[2] + 1 || lz == b[3] - 1) && lx >= 122 && lx <= 128) {
			return Part.TAR_PIPE_BUNDLE; // frost-rimed coolant pipes
		}
		if (y == FLOOR_Y + 1) {
			if ((lz == b[2] + 1 || lz == b[3] - 1) && lx >= 124 && lx <= 127) return Part.CABLE_GUTTER;
			if ((lx == 124 && lz == 79) || (lx == 126 && lz == 81) || (lx == 127 && lz == 79)) return Part.SHATTERED_DEBRIS;
		}
		return Part.AIR;
	}

	private static Part airlockPart(int lx, int y, int lz) {
		if (y == ROOF_Y) return Part.CEILING_SLAB;
		if (y == FLOOR_Y) return Part.GRATE_FLOOR;
		if (lx == 78 || lx == 82) return Part.TAR_PIPE_BUNDLE; // acoustic wedge airlock walls
		if (y == CEIL_Y && (lz == 116 || lz == 118)) return Part.CEILING_BEAM;
		return Part.AIR;
	}

	private static Part connector11Part(int lx, int y, int lz) {
		if (y == ROOF_Y) return Part.FROST_CONCRETE;
		if (y == FLOOR_Y) return Part.FROST_CONCRETE;
		if (lz == 78 || lz == 82) return Part.FROST_CONCRETE;
		if (y == CEIL_Y && lx == 117) return Part.CEILING_BEAM;
		return Part.AIR;
	}

	static BlockState blockAt(long seed, int x, int y, int z) {
		int lx = Level6Layout.localCoord(x);
		int lz = Level6Layout.localCoord(z);

		PropCell prop = PROP_CELLS.get(new BlockPos(lx, y, lz));
		if (prop != null) {
			Level6BigBlock block = switch (prop.kind()) {
				case OCCUPANT_NEST -> (Level6BigBlock) Level6Blocks.L6_OCCUPANT_NEST;
				case FAKE_LAMP_SHRINE -> (Level6BigBlock) Level6Blocks.L6_FAKE_LAMP_SHRINE;
				case FOAM_BALE -> (Level6BigBlock) Level6Blocks.L6_FOAM_BALE_STACK;
				case RECORDER_DESK -> (Level6BigBlock) Level6Blocks.L6_ANECHOIC_RECORDER_DESK;
				case FROZEN_BLAST_DOOR -> (Level6BigBlock) Level6Blocks.L6_FROZEN_BLAST_DOOR;
				case FROZEN_WHEEL_LOCK -> (Level6BigBlock) Level6Blocks.L6_FROZEN_WHEEL_LOCK;
				case FROZEN_SUPPLY_CRATES -> (Level6BigBlock) Level6Blocks.L6_FROZEN_SUPPLY_CRATES;
				case EXPEDITION_PACK -> (Level6BigBlock) Level6Blocks.L6_EXPEDITION_PACK;
			};
			return block.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, prop.facing())
					.setValue(Level6BigBlock.PART, prop.partIdx());
		}

		// #10 Quietest Room specific blocks: sole switch wall, central hanging bare bulb, 3D acoustic wedge walls
		if (inBox(lx, lz, R10_BOUNDS) && y >= FLOOR_Y + 1 && y <= CEIL_Y) {
			int[] b = R10_BOUNDS;
			if (lz == b[3] && lx == 80 && y == FLOOR_Y + 2) {
				return Level6Blocks.L6_QUIET_SWITCH_WALL.defaultBlockState();
			}
			if (lx == 80 && lz == 125 && y == CEIL_Y) {
				return Level6Blocks.L6_QUIET_BARE_BULB.defaultBlockState();
			}
			boolean onWall = lx == b[0] || lx == b[1] || lz == b[2] || lz == b[3];
			boolean northDoor = lz == b[2] && lx >= 79 && lx <= 81 && y <= FLOOR_Y + 3;
			if (onWall && !northDoor) {
				// Solid corner pilasters prevent perpendicular 3D acoustic wedges from clipping into each other!
				if ((lx == b[0] || lx == b[1]) && (lz <= b[2] + 1 || lz >= b[3] - 1)) {
					return Level6Blocks.L6_MONOLITH_BASALT.defaultBlockState();
				}
				if ((lz == b[2] || lz == b[3]) && (lx <= b[0] + 1 || lx >= b[1] - 1)) {
					return Level6Blocks.L6_MONOLITH_BASALT.defaultBlockState();
				}
				Direction face = Direction.NORTH;
				if (lx == b[0]) face = Direction.EAST;
				else if (lx == b[1]) face = Direction.WEST;
				else if (lz == b[2]) face = Direction.SOUTH;
				return Level6Blocks.L6_ANECHOIC_WEDGE.defaultBlockState().setValue(Level6FacingBlock.FACING, face);
			}
		}

		// Airlock acoustic wedge walls
		if (inAirlockTo10(lx, lz) && y >= FLOOR_Y + 1 && y <= CEIL_Y && (lx == 78 || lx == 82)) {
			return Level6Blocks.L6_ANECHOIC_WEDGE.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, lx == 78 ? Direction.EAST : Direction.WEST);
		}

		// #11 Frozen Blast Door Hall hanging 3D icicles & organic ice sheet near blast door (NO checkerboard!)
		if (inBox(lx, lz, R11_BOUNDS)) {
			if ((y == VAULT_CEIL_Y && (lx == 122 || lx == 125 || lx == 128) && (lz == 76 || lz == 80 || lz == 84))
					|| (y == VAULT_CEIL_Y - 1 && (lx == 124 || lx == 126) && (lz == 78 || lz == 82))) {
				return Level6Blocks.L6_ICICLE_STALACTITE.defaultBlockState();
			}
			// Organic creeping ice sheet fanning out from the frozen blast door (lx >= 127) & room perimeter
			if (y == FLOOR_Y && lz != 80 && lx != 125 && (lx >= 127 || lz <= 76 || lz >= 84)) {
				return Level6Blocks.L6_ALMOND_ICE_THICK.defaultBlockState();
			}
			if (y == FLOOR_Y + 1 && (lz == 76 || lz == 84) && (lx == 126 || lx == 128)) {
				return Level6Blocks.L6_PATCHY_SNOW.defaultBlockState();
			}
		}

		Part part = partAt(seed, x, y, z);
		return switch (part) {
			case AIR -> Blocks.AIR.defaultBlockState();
			case ROCK -> Blocks.DEEPSLATE.defaultBlockState();
			case FROST_CONCRETE -> Level6Blocks.L6_FROST_CONCRETE.defaultBlockState();
			case RIVETED_SKIRT -> Level6Blocks.L6_RIVETED_SKIRT.defaultBlockState();
			case GRATE_FLOOR -> Level6Blocks.L6_ANECHOIC_GRATE_FLOOR.defaultBlockState();
			case DRAIN_GRATE -> Level6Blocks.L6_DRAIN_GRATE.defaultBlockState();
			case CEILING_SLAB -> Level6Blocks.L6_CEILING_SLAB_STAINED.defaultBlockState();
			case SHATTERED_DEBRIS -> Level6Blocks.L6_SHATTERED_LAMP_DEBRIS.defaultBlockState();
			case CEILING_BEAM -> Level6Blocks.L6_CEILING_BEAM.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, (lx == 78 || lx == 82 || lx == 123 || lx == 127) ? Direction.EAST : Direction.NORTH);
			case TAR_PIPE_BUNDLE -> Level6Blocks.L6_TAR_PIPE_BUNDLE.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, lz == R11_BOUNDS[2] + 1 ? Direction.SOUTH : Direction.NORTH);
			case CABLE_GUTTER -> Level6Blocks.L6_CABLE_GUTTER.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, Direction.NORTH);
			default -> Blocks.AIR.defaultBlockState();
		};
	}
}
