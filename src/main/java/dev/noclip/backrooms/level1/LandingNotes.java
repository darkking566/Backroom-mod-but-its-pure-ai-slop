package dev.noclip.backrooms.level1;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Notes on the floor near where people come out in Level 1 (docs/1-遊戲玩法/README.md, "Level 1 落點附近的紙條", the
 * user, 2026-11-30). Two kinds, written apart: an exit note says what the way on to Level 2 looks like (the stairs
 * down through a hole in the floor, or the halls where the pipes crowd in) and roughly which way it is; a rumour says
 * who else is down here, M.E.G.'s outpost First Light above all, and roughly which way they camp. The direction is
 * worked out from where the note lies when it is read, so it is true for that stretch of Level 1.
 */
final class LandingNotes {
	/** Wordings of each note. */
	static final int VARIANTS = 2;
	/** How far from the landing the notes lie, in blocks. */
	private static final int NEAR = 3, FAR = 8;
	/** No new notes where one already lies this close (the next person through the same exit finds the same notes). */
	private static final int ALREADY = 16;
	/** How far the writers knew their way around, in districts. */
	private static final int EXIT_SEARCH = 6, RUMOR_SEARCH = 8;
	/** Pipe zones lie round the middle of some regions this many blocks wide (Level1Layout.pipeZone). */
	private static final int REGION = Level1Layout.DISTRICT * 4;
	/** Rumours mention the settlements in this order: M.E.G. first, since the note is there to send people to it. */
	private static final Level1Layout.Base[] ORDER = {
			Level1Layout.Base.FIRST_LIGHT, Level1Layout.Base.TRADERS_KEEP, Level1Layout.Base.HIPPOCRATES,
			Level1Layout.Base.BLINK, Level1Layout.Base.CORNUCOPIA, Level1Layout.Base.TOMS, Level1Layout.Base.SIGNUP};

	private LandingNotes() {
	}

	/** Someone came out in Level 1 here: unless notes already lie nearby, put down one of each kind a few steps away. */
	static void lay(ServerLevel level, BlockPos landing) {
		if (near(level, landing)) return;
		Random random = new Random(level.getRandom().nextLong());
		List<BlockPos> spots = spots(level, landing, random);
		LandingNoteBlock.Kind[] kinds = LandingNoteBlock.Kind.values();
		for (int i = 0; i < kinds.length && i < spots.size(); i++) {
			BlockState note = Level1Blocks.LANDING_NOTE.defaultBlockState()
					.setValue(LandingNoteBlock.KIND, kinds[i])
					.setValue(LandingNoteBlock.VARIANT, random.nextInt(VARIANTS))
					.setValue(LandingNoteBlock.FACING, Direction.from2DDataValue(random.nextInt(4)));
			level.setBlock(spots.get(i), note, Block.UPDATE_ALL);
		}
	}

	/** Whether a note already lies within ALREADY blocks of {@code at} on the same floor. */
	static boolean near(ServerLevel level, BlockPos at) {
		for (BlockPos pos : BlockPos.betweenClosed(at.offset(-ALREADY, -1, -ALREADY), at.offset(ALREADY, 1, ALREADY))) {
			if (level.isLoaded(pos) && level.getBlockState(pos).is(Level1Blocks.LANDING_NOTE)) return true;
		}
		return false;
	}

	/** Free floor round the landing, nearest rings first, the spots at least three blocks apart. */
	private static List<BlockPos> spots(ServerLevel level, BlockPos landing, Random random) {
		List<BlockPos> out = new ArrayList<>();
		for (int r = NEAR; r <= FAR && out.size() < 2; r++) {
			List<BlockPos> ring = new ArrayList<>();
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
					BlockPos at = landing.offset(dx, 0, dz);
					if (free(level, at)) ring.add(at);
				}
			}
			Collections.shuffle(ring, random);
			for (BlockPos at : ring) {
				if (out.size() >= 2) break;
				if (out.stream().anyMatch(o -> o.distManhattan(at) < 3)) continue;
				out.add(at);
			}
		}
		return out;
	}

	/** Open air with headroom over a full floor. */
	private static boolean free(ServerLevel level, BlockPos at) {
		if (!level.isLoaded(at)) return false;
		if (!level.getBlockState(at).isAir() || !level.getBlockState(at.above()).isAir()) return false;
		BlockPos below = at.below();
		return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
	}

	/** Shows the reader what the note at {@code pos} says. */
	static void read(ServerLevel level, ServerPlayer reader, BlockPos pos, BlockState state) {
		long seed = Level1ChunkGenerator.planSeed(level.getChunkSource().randomState());
		Component text = text(seed, pos.getX(), pos.getZ(), state.getValue(LandingNoteBlock.KIND), state.getValue(LandingNoteBlock.VARIANT));
		reader.sendSystemMessage(Component.translatable("message.noclip_backrooms.level1.note.header").withStyle(ChatFormatting.GRAY)
				.append(" ").append(text.copy().withStyle(ChatFormatting.WHITE)));
	}

	/** What a note of this kind and wording says when it lies at (x, z). */
	static Component text(long seed, int x, int z, LandingNoteBlock.Kind kind, int variant) {
		String key = "message.noclip_backrooms.level1.note.";
		int wording = Math.floorMod(variant, VARIANTS);
		if (kind == LandingNoteBlock.Kind.EXIT) {
			int[] stairs = nearestStairsDown(seed, x, z);
			int[] pipes = nearestPipeZone(seed, x, z);
			int[] to = stairs;
			String what = "stairs";
			if (pipes != null && (stairs == null || distance(pipes, x, z) < distance(stairs, x, z))) {
				to = pipes;
				what = "pipes";
			}
			if (to == null) return Component.translatable(key + "exit.none." + wording);
			return Component.translatable(key + "exit." + what + "." + wording, way(to, x, z), steps(to, x, z, 10));
		}
		Level1Layout.Base base = null;
		int[] camp = null;
		for (Level1Layout.Base candidate : ORDER) {
			camp = nearestBase(seed, x, z, candidate);
			if (camp != null) {
				base = candidate;
				break;
			}
		}
		if (base == null) return Component.translatable(key + "rumor.none." + wording);
		return Component.translatable(key + "rumor." + base.name().toLowerCase(Locale.ROOT) + "." + wording,
				way(camp, x, z), steps(camp, x, z, 50));
	}

	/** The top of the nearest stairs down to Level 2 within EXIT_SEARCH districts, or null. */
	static int @Nullable [] nearestStairsDown(long seed, int x, int z) {
		int dx0 = Math.floorDiv(x, Level1Layout.DISTRICT), dz0 = Math.floorDiv(z, Level1Layout.DISTRICT);
		int[] best = null;
		for (int dx = dx0 - EXIT_SEARCH; dx <= dx0 + EXIT_SEARCH; dx++) {
			for (int dz = dz0 - EXIT_SEARCH; dz <= dz0 + EXIT_SEARCH; dz++) {
				for (HallPlan.Placed placed : Level1Layout.exits(seed, dx, dz)) {
					if (placed.exit() != Level1Exit.STAIRS_DOWN) continue;
					int[] spot = placed.spot();
					if (best == null || distance(spot, x, z) < distance(best, x, z)) best = spot;
				}
			}
		}
		return best;
	}

	/** The middle of the nearest pipe zone (the walk to Level 2 the wiki gives) in this region or the next two out, or null. */
	static int @Nullable [] nearestPipeZone(long seed, int x, int z) {
		int rx0 = Math.floorDiv(x, REGION), rz0 = Math.floorDiv(z, REGION);
		int[] best = null;
		for (int rx = rx0 - 2; rx <= rx0 + 2; rx++) {
			for (int rz = rz0 - 2; rz <= rz0 + 2; rz++) {
				int[] middle = {rx * REGION + REGION / 2, rz * REGION + REGION / 2};
				if (Level1Layout.pipeZone(seed, middle[0], middle[1]) < 0) continue;
				if (best == null || distance(middle, x, z) < distance(best, x, z)) best = middle;
			}
		}
		return best;
	}

	/** The middle of the nearest settlement of this kind within RUMOR_SEARCH districts, or null. */
	static int @Nullable [] nearestBase(long seed, int x, int z, Level1Layout.Base kind) {
		int dx0 = Math.floorDiv(x, Level1Layout.DISTRICT), dz0 = Math.floorDiv(z, Level1Layout.DISTRICT);
		int[] best = null;
		for (int dx = dx0 - RUMOR_SEARCH; dx <= dx0 + RUMOR_SEARCH; dx++) {
			for (int dz = dz0 - RUMOR_SEARCH; dz <= dz0 + RUMOR_SEARCH; dz++) {
				if (Level1Layout.base(seed, dx, dz) != kind) continue;
				int[] middle = {dx * Level1Layout.DISTRICT + Level1Layout.DISTRICT / 2, dz * Level1Layout.DISTRICT + Level1Layout.DISTRICT / 2};
				if (best == null || distance(middle, x, z) < distance(best, x, z)) best = middle;
			}
		}
		return best;
	}

	private static double distance(int[] to, int x, int z) {
		return Math.hypot(to[0] - x, to[1] - z);
	}

	/** "north-east", as the wandering trader in Level 0 says it. */
	private static Component way(int[] to, int x, int z) {
		double degrees = Math.toDegrees(Math.atan2(to[0] - x, -(to[1] - z)));
		return Component.translatable("wanderer.noclip_backrooms.dir." + Math.floorMod((int) Math.round(degrees / 45.0), 8));
	}

	/** The distance in steps, rounded to {@code round} (the rumours only roughly). */
	private static int steps(int[] to, int x, int z, int round) {
		return Math.max(round, (int) Math.round(distance(to, x, z) / round) * round);
	}
}
