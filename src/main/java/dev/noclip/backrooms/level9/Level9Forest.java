package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.level9.Level9Layout.Band;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * The trees (二.1, 四.5): the nightwood forest beyond the back band (Fandom: denser than any temperate wood, dark bark,
 * near-black leaves), thicker the deeper you go; dead trees standing here and there among the strange houses (Wikidot's
 * one word about the place: dead trees); ferns and dead bushes underfoot. One tree at most per {@value #CELL}-block cell.
 * Stand-ins: dark oak log and persistent leaves for nightwood, a pale oak log for a dead trunk, swapped in placed().
 */
final class Level9Forest {
	static final int CELL = 5, REACH = 3;
	static final BlockState LOG = Blocks.DARK_OAK_LOG.defaultBlockState();
	static final BlockState DEAD_LOG = Blocks.PALE_OAK_LOG.defaultBlockState();
	static final BlockState LEAVES = Blocks.DARK_OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
	static final BlockState FERN = Blocks.FERN.defaultBlockState();
	static final BlockState DEAD_BUSH = Blocks.DEAD_BUSH.defaultBlockState();

	record Tree(int x, int z, int base, int height, int radius, boolean dead, long shape) {
		@Nullable BlockState at(int x, int y, int z) {
			if (x == this.x && z == this.z) {
				if (y > base && y <= base + height) return dead ? DEAD_LOG : LOG;
				return null;
			}
			if (dead) {
				// Asymmetric, crooked dead branches so silhouettes read as withered trees rather than uniform crosses.
				int top = base + height;
				Direction main = Direction.Plane.HORIZONTAL.getRandomDirection(net.minecraft.util.RandomSource.create(shape));
				Direction side = ((shape & 4) == 0) ? main.getClockWise() : main.getCounterClockWise();
				int h1 = top - 1 - (int) ((shape >>> 3) & 1);
				int h2 = top - 2 - (int) ((shape >>> 4) & 1);
				if (y == h1 && x == this.x + main.getStepX() && z == this.z + main.getStepZ()) {
					return DEAD_LOG.setValue(RotatedPillarBlock.AXIS, main.getAxis());
				}
				if ((shape & 8) != 0 && y == h1 + 1 && x == this.x + main.getStepX() * 2 && z == this.z + main.getStepZ() * 2) {
					return DEAD_LOG;
				}
				if (y == h2 && x == this.x + side.getStepX() && z == this.z + side.getStepZ()) {
					return DEAD_LOG.setValue(RotatedPillarBlock.AXIS, side.getAxis());
				}
				return null;
			}
			int dy = y - (base + height);
			if (dy < -3 || dy > 1) return null;
			int r = dy == 1 ? radius - 1 : dy == -3 ? radius - 1 : radius;
			int dx = x - this.x, dz = z - this.z;
			if (dx * dx + dz * dz > r * r + 1) return null;
			// Ragged edge: some corner leaves are missing.
			if (dx * dx + dz * dz >= r * r && ((x * 7 + y * 13 + z * 5) & 3) == 0) return null;
			return LEAVES;
		}
	}

	private static final Tree NONE = new Tree(0, 0, 0, 0, 0, false, 0L);
	private static final int CACHE = 16384;
	private static final Map<Long, Tree> TREES = new LinkedHashMap<>(512, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Long, Tree> eldest) {
			return size() > CACHE;
		}
	};

	private Level9Forest() {
	}

	/** The tree of one cell, or null. */
	static @Nullable Tree tree(long seed, int cx, int cz) {
		long key = Level9Layout.hash(seed, cx, cz, 70);
		Tree t;
		synchronized (TREES) {
			t = TREES.get(key);
		}
		if (t == null) {
			t = grow(seed, cx, cz);
			synchronized (TREES) {
				TREES.put(key, t);
			}
		}
		return t == NONE ? null : t;
	}

	private static Tree grow(long seed, int cx, int cz) {
		long h = Level9Layout.hash(seed, cx, cz, 71);
		int x = cx * CELL + 1 + (int) Math.floorMod(h, (long) (CELL - 2)), z = cz * CELL + 1 + (int) Math.floorMod(h >>> 8, (long) (CELL - 2));
		Level9ChunkGenerator.Column c = Level9ChunkGenerator.column(seed, x, z, false);
		double roll = ((h >>> 20) & 0xFFFF) / 65536.0;
		if (c.water() != Level9Layout.NO_LAKE || c.paved() >= 0 || c.trail()) return NONE;
		if (c.mouth() != null && Math.abs(c.along() - c.mouth().trailAlong()) <= 3) return NONE;
		boolean dead;
		if (c.band() == Band.FOREST) {
			double d = c.street() == null ? 400 : c.street().d();
			if (roll > (d > 200 ? 0.85 : 0.65)) return NONE;
			dead = roll < 0.03;
		} else if (c.band() == Band.BACK) {
			if (roll > 0.06) return NONE;
			dead = true;
		} else {
			return NONE;
		}
		int height = dead ? 4 + (int) ((h >>> 40) & 3) : 7 + (int) ((h >>> 40) & 7);
		return new Tree(x, z, c.ground(), height, dead ? 0 : 2 + (int) ((h >>> 44) & 1), dead, h);
	}

	/** Every tree whose wood or leaves can reach this column. */
	static List<Tree> near(long seed, int x, int z) {
		List<Tree> out = null;
		int x0 = Math.floorDiv(x - REACH, CELL), x1 = Math.floorDiv(x + REACH, CELL);
		int z0 = Math.floorDiv(z - REACH, CELL), z1 = Math.floorDiv(z + REACH, CELL);
		for (int cx = x0; cx <= x1; cx++) {
			for (int cz = z0; cz <= z1; cz++) {
				Tree t = tree(seed, cx, cz);
				if (t == null || Math.abs(t.x() - x) > REACH || Math.abs(t.z() - z) > REACH) continue;
				if (out == null) out = new ArrayList<>(2);
				out.add(t);
			}
		}
		return out == null ? List.of() : out;
	}

	/** Undergrowth on the forest floor (and a dead bush now and then in the back band). */
	static @Nullable BlockState undergrowth(long seed, Level9ChunkGenerator.Column c) {
		if (c.paved() >= 0 || c.trail() || c.water() != Level9Layout.NO_LAKE) return null;
		double u = Level9Layout.unit(seed, c.x(), c.z(), 72);
		if (c.band() == Band.FOREST) return u < 0.10 ? FERN : u < 0.12 ? DEAD_BUSH : null;
		if (c.band() == Band.BACK) return u < 0.01 ? DEAD_BUSH : null;
		return null;
	}
}
