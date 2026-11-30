package dev.noclip.backrooms.level3;

import dev.noclip.backrooms.core.ExitSigns;

/**
 * The words beside Level 3's ways out (core.ExitSigns), in chalk on the station's brick and steel: above the
 * elevators, beside the door in Base Gamma, and on the floor by the car.
 */
final class Level3ExitSigns {
	static final int CHALK = 0xD8D2C2;

	private Level3ExitSigns() {
	}

	static void register() {
		ExitSigns.level(Level3::is, CHALK)
				.wall("l3.elevator", Level3Blocks.ELEVATOR)
				.wall("l3.base_gamma_door", Level3Blocks.BASE_GAMMA_DOOR)
				.wall("l3.car", Level3Blocks.CAR)
				.register();
	}
}
