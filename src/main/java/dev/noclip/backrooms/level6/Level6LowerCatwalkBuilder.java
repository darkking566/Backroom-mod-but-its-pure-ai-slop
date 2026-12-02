package dev.noclip.backrooms.level6;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Batch B11: Lower-tier Abyssal Mold Caverns &amp; Suspended Metal Catwalk
 * (#16 {@link Level6Layout.SpaceId#RICKETY_MOLD_CATWALK}).
 * <p>
 * Runs North–South along {@code lx = 72..96, lz = 40..124} centered around the Middle-tier downward ladder shaft
 * ({@code DOWN_SHAFT_X = 84, DOWN_SHAFT_Z = 80}), with organic bulging wet-rock &amp; mold-encrusted rift walls,
 * 14-block drop to the abyssal floor, suspended 3-block rusted grating walkway with sagging loose grates,
 * crooked railings with broken gaps, hanging ceiling chains, cantilevered wall brackets, stalactites,
 * giant 2x2x2 abyssal mold colonies, and survey rope/warning landings.
 */
final class Level6LowerCatwalkBuilder {
	static final int RIFT_CX = Level6Layout.DOWN_SHAFT_X; // 84
	static final int RIFT_MIN_Z = 40;
	static final int RIFT_MAX_Z = 124;
	static final int CATWALK_Y = Level6Layout.LOWER_CATWALK_Y; // 22

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	private enum PropKind {
		GIANT_MOLD,
		CATWALK_BRACKET,
		ROPE_REEL
	}

	private record PropCell(PropKind kind, Direction facing, int partIdx) {
	}

	private static final Map<BlockPos, PropCell> PROPS = buildProps();

	private Level6LowerCatwalkBuilder() {
	}

	/** Gently curving suspended catwalk centerline X at local Z (straightens cleanly into both B12 exits). */
	static int catwalkCenterX(int lz) {
		if ((lz >= 76 && lz <= 84) || lz <= 44 || lz >= 120) return RIFT_CX;
		return RIFT_CX + (int) Math.round(Math.sin((lz - 80) * 0.11) * 1.8);
	}

	/** Organic cavern rift half-width at (lz, y) so walls bulge and vault naturally. */
	static int riftHalfWidth(int lz, int y) {
		double base = 8.0 + Math.sin(lz * 0.13) * 1.4;
		if (y < 12) base -= (12 - y) * 0.45;
		if (y > 27) base -= (y - 27) * 0.65;
		return Math.max(4, (int) Math.round(base));
	}

	private static Map<BlockPos, PropCell> buildProps() {
		Map<BlockPos, PropCell> map = new HashMap<>();

		// Survey rope reel & drop warning sign on the central descent landing + north/south landings
		putBig(map, PropKind.ROPE_REEL, 2, 2, 1, RIFT_CX - 3, CATWALK_Y + 1, 77, Direction.SOUTH);
		putBig(map, PropKind.ROPE_REEL, 2, 2, 1, catwalkCenterX(54) - 1, CATWALK_Y + 1, 54, Direction.SOUTH);
		putBig(map, PropKind.ROPE_REEL, 2, 2, 1, catwalkCenterX(106) - 1, CATWALK_Y + 1, 106, Direction.NORTH);

		// Cantilevered steel brackets supporting the catwalk underneath every 6 blocks (no floating metal!)
		for (int lz = 44; lz <= 120; lz += 6) {
			int cx = catwalkCenterX(lz);
			putBig(map, PropKind.CATWALK_BRACKET, 1, 2, 2, cx - 2, CATWALK_Y - 2, lz, Direction.EAST);
			putBig(map, PropKind.CATWALK_BRACKET, 1, 2, 2, cx + 2, CATWALK_Y - 2, lz, Direction.WEST);
		}

		// Giant 2x2x2 abyssal mold colonies perched on rock ledges flanking the catwalk & down in the abyss
		int[] moldZs = {48, 58, 68, 74, 88, 98, 110, 118};
		for (int i = 0; i < moldZs.length; i++) {
			int mz = moldZs[i];
			int cx = catwalkCenterX(mz);
			int hw = riftHalfWidth(mz, CATWALK_Y);
			boolean leftSide = (i % 2 == 0);
			int mx = leftSide ? (RIFT_CX - hw + 1) : (RIFT_CX + hw - 3);
			// Mid-wall ledge cluster visible directly from the catwalk
			putBig(map, PropKind.GIANT_MOLD, 2, 2, 2, mx, CATWALK_Y - 1, mz, leftSide ? Direction.EAST : Direction.WEST);
			// Abyss floor cluster on opposite side
			int floorX = leftSide ? (cx + 3) : (cx - 5);
			putBig(map, PropKind.GIANT_MOLD, 2, 2, 2, floorX, Level6Layout.LOWER_FLOOR_Y + 1, mz + 2, Direction.NORTH);
		}

		return map;
	}

	private static void putBig(Map<BlockPos, PropCell> map, PropKind kind, int w, int d, int h,
			int ox, int oy, int oz, Direction facing) {
		int total = w * d * h;
		for (int p = 0; p < total; p++) {
			int x = p % w;
			int z = (p / w) % d;
			int y = p / (w * d);
			BlockPos off = switch (facing) {
				case EAST -> new BlockPos(-z, y, x);
				case SOUTH -> new BlockPos(-x, y, -z);
				case WEST -> new BlockPos(z, y, -x);
				default -> new BlockPos(x, y, z);
			};
			map.put(new BlockPos(ox, oy, oz).offset(off), new PropCell(kind, facing, p));
		}
	}

	static boolean owns(int lx, int y, int lz) {
		return y >= Level6Layout.LOWER_MIN_Y && y <= Level6Layout.LOWER_MAX_Y
				&& lz >= RIFT_MIN_Z && lz <= RIFT_MAX_Z
				&& lx >= 68 && lx <= 100;
	}

	/** Pure registry-free check for whether (lx, y, lz) has a solid catwalk deck supporting the player. */
	static boolean hasCatwalkDeck(int lx, int y, int lz) {
		if (y != CATWALK_Y) return false;
		boolean onLanding = lx >= RIFT_CX - 3 && lx <= RIFT_CX + 2 && lz >= 77 && lz <= 83;
		int cx = catwalkCenterX(lz);
		boolean onWalkway = lz >= RIFT_MIN_Z + 2 && lz <= RIFT_MAX_Z - 2 && Math.abs(lx - cx) <= 1;
		return onLanding || onWalkway;
	}

	static BlockState blockAt(long seed, int x, int y, int z) {
		int lx = Level6Layout.localCoord(x);
		int lz = Level6Layout.localCoord(z);

		// Multi-block 3D props (giant mold colonies, cantilevered brackets, rope/warning landings)
		PropCell prop = PROPS.get(new BlockPos(lx, y, lz));
		if (prop != null) {
			Level6BigBlock block = switch (prop.kind()) {
				case GIANT_MOLD -> (Level6BigBlock) Level6Blocks.L6_GIANT_MOLD_CLUSTER;
				case CATWALK_BRACKET -> (Level6BigBlock) Level6Blocks.L6_CATWALK_BRACKET;
				case ROPE_REEL -> (Level6BigBlock) Level6Blocks.L6_CAVERN_ROPE_REEL;
			};
			return block.defaultBlockState()
					.setValue(Level6FacingBlock.FACING, prop.facing())
					.setValue(Level6BigBlock.PART, prop.partIdx());
		}

		int hw = riftHalfWidth(lz, y);
		int distFromCenter = Math.abs(lx - RIFT_CX);
		int ceilY = 32 - (distFromCenter / 4);

		// Solid cavern rift shell & floor
		if (y <= Level6Layout.LOWER_FLOOR_Y || y >= ceilY || distFromCenter > hw || lz == RIFT_MIN_Z || lz == RIFT_MAX_Z) {
			int h = Math.floorMod(Level6Layout.hash(seed, lx, y * 31 + lz, 1110), 10);
			return (h < 4)
					? Level6Blocks.L6_CAVERN_MOLD_WALL.defaultBlockState()
					: Level6Blocks.L6_CAVERN_WET_ROCK.defaultBlockState();
		}

		// Natural rock shelf ledges protruding under the mid-wall giant mold clusters so they never float
		if (y == CATWALK_Y - 2 && distFromCenter >= hw - 2) {
			return Level6Blocks.L6_CAVERN_MOLD_WALL.defaultBlockState();
		}

		int cx = catwalkCenterX(lz);
		boolean onLanding = lx >= RIFT_CX - 3 && lx <= RIFT_CX + 2 && lz >= 77 && lz <= 83;
		boolean onWalkway = lz >= RIFT_MIN_Z + 2 && lz <= RIFT_MAX_Z - 2 && Math.abs(lx - cx) <= 1;

		// Suspended metal catwalk deck (y = 22)
		if (y == CATWALK_Y && (onLanding || onWalkway)) {
			// Periodic sagging loose grate panels along the main catwalk span (safe landing stays solid)
			if (!onLanding && lx == cx && Math.floorMod(lz, 6) == 0) {
				return Level6Blocks.L6_CATWALK_LOOSE_GRATE.defaultBlockState();
			}
			return Level6Blocks.L6_CATWALK_GRATE.defaultBlockState();
		}

		// Crooked rusted railings along outer catwalk edges (y = 23) with intentional broken gaps
		if (y == CATWALK_Y + 1 && onWalkway && !onLanding) {
			boolean leftEdge = (lx == cx - 1);
			boolean rightEdge = (lx == cx + 1);
			if (leftEdge || rightEdge) {
				int gapRoll = Math.floorMod(lz * 3 + (leftEdge ? 1 : 4), 9);
				if (gapRoll >= 2) {
					return Level6Blocks.L6_CATWALK_RAILING.defaultBlockState()
							.setValue(Level6FacingBlock.FACING, leftEdge ? Direction.WEST : Direction.EAST);
				}
			}
		}

		// Suspended ceiling chains anchoring the catwalk to the cavern vault (y = 23 .. ceilY - 1)
		if (y > CATWALK_Y && y < ceilY && !onLanding
				&& lz >= RIFT_MIN_Z + 4 && lz <= RIFT_MAX_Z - 4
				&& Math.floorMod(lz, 6) == 3
				&& (lx == cx - 2 || lx == cx + 2)) {
			return Level6Blocks.L6_HANGING_CHAIN_LONG.defaultBlockState();
		}

		// Cavern ceiling stalactites & broken pipe stubs hanging from the vault
		if (y == ceilY - 1 || y == ceilY - 2) {
			int h = Math.floorMod(Level6Layout.hash(seed, lx, lz, 1117), 16);
			if (h == 0 || (y == ceilY - 1 && h <= 2)) {
				return Level6Blocks.L6_ICICLE_STALACTITE.defaultBlockState()
						.setValue(Level6FacingBlock.FACING, Direction.NORTH);
			}
		}

		return AIR;
	}
}
