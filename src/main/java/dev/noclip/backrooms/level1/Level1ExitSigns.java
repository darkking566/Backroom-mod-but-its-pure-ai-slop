package dev.noclip.backrooms.level1;

import dev.noclip.backrooms.core.ExitSigns;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The words beside Level 1's ways out (core.ExitSigns), in black marker on the concrete: above the doors and openings
 * in the service rooms, on the floor in front of the cracked pillars and lone door frames, beside the cellar hatches,
 * and at the top of the stairs down to Level 2 and up to Level 0 (the darkness they end in is far from where you
 * decide).
 */
final class Level1ExitSigns {
	static final int MARKER = 0x1E1C1A;

	private Level1ExitSigns() {
	}

	static void register() {
		ExitSigns.level(Level1::is, MARKER)
				.wall("l1.white_door", Level1Blocks.WHITE_DOOR, Level1Blocks.WHITE_DOOR_TOP)
				.wall("l1.reinforced_door", Level1Blocks.REINFORCED_DOOR, Level1Blocks.REINFORCED_DOOR_TOP)
				.wall("l1.automatic_door", Level1Blocks.AUTOMATIC_DOOR, Level1Blocks.AUTOMATIC_DOOR_TOP)
				.wall("l1.pickaxe_door", Level1Blocks.PICKAXE_DOOR, Level1Blocks.PICKAXE_DOOR_TOP)
				.wall("l1.concrete_door", Level1Blocks.CONCRETE_DOOR, Level1Blocks.CONCRETE_DOOR_TOP)
				.wall("l1.glass_door", Level1Blocks.GLASS_DOOR, Level1Blocks.GLASS_DOOR_TOP)
				.wall("l1.symbol_door", Level1Blocks.SYMBOL_DOOR, Level1Blocks.SYMBOL_DOOR_TOP)
				.wall("l1.frozen_door", Level1Blocks.FROZEN_DOOR, Level1Blocks.FROZEN_DOOR_TOP)
				.wall("l1.bunker_door", Level1Blocks.BUNKER_DOOR, Level1Blocks.BUNKER_DOOR_TOP)
				.wall("l1.cold_door", Level1Blocks.COLD_DOOR, Level1Blocks.COLD_DOOR_TOP)
				.wall("l1.elevator_door", Level1Blocks.ELEVATOR_DOOR, Level1Blocks.ELEVATOR_DOOR_TOP)
				.wall("l1.white_wood_door", Level1Blocks.WHITE_WOOD_DOOR, Level1Blocks.WHITE_WOOD_DOOR_TOP)
				.wall("l1.root_door", Level1Blocks.ROOT_DOOR, Level1Blocks.ROOT_DOOR_TOP)
				.wall("l1.attic_hatch", Level1Blocks.ATTIC_HATCH)
				.wall("l1.outdoor_gap", Level1Blocks.OUTDOOR_GAP)
				.wall("l1.wall_vent", Level1Blocks.WALL_VENT)
				.wall("l1.inverted_wall", Level1Blocks.INVERTED_WALL)
				.wall("l1.palace_painting", Level1Blocks.PALACE_PAINTING)
				.wall("l1.outlet_wall", Level1Blocks.OUTLET_WALL)
				.wall("l1.cracked_pillar", Level1Blocks.CRACKED_PILLAR)
				.wall("l1.door_frame", Level1Blocks.DOOR_FRAME, Level1Blocks.DOOR_FRAME_TOP)
				.wall("l1.booth_drawer", Level1Blocks.BOOTH_DRAWER)
				.floor("l1.cellar_hatch", Level1Blocks.CELLAR_HATCH)
				.custom("l1.stairs_down", (level, pos, state, exit) -> topOfStairs(pos, exit.key()), Level1Blocks.DARKNESS_BELOW)
				.custom("l1.stairs_up", (level, pos, state, exit) -> topOfStairs(pos, exit.key()), Level1Blocks.DARKNESS_ABOVE)
				.register();
	}

	/**
	 * Stairs (Level1Exits.stairsDown / stairsUp) run along +Z from the hall floor and end, seven blocks on, in the
	 * darkness: the words go on the hall floor just before the first step, read by someone about to go down (or up).
	 */
	private static ExitSigns.Hint topOfStairs(BlockPos darkness, String key) {
		BlockPos air = new BlockPos(darkness.getX(), Level1ChunkGenerator.FLOOR_Y + 1, darkness.getZ() - 7);
		return ExitSigns.onFloor(key, air, Direction.NORTH);
	}
}
