package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.level9.Level9ChunkGenerator.Column;
import dev.noclip.backrooms.level9.Level9Layout.Street;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.LeafLitterBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * The main streets (二.1, 二.3, 三.4): wet unlined-or-wrongly-lined asphalt level across, rising and falling in half
 * blocks along; concrete sidewalks a curb's half block up; the sodium lamps; puddles, leaf litter and storm drains;
 * a dashed centre line and far too many zebra crossings (Fandom: the markings break every traffic rule); roundabouts
 * with a dry fountain or a lawn at most crossings, and turning circles where a street ends.
 * <p>Plan stand-ins (unit tests cannot register blocks), swapped by {@link Level9ChunkGenerator#placed}: black concrete
 * asphalt, polished blackstone slab half-asphalt, smooth stone sidewalk and its slab curb, white concrete paint,
 * polished basalt storm drain, an iron-bar pole with an end-rod foot, wall torches for lamp heads.
 */
final class Level9Streets {
	static final int LAMP_EVERY = 24, LAMP_ROW = 6, POST = 5;
	static final BlockState POLE = Blocks.IRON_BARS.defaultBlockState();
	static final BlockState FOOT = Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP);
	static final BlockState ASPHALT = Level9ChunkGenerator.ASPHALT;
	static final BlockState ASPHALT_HALF = Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState();
	static final BlockState SIDEWALK = Level9ChunkGenerator.SIDEWALK;
	static final BlockState CURB = Blocks.SMOOTH_STONE_SLAB.defaultBlockState();
	static final BlockState PAINT = Blocks.CONCRETE.white().defaultBlockState();
	static final BlockState PAINT_HALF = Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState();
	/** A puddle on a road that sits a half block up: the asphalt slab holding water. */
	static final BlockState PUDDLE_HALF = Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState()
			.setValue(net.minecraft.world.level.block.SlabBlock.WATERLOGGED, true);
	static final BlockState DRAIN = Blocks.POLISHED_BASALT.defaultBlockState();
	static final BlockState PUDDLE = Blocks.WATER.defaultBlockState();
	static final BlockState LEAVES = Blocks.LEAF_LITTER.defaultBlockState();
	static final BlockState BASIN = Blocks.STONE_BRICKS.defaultBlockState();
	static final BlockState BASIN_RIM = Blocks.STONE_BRICK_SLAB.defaultBlockState();
	static final BlockState LAWN = Level9ChunkGenerator.GRASS;
	/** Roundabouts: the island and the ring round it; turning circles. */
	static final double ISLAND = 6, RING = 16, CIRCLE = 12;

	enum LampMode { STEADY, FLICKER, DEAD }

	enum Crossing { NONE, PLAIN, ROUNDABOUT, TURNING }

	private Level9Streets() {
	}

	// --- crossings ---------------------------------------------------------------------------------------------

	/** How many street segments meet at the grid point {@code (i, j)}. */
	static int arms(long seed, int i, int j) {
		int n = 0;
		if (Level9Layout.vertical(seed, i, j - 1)) n++;
		if (Level9Layout.vertical(seed, i, j)) n++;
		if (Level9Layout.horizontal(seed, i - 1, j)) n++;
		if (Level9Layout.horizontal(seed, i, j)) n++;
		return n;
	}

	static Crossing crossing(long seed, int i, int j) {
		int arms = arms(seed, i, j);
		if (arms == 0) return Crossing.NONE;
		if (arms == 1) return Crossing.TURNING;
		if (arms >= 3 && Level9Layout.unit(seed, i, j, 52) < 0.6) return Crossing.ROUNDABOUT;
		return Crossing.PLAIN;
	}

	/** {gridI, gridJ, distance * 1000} of the crossing nearest a column. */
	static double[] nearCrossing(int x, int z) {
		int i = Math.round((float) x / Level9Layout.CELL), j = Math.round((float) z / Level9Layout.CELL);
		double dx = x + 0.5 - i * Level9Layout.CELL, dz = z + 0.5 - j * Level9Layout.CELL;
		return new double[] {i, j, Math.hypot(dx, dz)};
	}

	/** The island in the middle of a roundabout: lawn, or a dry fountain (Fandom). */
	static boolean fountain(long seed, int i, int j) {
		return Level9Layout.unit(seed, i, j, 53) < 0.55;
	}

	/** A column's surface override at a roundabout or turning circle: {band code, halves}, or null. */
	static int @Nullable [] crossingSurface(long seed, int x, int z) {
		double[] near = nearCrossing(x, z);
		if (near[2] >= RING + 2) return null;
		int i = (int) near[0], j = (int) near[1];
		Crossing kind = crossing(seed, i, j);
		if (kind != Crossing.ROUNDABOUT && kind != Crossing.TURNING) return null;
		int halves = (int) Math.round(2 * Level9Layout.baseGround(seed, i * Level9Layout.CELL, j * Level9Layout.CELL));
		double r = near[2];
		if (kind == Crossing.ROUNDABOUT) {
			if (r < ISLAND) return new int[] {2, halves + 1};
			if (r < RING) return new int[] {0, halves};
			return new int[] {1, halves + 1};
		}
		if (r < CIRCLE) return new int[] {0, halves};
		if (r < CIRCLE + 2) return new int[] {1, halves + 1};
		return null;
	}

	// --- lamps -------------------------------------------------------------------------------------------------

	/** Whether a lamp stands at this column: on the outer sidewalk row, at its spacing, away from the crossings. */
	static boolean lampAt(Column c) {
		Street s = c.street();
		if (s == null || c.offset() != LAMP_ROW || !s.square() || c.crossing()) return false;
		int along = c.along();
		if (along < 20 || along > Level9Layout.CELL - 20) return false;
		return Math.floorMod(along - (s.side() > 0 ? 0 : LAMP_EVERY / 2), LAMP_EVERY) == 0;
	}

	/** Half burn steady, a fifth flicker, the rest are dead (二.3). */
	static LampMode mode(long seed, int x, int z) {
		double u = Level9Layout.unit(seed, x, z, 51);
		return u < 0.5 ? LampMode.STEADY : u < 0.7 ? LampMode.FLICKER : LampMode.DEAD;
	}

	/** The way a lamp's head reaches: toward the road. */
	static Direction towardRoad(Street s) {
		if (s.vertical()) return s.side() > 0 ? Direction.WEST : Direction.EAST;
		return s.side() > 0 ? Direction.NORTH : Direction.SOUTH;
	}

	// --- the surface -------------------------------------------------------------------------------------------

	/** The centre line: a dash on one side of the middle, five on, five off (the road is unlined on some streets). */
	static boolean centreLine(long seed, Column c) {
		Street s = c.street();
		if (s == null || c.offset() != 0 || s.side() < 0 || c.crossing()) return false;
		if (Level9Layout.unit(seed, s.line(), s.seg() * 2 + (s.vertical() ? 1 : 0), 54) < 0.3) return false;
		return Math.floorMod(c.along(), 10) < 5;
	}

	/** Zebra crossings, three to five a segment where one would do: stripes across the road, every other block. */
	static boolean zebra(long seed, Column c) {
		Street s = c.street();
		if (s == null || c.offset() > 4 || c.crossing()) return false;
		int n = 3 + (int) Math.floorMod(Level9Layout.hash(seed, s.line(), s.seg() * 2 + (s.vertical() ? 1 : 0), 55), 3L);
		for (int k = 0; k < n; k++) {
			int at = 20 + (int) Math.floorMod(Level9Layout.hash(seed, s.line() * 7 + k, s.seg() * 2 + (s.vertical() ? 1 : 0), 56), 120L);
			if (c.along() >= at && c.along() < at + 4) return Math.floorMod(c.offset(), 2) == 0;
		}
		return false;
	}

	static boolean drain(Column c) {
		return c.street() != null && c.offset() == 4 && !c.crossing() && Math.floorMod(c.along(), 32) == 8;
	}

	static boolean puddle(long seed, Column c) {
		return Level9Layout.noise(seed, c.x() / 5.0, c.z() / 5.0, 61) > 0.78;
	}

	static boolean leafy(long seed, int x, int z) {
		return Level9Layout.noise(seed, x / 4.0, z / 4.0, 62) > 0.68;
	}

	/** The top block of a road, sidewalk or crossing column (at {@code c.ground()}), or null for other bands. */
	static @Nullable BlockState surface(long seed, Column c) {
		switch (c.paved()) {
			case 0 -> {
				if (drain(c)) return DRAIN;
				if (c.half()) return ASPHALT;
				if (zebra(seed, c) || centreLine(seed, c)) return PAINT;
				if (puddle(seed, c)) return PUDDLE;
				return ASPHALT;
			}
			case 1 -> {
				return SIDEWALK;
			}
			case 2 -> {
				return LAWN;
			}
			default -> {
				return null;
			}
		}
	}

	/** What stands on a paved column above its top block: the half block, leaf litter, lamps, the fountain. */
	static @Nullable BlockState above(long seed, Column c, int y) {
		int g = c.ground();
		if (lampAt(c)) {
			if (y == g + 1) return FOOT;
			if (y > g + 1 && y <= g + POST) return POLE;
			if (y == g + POST + 1) return head(seed, c);
			return null;
		}
		if (y == g + 1 && c.half()) {
			if (c.paved() != 0) return c.paved() == 1 ? CURB : null;
			if (drain(c)) return ASPHALT_HALF;
			if (zebra(seed, c) || centreLine(seed, c)) return PAINT_HALF;
			return puddle(seed, c) ? PUDDLE_HALF : ASPHALT_HALF;
		}
		if (c.paved() == 2) return island(seed, c, y);
		if (y == g + 1 && !c.half() && c.paved() == 0 && c.offset() >= 3 && leafy(seed, c.x(), c.z()) && !puddle(seed, c)) {
			return LEAVES.setValue(LeafLitterBlock.AMOUNT, 1 + Math.floorMod(c.x() * 3 + c.z(), 4));
		}
		return null;
	}

	private static BlockState head(long seed, Column c) {
		Direction facing = towardRoad(c.street());
		return switch (mode(seed, c.x(), c.z())) {
			case STEADY -> Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.FACING, facing)
					.setValue(RedstoneWallTorchBlock.LIT, true);
			case DEAD -> Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.FACING, facing)
					.setValue(RedstoneWallTorchBlock.LIT, false);
			case FLICKER -> Blocks.SOUL_WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, facing);
		};
	}

	/** A roundabout's island: a dry stone fountain (basin ring, a dry spout in the middle) or a lawn. */
	private static @Nullable BlockState island(long seed, Column c, int y) {
		double[] near = nearCrossing(c.x(), c.z());
		if (!fountain(seed, (int) near[0], (int) near[1])) return null;
		double r = near[2];
		int g = c.ground();
		if (r >= 2.2 && r < 3.4 && y == g + 1) return BASIN;
		if (r >= 2.2 && r < 3.4 && y == g + 2) return BASIN_RIM;
		if (r < 0.8 && y >= g + 1 && y <= g + 3) return BASIN;
		if (r < 0.8 && y == g + 4) return BASIN_RIM;
		return null;
	}
}
