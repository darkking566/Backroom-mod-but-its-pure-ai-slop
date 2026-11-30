package dev.noclip.backrooms.level4;

import dev.noclip.backrooms.core.ExitSigns;

/**
 * The words beside Level 4's ways out (core.ExitSigns), in marker on the office walls. The wild exits may vanish
 * when nobody is looking (Level4VanishingExits); their words stay, beside nothing.
 */
final class Level4ExitSigns {
	static final int MARKER = 0x1F2024;

	private Level4ExitSigns() {
	}

	static void register() {
		ExitSigns.level(Level4::is, MARKER)
				.wall("l4.elevator_3", Level4Blocks.OFFICE_ELEVATOR)
				.wall("l4.stairwell_5", Level4Blocks.OFFICE_STAIRWELL_5)
				.wall("l4.stairwell_6", Level4Blocks.OFFICE_STAIRWELL_6)
				.wall("l4.basement_71", Level4Blocks.OFFICE_BASEMENT_71)
				.wall("l4.door_4p3", Level4Blocks.OFFICE_DOOR_4P3)
				.wall("l4.door_11", Level4Blocks.OFFICE_DOOR_11)
				.wall("l4.door_13", Level4Blocks.OFFICE_DOOR_13)
				.floor("l4.hatch_2", Level4Blocks.OFFICE_HATCH_2)
				.register();
	}
}
