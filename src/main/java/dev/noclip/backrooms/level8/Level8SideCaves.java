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
			// The old camps' bridge stays level with the walkway (it spans the chasm on rock either side).
			if (name.equals("old_camp") && lz >= 12 && lz <= 17) return feet - 1;
			double roll = Math.min(1, lz / 3.0) * (3.4 * Math.sin(x * 0.31) + 2.4 * Math.cos(z * 0.27) + 1.5 * Math.sin((x + z) * 0.47) - 0.4);
			// Level for the first two blocks in from the doorway, then up to a block more each step.
			int reach = Math.min(3, Math.max(0, lz - 2));
			return feet - 1 + (int) Math.max(-reach, Math.min(reach, Math.round(roll)));
		}

		/** The roof: sagging and uneven (the guard wants a rough ceiling), taller in Neo Moville. */
		int roof(int x, int z) {
			double sag = 2.5 * Math.sin(x * 0.23) + 2.0 * Math.cos(z * 0.29) + 1.5 * Math.cos((x - z) * 0.41) + Level8Caves.unit(0, x, feet, z, 70) * 2;
			int base = switch (name) {
				case "movile", "town", "church" -> 12;
				case "woodland" -> 16;
				default -> 8;
			};
			return feet + base + (int) Math.round(sag);
		}
	}

	public static final Side BARRENS, MINE, CORDON, SPIDERS, TAR, MOVILE;
	/** B19: the ancient band's places, then the bottom's, then the road at the avenue's end. */
	public static final Side WOODLAND, TOWN, CHURCH, HIVE, CAMP4, POOL, OLD_CAMP, ROAD;
	/** B21: the alcoves of the ways out with nothing else to them: 75's silver tunnel, 93's wall, 205's ledge, 69's worn ring. */
	public static final Side SILVER, WALL93, LEDGE205, RING69;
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
		int ancient = Level8Layout.ANCIENT_MIN_Y, danger = Level8Layout.DANGER_MIN_Y;
		WOODLAND = pick("woodland", 2, used, taken, ancient, danger);
		TOWN = pick("town", 2, used, taken, ancient, danger);
		CHURCH = pick("church", 1, used, taken, ancient, danger);
		HIVE = pick("hive", 1, used, taken, ancient, danger);
		CAMP4 = pick("camp4", 1, used, taken, ancient, danger);
		POOL = pick("pool", 1, used, taken, 0, ancient);
		OLD_CAMP = pick("old_camp", 1, used, taken, 0, ancient);
		ROAD = road();
		int top = Level8Layout.HEIGHT;
		SILVER = pick("silver", 0, used, taken, Level8Layout.SETTLEMENT_MIN_Y, top);
		WALL93 = pick("wall93", 0, used, taken, Level8Layout.SETTLEMENT_MIN_Y, top);
		LEDGE205 = pick("ledge205", 0, used, taken, ancient, danger);
		RING69 = pick("ring69", 0, used, taken, 0, ancient);
		SIDES = List.of(BARRENS, MINE, CORDON, SPIDERS, TAR, MOVILE, WOODLAND, TOWN, CHURCH, HIVE, CAMP4, POOL, OLD_CAMP, ROAD,
				SILVER, WALL93, LEDGE205, RING69);
	}

	private Level8SideCaves() {
	}

	/**
	 * The first danger-band avenue stop on a straight stretch with room on one side: its cells (and those beside them)
	 * off the avenue and no other place's; two places may share a stop, one either side (the band has few straight
	 * stretches). Halls, landmarks and the jungle keep two caves clear.
	 */
	private static Side pick(String name, int depth, List<int[]> used, List<int[]> taken) {
		return pick(name, depth, used, taken, Level8Layout.DANGER_MIN_Y, Level8Layout.SETTLEMENT_MIN_Y);
	}

	private static Side pick(String name, int depth, List<int[]> used, List<int[]> taken, int minY, int maxY) {
		List<int[]> stops = Level8Avenue.stops();
		List<Vec3> line = Level8Avenue.line();
		for (int i = 1; i + 1 < stops.size(); i++) {
			int[] c = stops.get(i);
			Vec3 here = line.get(i), prev = line.get(i - 1), next = line.get(i + 1);
			if (here.y < minY || here.y >= maxY || Level8Avenue.kind(c[0], c[1], c[2]) != Level8Avenue.Kind.STOP) continue;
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
		throw new IllegalStateException("no avenue stop between y " + minY + " and " + maxY + " for " + name);
	}

	/** The avenue's end (#30): its last stop, the way it was heading, one cell on into a road. */
	private static Side road() {
		List<int[]> stops = Level8Avenue.stops();
		List<Vec3> line = Level8Avenue.line();
		int[] c = stops.getLast();
		Vec3 last = line.getLast(), before = line.get(line.size() - 2);
		Direction out = Direction.getApproximateNearest(last.x - before.x, 0, last.z - before.z);
		return new Side("road", c, 1, out, c[0] * CELL + HALF, c[2] * CELL + HALF, (int) Math.floor(c[1] * CELL + HALF - 5.0) - 2);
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
		return sideAt(pos.getX(), pos.getY(), pos.getZ());
	}

	static @Nullable Side sideAt(int x, int y, int z) {
		for (Side s : SIDES) if (s.inside(x, y, z)) return s;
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
			if (s.passage(x, y, z)) return switch (s.name()) {
				case "cordon" -> cordon(s, x, y, z);
				case "silver", "wall93", "ledge205", "ring69" -> exitAlcove(s, x, y, z);
				default -> passage(s, x, y, z);
			};
			int a = s.across(x, z), o = s.outward(x, z) - HALF;
			if (s == CAMP4 && o >= DOOR_O) return camp4Door(s, a, o, x, y, z);
			if (s == CORDON || !s.open(x, z)) return Blocks.STONE.defaultBlockState();
			int g = s.ground(x, z), top = s.roof(x, z);
			if (s == POOL && y < g && y >= g - POOL_DEPTH && poolAt(s, x, z)) return Blocks.WATER.defaultBlockState();
			if (s == OLD_CAMP && y < g && y >= g - PIT_DEPTH && pit(o)) return y == g - PIT_DEPTH ? Blocks.GRAVEL.defaultBlockState()
					// A ladder up the near wall, out of the chasm.
					: a == 3 && o == 13 && y > g - PIT_DEPTH ? Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, s.out())
					: Blocks.AIR.defaultBlockState();
			if (y < g || y > top) return Blocks.STONE.defaultBlockState();
			if (y == top) return Level8Caves.unit(0, x, y, z, 71) < 0.1
					? Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.DOWN) : roof(s, x, y, z);
			int h = y - g;
			BlockState b = switch (s.name()) {
				case "barrens" -> barrens(a, o, x, h, z);
				case "mine" -> mine(s, a, o, x, h, z);
				case "spiders" -> spiders(s, a, o, x, h, z);
				case "tar" -> tar(s, x, h, z);
				case "movile" -> movile(a, o, x, h, z);
				case "woodland" -> woodland(a, o, x, h, z);
				case "town" -> town(a, o, x, h, z, top - g);
				case "church" -> church(s, a, o, x, h, z, top - g);
				case "hive" -> hive(s, a, o, x, h, z);
				case "camp4" -> camp4(a, o, x, h, z);
				case "pool" -> pool(s, a, o, x, h, z);
				case "old_camp" -> oldCamp(s, a, o, x, h, z);
				default -> road(a, o, x, h, z);
			};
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
		if (s == SPIDERS || s == HIVE && Level8Caves.unit(0, x, y, z, 76) < 0.6) return s == HIVE ? Blocks.WOOL.lightGray().defaultBlockState() : Blocks.COBWEB.defaultBlockState();
		if (s == POOL && Level8Caves.unit(0, x, y, z, 77) < 0.5) return Blocks.PACKED_ICE.defaultBlockState();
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

	/** Where along an exit alcove (local, from its mouth) each one's thing is. */
	static final int SILVER_END = 10, WALL93_AT = 8, LEDGE_FROM = 7, LEDGE_TO = 9, RING_AT = 7;

	/**
	 * The exit alcoves (出入口表), each a dead end off the walkway: 75's narrow tunnel lined in silver (iron) to its end;
	 * 93's passage up to a scratched wall; 205's tall alcove with a ledge of rock to stand on; 69's dry floor worn into a
	 * ring by feet.
	 */
	private static BlockState exitAlcove(Side s, int x, int y, int z) {
		int a = s.across(x, z), lz = s.outward(x, z) - 2, h = y - s.feet();
		BlockState rock = Blocks.STONE.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
		switch (s.name()) {
			case "silver" -> {
				if (Math.abs(a) > 2 || h > 3 || lz > SILVER_END + 1) return rock;
				return Math.abs(a) == 2 || h == -1 || h == 3 || lz == SILVER_END + 1 ? Blocks.IRON_BLOCK.defaultBlockState() : air;
			}
			case "wall93" -> {
				if (Math.abs(a) > 2 || h > 3 || lz > WALL93_AT) return rock;
				if (lz == WALL93_AT) return Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
				return Math.abs(a) == 2 || h == 3 ? rock : h == -1 ? Blocks.GRAVEL.defaultBlockState() : air;
			}
			case "ledge205" -> {
				if (Math.abs(a) > 4 || h > 6 || lz > LEDGE_TO + 2) return rock;
				if (Math.abs(a) == 4 || h == 6 || lz == LEDGE_TO + 2) return h >= 4 && Level8Caves.unit(0, x, y, z, 78) < 0.3 ? Blocks.END_ROD.defaultBlockState()
						.setValue(EndRodBlock.FACING, Direction.DOWN) : rock;
				if (h == -1) return Blocks.GRAVEL.defaultBlockState();
				// The ledge: a block of smooth rock, three by three, to stand on and look up from.
				if (h == 0 && Math.abs(a) <= 1 && lz >= LEDGE_FROM && lz <= LEDGE_TO) return Blocks.SMOOTH_STONE.defaultBlockState();
				return air;
			}
			default -> {
				if (Math.abs(a) > 4 || h > 5 || lz > RING_AT + 4) return rock;
				if (Math.abs(a) == 4 || h == 5 || lz == RING_AT + 4) return rock;
				if (h == -1) {
					// A ring worn into the floor by feet going round and round (packed dirt), the middle untouched.
					int da = a, dz = lz - RING_AT;
					double r = Math.sqrt(da * da + dz * dz);
					return r >= 1.5 && r < 2.6 ? Blocks.PACKED_MUD.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
				}
				return air;
			}
		}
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

	// ---- B19 ------------------------------------------------------------------------------------------------------

	/** Where Hammotz camp 4's back wall stands (local out from the cave's start), the door to 203 in it. */
	static final int DOOR_O = 28;
	static final int POOL_RADIUS = 8, POOL_DEPTH = 3, PIT_DEPTH = 6;

	/** The arm woodland: arm-shaped spikes on a jittered grid, thick ones two wide, red moss about their roots. */
	private static @Nullable BlockState woodland(int a, int o, int x, int h, int z) {
		if (Math.abs(a) <= 1) return h == 0 && Level8Caves.unit(0, x, 95, z, 96) < 0.3 ? Blocks.CRIMSON_NYLIUM.defaultBlockState() : null;
		int gx = Math.floorDiv(a + HALF, 6), gz = Math.floorDiv(o, 6);
		int ax = gx * 6 - HALF + 1 + (int) (Level8Caves.unit(0, gx, 97, gz, 98) * 4), az = gz * 6 + 1 + (int) (Level8Caves.unit(0, gx, 99, gz, 100) * 4);
		if (Math.abs(ax) <= 2) ax += ax < 0 ? -2 : 3;
		boolean thick = Level8Caves.unit(0, gx, 101, gz, 102) < 0.3;
		int tall = 4 + (int) (Level8Caves.unit(0, gx, 103, gz, 104) * (thick ? 9 : 6));
		boolean arm = (a == ax || thick && a == ax + 1) && (o == az || thick && o == az + 1);
		if (arm && h >= 1 && h <= tall) return Blocks.CALCITE.defaultBlockState();
		// The hand: fingers one block out from the top on every side.
		if (Math.abs(a - ax) + Math.abs(o - az) == 1 + (thick ? 1 : 0) && h == tall && !arm) return Blocks.CALCITE.defaultBlockState();
		boolean root = Math.abs(a - ax) <= 2 && Math.abs(o - az) <= 2;
		if (root && h == 0) return Blocks.CRIMSON_NYLIUM.defaultBlockState();
		if (root && h == 1 && Level8Caves.unit(0, x, 105, z, 106) < 0.2) return Blocks.CRIMSON_ROOTS.defaultBlockState();
		if (arm && h == tall + 1) return Blocks.SHROOMLIGHT.defaultBlockState();
		// It rains in here: puddles between the arms.
		if (h == 0 && !root && Level8Caves.unit(0, x, 123, z, 124) < 0.08) return Blocks.WATER.defaultBlockState();
		return null;
	}

	/** Kavigost: a wall with a gate across the near end, stone huts in rows, ore heaps, a mine mouth at the back. */
	private static @Nullable BlockState town(int a, int o, int x, int h, int z, int height) {
		if (o == 4 && Math.abs(a) > 2 && h >= 1 && h <= 4) return Blocks.COBBLESTONE_WALL.defaultBlockState();
		int hx = Math.floorMod(a + HALF, 8), hz = Math.floorMod(o - 7, 9), row = Math.floorDiv(o - 7, 9);
		boolean hut = o >= 7 && row <= 4 && Math.abs(a) > 3 && hx >= 1 && hx <= 5 && hz >= 1 && hz <= 5;
		if (hut) {
			boolean wall = hx == 1 || hx == 5 || hz == 1 || hz == 5, door = hx == 3 && hz == 1;
			if (h >= 1 && h <= 3 && wall && !(door && h <= 2)) return Blocks.STONE_BRICKS.defaultBlockState();
			if (h == 4) return Blocks.STONE_BRICK_SLAB.defaultBlockState();
			if (h == 1 && hx == 4 && hz == 4) return Blocks.BARREL.defaultBlockState();
			if (h == 1 && hx == 2 && hz == 4) return Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
			if (h == 1 && hx == 2 && hz == 2) return Blocks.OAK_SLAB.defaultBlockState();
			return null;
		}
		if (h == 1 && Math.abs(a) == 4 && Math.floorMod(o, 11) == 5) return Blocks.IRON_BARS.defaultBlockState();
		if (h == 1 && Math.abs(a) == 2 && Math.floorMod(o, 11) == 5) return Blocks.IRON_ORE.defaultBlockState();
		if (h == 1 && Math.abs(a) == 3 && Math.floorMod(o, 11) == 5) return Blocks.RAW_IRON_BLOCK.defaultBlockState();
		if (h == 2 && Math.abs(a) == 2 && Math.floorMod(o, 11) == 5) return Blocks.COAL_ORE.defaultBlockState();
		// Lamps on chains hung from the roof over the street, long burnt out.
		if (Math.abs(a) == 1 && Math.floorMod(o, 7) == 3 && h >= 6 && h < height) return h == 6 ? Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true) : Blocks.IRON_CHAIN.defaultBlockState();
		return null;
	}

	/** The church ruins: a stone chapel with pews and an altar, iron-barred pens either side, a spire. */
	private static @Nullable BlockState church(Side s, int a, int o, int x, int h, int z, int height) {
		boolean chapel = Math.abs(a) <= 5 && o >= 6 && o <= 20;
		if (chapel) {
			boolean wall = Math.abs(a) == 5 || o == 6 || o == 20, door = o == 6 && Math.abs(a) <= 1 && h <= 3;
			// Ruined: each stretch of wall broken off at its own height (whole, never with holes that leave bricks hanging).
			int wallTop = Level8Caves.unit(0, x, 0, z, 107) < 0.3 ? 2 + (int) (Level8Caves.unit(0, x, 1, z, 107) * 3) : 5;
			if (h >= 1 && h <= wallTop && wall && !door) return Blocks.STONE_BRICKS.defaultBlockState();
			if (h == 6 && wall && wallTop == 5) return Blocks.MOSSY_STONE_BRICK_SLAB.defaultBlockState();
			if (h == 1 && Math.abs(a) >= 2 && Math.abs(a) <= 3 && Math.floorMod(o, 3) == 0 && o > 7 && o < 17) {
				return Blocks.OAK_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, s.out().getOpposite());
			}
			if (o == 18 && Math.abs(a) <= 1 && h == 1) return Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
			if (o == 18 && a == 0 && h == 2) return Blocks.CANDLE.defaultBlockState();
			// The spire over the door, as high as the roof allows.
			if (o == 6 && Math.abs(a) == 2 && h >= 6 && h < height) return Blocks.STONE_BRICK_WALL.defaultBlockState();
			return null;
		}
		boolean pen = Math.abs(a) >= 8 && Math.abs(a) <= 12 && o >= 8 && o <= 20;
		if (pen && (Math.abs(a) == 8 || o == 8 || o == 20 || Math.floorMod(o - 8, 4) == 0) && h >= 1 && h <= 3) return Blocks.IRON_BARS.defaultBlockState();
		if (pen && h == 1 && Level8Caves.unit(0, x, 108, z, 109) < 0.05) return Blocks.BONE_BLOCK.defaultBlockState();
		return null;
	}

	/** The hive: paper cocoons over the walls and roof, eggs in clutches, a great cocoon in the middle. */
	private static @Nullable BlockState hive(Side s, int a, int o, int x, int h, int z) {
		double edge = Math.hypot(a / (HALF - 1.5), (o - s.depth() * HALF) / (s.depth() * HALF - 1.5));
		double r = Level8Caves.unit(0, x, h, z, 110);
		if (Math.abs(a) <= 1) return null;
		if (h >= 1 && edge > 0.72 && r < 0.6) return (r < 0.3 ? Blocks.WOOL.white() : Blocks.WOOL.lightGray()).defaultBlockState();
		double mid = Math.hypot(a, o - s.depth() * HALF);
		if (mid < 3.5 && h >= 1 && h <= 5 - (int) mid) return Blocks.WOOL.white().defaultBlockState();
		// Egg film in clutches (frogspawn would need water under it).
		if (h == 1 && Level8Caves.unit(0, x, 111, z, 112) < 0.04) return Blocks.CARPET.white().defaultBlockState();
		return null;
	}

	/** Hammotz camp 4: two tents, a rope line, a gear rack, a fire pit; the back wall with the door to 203. */
	private static @Nullable BlockState camp4(int a, int o, int x, int h, int z) {
		for (int tent : new int[] {-6, 6}) {
			int ta = a - tent, to = o - 12;
			if (Math.abs(ta) <= 2 && Math.abs(to) <= 2) {
				if (Math.abs(ta) == 2 && Math.abs(to) == 2 && h >= 1 && h <= 2) return Blocks.SPRUCE_FENCE.defaultBlockState();
				if (h == 3) return (tent < 0 ? Blocks.WOOL.orange() : Blocks.WOOL.green()).defaultBlockState();
				if (h == 1 && Math.abs(ta) <= 1 && Math.abs(to) <= 1) return Blocks.CARPET.gray().defaultBlockState();
				return null;
			}
		}
		if (a == 0 && o == 18 && h == 1) return Blocks.CAMPFIRE.defaultBlockState();
		// The gear rack: posts and a rail of chains, a chest at its foot.
		if (a == -3 && o >= 20 && o <= 24 && (o == 20 || o == 24) && h >= 1 && h <= 4) return Blocks.SPRUCE_FENCE.defaultBlockState();
		if (a == -3 && o > 20 && o < 24 && h == 4) return Blocks.SPRUCE_SLAB.defaultBlockState();
		if (a == -3 && o > 20 && o < 24 && h == 3) return Blocks.IRON_CHAIN.defaultBlockState();
		if (a == -4 && o == 22 && h == 1) return Blocks.CHEST.defaultBlockState();
		// A rope line between the tents.
		if (o == 12 && Math.abs(a) <= 3 && h == 3) return Blocks.IRON_CHAIN.defaultBlockState().setValue(net.minecraft.world.level.block.ChainBlock.AXIS,
				Direction.Axis.X);
		return null;
	}

	/** The back of camp 4: rock, but a door to Level 203 on the middle line, a step of floor before it. */
	private static BlockState camp4Door(Side s, int a, int o, int x, int y, int z) {
		int[] before = s.world(0, HALF + DOOR_O - 1);
		int h = y - (s.ground(before[0], before[1]) + 1);
		if (a != 0 || o > DOOR_O + 1 || h < 0 || h > 1) return Blocks.STONE.defaultBlockState();
		if (o == DOOR_O + 1) return Blocks.AIR.defaultBlockState();
		return Blocks.DARK_OAK_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, s.out().getOpposite())
				.setValue(net.minecraft.world.level.block.DoorBlock.HALF, h == 0 ? net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER
						: net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER);
	}

	/** Behind 203's door, standing on that step. */
	static boolean door203(int x, int y, int z) {
		return !CAMP4.passage(x, y, z) && CAMP4.inside(x, y, z) && CAMP4.across(x, z) == 0 && CAMP4.outward(x, z) - HALF == DOOR_O + 1;
	}

	/** The cold pool: black water sunk in the middle under frosted rock, ice about the rim, the ground cracked by it. */
	static boolean poolAt(Side s, int x, int z) {
		Vec3 m = s.middle();
		return Math.hypot(x + 0.5 - m.x, z + 0.5 - m.z) <= POOL_RADIUS;
	}

	private static @Nullable BlockState pool(Side s, int a, int o, int x, int h, int z) {
		if (poolAt(s, x, z)) return h == 0 ? Blocks.WATER.defaultBlockState() : null;
		Vec3 m = s.middle();
		double d = Math.hypot(x + 0.5 - m.x, z + 0.5 - m.z);
		if (h == 0 && d <= POOL_RADIUS + 2 && Level8Caves.unit(0, x, 113, z, 114) < 0.5) return Blocks.PACKED_ICE.defaultBlockState();
		if (h == 0 && crack(s, x, z)) return Blocks.SUSPICIOUS_GRAVEL.defaultBlockState();
		return null;
	}

	/** A patch of cracked ground by the pool that gives way (Level8Ancient): a 3-block cross near the far wall. */
	static boolean crack(Side s, int x, int z) {
		int[] c = s.world(5, HALF + s.depth() * HALF + POOL_RADIUS + 3);
		return Math.abs(x - c[0]) + Math.abs(z - c[1]) <= 1;
	}

	/** The old camps: a chasm across the cave, a plank bridge over it, rotten tents and dumped supplies either side. */
	static boolean pit(int o) {
		return o >= 13 && o <= 16;
	}

	private static @Nullable BlockState oldCamp(Side s, int a, int o, int x, int h, int z) {
		if (pit(o)) return Math.abs(a) <= 1 && h == 0 ? Blocks.OAK_PLANKS.defaultBlockState() : null;
		for (int[] t : new int[][] {{-6, 7}, {5, 22}, {-5, 24}}) {
			int ta = a - t[0], to = o - t[1];
			if (Math.abs(ta) <= 2 && Math.abs(to) <= 2) {
				if (Math.abs(ta) == 2 && Math.abs(to) == 2 && h >= 1 && h <= 2) return Blocks.DARK_OAK_FENCE.defaultBlockState();
				if (h == 3 && Level8Caves.unit(0, x, 115, z, 116) < 0.7) return Blocks.WOOL.brown().defaultBlockState();
				return null;
			}
		}
		if (h == 1 && Math.abs(a) >= 4 && Level8Caves.unit(0, x, 117, z, 118) < 0.04) return Blocks.BARREL.defaultBlockState();
		if (h == 1 && Math.abs(a) >= 4 && Level8Caves.unit(0, x, 119, z, 120) < 0.03) return Blocks.CHEST.defaultBlockState();
		// Old lantern posts, fallen dark.
		if (Math.abs(a) == 2 && Math.floorMod(o, 9) == 4 && !pit(o)) return h >= 1 && h <= 3 ? Blocks.DARK_OAK_FENCE.defaultBlockState()
				: h == 4 ? Blocks.LANTERN.defaultBlockState() : null;
		return null;
	}

	/** The road: rock floor turning to rubble then asphalt down the middle, a dim light growing at the far end. */
	private static @Nullable BlockState road(int a, int o, int x, int h, int z) {
		if (h == 0 && Math.abs(a) <= 3) {
			if (o < 6) return Level8Caves.unit(0, x, 121, z, 122) < o / 6.0 ? Blocks.GRAVEL.defaultBlockState() : null;
			if (o < 10) return Level8Caves.unit(0, x, 121, z, 122) < (o - 6) / 4.0 ? Blocks.CONCRETE.black().defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
			return a == 0 && Math.floorMod(o, 4) < 2 ? Blocks.CONCRETE.yellow().defaultBlockState() : Blocks.CONCRETE.black().defaultBlockState();
		}
		// The light at the end: a glow set into the far wall at eye height.
		if (Math.abs(a) <= 1 && o >= ROAD_END && h >= 1 && h <= 3) return Blocks.OCHRE_FROGLIGHT.defaultBlockState();
		return null;
	}

	/** Where the road's light is; walk up to it and the level ends (Level8Ancient). */
	static final int ROAD_END = 27;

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
