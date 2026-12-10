package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.ExitSigns;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Where the Ninth Avenue's markers stand in one world: on the tunnel wall to the right of the way at each
 * {@link Level8Avenue.Mark} (or the left wall if the right is too far), facing into the tunnel, with the number painted
 * above, a warning below the one before a turning cave, and now and then a few words scratched by someone before you.
 * The walls depend on the world's caves, so this is worked out per seed (once, about a hundred and forty markers).
 */
final class Level8Waymarks {
	/** The last world's markers; one world at a time is open, and another seed just works them out again. */
	private static volatile @Nullable Placed placed;
	static final int SCRAWLS = 6;

	record Marker(Level8Avenue.Mark mark, BlockPos pos, Direction facing, boolean left) {
	}

	private record Placed(long seed, Map<Long, Marker> byPos) {
	}

	private Level8Waymarks() {
	}

	/** The marker at this position, as a plan stand-in (a redstone wall torch: lit = arrow left; Level8ChunkGenerator.placed swaps it), or null. */
	static @Nullable BlockState at(long seed, int x, int y, int z) {
		if (Level8Avenue.kind(Math.floorDiv(x, Level8Caves.CELL), Math.floorDiv(y, Level8Caves.CELL), Math.floorDiv(z, Level8Caves.CELL)) == null) {
			return null;
		}
		Marker m = markers(seed).get(BlockPos.asLong(x, y, z));
		return m == null ? null : Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.FACING, m.facing())
				.setValue(RedstoneWallTorchBlock.LIT, m.left());
	}

	static Map<Long, Marker> markers(long seed) {
		Placed p = placed;
		if (p == null || p.seed() != seed) {
			p = new Placed(seed, place(seed));
			placed = p;
		}
		return p.byPos();
	}

	private static Map<Long, Marker> place(long seed) {
		Map<Long, Marker> out = new HashMap<>();
		for (Level8Avenue.Mark mark : Level8Avenue.marks()) {
			Marker m = wall(seed, mark, mark.travel().getClockWise());
			if (m == null) m = wall(seed, mark, mark.travel().getCounterClockWise());
			if (m != null) out.put(m.pos().asLong(), m);
		}
		return out;
	}

	/** The open block against the wall on side {@code side} of the line, or null if no wall within reach. */
	private static @Nullable Marker wall(long seed, Level8Avenue.Mark mark, Direction side) {
		Vec3 n = new Vec3(side.getStepX(), 0, side.getStepZ());
		BlockPos last = null;
		for (int k = 0; k <= 6; k++) {
			BlockPos b = BlockPos.containing(mark.at().add(n.scale(k)));
			// The Empty Nest's hall is a wall too: a marker may hang on its outside, never end up inside it.
			Level8Caves.Fill f = Level8Outpost.inside(b.getX(), b.getY(), b.getZ()) || Level8Landmarks.inside(b.getX(), b.getY(), b.getZ())
					|| Level8Jungle.inside(b.getX(), b.getY(), b.getZ()) || Level8SideCaves.inside(b.getX(), b.getY(), b.getZ()) ? Level8Caves.Fill.ROCK
					: Level8Caves.fill(seed, Level8Caves.Versions.NONE, b.getX(), b.getY(), b.getZ());
			if (f == Level8Caves.Fill.AIR) {
				last = b;
				continue;
			}
			if (last == null || f != Level8Caves.Fill.ROCK) return null;
			Direction facing = side.getOpposite();
			// Looking at the wall (along side), your right hand is side's clockwise.
			return new Marker(mark, last, facing, mark.travel() != side.getClockWise());
		}
		return null;
	}

	/** The words that go with the markers in one chunk (core.ExitSigns writes them once, as the chunk first loads). */
	static List<ExitSigns.Hint> hints(ServerLevel level, ChunkPos chunk) {
		long seed = Level8ChunkGenerator.planSeed(level.getChunkSource().randomState());
		List<ExitSigns.Hint> out = new ArrayList<>();
		for (Marker m : markers(seed).values()) {
			if (m.pos().getX() >> 4 != chunk.x() || m.pos().getZ() >> 4 != chunk.z()) continue;
			if (!level.getBlockState(m.pos()).is(Level8Blocks.WAYMARK)) continue;
			Direction f = m.facing();
			Vec3 plate = Vec3.atCenterOf(m.pos()).subtract(f.getStepX() * 0.44, 0, f.getStepZ() * 0.44);
			out.add(new ExitSigns.Hint("l8.mark", plate.add(0, 0.62, 0), f, false, 80, 0xC9E05A, List.of(m.mark().number())));
			if (m.mark().beforeTurn()) out.add(new ExitSigns.Hint("l8.turn_ahead", plate.add(0, -0.62, 0), f, false, 90, 0xC9E05A, List.of()));
			else if (m.mark().number() % 9 == 4) {
				out.add(new ExitSigns.Hint("l8.scrawl_" + (m.mark().number() / 9 % SCRAWLS + 1), plate.add(0, -0.62, 0), f, false, 90));
			}
		}
		// The face-rock chamber's marker (附件 #10): a number lower than the avenue's own nearby.
		BlockPos face = Level8Landmarks.faceMark();
		if (face.getX() >> 4 == chunk.x() && face.getZ() >> 4 == chunk.z() && level.getBlockState(face).is(Level8Blocks.WAYMARK)) {
			out.add(new ExitSigns.Hint("l8.mark", Vec3.atCenterOf(face).add(0, 0.62, 0.44), Direction.NORTH, false, 80, 0xC9E05A, List.of(faceNumber(seed))));
		}
		return out;
	}

	/** The face chamber's number: six lower than the avenue marker nearest it. */
	static int faceNumber(long seed) {
		BlockPos face = Level8Landmarks.faceMark();
		Marker near = null;
		for (Marker m : markers(seed).values()) if (near == null || m.pos().distSqr(face) < near.pos().distSqr(face)) near = m;
		return Math.max(1, (near == null ? 1 : near.mark().number()) - 6);
	}
}
