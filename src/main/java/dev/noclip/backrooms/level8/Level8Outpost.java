package dev.noclip.backrooms.level8;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The halls built into the rock beside the Ninth Avenue, each in an avenue cave where the avenue runs east along its
 * north side (the waymarks are on the far, north wall): a steel-framed box opening onto the walkway through a doorway in
 * the middle of its north wall.
 * <ul>
 *   <li>{@link #NEST}: M.E.G.'s Empty Nest outpost (附件 #13, B12) in {@link Level8Avenue#outpost()}: a reception counter,
 *       the map table, the radio desk, three cots for the sick, supply barrels, a stove, and the door to M.E.G.'s
 *       headquarters in the middle of the back wall.</li>
 *   <li>{@link #HAMMOTZ}: the Hammotz cavers' main base (附件 #14, B13) in the next avenue cave: the leader's desk, the
 *       tailor's loom, the laboratory bench, the soup pot and smoker, three bunks, supply barrels and a stove.</li>
 *   <li>{@link #BONFIRE}: the bonfire community (附件 #15, B14) five stops on, where Hammotz's guide brings you: no lamps,
 *       only its fires ({@link #FIRES}: the big one, and two more lit while there is food), the fish barrels, the soup pot,
 *       the water butt, four bunks, a rug where the child plays.</li>
 * </ul>
 * Plan blocks are vanilla stand-ins (unit tests cannot register blocks): the iron door is the headquarters door and
 * the red bed an l8_cot ({@link Level8ChunkGenerator#placed}); stone is the band's rock.
 * <p>shortcut: each hall is one fixed box for every world (the avenue never moves); it is not cut to the cave's shape.
 */
public final class Level8Outpost {
	/** One hall: the avenue's middle through its cave, the walkway's feet height there, the box, what stands inside. */
	public record Hall(String name, int[] cave, int cx, int cz, int floor, Furnisher furnisher) {
		public int minX() {
			return cx - 7;
		}

		public int maxX() {
			return cx + 7;
		}

		public int minY() {
			return floor - 1;
		}

		public int maxY() {
			return floor + 5;
		}

		/** Two off the line: clear of the walkway (half 1.5 wide), the wall beside it. */
		public int minZ() {
			return cz + 2;
		}

		public int maxZ() {
			return cz + 12;
		}

		/** Inside the box (walls included). */
		public boolean contains(int x, int y, int z) {
			return x >= minX() && x <= maxX() && y >= minY() && y <= maxY() && z >= minZ() && z <= maxZ();
		}

		public boolean contains(BlockPos at) {
			return contains(at.getX(), at.getY(), at.getZ());
		}

		/** The middle of the floor, where its people look for work from. */
		public BlockPos middle() {
			return new BlockPos(cx, floor, (minZ() + maxZ()) / 2);
		}

		/** Standing in the doorway, on the avenue side. */
		public Vec3 doorway() {
			return new Vec3(cx + 0.5, floor, minZ() - 0.5);
		}
	}

	/** What stands at a spot inside a hall: lx, lz from its west and north walls, dx from the doorway's middle, h above the floor. */
	@FunctionalInterface
	interface Furnisher {
		@Nullable BlockState at(int lx, int lz, int dx, int h);
	}

	public static final Hall NEST = hall("nest", Level8Avenue.outpost(), Level8Outpost::nest);
	public static final Hall HAMMOTZ = hall("hammotz", Level8Avenue.stopAfter(Level8Avenue.outpost(), 1), Level8Outpost::hammotz);
	public static final Hall BONFIRE = hall("bonfire", Level8Avenue.stopAfter(HAMMOTZ.cave(), 5), Level8Outpost::bonfire);
	public static final List<Hall> HALLS = List.of(NEST, HAMMOTZ, BONFIRE);
	/** The bonfire community's fires {dx, lz}: the first always burns, the others only while the camp has food. */
	static final int[][] FIRES = {{-3, 5}, {-2, 5}, {3, 8}};

	/** The Empty Nest's box, kept by name for the code and tests written against it (B12). */
	static final int CX = NEST.cx, CZ = NEST.cz, FLOOR = NEST.floor;
	static final int MIN_X = NEST.minX(), MAX_X = NEST.maxX(), MIN_Y = NEST.minY(), MAX_Y = NEST.maxY(), MIN_Z = NEST.minZ(), MAX_Z = NEST.maxZ();
	/** Rock under a hall, so it never hangs over an open cave floor. */
	private static final int FOUNDATION = 6;
	/** Plan stand-ins. */
	private static final BlockState ROCK = Blocks.STONE.defaultBlockState(), AIR = Blocks.AIR.defaultBlockState(),
			FLOOR_SLAB = Blocks.SMOOTH_STONE.defaultBlockState(), STEEL = Blocks.IRON_BLOCK.defaultBlockState(),
			BARREL = Blocks.BARREL.defaultBlockState(), MAP_TABLE = Blocks.CARTOGRAPHY_TABLE.defaultBlockState(),
			RADIO = Blocks.NOTE_BLOCK.defaultBlockState(),
			COUNTER = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X),
			STOVE = Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false),
			LANTERN = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true),
			WEB = Blocks.COBWEB.defaultBlockState(), LOOM = Blocks.LOOM.defaultBlockState(),
			LAB = Blocks.BREWING_STAND.defaultBlockState(), POT = Blocks.CAULDRON.defaultBlockState(),
			SMOKER = Blocks.SMOKER.defaultBlockState(), WATER_BUTT = Blocks.WATER_CAULDRON.defaultBlockState(),
			RUG = Blocks.CARPET.red().defaultBlockState();

	private Level8Outpost() {
	}

	private static Hall hall(String name, int[] cave, Furnisher furnisher) {
		int cx = cave[0] * Level8Caves.CELL + Level8Caves.CELL / 2;
		int cz = cave[2] * Level8Caves.CELL + Level8Caves.CELL / 2;
		// The walkway's feet: two under the avenue's line (Level8Caves.walkway).
		int floor = (int) Math.floor(cave[1] * Level8Caves.CELL + Level8Caves.CELL / 2.0 - 5) - 2;
		return new Hall(name, cave, cx, cz, floor, furnisher);
	}

	/** Inside any hall's box (walls included). */
	public static boolean inside(int x, int y, int z) {
		return hallAt(x, y, z) != null;
	}

	public static @Nullable Hall hallAt(int x, int y, int z) {
		for (Hall hall : HALLS) if (hall.contains(x, y, z)) return hall;
		return null;
	}

	/** A hall cave's tunnel toward the hall's side would run into its wall: there is none. */
	static boolean closes(int cx, int cy, int cz, Direction d) {
		for (Hall hall : HALLS) {
			int[] c = hall.cave();
			if (cx == c[0] && cy == c[1] && (cz == c[2] && d == Direction.SOUTH || cz == c[2] + 1 && d == Direction.NORTH)) return true;
		}
		return false;
	}

	/** The Empty Nest's headquarters door's lower half (the middle of the back wall, inside). */
	public static BlockPos door() {
		return new BlockPos(CX, FLOOR, MAX_Z - 1);
	}

	public static BlockPos middle() {
		return NEST.middle();
	}

	public static Vec3 doorway() {
		return NEST.doorway();
	}

	/** The plan block of whichever hall is here, or null outside them all. */
	static @Nullable BlockState at(int x, int y, int z) {
		for (Hall hall : HALLS) {
			BlockState s = at(hall, x, y, z);
			if (s != null) return s;
		}
		return null;
	}

	private static @Nullable BlockState at(Hall hall, int x, int y, int z) {
		if (x < hall.minX() || x > hall.maxX() || z < hall.minZ() || z > hall.maxZ() || y > hall.maxY() || y < hall.minY() - FOUNDATION) return null;
		if (y < hall.minY()) return ROCK;
		int lx = x - hall.minX(), lz = z - hall.minZ(), h = y - hall.floor(), dx = x - hall.cx();
		boolean wallX = x == hall.minX() || x == hall.maxX(), wallZ = z == hall.minZ() || z == hall.maxZ();
		if (y == hall.minY()) return FLOOR_SLAB;
		if (y == hall.maxY()) return lx % 4 == 3 ? STEEL : ROCK;
		if (wallX || wallZ) {
			// The doorway onto the avenue, three wide and three high.
			if (z == hall.minZ() && Math.abs(dx) <= 1 && h <= 2) return AIR;
			// Steel posts at the corners and every four blocks.
			boolean post = wallZ && lx % 4 == 3 || wallX && lz % 5 == 0;
			return post ? STEEL : ROCK;
		}
		BlockState inside = hall.furnisher().at(lx, lz, dx, h);
		return inside == null ? AIR : inside;
	}

	/** Lanterns hanging from the roof. */
	private static @Nullable BlockState lantern(int lx, int lz, int h) {
		return h == 4 && lx % 4 == 2 && lz % 4 == 2 ? LANTERN : null;
	}

	/** A cot two cells long at (lx, lx + 1), head west (an l8_cot facing north lies head west, foot east). */
	private static @Nullable BlockState cot(int lx, int head) {
		if (lx != head && lx != head + 1) return null;
		return Blocks.BED.red().defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH)
				.setValue(BedBlock.PART, lx == head ? BedPart.HEAD : BedPart.FOOT);
	}

	/** The cots' rows (from the north wall). */
	static final int[] COT_LZ = {2, 4, 6};
	/** The Empty Nest's cot heads by z (west wall, feet east), kept by name. */
	static final int[] COT_Z = {MIN_Z + 2, MIN_Z + 4, MIN_Z + 6};

	private static @Nullable BlockState nest(int lx, int lz, int dx, int h) {
		// The headquarters door, two high, its face along X.
		if (dx == 0 && lz == 9 && h <= 1) {
			return Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.HALF, h == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
					.setValue(DoorBlock.FACING, Direction.NORTH);
		}
		// Lanterns, and a cobweb in two corners nobody sweeps.
		if (h == 4) {
			if (lx == 1 && lz == 9 || lx == 13 && lz == 1) return WEB;
			return lantern(lx, lz, h);
		}
		// Cots along the west wall.
		for (int row : COT_LZ) if (lz == row && h == 0 && cot(lx, 1) != null) return cot(lx, 1);
		// Supply barrels along the east wall, every other stack three high.
		if (lx == 13 && lz >= 2 && lz <= 8 && h <= (lz % 2 == 0 ? 2 : 1)) return BARREL;
		// The reception counter inside the doorway, east of the way in.
		if (lz == 2 && h == 0 && dx >= 2 && dx <= 4) return COUNTER;
		// The map table and the radio desk (a barrel with the set on it) in the middle.
		if (lz == 5 && h == 0 && (dx == -2 || dx == -1)) return MAP_TABLE;
		if (lz == 5 && dx == 3) return h == 0 ? BARREL : h == 1 ? RADIO : null;
		// The stove in the back corner, away from the cots' heads.
		if (lz == 8 && lx == 11 && h == 0) return STOVE;
		return null;
	}

	private static @Nullable BlockState hammotz(int lx, int lz, int dx, int h) {
		if (h == 4) return lantern(lx, lz, h);
		// Bunks along the east wall.
		for (int row : COT_LZ) if (lz == row + 1 && h == 0 && cot(lx, 12) != null) return cot(lx, 12);
		// Supply barrels along the west wall, every other stack three high.
		if (lx == 1 && lz >= 2 && lz <= 8 && h <= (lz % 2 == 0 ? 2 : 1)) return BARREL;
		// The leader's desk west of the way in, the tailor's loom east of it.
		if (lz == 2 && h == 0 && dx >= -4 && dx <= -2) return COUNTER;
		if (lz == 2 && h == 0 && dx == 3) return LOOM;
		// The laboratory bench (where food and gear turn up out of nowhere) and the kitchen: soup pot and smoker.
		if (lz == 6 && h == 0 && dx == -3) return LAB;
		if (lz == 6 && h == 0 && dx == -4) return COUNTER;
		if (lz == 6 && h == 0 && dx == 2) return POT;
		if (lz == 6 && h == 0 && dx == 3) return SMOKER;
		// The stove at the back.
		if (lz == 9 && dx == -2 && h == 0) return STOVE;
		return null;
	}

	private static @Nullable BlockState bonfire(int lx, int lz, int dx, int h) {
		// No lamps: cobwebs up in the dark corners, the fires light the hall.
		if (h == 4) return lx == 1 && lz == 9 || lx == 13 && lz == 1 || lx == 1 && lz == 1 ? WEB : null;
		for (int[] f : FIRES) if (dx == f[0] && lz == f[1] && h == 0) return STOVE;
		// Bunks along the east wall.
		for (int row = 2; row <= 8; row += 2) if (lz == row && h == 0 && cot(lx, 12) != null) return cot(lx, 12);
		// The fish barrels along the west wall, every other stack three high.
		if (lx == 1 && lz >= 2 && lz <= 8 && h <= (lz % 2 == 0 ? 2 : 1)) return BARREL;
		// The kitchen inside the doorway: soup pot and smoker; the water butt by the keeper.
		if (lz == 2 && h == 0 && dx == 3) return POT;
		if (lz == 2 && h == 0 && dx == 4) return SMOKER;
		if (lz == 2 && h == 0 && dx == -3) return WATER_BUTT;
		// The child's rug.
		if (lz == 7 && h == 0 && dx == -4) return RUG;
		return null;
	}
}
