package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.ExitSigns;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** Words in Level 8 (core.ExitSigns). B02: only the M.E.G. welcome sign by the entrance pool; B21 adds every exit. */
final class Level8Exits {
	/** Scratched-in words are pale against the dark limestone. */
	private static final int CARVED = 0xC8C2B4;
	/** The sign's paint (plan: M.E.G. sign yellow-green). */
	static final int MEG_PAINT = 0xC9E05A;
	/** The spider nests' glyphs glow a sickly green. */
	static final int GLYPH = 0x8CFFA0;

	private Level8Exits() {
	}

	static void register() {
		ExitSigns.level(Level8::is, CARVED).extra(Level8Exits::planned).extra(Level8Waymarks::hints).register();
	}

	static ExitSigns.Hint welcome() {
		BlockPos board = new BlockPos(Level8Layout.POOL_X, Level8Layout.SIGN_Y, Level8Layout.SIGN_Z);
		return ExitSigns.onWall("l8.welcome", board, Direction.SOUTH, 120).inColor(MEG_PAINT);
	}

	private static List<ExitSigns.Hint> planned(ServerLevel level, ChunkPos chunk) {
		List<ExitSigns.Hint> out = new java.util.ArrayList<>();
		// Under the vent ladder in the Rotness Jungle (出入口表 "2"): a board on the wall beside it.
		BlockPos foot = Level8Jungle.ladderFoot();
		// The glowing glyphs by the spider nests' mouth (附件 #21), on the passage's west wall.
		var spiders = Level8SideCaves.SPIDERS;
		int[] g = spiders.world(-2, 4);
		BlockPos glyph = new BlockPos(g[0], spiders.feet() + 1, g[1]);
		for (ExitSigns.Hint hint : List.of(welcome(), ExitSigns.onWall("l8.vent_warning", foot.offset(-1, 1, 1), Direction.EAST, 70),
				ExitSigns.onWall("l8.spider_glyph", glyph, spiders.out().getCounterClockWise(), 60).inColor(GLYPH))) {
			int x = (int) Math.floor(hint.at().x), z = (int) Math.floor(hint.at().z);
			if (x >> 4 == chunk.x() && z >> 4 == chunk.z()) out.add(hint);
		}
		return out;
	}
}
