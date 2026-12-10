package dev.noclip.backrooms.level8;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The danger band's places beside the avenue (附件 #18–23; B18). Each is dug like the Rotness Jungle (Level8Jungle): a
 * short passage off an avenue stop's walkway, across it, into cave cells of its own, walled all round, never
 * reshuffled. Everything below is laid out in the place's own frame: {@code across} along the walkway, {@code out}
 * away from it (the walkway's line is out = 0, the first cell begins at out = 16).
 * <ul>
 *   <li>{@link #BARRENS}: crowded tents, poles, hanging ropes, filthy sheets, mud and sewage (#18; people in
 *       Level8Danger).</li>
 *   <li>{@link #MINE}: B.N.T.G. resource extraction outpost 3 (#19): copper in the walls, timbering, a rail line,
 *       machines left behind.</li>
 *   <li>{@link #CORDON}: U.E.C.'s Kolpolos institute, the cordon only (#20): a guard post behind wire and searchlights,
 *       a steel wall beyond; no cave dug (what lies past it is unknown).</li>
 *   <li>{@link #SPIDERS}: the spider nests (#21): webs over the walls, egg sacs; glowing glyphs by the mouth.</li>
 *   <li>{@link #TAR}: the tar pits (#23): black, steaming pools (Level8Danger: sticky, and the deep one goes
 *       elsewhere).</li>
 *   <li>{@link #MOVILE}: Neo Moville (#22): two cells deep, sulfur air, bacterial mats over rock and pools, a marked
 *       route of lanterns down the middle.</li>
 * </ul>
 * Plan blocks are vanilla (stone is the band's rock, gravel rubble, the end rod a spike).
 * <p>shortcut: Neo Moville is 28 by 60, not a football pitch (100 by 60); each place is one fixed shape.
 */
public final class Level8SideCaves {
	private static final int CELL = Level8Caves.CELL, HALF = CELL / 2;

	/** One place: its avenue cave, how far it goes out (cells; 0: the cordon's alcove only), which way, its walkway. */
	public record Side(String name, int[] walk, int depth, Direction out, int cx, int cz, int feet) {
		/** Across the walkway (local x). */
		int across(int x, int z) {
			return (x - cx) * out.getStepZ() - (z - cz) * out.getStepX();
		}

		/** Away from the walkway (local z). */
		int outward(int x, int z) {
			return (x - cx) * out.getStepX() + (z - cz) * out.getStepZ();
		}

		/** World x, z of a local spot. */
		public int[] world(int a, int o) {
			return new int[] {cx + a * out.getStepZ() + o * out.getStepX(), cz - a * out.getStepX() + o * out.getStepZ()};
		}

		Vec3 worldVec(double a, double o, double y) {
			return new Vec3(cx + 0.5 + a * out.getStepZ() + o * out.getStepX(), y, cz + 0.5 - a * out.getStepX() + o * out.getStepZ());
		}

		public boolean cell(int cx, int cy, int cz) {
			if (cy != walk[1]) return false;
			for (int k = 1; k <= depth; k++) {
				if (cx == walk[0] + out.getStepX() * k && cz == walk[2] + out.getStepZ() * k) return true;
			}
			return false;
		}

		boolean passage(int x, int y, int z) {
			int a = across(x, z), o = outward(x, z);
			int end = depth == 0 ? 14 : first(), half = depth == 0 ? 6 : 2;
			return Math.abs(a) <= half && y >= feet - 1 && y <= feet + (depth == 0 ? 6 : 3) && o >= 2 && o < end;
		}

		public boolean inside(int x, int y, int z) {
			return passage(x, y, z) || cell(Math.floorDiv(x, CELL), Math.floorDiv(y, CELL), Math.floorDiv(z, CELL));
		}

		/** How far out the first cell begins: a block further going north or west (the centre is a block off middle). */
		public int first() {
			return out.getAxisDirection() == Direction.AxisDirection.POSITIVE ? HALF : HALF + 1;
		}

		/** Where the passage meets the walkway. */
		public Vec3 door() {
			return worldVec(0, 2, feet);
		}

		/** The middle of the dug cave(s) at the walkway's height. */
		public Vec3 middle() {
			return worldVec(0, HALF + depth * HALF, feet);
		}

		/** The cave's own open plan: an oval one wall in from its cells (and the doorway's last steps). */
		boolean open(int x, int z) {
			int a = across(x, z), o = outward(x, z);
			double da = a / (HALF - 1.5), dz = (o - (HALF + depth * HALF)) / (depth * HALF - 1.5);
			return da * da + dz * dz <= 1 || Math.abs(a) <= 1 && o >= HALF && o <= HALF + 3;
		}

		/** The ground's top block: the walkway's floor by the doorway, rolling up to three blocks either way inside. */
		int ground(int x, int z) {
			int lz = outward(x, z) - HALF;
			double roll = Math.min(1, lz / 3.0) * (3.4 * Math.sin(x * 0.31) + 2.4 * Math.cos(z * 0.27) + 1.5 * Math.sin((x + z) * 0.47) - 0.4);
			return feet - 1 + (int) Math.max(-Math.min(3, lz), Math.min(Math.min(3, lz), Math.round(roll)));
		}

		/** The roof: sagging and uneven (the guard wants a rough ceiling), taller in Neo Moville. */
		int roof(int x, int z) {
			double sag = 2.5 * Math.sin(x * 0.23) + 2.0 * Math.cos(z * 0.29) + 1.5 * Math.cos((x - z) * 0.41) + Level8Caves.unit(0, x, feet, z, 70) * 2;
			return feet + (name.equals("movile") ? 12 : 8) + (int) Math.round(sag);
		}
	}

	public static final Side BARRENS, MINE, CORDON, SPIDERS, TAR, MOVILE;
	public static final List<Side> SIDES;

	static {
		List<int[]> used = new ArrayList<>();
		for (Level8Outpost.Hall h : Level8Outpost.HALLS) used.add(h.cave());
		for (Level8Landmarks.Alcove a : Level8Landmarks.alcoves()) used.add(a.cave());
		used.add(Level8Jungle.WALK);
		List<int[]> taken = new ArrayList<>();
		MOVILE = pick("movile", 2, used, taken);
		BARRENS = pick("barrens", 1, used, taken);
		MINE = pick("mine", 1, used, taken);
		SPIDERS = pick("spiders", 1, used, taken);
		TAR = pick("tar", 1, used, taken);
		CORDON = pick("cordon", 0, used, taken);
		SIDES = List.of(BARRENS, MINE, CORDON, SPIDERS, TAR, MOVILE);
	}

	private Level8SideCaves() {
	}

	/**
	 * The first danger-band avenue stop on a straight stretch with room on one side: its cells (and those beside them)
	 * off the avenue and no other place's; two places may share a stop, one either side (the band has few straight
	 * stretches). Halls, landmarks and the jungle keep two caves clear.
	 */
	private static Side pick(String name, int depth, List<int[]> used, List<int[]> taken) {
		List<int[]> stops = Level8Avenue.stops();
		List<Vec3> line = Level8Avenue.line();
		for (int i = 1; i + 1 < stops.size(); i++) {
			int[] c = stops.get(i);
			Vec3 here = line.get(i), prev = line.get(i - 1), next = line.get(i + 1);
			if (here.y < Level8Layout.DANGER_MIN_Y || here.y >= Level8Layout.SETTLEMENT_MIN_Y || Level8Avenue.kind(c[0], c[1], c[2]) != Level8Avenue.Kind.STOP) continue;
			if (prev.y != here.y || next.y != here.y) continue;
			boolean eastWest = prev.z == here.z && next.z == here.z, northSouth = prev.x == here.x && next.x == here.x;
			if (!eastWest && !northSouth) continue;
			boolean near = false;
			for (int[] u : used) near |= Math.abs(u[0] - c[0]) + Math.abs(u[1] - c[1]) + Math.abs(u[2] - c[2]) <= 2;
			if (near) continue;
			Direction[] sides = eastWest ? new Direction[] {Direction.SOUTH, Direction.NORTH} : new Direction[] {Direction.EAST, Direction.WEST};
			for (Direction out : sides) {
				if (!free(c, out, Math.max(1, depth), taken)) continue;
				for (int k = 1; k <= Math.max(1, depth); k++) taken.add(new int[] {c[0] + out.getStepX() * k, c[1], c[2] + out.getStepZ() * k});
				return new Side(name, c, depth, out, c[0] * CELL + HALF, c[2] * CELL + HALF, (int) Math.floor(c[1] * CELL + HALF - 5.0) - 2);
			}
		}
		throw new IllegalStateException("no danger-band avenue stop for " + name);
	}

	private static boolean free(int[] c, Direction out, int depth, List<int[]> taken) {
		Direction side = out.getClockWise();
		for (int k = 1; k <= depth; k++) {
			for (int s = -1; s <= 1; s++) {
				int x = c[0] + out.getStepX() * k + side.getStepX() * s, z = c[2] + out.getStepZ() * k + side.getStepZ() * s;
				if (Level8Avenue.kind(x, c[1], z) != null || Level8Caves.first(x, c[1], z) || Level8Jungle.cell(x, c[1], z)) return false;
				for (int[] t : taken) if (t[0] == x && t[1] == c[1] && t[2] == z) return false;
			}
		}
		return true;
	}

	public static @Nullable Side at(BlockPos pos) {
		for (Side s : SIDES) if (s.inside(pos.getX(), pos.getY(), pos.getZ())) return s;
		return null;
	}

	static boolean inside(int x, int y, int z) {
		for (Side s : SIDES) if (s.inside(x, y, z)) return true;
		return false;
	}

	static boolean cell(int cx, int cy, int cz) {
		for (Side s : SIDES) if (s.cell(cx, cy, cz)) return true;
		return false;
	}

	/** Neo Moville's sulfur air (Level8Caves.air). */
	static boolean movile(int cx, int cy, int cz) {
		return MOVILE.cell(cx, cy, cz);
	}

	/** No tunnel into a place's cells, none between them, and none out of its avenue cave toward it. */
	static boolean closes(int cx, int cy, int cz, Direction d) {
		for (Side s : SIDES) {
			if (s.cell(cx, cy, cz) || s.cell(cx + d.getStepX(), cy + d.getStepY(), cz + d.getStepZ())) return true;
			if (cx == s.walk()[0] && cy == s.walk()[1] && cz == s.walk()[2] && d == s.out()) return true;
		}
		return false;
	}


	// No static block fields: Level8Caves loads this class before the registries bootstrap in unit tests.
	/** The plan block here, or null outside every place. */
	static @Nullable BlockState at(int x, int y, int z) {
		for (Side s : SIDES) {
			if (!s.inside(x, y, z)) continue;
			if (s.passage(x, y, z)) return s == CORDON ? cordon(s, x, y, z) : passage(s, x, y, z);
			if (s == CORDON || !s.open(x, z)) return Blocks.STONE.defaultBlockState();
			int g = s.ground(x, z), top = s.roof(x, z);
			if (y < g || y > top) return Blocks.STONE.defaultBlockState();
			int a = s.across(x, z), o = s.outward(x, z) - HALF;
			if (y == top) return Level8Caves.unit(0, x, y, z, 71) < 0.1
					? Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.DOWN) : roof(s, x, y, z);
			BlockState b = s == BARRENS ? barrens(a, o, x, y - g, z) : s == MINE ? mine(s, a, o, x, y - g, z) : s == SPIDERS ? spiders(s, a, o, x, y - g, z)
					: s == TAR ? tar(s, x, y - g, z) : movile(a, o, x, y - g, z);
			if (b != null) return b;
			if (y == g) {
				if (Level8Caves.unit(0, x, y, z, 72) < 0.07) return Blocks.GRAVEL.defaultBlockState();
				return s == BARRENS ? Blocks.MUD.defaultBlockState() : Blocks.STONE.defaultBlockState();
			}
			if (y == g + 1 && Math.abs(a) > 2 && Level8Caves.unit(0, x, y, z, 73) < 0.025) {
				return Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP);
			}
			return Blocks.AIR.defaultBlockState();
		}
		return null;
	}

	/** The top layer under the roof: ore in the mine, webs in the nests, open elsewhere. */
	private static BlockState roof(Side s, int x, int y, int z) {
		if (s == MINE && Level8Caves.unit(0, x, y, z, 74) < 0.15) return Blocks.COPPER_ORE.defaultBlockState();
		if (s == SPIDERS) return Blocks.COBWEB.defaultBlockState();
		return Blocks.AIR.defaultBlockState();
	}

	private static BlockState passage(Side s, int x, int y, int z) {
		if (Math.abs(s.across(x, z)) == 2 || y == s.feet() + 3) return Blocks.STONE.defaultBlockState();
		if (y == s.feet() - 1) return s == TAR || s == MOVILE ? Blocks.STONE.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
		// Webs creeping out of the nests along the passage, overhead.
		if (s == SPIDERS && y == s.feet() + 2 && Level8Caves.unit(0, x, y, z, 75) < 0.5) return Blocks.COBWEB.defaultBlockState();
		return Blocks.AIR.defaultBlockState();
	}

	/** The cordon: an alcove off the walkway, wire across it, searchlights, the guards' side, a steel wall at the back. */
	private static BlockState cordon(Side s, int x, int y, int z) {
		int a = s.across(x, z), lz = s.outward(x, z) - 2, h = y - s.feet();
		if (Math.abs(a) == 6 || h == 6 || h == -1) return h == -1 && lz > 4 ? Blocks.SMOOTH_STONE.defaultBlockState() : h == -1 ? Blocks.GRAVEL.defaultBlockState() : Blocks.STONE.defaultBlockState();
		if (lz == 11) return Blocks.IRON_BLOCK.defaultBlockState();
		// The wire: a fence of bars with tangles of razor wire (webs), and no way through.
		if (lz == 4 && h <= 1) return Blocks.IRON_BARS.defaultBlockState();
		if (lz == 4 && h == 2 && Math.floorMod(a, 2) == 0) return Blocks.COBWEB.defaultBlockState();
		if (lz == 3 && h == 0 && Math.abs(a) >= 2 && Math.floorMod(a, 3) == 0) return Blocks.COBWEB.defaultBlockState();
		// Searchlights on posts either side behind the wire, their cables run up into the roof.
		if (Math.abs(a) == 4 && lz == 6) return h <= 2 ? Blocks.IRON_BARS.defaultBlockState() : h == 3 ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.IRON_CHAIN.defaultBlockState();
		// A guard booth: a bench and a locker by the steel wall.
		if (a == 3 && lz == 9 && h == 0) return Blocks.SMOOTH_STONE_SLAB.defaultBlockState();
		if (a == -3 && lz == 9 && h <= 1) return Blocks.IRON_BLOCK.defaultBlockState();
		return Blocks.AIR.defaultBlockState();
	}

	/** The barrens: tents on a grid (posts, a wool roof, a filthy sheet), long poles with ropes hanging off them. */
	private static @Nullable BlockState barrens(int a, int o, int x, int h, int z) {
		int tx = Math.floorMod(a + HALF, 7), tz = Math.floorMod(o, 7), gx = Math.floorDiv(a + HALF, 7), gz = Math.floorDiv(o, 7);
		boolean tent = Math.abs(a) > 3 && Level8Caves.unit(0, gx, 80, gz, 81) < 0.75 && tx >= 1 && tx <= 4 && tz >= 1 && tz <= 4;
		if (tent) {
			boolean post = (tx == 1 || tx == 4) && (tz == 1 || tz == 4);
			if (post && h >= 1 && h <= 2) return Blocks.OAK_FENCE.defaultBlockState();
			if (h == 3) return ((gx + gz) % 2 == 0 ? Blocks.WOOL.white() : Blocks.WOOL.brown()).defaultBlockState();
			if (h == 1 && tx >= 2 && tx <= 3 && tz >= 2 && tz <= 3) return Blocks.CARPET.brown().defaultBlockState();
			if (h == 0) return Blocks.MUD.defaultBlockState();
			return null;
		}
		// Poles between the tents, a rope (chain) hanging from each.
		if (tx == 6 && tz == 6 && Math.abs(a) > 2) return h >= 1 && h <= 5 ? Blocks.OAK_FENCE.defaultBlockState() : null;
		if (tx == 6 && tz == 5 && Math.abs(a) > 2 && h >= 3 && h <= 5) return Blocks.IRON_CHAIN.defaultBlockState();
		// Sewage in the low spots.
		if (h == 0 && Math.abs(a) > 1 && Level8Caves.unit(0, x, 82, z, 83) < 0.09) return Blocks.WATER.defaultBlockState();
		return null;
	}

	/** The mine: timber frames every six blocks, a rail line down it, machines left by one wall, raw copper by the other. */
	private static @Nullable BlockState mine(Side s, int a, int o, int x, int h, int z) {
		RailShape along = s.out().getAxis() == Direction.Axis.Z ? RailShape.NORTH_SOUTH : RailShape.EAST_WEST;
		if (h == 1 && a == 3 && o > 2) return Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, along);
		if (Math.floorMod(o, 6) == 3 && Math.abs(a) == 5) return h >= 1 && h <= 4 ? Blocks.SPRUCE_LOG.defaultBlockState() : null;
		if (Math.floorMod(o, 6) == 3 && Math.abs(a) <= 5 && h == 5) return Blocks.SPRUCE_PLANKS.defaultBlockState();
		if (h == 1 && a == -6) {
			int k = Math.floorMod(o, 9);
			if (k == 1) return Blocks.BLAST_FURNACE.defaultBlockState();
			if (k == 4) return Blocks.GRINDSTONE.defaultBlockState();
			if (k == 7) return Blocks.CHIPPED_ANVIL.defaultBlockState();
		}
		if (h == 1 && a == 7 && Math.floorMod(o, 8) == 2) return Blocks.RAW_COPPER_BLOCK.defaultBlockState();
		if (h == 0 && Math.abs(a) > 1 && a != 3 && Level8Caves.unit(0, x, 84, z, 85) < 0.06) return Blocks.WATER.defaultBlockState();
		return null;
	}

	/** The nests: webs over everything near the walls and some in the open, egg sacs in clumps. */
	private static @Nullable BlockState spiders(Side s, int a, int o, int x, int h, int z) {
		double edge = Math.hypot(a / (HALF - 1.5), (o - s.depth() * HALF) / (s.depth() * HALF - 1.5));
		double r = Level8Caves.unit(0, x, h, z, 86);
		boolean way = Math.abs(a) <= 1;
		if (h >= 1 && edge > 0.75 && r < 0.45) return Blocks.COBWEB.defaultBlockState();
		if (h >= 2 && !way && r < 0.06) return Blocks.COBWEB.defaultBlockState();
		if (h == 1 && !way && Level8Caves.unit(0, x, 87, z, 88) < 0.05) return Blocks.WOOL.white().defaultBlockState();
		if (h == 0 && !way && Level8Caves.unit(0, x, 89, z, 90) < 0.05) return Blocks.WATER.defaultBlockState();
		return null;
	}

	/** The tar pits: round pools of tar sunk into the floor. */
	private static @Nullable BlockState tar(Side s, int x, int h, int z) {
		if (h == 0 && pit(s, x, z) >= 0) return Blocks.CONCRETE.black().defaultBlockState();
		if (h == 0 && Level8Caves.unit(0, x, 91, z, 92) < 0.05) return Blocks.WATER.defaultBlockState();
		return null;
	}

	/** Which tar pool (0..2) a spot is in, or -1. */
	static int pit(Side s, int x, int z) {
		int[][] pools = pits(s);
		for (int i = 0; i < pools.length; i++) if (Math.hypot(x - pools[i][0], z - pools[i][1]) <= pools[i][2]) return i;
		return -1;
	}

	/** {x, z, radius} of each tar pool; the last, deepest one goes elsewhere (Level8Danger). */
	static int[][] pits(Side s) {
		int mid = HALF + s.depth() * HALF;
		int[] p0 = s.world(-7, mid - 3), p1 = s.world(6, mid + 4), p2 = s.world(-3, mid + 9);
		return new int[][] {{p0[0], p0[1], 3}, {p1[0], p1[1], 3}, {p2[0], p2[1], 2}};
	}

	/** Neo Moville: yellow-white mats over the floor and pools, glowing growth, a route of lanterns down the middle. */
	private static @Nullable BlockState movile(int a, int o, int x, int h, int z) {
		if (Math.abs(a) == 2 && Math.floorMod(o, 6) == 2 && o > 2) {
			if (h >= 1 && h <= 2) return Blocks.OAK_FENCE.defaultBlockState();
			if (h == 3) return Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false);
		}
		if (Math.abs(a) <= 1) return null;
		double r = Level8Caves.unit(0, x, 93, z, 94);
		if (h == 0 && r < 0.18) return Blocks.WATER.defaultBlockState();
		if (h == 0 && r < 0.42) return (r < 0.3 ? Blocks.DYED_TERRACOTTA.yellow() : Blocks.DYED_TERRACOTTA.white()).defaultBlockState();
		if (h == 1 && r > 0.95) return Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true);
		return null;
	}
}
