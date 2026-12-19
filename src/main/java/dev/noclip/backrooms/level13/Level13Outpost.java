package dev.noclip.backrooms.level13;

import dev.noclip.backrooms.headquarters.OutpostDoorBlock;
import dev.noclip.backrooms.level13.Level13Plan.Band;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jspecify.annotations.Nullable;

/**
 * Hand-crafted architectural hubs for B09 (docs/5-樓層/019b-Level13-溫水煮青蛙.md 四.4):
 * <ol>
 *   <li><b>283F B.N.T.G. Free Housing Project Outpost</b> in Cell (1, 0) ({@code x=24..47, z=0..23, y=56..60}):
 *       reception desks, B.N.T.G. Headquarters OutpostDoorBlock, Re-Alliance relief beds & posters,
 *       direct Level 11 express door, and stocked fridges.</li>
 *   <li><b>277F Michael Corvette Interview Site</b> in Cell (0, -1) ({@code x=3..11, z=-16..-8, y=26..30}):
 *       windowless warm room with bed and sofa 1.5 blocks apart, broken-glass note context.</li>
 * </ol>
 */
public final class Level13Outpost {
	public static final int Y_283 = Level13Plan.floorY(Level13Plan.storyForFloor(Band.HIGH, 283));
	public static final int Y_277 = Level13Plan.floorY(Level13Plan.storyForFloor(Band.HIGH, 277));

	public static final int OUTPOST_MIN_X = 24;
	public static final int OUTPOST_MAX_X = 47;
	public static final int OUTPOST_MIN_Z = 0;
	public static final int OUTPOST_MAX_Z = 23;

	public static final BlockPos HQ_DOOR_POS = new BlockPos(31, Y_283 + 1, 16);
	public static final BlockPos EXPRESS_L11_POS = new BlockPos(39, Y_283 + 1, 3);
	public static final BlockPos MICHAEL_CENTER = new BlockPos(7, Y_277 + 1, -12);

	private Level13Outpost() {
	}

	public static boolean inHub(BlockPos pos) {
		return pos.getX() >= OUTPOST_MIN_X && pos.getX() <= OUTPOST_MAX_X
				&& pos.getZ() >= OUTPOST_MIN_Z && pos.getZ() <= OUTPOST_MAX_Z
				&& pos.getY() >= Y_283 && pos.getY() <= Y_283 + Level13Plan.FLOOR_H - 1;
	}

	public static @Nullable BlockState overrideAt(int x, int y, int z) {
		if (y >= Y_283 && y < Y_283 + Level13Plan.FLOOR_H
				&& x >= OUTPOST_MIN_X && x <= OUTPOST_MAX_X && z >= OUTPOST_MIN_Z && z <= OUTPOST_MAX_Z) {
			return outpost283Block(x, y - Y_283, z);
		}
		if (y >= Y_277 && y < Y_277 + Level13Plan.FLOOR_H
				&& x >= 3 && x <= 11 && z >= -16 && z <= -8) {
			return michael277Block(x, y - Y_277, z);
		}
		return null;
	}

	private static @Nullable BlockState outpost283Block(int x, int dy, int z) {
		// North corridor (z=0..2): leave x=24..26 stairwell edge or corridor to standard unless ceiling lights/signs
		if (z <= 2) {
			if (dy == 0) {
				boolean center = z == 1 || (x == 25 && z != 0);
				return (center ? Level13Blocks.FLOOR_TERRAZZO_CENTER : Level13Blocks.FLOOR_TERRAZZO_BORDER).defaultBlockState();
			}
			if (dy == 4) {
				if (z == 1 && (x == 27 || x == 33 || x == 39 || x == 45)) {
					return Level13Blocks.BATTEN_LIGHT.defaultBlockState()
							.setValue(Level13LampBlock.Axial.AXIS, Direction.Axis.X)
							.setValue(Level13LampBlock.MODE, Level13LampBlock.Mode.LIT);
				}
				return Level13Blocks.CEILING_POPCORN.defaultBlockState();
			}
			if (dy == 3 && z == 2 && (x == 31 || x == 39)) {
				return Level13Blocks.EXIT_SIGN_RED.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.SOUTH);
			}
			if (dy == 2 && z == 2 && (x == 28 || x == 35 || x == 42)) {
				return Level13Blocks.REALLIANCE_POSTER.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.SOUTH);
			}
			return Blocks.AIR.defaultBlockState();
		}

		// Outpost interior spans x=27..46, z=3..17
		if (x < 27 || z > 17) return null;

		if (dy == 0) {
			if (x >= 42 && z <= 6) return Level13Blocks.FLOOR_LINOLEUM_WHITE.defaultBlockState();
			if (x >= 30 && x <= 32 && z == 16) return Level13Blocks.FLOOR_TERRAZZO_CENTER.defaultBlockState();
			return Level13Blocks.CARPET_MOTEL.defaultBlockState();
		}
		if (dy == 4) {
			if ((x == 31 && z == 8) || (x == 40 && z == 8) || (x == 31 && z == 14)) {
				return Level13Blocks.ROOM_LIGHT.defaultBlockState().setValue(Level13LampBlock.MODE, Level13LampBlock.Mode.LIT);
			}
			return Level13Blocks.CEILING_POPCORN.defaultBlockState();
		}

		// North corridor wall (z == 3)
		if (z == 3) {
			if ((x == 31 || x == 32) && (dy == 1 || dy == 2)) return Blocks.AIR.defaultBlockState(); // reception wide entrance
			if (x == 39 && (dy == 1 || dy == 2)) {
				return Level13Blocks.DOOR_WHITE.defaultBlockState()
						.setValue(DoorBlock.FACING, Direction.NORTH)
						.setValue(DoorBlock.HALF, dy == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER); // -> Level 11
			}
			return Level13Blocks.WALL_MOTEL_SAGE.defaultBlockState();
		}

		// Outer perimeter walls
		if (x == 27 || x == 46 || z == 17) {
			return Level13Blocks.WALL_MOTEL_SAGE.defaultBlockState();
		}

		// B.N.T.G. Headquarters Outpost Door embedded in inner north-facing bulkhead at z == 16
		if (z == 16) {
			if (x == 31 && (dy == 1 || dy == 2)) {
				return OutpostDoorBlock.of("bntg", dy == 2, Direction.Axis.X);
			}
			if (x >= 29 && x <= 33) return Level13Blocks.WALL_CMU.defaultBlockState();
			return Blocks.AIR.defaultBlockState();
		}

		// Dividing partition between Reception (28..35) and Relief/Rehab wing (36..45)
		if (x == 36) {
			if ((z == 7 || z == 8) && (dy == 1 || dy == 2)) return Blocks.AIR.defaultBlockState();
			return Level13Blocks.WALL_MOTEL_SAGE.defaultBlockState();
		}

		// North corridor exterior posters facing hallway
		if (dy == 2 && z == 4 && (x == 29 || x == 34 || x == 42)) {
			return Level13Blocks.REALLIANCE_POSTER.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
		}
		// Posters on reception & east wing walls
		if (dy == 2 && x == 28 && z == 9) {
			return Level13Blocks.REALLIANCE_POSTER.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.EAST);
		}
		if (dy == 2 && x == 45 && z == 9) {
			return Level13Blocks.REALLIANCE_POSTER.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.WEST);
		}

		// Fridges (2 blocks tall)
		if ((x == 34 && z == 5 || x == 44 && z == 5) && (dy == 1 || dy == 2)) {
			return Level13Blocks.FRIDGE.defaultBlockState()
					.setValue(Level13FridgeBlock.FACING, Direction.SOUTH)
					.setValue(Level13FridgeBlock.HALF, dy == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
					.setValue(Level13FridgeBlock.OPEN, false)
					.setValue(Level13FridgeBlock.STOCKED, true);
		}

		// Kitchenette + upper white cabinet at x=42..43, z=5
		if ((x == 42 || x == 43) && z == 5) {
			if (dy == 1) return Level13Blocks.KITCHENETTE.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.SOUTH);
			if (dy == 2) return Level13Blocks.WALL_CABINET_WHITE.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.SOUTH);
		}

		if (dy == 1) {
			// Reception desks & seating
			if ((x == 29 || x == 33) && z == 8) return Level13Blocks.MOTEL_TABLE.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
			if (x == 29 && z == 9) return Level13Blocks.TEAL_CHAIR.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
			if (x == 33 && z == 9) return Level13Blocks.TEAL_CHAIR.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
			if (x == 28 && z == 5) return Level13Blocks.WICKER_LAMP.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.SOUTH);
			// Rehab & Relief beds (HEAD at z=12, clear z=13 for foot!)
			if ((x == 39 || x == 42) && z == 12) {
				return Level13Blocks.BNTG_BED.defaultBlockState().setValue(dev.noclip.backrooms.core.LongBedBlock.FACING, Direction.NORTH);
			}
			if (x == 40 && z == 12) return Level13Blocks.WICKER_LAMP.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
			if (x == 44 && z == 12) return Level13Blocks.TV.defaultBlockState().setValue(Level13TvBlock.FACING, Direction.NORTH).setValue(Level13TvBlock.ON, true);
			if (x == 37 && (z == 11 || z == 12)) return Level13Blocks.MOVING_BOX_OPEN.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.EAST);
			// Phase 4 Outpost extensions: notice mailbox wall, rehab ledger shelf, relief hydration table & calendar
			if (x == 28 && z >= 11 && z <= 13) return Level13Blocks.MAILBOX_BANK.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.EAST);
			if (x == 35 && z == 10) return Level13Blocks.BOOKSHELF.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.WEST);
			if (x == 34 && z == 14) return Level13Blocks.DINETTE_TABLE.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
			if (x == 35 && z == 14) return Level13Blocks.OLD_BOOKS_STACK.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.WEST);
			if (x == 45 && z == 7) return Level13Blocks.DINETTE_TABLE.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.WEST);
			if (x == 45 && z == 8) return Level13Blocks.TIPPED_CUP.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.WEST);
		}
		if (dy == 2) {
			if (x == 28 && z >= 11 && z <= 13) return Level13Blocks.MAILBOX_BANK.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.EAST);
			if (x == 35 && z == 10) return Level13Blocks.REGISTRY_LEDGER.defaultBlockState().setValue(Level13LedgerBlock.FACING, Direction.WEST);
			if (x == 35 && z == 12) return Level13Blocks.WALL_CALENDAR.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.WEST);
			if (x == 45 && z == 10) return Level13Blocks.WALL_CALENDAR.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.WEST);
			if (x == 37 && z == 5) return Level13Blocks.REALLIANCE_POSTER.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.EAST);
		}

		return Blocks.AIR.defaultBlockState();
	}

	private static BlockState michael277Block(int x, int dy, int z) {
		if (dy == 0) return Level13Blocks.FLOOR_HARDWOOD.defaultBlockState();
		if (dy == 4) {
			if (x == 7 && z == -12) {
				return Level13Blocks.ROOM_LIGHT.defaultBlockState().setValue(Level13LampBlock.MODE, Level13LampBlock.Mode.DYING);
			}
			return Level13Blocks.CEILING_POPCORN.defaultBlockState();
		}
		if (x == 3 || x == 11 || z == -16 || z == -8) {
			if (x == 3 && z == -13 && (dy == 1 || dy == 2)) return Blocks.AIR.defaultBlockState();
			return Level13Blocks.WALL_WARM.defaultBlockState();
		}
		if (dy == 1) {
			// Cramped interview layout: bed head at (9, -11) facing east -> foot at (8, -11), hard sofa at (6, -11) 1.5 blocks away
			if (x == 9 && z == -11) return Level13Blocks.RESIDENT_BED.defaultBlockState().setValue(dev.noclip.backrooms.core.LongBedBlock.FACING, Direction.EAST);
			if (x == 6 && (z == -12 || z == -11)) return Level13Blocks.DRAPED_SOFA.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.EAST);
			if (x == 9 && z == -14) return Level13Blocks.TV.defaultBlockState().setValue(Level13TvBlock.FACING, Direction.WEST).setValue(Level13TvBlock.ON, true);
			if (x == 10 && z == -10) return Level13Blocks.SWING_LAMP.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.WEST);
			if (x == 4 && z == -10) return Level13Blocks.MOVING_BOX_CLOSED.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
		}
		return Blocks.AIR.defaultBlockState();
	}
}
