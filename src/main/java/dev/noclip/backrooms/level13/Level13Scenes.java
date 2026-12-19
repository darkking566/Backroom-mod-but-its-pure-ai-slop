package dev.noclip.backrooms.level13;

import dev.noclip.backrooms.level13.Level13Plan.Band;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jspecify.annotations.Nullable;

/**
 * Seven fixed reference-recreation scenes for Level 13 (docs/5-樓層/019b-Level13-溫水煮青蛙（場景對照）.md),
 * mapping every image on the Wikidot page (S00_13background2 through S06_re_alliance) to an exact
 * in-world build, camera coordinates, orientation, and vertical FOV for automated 4-panel QC comparison.
 */
public final class Level13Scenes {
	public record Scene(
			String id,
			Band band,
			int story,
			double camX,
			double camY,
			double camZ,
			float yaw,
			float pitch,
			float fov,
			int minX,
			int minZ,
			int maxX,
			int maxZ) {
	}

	private static final int Y_277 = Level13Plan.floorY(Level13Plan.storyForFloor(Band.HIGH, 277));
	private static final int Y_283 = Level13Plan.floorY(Level13Plan.storyForFloor(Band.HIGH, 283));
	private static final int Y_144 = Level13Plan.floorY(4);

	public static final List<Scene> SCENES = List.of(
			// S00: 13background2.jpg — dim green ceiling bowl lights & dark recesses in MID 144F south corridor
			new Scene("S00", Band.MID, 4,
					Band.MID.anchorX() + 1.5, Y_144 + 2.55, 25.2, 0.0F, -4.0F, 48.0F,
					Band.MID.anchorX() - 1, 24, Band.MID.anchorX() + 3, 47),
			// S01: 13vertical.jpg — standard CMU + popcorn + crown molding + terrazzo corridor on 277F
			new Scene("S01", Band.HIGH, Level13Plan.storyForFloor(Band.HIGH, 277),
					1.5, Y_277 + 2.65, 2.2, 0.0F, 2.0F, 50.0F,
					0, 0, 2, 47),
			// S02: 13room.jpg — vacant apartment living room: 4-wide blank drywall, side openings, boxes, draped sofa
			new Scene("S02", Band.HIGH, Level13Plan.storyForFloor(Band.HIGH, 277),
					16.8, Y_277 + 2.30, 10.6, 180.0F, 5.0F, 52.0F,
					13, 4, 22, 13),
			// S03: 13resident.jpg — compact warm-lit resident bedroom: tab curtain, olive bed, swing lamp, bins
			new Scene("S03", Band.HIGH, Level13Plan.storyForFloor(Band.HIGH, 277),
					4.35, Y_277 + 2.15, 21.8, -132.0F, 8.0F, 48.0F,
					3, 16, 8, 23),
			// S04: 13bntgroom.jpg — 283F B.N.T.G. studio: orange-green bed, wicker lamp, round table+cup, kitchenette
			new Scene("S04", Band.HIGH, Level13Plan.storyForFloor(Band.HIGH, 283),
					13.8, Y_283 + 2.45, 11.2, -142.0F, 10.0F, 52.0F,
					13, 3, 23, 13),
			// S05: 13fridge.jpg — 283F west kitchenette open 4-tier stocked refrigerator door closeup
			new Scene("S05", Band.HIGH, Level13Plan.storyForFloor(Band.HIGH, 283),
					10.45, Y_283 + 2.02, 10.40, 90.0F, 0.0F, 60.0F,
					8, 9, 10, 12),
			// S06: the_re-alliance.png — 283F disaster-border ruined wall with Re-Alliance poster
			new Scene("S06", Band.HIGH, Level13Plan.storyForFloor(Band.HIGH, 283),
					5.5, Y_283 + 2.50, 11.6, 180.0F, 0.0F, 48.0F,
					4, 9, 7, 12)
	);

	private Level13Scenes() {
	}

	public static List<Scene> all() {
		return SCENES;
	}

	public static @Nullable Scene byId(String id) {
		String upper = id.toUpperCase(Locale.ROOT);
		for (Scene s : SCENES) {
			if (s.id().equals(upper)) return s;
		}
		return null;
	}

	/**
	 * Returns an exact {@code l13_*} override block for any coordinate inside one of the 7 fixed scenes,
	 * or {@code null} when normal procedural mapping applies.
	 */
	public static @Nullable BlockState overrideAt(int x, int y, int z) {
		int story = Level13Plan.storyFromY(y);
		int dy = y - Level13Plan.floorY(story);
		if (dy < 0 || dy > 4) return null;

		Band band = Level13Plan.bandAt(x);
		// S00: MID story 4 (144F), x in [15983..15987], z in [24..47]
		if (band == Band.MID && story == 4 && z >= 24 && z <= 47) {
			int ax = Band.MID.anchorX();
			if (x >= ax - 1 && x <= ax + 3) {
				return s00Block(x - ax, dy, z);
			}
		}

		if (band == Band.HIGH && story == 2) {
			// S01: 277F main perspective corridor, x in [0..2], z in [0..47]
			if (x >= 0 && x <= 2 && z >= 0 && z <= 47) {
				BlockState b = s01Block(x, dy, z);
				if (b != null) return b;
			}
			// S02: 277F east apartment living room, x in [13..22], z in [4..13]
			if (x >= 13 && x <= 22 && z >= 4 && z <= 13) {
				return s02Block(x, dy, z);
			}
			// S03: 277F west apartment bedroom, x in [3..8], z in [16..23]
			if (x >= 3 && x <= 8 && z >= 16 && z <= 23) {
				BlockState b = s03Block(x, dy, z);
				if (b != null) return b;
			}
		}

		if (band == Band.HIGH && story == 8) {
			// S04: 283F B.N.T.G. studio, x in [13..23], z in [3..13]
			if (x >= 13 && x <= 23 && z >= 3 && z <= 13) {
				return s04Block(x, dy, z);
			}
			// S05: 283F open 4-tier fridge closeup, x in [8..10], z in [9..12]
			if (x >= 8 && x <= 10 && z >= 9 && z <= 12) {
				BlockState b = s05Block(x, dy, z);
				if (b != null) return b;
			}
			// S06: 283F Re-Alliance disaster wall, x in [4..7], z in [9..12]
			if (x >= 4 && x <= 7 && z >= 9 && z <= 12) {
				BlockState b = s06Block(x, dy, z);
				if (b != null) return b;
			}
		}
		return null;
	}

	private static @Nullable BlockState s00Block(int lx, int dy, int z) {
		// lx=0..2 corridor interior, lx=-1 & lx=3 side walls with dark doorways every 4 blocks
		if (dy == 0) {
			if (lx == 1 && z < 44) return Level13Blocks.FLOOR_TERRAZZO_BORDER.defaultBlockState();
			return Blocks.CONCRETE.black().defaultBlockState();
		}
		if (dy == 4) {
			if (lx == 1 && (z == 28 || z == 37)) {
				return Level13Blocks.DOME_LIGHT.defaultBlockState().setValue(Level13LampBlock.MODE, Level13LampBlock.Mode.LIT);
			}
			return Level13Blocks.WALL_OLIVE_DIM.defaultBlockState();
		}
		if (z == 45 && lx >= 0 && lx <= 2) {
			// Pitch-black dead-end chamber beyond z=44
			return Blocks.CONCRETE.black().defaultBlockState();
		}
		if (lx == -1 || lx == 3) {
			boolean doorway = (z == 29 || z == 33 || z == 38 || z == 42) && (dy == 1 || dy == 2);
			if (doorway) return Blocks.AIR.defaultBlockState();
			return Level13Blocks.WALL_OLIVE_DIM.defaultBlockState();
		}
		// Subtle trim lintel above door recesses (lx == 0 or lx == 2 at dy == 3)
		if (dy == 3 && (z == 29 || z == 33 || z == 38 || z == 42) && (lx == 0 || lx == 2)) {
			return Level13Blocks.CROWN_MOLDING.defaultBlockState().setValue(Level13PropBlock.FACING, lx == 0 ? Direction.WEST : Direction.EAST);
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static @Nullable BlockState s01Block(int x, int dy, int z) {
		// Preserve corridor walls at x=-1 and x=3 unless doorway, plus ceiling trim, smoke detector, lights, EXIT
		if (x == -1 || x == 3) {
			// Let generator carve doorway openings; only ensure solid walls are l13_wall_cmu
			return null;
		}
		if (dy == 0) {
			return x == 1 ? Level13Blocks.FLOOR_TERRAZZO_CENTER.defaultBlockState()
					: Level13Blocks.FLOOR_TERRAZZO_BORDER.defaultBlockState();
		}
		if (dy == 4) {
			if (x == 1 && (z == 9 || z == 17 || z == 25 || z == 33 || z == 41)) {
				return Level13Blocks.BATTEN_LIGHT.defaultBlockState()
						.setValue(Level13LampBlock.AXIS, Direction.Axis.Z)
						.setValue(Level13LampBlock.MODE, Level13LampBlock.Mode.LIT);
			}
			return Level13Blocks.CEILING_POPCORN.defaultBlockState();
		}
		if (dy == 3) {
			if (x == 1 && z == 5) return Level13Blocks.SMOKE_DETECTOR.defaultBlockState();
			if (x == 1 && z == 44) return Level13Blocks.EXIT_SIGN_RED.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
			if (x == 0 && z >= 3 && z <= 45) return Level13Blocks.CROWN_MOLDING.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.WEST);
			if (x == 2 && z >= 3 && z <= 45) return Level13Blocks.CROWN_MOLDING.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.EAST);
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static BlockState s02Block(int x, int dy, int z) {
		if (dy == 0) {
			if (x <= 14 && z <= 7) return Level13Blocks.FLOOR_TILE_ENTRY.defaultBlockState();
			return Level13Blocks.CARPET_BROWN.defaultBlockState();
		}
		if (dy == 4) {
			if (x == 16 && z == 10) return Level13Blocks.ROOM_LIGHT.defaultBlockState().setValue(Level13LampBlock.MODE, Level13LampBlock.Mode.LIT);
			return Level13Blocks.CEILING_POPCORN.defaultBlockState();
		}
		// Back walls at z == 4 (passage back walls)
		if (z == 4) {
			if (x == 14 && (dy == 1 || dy == 2)) {
				return Level13Blocks.DOOR_WHITE.defaultBlockState()
						.setValue(DoorBlock.FACING, Direction.SOUTH)
						.setValue(DoorBlock.HALF, dy == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
			}
			if ((x == 19 || x == 20) && (dy == 1 || dy == 2)) return Blocks.CONCRETE.black().defaultBlockState();
			return Level13Blocks.WALL_DRYWALL.defaultBlockState();
		}
		// 4-wide central feature wall at z == 6 (x in 15..18), leaving left (13..14) and right (19..20) openings!
		if (z == 6 && x >= 15 && x <= 18) return Level13Blocks.WALL_DRYWALL.defaultBlockState();
		if (x == 22) return Level13Blocks.WALL_CMU.defaultBlockState();
		if (z == 13 && (x == 13 || x == 22)) return Level13Blocks.WALL_DRYWALL.defaultBlockState();

		if (dy == 1) {
			if (x == 13 && z == 5) return Level13Blocks.FLOOR_SHOES.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
			if (x == 17 && z == 7) return Level13Blocks.OUTLET.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
			if (x == 15 && z == 7) return Level13Blocks.BLACK_SATCHEL.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.SOUTH);
			if (x == 16 && z == 7) return Level13Blocks.MOVING_BOX_OPEN.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
			if (x == 18 && z == 7) return Level13Blocks.MOVING_BOX_CLOSED.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
			if (x == 14 && z == 8) return Level13Blocks.MOVING_BOX_CLOSED.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.EAST);
			if ((x == 16 || x == 17) && z == 9) return Level13Blocks.DRAPED_SOFA.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static @Nullable BlockState s03Block(int x, int dy, int z) {
		// Leave outer perimeter walls & bedroom door to generator, customize interior walls & bedroom props
		if (x == 3 || z == 23) return null;
		if (dy == 0) return Level13Blocks.FLOOR_HARDWOOD.defaultBlockState();
		if (dy == 4) {
			if (x == 6 && z == 19) return Level13Blocks.ROOM_LIGHT.defaultBlockState().setValue(Level13LampBlock.MODE, Level13LampBlock.Mode.BROKEN);
			return Level13Blocks.CEILING_POPCORN.defaultBlockState();
		}
		if (z == 16) {
			return x == 4 && (dy == 1 || dy == 2) ? Blocks.AIR.defaultBlockState() : Level13Blocks.WALL_WARM.defaultBlockState();
		}
		if (x == 8) return Level13Blocks.WALL_WARM.defaultBlockState();
		if (dy == 2 && z == 17 && (x == 5 || x == 6)) {
			return Level13Blocks.TAB_CURTAIN.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
		}
		if (dy == 1) {
			if (x == 4 && z == 17) return Level13Blocks.OUTLET.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
			if (x == 7 && z == 18) return Level13Blocks.SWING_LAMP.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.WEST);
			if (x == 7 && z == 19) return Level13Blocks.RESIDENT_BED.defaultBlockState().setValue(dev.noclip.backrooms.core.LongBedBlock.FACING, Direction.EAST);
			if (x == 7 && z == 21) return Level13Blocks.PLASTIC_BIN.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.WEST);
			if (x == 6 && z == 22) return Level13Blocks.LAUNDRY_BASKET.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static BlockState s04Block(int x, int dy, int z) {
		if (dy == 0) {
			return x >= 20 && z <= 6 ? Level13Blocks.FLOOR_LINOLEUM_WHITE.defaultBlockState()
					: Level13Blocks.CARPET_MOTEL.defaultBlockState();
		}
		if (dy == 4) {
			if (x == 17 && z == 8) return Level13Blocks.ROOM_LIGHT.defaultBlockState().setValue(Level13LampBlock.MODE, Level13LampBlock.Mode.BROKEN);
			return Level13Blocks.CEILING_POPCORN.defaultBlockState();
		}
		if (z == 3) return Level13Blocks.WALL_MOTEL_SAGE.defaultBlockState();
		if (x == 23) return Level13Blocks.WALL_MOTEL_SAGE.defaultBlockState();
		if (dy == 1) {
			if (x == 16 && z == 4) return Level13Blocks.WICKER_LAMP.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.SOUTH);
			if (x == 18 && z == 4) return Level13Blocks.BNTG_BED.defaultBlockState().setValue(dev.noclip.backrooms.core.LongBedBlock.FACING, Direction.NORTH);
			if (x == 21 && z == 4) return Level13Blocks.KITCHENETTE.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.SOUTH);
			if (x == 15 && z == 8) return Level13Blocks.MOTEL_TABLE.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.SOUTH);
			if (x == 14 && z == 8) return Level13Blocks.TEAL_CHAIR.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.EAST);
			if (x == 15 && z == 9) return Level13Blocks.TEAL_CHAIR.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
		}
		if (dy == 2 && x == 21 && z == 4) {
			return Level13Blocks.WALL_CABINET_WHITE.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.SOUTH);
		}
		if (x == 22 && z == 5 && (dy == 1 || dy == 2)) {
			return Level13Blocks.FRIDGE.defaultBlockState()
					.setValue(Level13FridgeBlock.FACING, Direction.WEST)
					.setValue(Level13FridgeBlock.HALF, dy == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
					.setValue(Level13FridgeBlock.OPEN, false)
					.setValue(Level13FridgeBlock.STOCKED, true);
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static @Nullable BlockState s05Block(int x, int dy, int z) {
		if (dy == 0) return Level13Blocks.FLOOR_LINOLEUM_WHITE.defaultBlockState();
		if (dy == 4) {
			if (x == 9 && z == 10) return Level13Blocks.ROOM_LIGHT.defaultBlockState().setValue(Level13LampBlock.MODE, Level13LampBlock.Mode.LIT);
			return Level13Blocks.CEILING_POPCORN.defaultBlockState();
		}
		if (z == 9 && (x == 9 || x == 10)) return Level13Blocks.WALL_DRYWALL.defaultBlockState();
		if (x == 8 && z == 9 && (dy == 1 || dy == 2)) {
			return Level13Blocks.FRIDGE.defaultBlockState()
					.setValue(Level13FridgeBlock.FACING, Direction.SOUTH)
					.setValue(Level13FridgeBlock.HALF, dy == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
					.setValue(Level13FridgeBlock.OPEN, true)
					.setValue(Level13FridgeBlock.STOCKED, true);
		}
		return Blocks.AIR.defaultBlockState();
	}

	private static @Nullable BlockState s06Block(int x, int dy, int z) {
		if (dy == 0) return Level13Blocks.FLOOR_TERRAZZO_BORDER.defaultBlockState();
		if (dy == 4) {
			if (x == 5 && z == 11) return Level13Blocks.ROOM_LIGHT.defaultBlockState().setValue(Level13LampBlock.MODE, Level13LampBlock.Mode.LIT);
			return Level13Blocks.CEILING_POPCORN.defaultBlockState();
		}
		if (z == 9) return Level13Blocks.WALL_RUINED.defaultBlockState();
		if (dy == 2 && x == 5 && z == 10) {
			return Level13Blocks.REALLIANCE_POSTER.defaultBlockState().setValue(Level13PropBlock.FACING, Direction.NORTH);
		}
		if (dy == 1 && x == 4 && z == 10) return Level13Blocks.RUBBLE.defaultBlockState();
		return Blocks.AIR.defaultBlockState();
	}
}
