package dev.noclip.backrooms.level2;

import dev.noclip.backrooms.core.ExitSigns;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.SplittableRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/**
 * The words beside Level 2's ways out (core.ExitSigns): above every door, hatch and dugout in the tunnel walls, in
 * chalk; and, from the plan, on the tunnel walls by the ways out that are not doors: just before and after a stretch
 * folded into Level 38, and here and there for the long walk to 158, the Konami walk to the Hub and the restroom door
 * to 189 (Level2Heat).
 */
final class Level2ExitSigns {
	/** Chalk on grey concrete. */
	static final int CHALK = 0xDCD6C6;
	private static final int SCATTER = 216;
	/** The chance that one region has each of the scattered words, by key. */
	private static final String[] SCATTERED = {"l2.walk_158", "l2.konami_hub", "l2.restroom_189"};
	private static final double[] SCATTER_CHANCE = {0.5, 0.25, 0.3};
	private static final Direction[] DIRECTIONS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

	private Level2ExitSigns() {
	}

	static void register() {
		ExitSigns.Builder builder = ExitSigns.level(Level2::is, CHALK);
		for (var entry : Level2Blocks.EXITS.entrySet()) {
			builder.wall("l2." + entry.getKey().name().toLowerCase(Locale.ROOT), entry.getValue());
		}
		builder.wall("l2.noclip_wall", Level2Blocks.NOCLIP_WALL);
		builder.extra(Level2ExitSigns::planned).register();
	}

	/** The words from the plan whose wall is in this chunk. */
	private static List<ExitSigns.Hint> planned(ServerLevel level, ChunkPos chunk) {
		long seed = Level2ChunkGenerator.planSeed(level.getChunkSource().randomState());
		List<ExitSigns.Hint> out = new ArrayList<>();
		int rx0 = Math.floorDiv(chunk.getMinBlockX(), Level2Plan.SIZE), rx1 = Math.floorDiv(chunk.getMaxBlockX(), Level2Plan.SIZE);
		int rz0 = Math.floorDiv(chunk.getMinBlockZ(), Level2Plan.SIZE), rz1 = Math.floorDiv(chunk.getMaxBlockZ(), Level2Plan.SIZE);
		for (int rx = rx0; rx <= rx1; rx++) {
			for (int rz = rz0; rz <= rz1; rz++) {
				for (Spot spot : spots(seed, rx, rz)) {
					if (spot.x() < chunk.getMinBlockX() || spot.x() > chunk.getMaxBlockX()) continue;
					if (spot.z() < chunk.getMinBlockZ() || spot.z() > chunk.getMaxBlockZ()) continue;
					BlockPos wall = new BlockPos(spot.x(), Level2ChunkGenerator.FLOOR_Y + 2, spot.z());
					out.add(ExitSigns.onWall(spot.key(), wall, DIRECTIONS[spot.facing()], 110));
				}
			}
		}
		return out;
	}

	/** One planned word: the wall column it is written on, which way it faces (a Level2Plan direction), and what. */
	record Spot(String key, int x, int z, int facing) {
	}

	/** Every planned word of one region. */
	static List<Spot> spots(long seed, int rx, int rz) {
		Level2Plan plan = Level2Plan.of(seed, rx, rz);
		List<Spot> out = new ArrayList<>();
		int x0 = rx * Level2Plan.SIZE, z0 = rz * Level2Plan.SIZE;
		if (plan.foldCell >= 0) {
			// On the same side as the fold's own wall, one cell before it and one after, so it is read on the way in.
			int axis = plan.straightAxis(plan.foldCell);
			int i = plan.foldCell % Level2Plan.N, j = plan.foldCell / Level2Plan.N;
			for (int way : axis == 0 ? new int[] {Level2Plan.EAST, Level2Plan.WEST} : new int[] {Level2Plan.NORTH, Level2Plan.SOUTH}) {
				Spot spot = wallSpot(seed, plan, x0, z0, i + Level2Plan.DX[way], j + Level2Plan.DZ[way], plan.foldWall, "l2.fold_38");
				if (spot != null) out.add(spot);
			}
		}
		SplittableRandom random = new SplittableRandom(Level2Layout.hash(seed, rx, rz, SCATTER));
		for (int k = 0; k < SCATTERED.length; k++) {
			if (random.nextDouble() >= SCATTER_CHANCE[k]) continue;
			for (int attempt = 0; attempt < 30; attempt++) {
				int c = random.nextInt(Level2Plan.N * Level2Plan.N);
				int side = random.nextInt(4);
				if (plan.straightAxis(c) < 0 || c == plan.foldCell) continue;
				Spot spot = wallSpot(seed, plan, x0, z0, c % Level2Plan.N, c / Level2Plan.N, side, SCATTERED[k]);
				if (spot == null) continue;
				out.add(spot);
				break;
			}
		}
		return out;
	}

	/** The middle of the wall on side {@code side} of cell (i, j), if it is plain wall with tunnel floor in front. */
	private static Spot wallSpot(long seed, Level2Plan plan, int x0, int z0, int i, int j, int side, String key) {
		if (i < 0 || j < 0 || i >= Level2Plan.N || j >= Level2Plan.N) return null;
		int c = Level2Plan.cell(i, j);
		if (plan.roomOf[c] >= 0 || plan.isOpen(c, side) || plan.feature(c, side) != Level2Plan.Feature.NONE) return null;
		int ox = side == Level2Plan.WEST ? 0 : side == Level2Plan.EAST ? Level2Plan.CELL - 1 : 2;
		int oz = side == Level2Plan.NORTH ? 0 : side == Level2Plan.SOUTH ? Level2Plan.CELL - 1 : 2;
		int x = x0 + i * Level2Plan.CELL + ox, z = z0 + j * Level2Plan.CELL + oz;
		int facing = Level2Plan.opposite(side);
		if (Level2Layout.tile(seed, x, z).kind() != Level2Layout.Kind.WALL) return null;
		if (Level2Layout.tile(seed, x + Level2Plan.DX[facing], z + Level2Plan.DZ[facing]).kind() != Level2Layout.Kind.FLOOR) return null;
		return new Spot(key, x, z, facing);
	}
}
