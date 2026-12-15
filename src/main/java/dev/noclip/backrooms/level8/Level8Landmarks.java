package dev.noclip.backrooms.level8;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Landmarks beside the Ninth Avenue (附件 #10, #11, #12, #16; B16), all in avenue caves (they never shuffle), each
 * dug into the rock on the south side of the walkway like the halls (Level8Outpost) but natural: rolling floor, uneven
 * roof, rubble and spikes.
 * <ul>
 *   <li>{@link #FACE}: the round stone chamber with a rock that looks like a face, a waymark over it whose number is
 *       lower than the one just passed (附件 #10, Wikidot).</li>
 *   <li>{@link #INSTRUMENTS}: the stone instrument cave (附件 #16): a violin, a guitar and a trombone grown into the walls,
 *       a wind chime of stone hanging on a chain, a toilet ringed with bongo drums, a stalactite with a kazoo-shaped
 *       notch (the kazoo lies under it: Level8Relics).</li>
 *   <li>{@link #PATH}: the Multidimensional Path (附件 #12, Wikidot): a maze of narrow passages, almond water seeping
 *       from the cracks feeding blue-green glowing growth, a stream with glowing marbles on its bed; a glimmer guide
 *       shows the way out (Level8Relics).</li>
 *   <li>{@link #corpses()}: one neat corpse per stretch of the avenue between turns (附件 #11), sitting by the walkway
 *       (an armor stand: Level8Relics).</li>
 * </ul>
 * Plan blocks are vanilla stand-ins: stone is the band's rock, gravel rubble, the end rod a spike, the redstone wall
 * torch a waymark.
 * <p>shortcut: each is one fixed shape for every world; the Multidimensional Path has 9 by 4 maze cells, not 23 named
 * passages, and its "clean" stream is water like any other.
 */
public final class Level8Landmarks {
	/** One dug-in landmark: its avenue cave, the walkway there (cx, cz, feet height), and its box south of the walkway. */
	public record Alcove(String name, int[] cave, int cx, int cz, int floor, int halfWidth, int depth) {
		public int minX() {
			return cx - halfWidth;
		}

		public int maxX() {
			return cx + halfWidth;
		}

		public int minY() {
			return floor - 6;
		}

		public int maxY() {
			return floor + 8;
		}

		public int minZ() {
			return cz + 2;
		}

		public int maxZ() {
			return cz + 2 + depth;
		}

		public boolean contains(int x, int y, int z) {
			return x >= minX() && x <= maxX() && y >= minY() && y <= maxY() && z >= minZ() && z <= maxZ();
		}

		/** The cave's cell box {minX, maxX, minY, maxY, minZ, maxZ}. */
		public int[] cell() {
			int c = Level8Caves.CELL;
			return new int[] {cave[0] * c, cave[0] * c + c - 1, cave[1] * c, cave[1] * c + c - 1, cave[2] * c, cave[2] * c + c - 1};
		}
	}

	/** A corpse by the walkway: where it sits and which way it looks (across the walkway). */
	public record Corpse(Vec3 at, float yaw) {
	}

	private static final BlockState ROCK = Blocks.STONE.defaultBlockState(), AIR = Blocks.AIR.defaultBlockState(),
			RUBBLE = Blocks.GRAVEL.defaultBlockState(), WATER = Blocks.WATER.defaultBlockState(),
			INSTRUMENT = Blocks.CALCITE.defaultBlockState(), CHAIN = Blocks.IRON_CHAIN.defaultBlockState(),
			CHIME = Blocks.POINTED_DRIPSTONE.defaultBlockState(), TOILET = Blocks.CAULDRON.defaultBlockState(),
			DRUM = Blocks.NOTE_BLOCK.defaultBlockState(), MARBLE = Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 2).setValue(SeaPickleBlock.WATERLOGGED, true),
			GROWTH = Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true);

	public static final Alcove FACE, INSTRUMENTS, PATH;
	private static final List<Corpse> CORPSES = new ArrayList<>();
	/** The maze: 9 by 4 cells of 3 blocks; for each cell, the cell toward the way out (-1 at the way out). */
	static final int MAZE_W = 9, MAZE_D = 4;
	private static final boolean[][] OPEN_EAST = new boolean[MAZE_W][MAZE_D], OPEN_SOUTH = new boolean[MAZE_W][MAZE_D];
	static final int[] TOWARD_EXIT = new int[MAZE_W * MAZE_D];

	static {
		List<int[]> stops = Level8Avenue.stops();
		List<Vec3> line = Level8Avenue.line();
		List<int[]> used = new ArrayList<>();
		for (Level8Outpost.Hall hall : Level8Outpost.HALLS) used.add(hall.cave());
		PATH = alcove("path", pick(stops, line, used, 300, 384), 14, 13);
		FACE = alcove("face", pick(stops, line, used, 140, 300), 9, 13);
		INSTRUMENTS = alcove("instruments", pick(stops, line, used, 220, 300), 9, 13);
		// One corpse per stretch between turns, at its middle free stop, on the walkway's edge facing across it.
		List<Integer> stretch = new ArrayList<>();
		for (int i = 0; i <= stops.size(); i++) {
			int[] c = i < stops.size() ? stops.get(i) : null;
			if (c != null && Level8Avenue.kind(c[0], c[1], c[2]) == Level8Avenue.Kind.STOP) {
				// Level on both sides: a ramp's slope would leave the seat hanging over the lower walkway.
				boolean level = i > 0 && i + 1 < stops.size() && line.get(i - 1).y == line.get(i).y && line.get(i + 1).y == line.get(i).y;
				if (used.stream().noneMatch(u -> Arrays.equals(u, c)) && level) stretch.add(i);
				continue;
			}
			if (stretch.size() >= 3) {
				int at = stretch.get(stretch.size() / 2);
				Vec3 here = line.get(at), next = line.get(at + 1);
				Vec3 along = new Vec3(next.x - here.x, 0, next.z - here.z).normalize();
				Vec3 side = new Vec3(-along.z, 0, along.x);
				Vec3 edge = here.add(side.scale(0.6));
				Vec3 seat = new Vec3(Math.floor(edge.x) + 0.5, Math.floor(here.y) - 2, Math.floor(edge.z) + 0.5);
				// Facing back across the walkway (Minecraft yaw: 0 looks south, +z).
				CORPSES.add(new Corpse(seat, (float) Math.toDegrees(Math.atan2(side.x, -side.z))));
			}
			stretch.clear();
		}
		maze();
	}

	private Level8Landmarks() {
	}

	/** The first plain stop in this height band whose walkway runs east-west, away from the halls and the others. */
	private static int[] pick(List<int[]> stops, List<Vec3> line, List<int[]> used, int minY, int maxY) {
		for (int i = 1; i + 1 < stops.size(); i++) {
			int[] c = stops.get(i);
			double y = line.get(i).y;
			if (y < minY || y >= maxY || Level8Avenue.kind(c[0], c[1], c[2]) != Level8Avenue.Kind.STOP) continue;
			if (line.get(i - 1).z != line.get(i).z || line.get(i + 1).z != line.get(i).z) continue;
			boolean near = false;
			for (int[] u : used) near |= Math.abs(u[0] - c[0]) + Math.abs(u[1] - c[1]) + Math.abs(u[2] - c[2]) <= 1;
			if (near) continue;
			used.add(c);
			return c;
		}
		throw new IllegalStateException("no stop for a landmark between y " + minY + " and " + maxY);
	}

	private static Alcove alcove(String name, int[] cave, int halfWidth, int depth) {
		int cx = cave[0] * Level8Caves.CELL + Level8Caves.CELL / 2, cz = cave[2] * Level8Caves.CELL + Level8Caves.CELL / 2;
		int floor = (int) Math.floor(cave[1] * Level8Caves.CELL + Level8Caves.CELL / 2.0 - 5) - 2;
		return new Alcove(name, cave, cx, cz, floor, halfWidth, depth);
	}

	public static List<Corpse> corpses() {
		return CORPSES;
	}

	public static List<Alcove> alcoves() {
		return List.of(FACE, INSTRUMENTS, PATH);
	}

	public static boolean inside(int x, int y, int z) {
		for (Alcove a : alcoves()) if (a.contains(x, y, z)) return true;
		return false;
	}

	/** An alcove's cave has no tunnel south (it would run into the alcove's back). */
	static boolean closes(int cx, int cy, int cz, Direction d) {
		for (Alcove a : alcoves()) {
			int[] c = a.cave();
			if (cx == c[0] && cy == c[1] && (cz == c[2] && d == Direction.SOUTH || cz == c[2] + 1 && d == Direction.NORTH)) return true;
		}
		return false;
	}

	// ---- shapes --------------------------------------------------------------------------------------------------

	/** The rolling floor height above the walkway's feet height (0 at the doorway). */
	static int ground(Alcove a, int x, int z) {
		int lz = z - a.minZ();
		// Rolling, but never steeper than a step a block, and level at the doorway.
		double roll = Math.min(1, lz / 2.5) * (3.9 * Math.sin((x - a.minX()) / 4.4) + 1.7 * Math.sin((x - z) / 3.3) + 2.3 * Math.cos(lz / 2.9) - 1.0);
		return (int) Math.max(Math.max(-4, -lz), Math.min(Math.min(3, lz), Math.round(roll)));
	}

	/** The roof's height above the floor there: uneven. */
	static int headroom(Alcove a, int x, int z) {
		// The face and the wind chime want the roof high over them.
		if (a != PATH && Math.abs(x - a.cx()) <= 2 && z >= a.maxZ() - 4) return 6;
		if (a == INSTRUMENTS && Math.abs(x - a.cx()) <= 1 && Math.abs(z - a.minZ() - 4) <= 1) return 6;
		return 4 + (int) (Level8Caves.unit(0, x, a.floor(), z, 40) * 3);
	}

	/** The landmark's plan block here, or null outside every landmark. */
	static @Nullable BlockState at(int x, int y, int z) {
		for (Alcove a : alcoves()) {
			if (!a.contains(x, y, z)) continue;
			// The doorway onto the walkway, three wide.
			int floorY = a.floor() + ground(a, x, z) - 1;
			boolean open = a == PATH ? mazeOpen(a, x, z) : shape(a, x, z);
			if (z == a.minZ() && (Math.abs(x - doorX(a)) <= 1 || a == PATH && Math.abs(x - exitX()) <= 1)) {
				open = true;
				floorY = a.floor() - 1;
			}
			int top = floorY + headroom(a, x, z);
			if (!open || y < floorY || y > top) return ROCK;
			if (y == floorY) return floor(a, x, z);
			BlockState prop = a == FACE ? face(a, x, y - floorY, z) : a == INSTRUMENTS ? instruments(a, x, y - floorY, z) : path(a, x, y - floorY, z);
			if (prop != null) return prop;
			if (y == top) return Level8Caves.unit(0, x, y, z, 41) < 0.12 ? ROCK
					: Level8Caves.unit(0, x, y, z, 42) < 0.1 ? Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.DOWN) : AIR;
			// Stubby spikes poking up from the floor here and there.
			if (y == floorY + 1 && !(a == PATH && stream(a, x, z)) && Level8Caves.unit(0, x, y, z, 46) < 0.04) {
				return Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP);
			}
			return AIR;
		}
		return null;
	}

	/** The Multidimensional Path's way out, over its last maze cell along the walkway. */
	static int exitX() {
		return PATH.minX() + 1 + (MAZE_W - 1) * 3 + 1;
	}

	private static int doorX(Alcove a) {
		return a == PATH ? a.minX() + 2 : a.cx();
	}

	/** Round rooms: an ellipse in the box. */
	private static boolean shape(Alcove a, int x, int z) {
		double dx = (x - a.cx()) / (a.halfWidth() - 0.5), dz = (z - (a.minZ() + a.maxZ()) / 2.0) / (a.depth() / 2.0 - 0.5);
		return dx * dx + dz * dz <= 1 || z <= a.minZ() + 1 && Math.abs(x - a.cx()) <= 1;
	}

	private static BlockState floor(Alcove a, int x, int z) {
		double r = Level8Caves.unit(0, x, a.floor(), z, 43);
		// The stream's bed: glowing marbles in the water here and there.
		if (a == PATH && stream(a, x, z)) return Level8Caves.unit(0, x, z, a.floor(), 44) < 0.3 ? MARBLE : WATER;
		return r < 0.18 ? RUBBLE : ROCK;
	}

	/** The face: a bulge of rock on the back wall with hollows for eyes and a mouth, a waymark over it facing out. */
	private static @Nullable BlockState face(Alcove a, int x, int h, int z) {
		int fz = a.maxZ() - 2, dx = x - a.cx();
		if (z == fz && Math.abs(dx) <= 2 && h >= 1 && h <= 4) {
			boolean eye = h == 3 && Math.abs(dx) == 1, mouth = h == 1 && Math.abs(dx) <= 1;
			return eye || mouth ? null : ROCK;
		}
		if (z == fz - 1 && dx == 0 && h == 5) return Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.FACING, Direction.NORTH);
		if (z == fz - 1 && dx == 0 && h == 2) return ROCK; // the nose
		return null;
	}

	/** The face's waymark (its number is lower than the avenue's own marker here: Level8Waymarks). */
	static net.minecraft.core.BlockPos faceMark() {
		int fz = FACE.maxZ() - 3;
		return new net.minecraft.core.BlockPos(FACE.cx(), FACE.floor() + ground(FACE, FACE.cx(), fz) - 1 + 5, fz);
	}

	/** Maps a solid rock block inside the Face bulge (Landmark #10) to its l8_face_relief part (0..8), or -1. */
	static int facePart(int x, int y, int z) {
		if (!FACE.contains(x, y, z)) return -1;
		int fz = FACE.maxZ() - 2, dx = x - FACE.cx();
		int h = y - (FACE.floor() + ground(FACE, x, z) - 1);
		if (z == fz - 1 && dx == 0 && h == 2) return 4; // protruding nose relief
		if (z != fz || Math.abs(dx) > 2 || h < 1 || h > 4) return -1;
		if (h == 4) return dx < 0 ? 0 : dx == 0 ? 1 : 2;
		if (h == 3 && dx == 0) return 1;
		if (h == 2) return dx < 0 ? 3 : dx == 0 ? 4 : 5;
		return dx < 0 ? 6 : dx == 0 ? 7 : 8;
	}

	/** Which Phase 2 carved prop replaces a stand-in inside the Stone Instrument Cave, or null to clear/keep. */
	static @Nullable BlockState placedInstrument(BlockState plan, int x, int y, int z) {
		if (!INSTRUMENTS.contains(x, y, z)) return null;
		int dx = x - INSTRUMENTS.cx(), lz = z - INSTRUMENTS.minZ();
		int h = y - (INSTRUMENTS.floor() + ground(INSTRUMENTS, x, z) - 1);
		if (plan.is(Blocks.CALCITE)) {
			if (dx == -5 && lz == 5) {
				return h == 2 ? Level8Blocks.STONE_VIOLIN.defaultBlockState().setValue(Level8InstrumentBlock.FACING, Direction.EAST)
						: AIR;
			}
			if (dx == 5 && (lz == 5 || lz == 4)) {
				return lz == 5 && h == 2 ? Level8Blocks.STONE_GUITAR.defaultBlockState().setValue(Level8InstrumentBlock.FACING, Direction.WEST)
						: AIR;
			}
			if (lz == INSTRUMENTS.depth() - 2 && Math.abs(dx) <= 3 && h == 2) {
				return dx == 0 ? Level8Blocks.STONE_TROMBONE.defaultBlockState().setValue(Level8InstrumentBlock.FACING, Direction.NORTH)
						: AIR;
			}
		}
		if (plan.is(Blocks.POINTED_DRIPSTONE) && dx == 0 && lz == 4 && h == 3) {
			return Level8Blocks.STONE_WINDCHIME.defaultBlockState().setValue(Level8InstrumentBlock.FACING, Direction.NORTH);
		}
		if (plan.is(Blocks.CAULDRON)) {
			return Level8Blocks.STONE_TOILET.defaultBlockState().setValue(Level8PropBlock.FACING, Direction.NORTH);
		}
		if (plan.is(Blocks.NOTE_BLOCK)) {
			Direction facing = Direction.from2DDataValue(Math.floorMod(dx + lz, 4));
			return Level8Blocks.STONE_BONGO.defaultBlockState().setValue(Level8InstrumentBlock.FACING, facing);
		}
		return null;
	}

	private static @Nullable BlockState instruments(Alcove a, int x, int h, int z) {
		int dx = x - a.cx(), lz = z - a.minZ();
		// Against the west wall: a violin (body two high, neck two); against the east: a guitar; the trombone along the back.
		if (dx == -5 && lz == 5 && h >= 1 && h <= 4) return INSTRUMENT;
		if (dx == 5 && lz == 5 && h >= 1 && h <= 4) return INSTRUMENT;
		if (dx == 5 && lz == 4 && h <= 2 && h >= 1) return INSTRUMENT;
		if (lz == a.depth() - 2 && Math.abs(dx) <= 3 && h == 2) return INSTRUMENT;
		// The wind chime: a chain down from the roof, stone hanging off it.
		if (dx == 0 && lz == 4 && h >= 3) return h == 3 ? CHIME.setValue(net.minecraft.world.level.block.PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN) : CHAIN;
		// The toilet ringed with bongo drums.
		if (dx == -2 && lz == 7 && h == 1) return TOILET;
		if (h == 1 && lz >= 6 && lz <= 8 && dx >= -3 && dx <= -1 && !(dx == -2 && lz == 7) && (dx + lz) % 2 == 0) return DRUM;
		// The stalactite with the kazoo-shaped notch.
		if (dx == 3 && lz == 7 && h >= 3) return CHIME.setValue(net.minecraft.world.level.block.PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN);
		return null;
	}

	/** Where the kazoo lies: under the notched stalactite. */
	static Vec3 kazooSpot() {
		int x = INSTRUMENTS.cx() + 3, z = INSTRUMENTS.minZ() + 7;
		return new Vec3(x + 0.5, INSTRUMENTS.floor() + ground(INSTRUMENTS, x, z), z + 0.5);
	}

	// ---- the maze --------------------------------------------------------------------------------------------------

	private static void maze() {
		// A fixed spanning tree (depth first from the way in, a fixed shuffle), so every world has the same maze.
		boolean[][] seen = new boolean[MAZE_W][MAZE_D];
		ArrayDeque<int[]> stack = new ArrayDeque<>();
		stack.push(new int[] {0, 0});
		seen[0][0] = true;
		long h = 0x5EED8L;
		while (!stack.isEmpty()) {
			int[] c = stack.peek();
			List<int[]> next = new ArrayList<>();
			for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				int nx = c[0] + d[0], nz = c[1] + d[1];
				if (nx >= 0 && nx < MAZE_W && nz >= 0 && nz < MAZE_D && !seen[nx][nz]) next.add(new int[] {nx, nz});
			}
			if (next.isEmpty()) {
				stack.pop();
				continue;
			}
			h = h * 6364136223846793005L + 1442695040888963407L;
			int[] n = next.get((int) ((h >>> 33) % next.size()));
			if (n[0] != c[0]) OPEN_EAST[Math.min(n[0], c[0])][c[1]] = true;
			else OPEN_SOUTH[c[0]][Math.min(n[1], c[1])] = true;
			seen[n[0]][n[1]] = true;
			stack.push(n);
		}
		// Toward the way out (the last cell along the walkway, east), breadth first.
		Arrays.fill(TOWARD_EXIT, -2);
		int exit = cell(MAZE_W - 1, 0);
		TOWARD_EXIT[exit] = -1;
		ArrayDeque<Integer> queue = new ArrayDeque<>(List.of(exit));
		while (!queue.isEmpty()) {
			int c = queue.poll(), cx = c / MAZE_D, cz = c % MAZE_D;
			for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				int nx = cx + d[0], nz = cz + d[1];
				if (nx < 0 || nx >= MAZE_W || nz < 0 || nz >= MAZE_D || TOWARD_EXIT[cell(nx, nz)] != -2 || !joined(cx, cz, nx, nz)) continue;
				TOWARD_EXIT[cell(nx, nz)] = c;
				queue.add(cell(nx, nz));
			}
		}
	}

	static int cell(int mx, int mz) {
		return mx * MAZE_D + mz;
	}

	static boolean joined(int ax, int az, int bx, int bz) {
		if (az == bz) return OPEN_EAST[Math.min(ax, bx)][az];
		return OPEN_SOUTH[ax][Math.min(az, bz)];
	}

	/** Each maze cell is 3 blocks: two open, then a wall that a joined neighbour opens. */
	private static boolean mazeOpen(Alcove a, int x, int z) {
		int lx = x - a.minX() - 1, lz = z - a.minZ() - 1;
		if (lx < 0 || lz < 0 || lx >= MAZE_W * 3 || lz >= MAZE_D * 3) return false;
		int mx = lx / 3, mz = lz / 3, ix = lx % 3, iz = lz % 3;
		if (ix < 2 && iz < 2) return true;
		if (ix == 2 && iz < 2) return mx + 1 < MAZE_W && OPEN_EAST[mx][mz];
		if (iz == 2 && ix < 2) return mz + 1 < MAZE_D && OPEN_SOUTH[mx][mz];
		return false;
	}

	/** The maze cell a spot is in, or -1 outside the maze. */
	static int mazeCell(int x, int z) {
		int lx = x - PATH.minX() - 1, lz = z - PATH.minZ() - 1;
		if (lx < 0 || lz < 0 || lx >= MAZE_W * 3 || lz >= MAZE_D * 3) return -1;
		return cell(lx / 3, lz / 3);
	}

	/** The middle of a maze cell at its floor's feet height. */
	static Vec3 mazeMiddle(int c) {
		int x = PATH.minX() + 1 + (c / MAZE_D) * 3 + 1, z = PATH.minZ() + 1 + (c % MAZE_D) * 3 + 1;
		return new Vec3(x, PATH.floor() + ground(PATH, x, z) + 0.5, z);
	}

	/** The stream runs down the maze's middle row of cells. */
	private static boolean stream(Alcove a, int x, int z) {
		int lz = z - a.minZ() - 1;
		return lz >= 0 && lz / 3 == 2 && lz % 3 == 0 && mazeOpen(a, x, z) && (x - a.minX()) % 5 != 0;
	}

	private static @Nullable BlockState path(Alcove a, int x, int h, int z) {
		// Blue-green growth on the floor where the almond water seeps.
		if (h == 1 && !stream(a, x, z) && Level8Caves.unit(0, x, z, a.floor(), 45) < 0.22) return GROWTH;
		return null;
	}
}
