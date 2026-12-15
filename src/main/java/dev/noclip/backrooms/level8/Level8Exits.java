package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.ExitSigns;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/** Words in Level 8 (core.ExitSigns). B02: only the M.E.G. welcome sign by the entrance pool; B21 adds every exit. */
final class Level8Exits {
	/** Scratched-in words are pale against the dark limestone. */
	private static final int CARVED = 0xE2DCCE;
	/** The sign's paint (plan: M.E.G. sign yellow-green, high contrast under shaders). */
	static final int MEG_PAINT = 0xDDF86B;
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
		// B19: the hive's one word, the church's glyphs and relic warning, the 203 door, the old record, the crack, the road.
		for (ExitSigns.Hint hint : List.of(welcome(), ExitSigns.onWall("l8.vent_warning", foot.offset(-1, 1, 1), Direction.EAST, 70),
				passage(Level8SideCaves.SPIDERS, "l8.spider_glyph", -2, 4).inColor(GLYPH), passage(Level8SideCaves.HIVE, "l8.hive_pray", -2, 6),
				passage(Level8SideCaves.CHURCH, "l8.church_glyphs", -2, 5).inColor(GLYPH), passage(Level8SideCaves.CHURCH, "l8.relic_warning", 2, 9),
				passage(Level8SideCaves.CAMP4, "l8.door_203", -2, 7), passage(Level8SideCaves.OLD_CAMP, "l8.old_record", 2, 6),
				passage(Level8SideCaves.POOL, "l8.crack_warning", -2, 8), passage(Level8SideCaves.ROAD, "l8.road_end", 2, 6),
				// B21: the tar's warning, the silver tunnel's, the scratched wall itself, the ledge's.
				passage(Level8SideCaves.TAR, "l8.tar_warning", 2, 5), passage(Level8SideCaves.SILVER, "l8.silver_warning", -2, 3),
				endWall(Level8SideCaves.WALL93, "l8.wall93", Level8SideCaves.WALL93_AT), passage(Level8SideCaves.LEDGE205, "l8.ledge205", -4, 5))) {
			int x = (int) Math.floor(hint.at().x), z = (int) Math.floor(hint.at().z);
			if (x >> 4 == chunk.x() && z >> 4 == chunk.z()) out.add(hint);
		}
		return out;
	}

	/** Where the spider nests' glyphs are written (the camera's scene: Level8Happenings). */
	static Vec3 glyph() {
		return passage(Level8SideCaves.SPIDERS, "l8.spider_glyph", -2, 4).at();
	}

	/** A hint on the wall that ends an alcove ({@code at} blocks in from its mouth), facing back out. */
	private static ExitSigns.Hint endWall(Level8SideCaves.Side side, String key, int at) {
		int[] w = side.world(0, 2 + at);
		return ExitSigns.onWall(key, new BlockPos(w[0], side.feet() + 1, w[1]), side.out().getOpposite(), 60);
	}

	/** A hint on a place's passage wall: across -2 (left going in) or 2, some way along. */
	private static ExitSigns.Hint passage(Level8SideCaves.Side side, String key, int across, int along) {
		int[] w = side.world(across, along);
		Direction facing = across < 0 ? side.out().getCounterClockWise() : side.out().getClockWise();
		return ExitSigns.onWall(key, new BlockPos(w[0], side.feet() + 1, w[1]), facing, 60);
	}
}
