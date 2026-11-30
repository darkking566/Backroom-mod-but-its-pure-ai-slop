package dev.noclip.backrooms.level0p1;

import dev.noclip.backrooms.core.ExitSigns;

/**
 * The words beside Zenith Station's ways out (core.ExitSigns), in marker on the white steel: by the yellow doorways
 * back to Level 0 and by the tears that cut you out to somewhere else.
 */
final class ZenithExitSigns {
	static final int MARKER = 0x23252B;

	private ZenithExitSigns() {
	}

	static void register() {
		ExitSigns.level(Level0p1::is, MARKER)
				.wall("l0p1.yellow_doorway", ZenithBlocks.YELLOW_DOORWAY)
				.wall("l0p1.static_tear", ZenithBlocks.STATIC_TEAR)
				.register();
	}
}
