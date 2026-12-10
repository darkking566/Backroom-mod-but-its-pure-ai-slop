package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.core.ExitSigns;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * Words in Level 9 (core.ExitSigns). B08: the neighbourhood watch's rules on the lamp posts (四.2 告示, rewritten, not
 * copied); B09 adds every way out.
 */
final class Level9Exits {
	/** Notice paper, faded under the sodium light. */
	private static final int PAPER = 0xD8D2BC;
	/** The rules a post may carry (graffiti.noclip_backrooms.exit.l9.rule_N); the last few are the twisted ones. */
	static final int RULES = 8;
	/** About a third of the lamp posts carry a notice. */
	static final double NOTICE_CHANCE = 0.35;

	private Level9Exits() {
	}

	static void register() {
		ExitSigns.level(Level9::is, PAPER).extra(Level9Exits::planned).register();
	}

	private static List<ExitSigns.Hint> planned(ServerLevel level, ChunkPos chunk) {
		long seed = Level9Events.seed(level);
		List<ExitSigns.Hint> out = new ArrayList<>();
		for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
			for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
				ExitSigns.Hint hint = notice(seed, Level9ChunkGenerator.column(seed, x, z, false));
				if (hint != null) out.add(hint);
			}
		}
		return out;
	}

	/** The notice on a lamp post, if this post has one: on the side facing the sidewalk, at eye height. */
	static ExitSigns.Hint notice(long seed, Level9ChunkGenerator.Column c) {
		if (!Level9Streets.lampAt(c) || Level9Layout.unit(seed, c.x(), c.z(), 61) >= NOTICE_CHANCE) return null;
		Direction facing = Level9Streets.towardRoad(c.street()).getOpposite();
		int rule = (int) (Level9Layout.unit(seed, c.x(), c.z(), 62) * RULES);
		Vec3 at = new Vec3(c.x() + 0.5 + facing.getStepX() * 0.16, c.ground() + 2.3, c.z() + 0.5 + facing.getStepZ() * 0.16);
		return new ExitSigns.Hint("l9.rule_" + rule, at, facing, false, 60);
	}
}
