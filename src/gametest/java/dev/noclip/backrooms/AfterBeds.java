package dev.noclip.backrooms;

import dev.noclip.backrooms.core.LongBedBlock;
import net.minecraft.world.level.block.state.BlockState;

/** For "world matches generator" checks. */
public final class AfterBeds {
	private AfterBeds() {}

	/** Beds get their foot, or are left out for lack of room, after generation. */
	public static boolean differs(BlockState expected, BlockState actual) {
		return expected.isAir() && actual.getBlock() instanceof LongBedBlock
				|| actual.isAir() && expected.getBlock() instanceof LongBedBlock;
	}
}
