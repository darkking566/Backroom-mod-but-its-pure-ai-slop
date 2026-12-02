package dev.noclip.backrooms.level5;

import dev.noclip.backrooms.core.ExitSigns;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * The words beside Level 5's ways out (core.ExitSigns), written in faded gold ink on the hotel walls
 * and scratched beside the sealed Level 6 hatch at the bottom of the Boiler Room descent shaft.
 */
final class Level5ExitSigns {
	static final int GOLD_INK = 0xC8A85A;

	private Level5ExitSigns() {
	}

	static void register() {
		ExitSigns.level(Level5::is, GOLD_INK)
				.wall("l5.stairwell_4", Level5Blocks.HOTEL_STAIRWELL_4)
				.wall("l5.elevator_3", Level5Blocks.HOTEL_ELEVATOR_3)
				.extra(Level5ExitSigns::descentHint)
				.register();
	}

	private static List<ExitSigns.Hint> descentHint(ServerLevel level, ChunkPos chunk) {
		long seed = Level5ChunkGenerator.planSeed(level.getChunkSource().randomState());
		int rx = Math.floorDiv(chunk.getMinBlockX(), Level5Plan.SIZE);
		int rz = Math.floorDiv(chunk.getMinBlockZ(), Level5Plan.SIZE);
		List<ExitSigns.Hint> out = new ArrayList<>();
		for (int drx = 0; drx <= 1; drx++) {
			for (int drz = 0; drz <= 1; drz++) {
				Level5Plan plan = Level5Plan.of(seed, rx + drx, rz + drz);
				int x = (rx + drx) * Level5Plan.SIZE + plan.descentI * Level5Plan.CELL + 3;
				int z = (rz + drz) * Level5Plan.SIZE + plan.descentJ * Level5Plan.CELL + 3;
				if ((x >> 4) != chunk.x() || (z >> 4) != chunk.z()) continue;
				out.add(new ExitSigns.Hint("l5.descent_6",
						new Vec3(x + 0.5, Level5Layout.DESCENT_FLOOR_Y + 1.03, z + 0.5),
						Direction.NORTH, true, 140));
			}
		}
		return out;
	}
}
