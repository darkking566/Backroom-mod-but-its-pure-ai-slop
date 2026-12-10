package dev.noclip.backrooms.level8;

import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.HugeMushroomBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Rotness Jungle (附件 #17, Wikidot; B17): a cave of its own beside the avenue in the settlement band, reached by a
 * short passage south off the walkway. A forest of glowing mushrooms, some the size of trees, over moss and ferns; a
 * hill in the middle with the Temple of God's Love of Proliferation on top (Level8Temple), a pilgrims' path straight
 * down to the passage; a roof full of vent grates, and up one of them, by a ladder on the west wall, the way to Level 2.
 * Plan blocks are vanilla (stone is the band's rock); mushrooms, moss and the temple are vanilla as they are.
 * <p>shortcut: the roof's own weak gravity (Wikidot) is not there, only bats hanging under it; one fixed shape.
 */
public final class Level8Jungle {
	/** The avenue cave the passage leaves from, and the jungle's own cell south of it. */
	static final int[] WALK, CELL;
	/** The walkway's line (x of the passage, z of the line), the walkway's feet height. */
	static final int CX, CZ, FEET;
	/** The jungle cell's corner, its roof (the lowest rock above), the temple's middle and its platform's top. */
	static final int X0, Y0, Z0, ROOF, TEMPLE_Z, TEMPLE_TOP;
	/** The vent ladder: its column, and the height a climber is through the roof. */
	static final int LADDER_X, LADDER_Z;
	private static final int HILL = 7, RADIUS = 14;

	static {
		List<int[]> stops = Level8Avenue.stops();
		List<Vec3> line = Level8Avenue.line();
		int[] walk = null;
		for (int i = 1; i + 1 < stops.size() && walk == null; i++) {
			int[] c = stops.get(i);
			double y = line.get(i).y;
			if (y < Level8Layout.SETTLEMENT_MIN_Y || y >= Level8Layout.UPPER_MIN_Y || Level8Avenue.kind(c[0], c[1], c[2]) != Level8Avenue.Kind.STOP) continue;
			if (line.get(i - 1).z != line.get(i).z || line.get(i + 1).z != line.get(i).z) continue;
			if (Level8Avenue.kind(c[0], c[1], c[2] + 1) != null || Level8Caves.first(c[0], c[1], c[2] + 1)) continue;
			boolean near = false;
			for (Level8Outpost.Hall h : Level8Outpost.HALLS) near |= close(h.cave(), c);
			for (Level8Landmarks.Alcove a : Level8Landmarks.alcoves()) near |= close(a.cave(), c);
			if (!near) walk = c;
		}
		if (walk == null) throw new IllegalStateException("no avenue stop for the Rotness Jungle");
		WALK = walk;
		CELL = new int[] {walk[0], walk[1], walk[2] + 1};
		int c = Level8Caves.CELL;
		CX = walk[0] * c + c / 2;
		CZ = walk[2] * c + c / 2;
		FEET = (int) Math.floor(walk[1] * c + c / 2.0 - 5) - 2;
		X0 = CELL[0] * c;
		Y0 = CELL[1] * c;
		Z0 = CELL[2] * c;
		ROOF = Y0 + 26;
		TEMPLE_Z = Z0 + 16;
		TEMPLE_TOP = FEET - 1 + HILL;
		LADDER_X = CX - RADIUS;
		LADDER_Z = TEMPLE_Z;
	}

	private Level8Jungle() {
	}

	private static boolean close(int[] a, int[] b) {
		return Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]) <= 2;
	}

	static boolean cell(int cx, int cy, int cz) {
		return cx == CELL[0] && cy == CELL[1] && cz == CELL[2];
	}

	/** No tunnel into the jungle's cell (it is walled all round), and none south out of the avenue cave. */
	static boolean closes(int cx, int cy, int cz, Direction d) {
		if (cell(cx, cy, cz) || cell(cx + d.getStepX(), cy + d.getStepY(), cz + d.getStepZ())) return true;
		return Arrays.equals(new int[] {cx, cy, cz}, WALK) && d == Direction.SOUTH;
	}

	/** The passage from the walkway's edge to the jungle's wall. */
	private static boolean passage(int x, int y, int z) {
		return Math.abs(x - CX) <= 2 && y >= FEET - 1 && y <= FEET + 3 && z >= CZ + 2 && z < Z0;
	}

	/** Inside the jungle's cell or its passage (walls included). */
	public static boolean inside(int x, int y, int z) {
		return passage(x, y, z) || Math.floorDiv(x, Level8Caves.CELL) == CELL[0] && Math.floorDiv(y, Level8Caves.CELL) == CELL[1]
				&& Math.floorDiv(z, Level8Caves.CELL) == CELL[2];
	}

	/** Inside the jungle's open floor plan (the oval). */
	static boolean open(int x, int z) {
		// Symmetric, one block of wall inside the cell all round.
		double dx = (x - CX) / (RADIUS + 0.5), dz = (z - TEMPLE_Z) / (RADIUS + 0.5);
		return dx * dx + dz * dz <= 1 || Math.abs(x - CX) <= 1 && z >= Z0 && z <= Z0 + 2;
	}

	/** The ground's top block: the walkway's floor at the edges, rolling a little, the hill in the middle (flat on top). */
	static int ground(int x, int z) {
		double d = Math.hypot(x - CX, z - TEMPLE_Z);
		int hill = (int) Math.round(Math.max(0, Math.min(HILL, HILL + 2.3 - d * 0.75)));
		boolean path = Math.abs(x - CX) <= 2;
		int roll = path || d > RADIUS - 2 ? 0 : (int) Math.round(Math.sin(x * 0.45) * Math.cos(z * 0.38) * 1.2);
		return FEET - 1 + Math.max(hill, roll);
	}

	/** Where the pilgrims' path from the passage meets the walkway. */
	static Vec3 door() {
		return new Vec3(CX + 0.5, FEET, CZ + 2.5);
	}

	/** A spot on the temple platform (dx, dz from its middle). */
	static Vec3 platform(int dx, int dz) {
		return new Vec3(CX + dx + 0.5, TEMPLE_TOP + 1, TEMPLE_Z + dz + 0.5);
	}

	/** The plan block here, or null outside. */
	static @Nullable BlockState at(int x, int y, int z) {
		if (passage(x, y, z)) {
			if (Math.abs(x - CX) == 2 || y == FEET + 3) return ROCK;
			if (y == FEET - 1) return Blocks.DIRT_PATH.defaultBlockState();
			return AIR;
		}
		if (!inside(x, y, z)) return null;
		if (!open(x, z)) return ROCK;
		// The vent ladder's shaft: up the west wall and through the roof.
		if (x == LADDER_X && z == LADDER_Z && y > ground(x, z) && y <= ROOF + 3) {
			return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST);
		}
		if (y > ROOF) return ROCK;
		if (y == ROOF) return vent(x, z) ? Blocks.IRON_BARS.defaultBlockState() : ROCK;
		int g = ground(x, z);
		if (y < g) return ROCK;
		BlockState temple = temple(x, y, z);
		if (temple != null) return temple;
		if (y == g) {
			if (Math.abs(x - CX) <= 1 && z < TEMPLE_Z) return Blocks.DIRT_PATH.defaultBlockState();
			// Here and there a scatter of fallen rock, or a puddle of the water that drips from the vents.
			double r = Level8Caves.unit(0, x, y, z, 64);
			if (Math.abs(x - CX) > 2 && r < 0.05) return Blocks.GRAVEL.defaultBlockState();
			if (Math.abs(x - CX) > 2 && r < 0.08 && tree(x, y + 1, z) == null) return Blocks.WATER.defaultBlockState();
			return Blocks.MOSS_BLOCK.defaultBlockState();
		}
		BlockState tree = tree(x, y, z);
		if (tree != null) return tree;
		if (y == g + 1 && Math.abs(x - CX) > 1) {
			double r = Level8Caves.unit(0, x, y, z, 60);
			if (r < 0.12) return Blocks.MOSS_CARPET.defaultBlockState();
			if (r < 0.19) return Blocks.FERN.defaultBlockState();
			if (r < 0.23) return Blocks.RED_MUSHROOM.defaultBlockState();
			if (r < 0.27) return Blocks.BROWN_MUSHROOM.defaultBlockState();
			if (r < 0.285) return Blocks.SHROOMLIGHT.defaultBlockState();
		}
		return AIR;
	}

	private static final BlockState ROCK = Blocks.STONE.defaultBlockState(), AIR = Blocks.AIR.defaultBlockState();

	/** Hundreds of vent mouths in the roof: a grate every few blocks. */
	static boolean vent(int x, int z) {
		return Math.floorMod(x, 3) == 0 && Math.floorMod(z, 3) == 1 && Level8Caves.unit(0, x, ROOF, z, 61) < 0.7;
	}

	/** The temple on the hill: a mossy stone platform, four pillars, a slab roof, a mushroom altar, a glow on top. */
	private static @Nullable BlockState temple(int x, int y, int z) {
		int dx = x - CX, dz = z - TEMPLE_Z, h = y - TEMPLE_TOP;
		if (Math.abs(dx) > 3 || Math.abs(dz) > 3 || h < 0 || h > 6) return null;
		if (h == 0) return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
		boolean corner = Math.abs(dx) == 3 && Math.abs(dz) == 3;
		if (h <= 4) {
			if (corner) return Blocks.STONE_BRICKS.defaultBlockState();
			if (dx == 0 && dz == 1 && h == 1) return Blocks.RED_MUSHROOM_BLOCK.defaultBlockState();
			if (dx == 0 && dz == 1 && h == 2) return Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true);
			return AIR;
		}
		if (h == 5) return Blocks.STONE_BRICK_SLAB.defaultBlockState();
		return dx == 0 && dz == 0 ? Blocks.SHROOMLIGHT.defaultBlockState() : AIR;
	}

	/** Mushroom trees: one in some of the 6-block squares, never on the path, the hill or under too low a roof. */
	private static @Nullable BlockState tree(int x, int y, int z) {
		int gx = Math.floorDiv(x - X0, 6), gz = Math.floorDiv(z - Z0, 6);
		for (int ox = -1; ox <= 1; ox++) {
			for (int oz = -1; oz <= 1; oz++) {
				int[] t = treeIn(gx + ox, gz + oz);
				if (t == null) continue;
				int tx = t[0], tz = t[1], top = t[2], red = t[3];
				int dx = x - tx, dz = z - tz, ax = Math.abs(dx), az = Math.abs(dz);
				if (dx == 0 && dz == 0 && y > ground(tx, tz) && y < top) return Blocks.MUSHROOM_STEM.defaultBlockState();
				int r = red == 1 ? 2 : 3;
				if (y == top && ax <= r && az <= r && !(ax == r && az == r)) {
					return (red == 1 ? Blocks.RED_MUSHROOM_BLOCK : Blocks.BROWN_MUSHROOM_BLOCK).defaultBlockState().setValue(HugeMushroomBlock.DOWN, false);
				}
				if (red == 1 && y == top - 1 && (ax == r || az == r) && ax <= r && az <= r && !(ax == r && az == r)) {
					return Blocks.RED_MUSHROOM_BLOCK.defaultBlockState();
				}
				// The glow under the caps.
				if (y == top - 1 && ax == 1 && az == 1) return Blocks.SHROOMLIGHT.defaultBlockState();
			}
		}
		return null;
	}

	/** The tree in one 6-block square: {x, z, cap height, red?}, or null. */
	private static int @Nullable [] treeIn(int gx, int gz) {
		double r = Level8Caves.unit(0, gx, 62, gz, 63);
		if (r > 0.75) return null;
		int tx = X0 + gx * 6 + 1 + (int) (r * 5.3) % 4, tz = Z0 + gz * 6 + 1 + (int) (r * 13.7) % 4;
		if (!open(tx, tz) || Math.abs(tx - CX) <= 3 || Math.hypot(tx - CX, tz - TEMPLE_Z) < 6) return null;
		if (Math.hypot(tx - CX, tz - TEMPLE_Z) > RADIUS - 1) return null;
		int top = ground(tx, tz) + 5 + (int) (r * 31) % 4;
		if (top >= ROOF - 1) return null;
		return new int[] {tx, tz, top, (int) (r * 97) % 2};
	}

	/** Under the vent ladder (where the warning is), and the board beside it on the wall. */
	static BlockPos ladderFoot() {
		return new BlockPos(LADDER_X, ground(LADDER_X, LADDER_Z) + 1, LADDER_Z);
	}
}
