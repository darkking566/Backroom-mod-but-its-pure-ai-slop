package dev.noclip.backrooms.core;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Places where finding your way fails (Level 11's deep dead city): held maps stop drawing (mixin.MapItemJammed) and
 * mapping beacons refuse (field.Evidence). Levels register where; registered once at start-up, so nothing to reset.
 */
public final class NavJam {
	private static final List<BiPredicate<ServerLevel, BlockPos>> JAMS = new CopyOnWriteArrayList<>();

	private NavJam() {
	}

	public static void register(BiPredicate<ServerLevel, BlockPos> jam) {
		JAMS.add(jam);
	}

	public static boolean jammed(ServerLevel level, BlockPos pos) {
		for (BiPredicate<ServerLevel, BlockPos> j : JAMS) {
			if (j.test(level, pos)) return true;
		}
		return false;
	}
}
