package dev.noclip.backrooms.level8;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The settlements built beside the Ninth Avenue, each in an avenue cave where the avenue runs east along its north
 * side (the waymarks are on the far, north wall):
 * <ul>
 *   <li>{@link #NEST}: M.E.G.'s Empty Nest outpost (附件 #13, B12/Phase 1): zoned forward command and quarantine
 *       outpost with reception desk, map &amp; radio room, fenced medical isolation bay, stacked supply crates, and the
 *       headquarters door in the back wall.</li>
 *   <li>{@link #HAMMOTZ}: the Hammotz cavers' main base (附件 #14, B13/Phase 1): arched half-natural cavern reinforced by
 *       two steel frames, featuring the leader &amp; survey desk, founder portrait, tailor workshop, mystery lab bench,
 *       soup cauldron &amp; smoker chimney, and bunk beds.</li>
 *   <li>{@link #BONFIRE}: the bonfire community (附件 #15, B14/Phase 1): a natural irregular limestone cavern hall (no
 *       steel box, no artificial lamps) with undulating ceiling and stalactites, pitched canvas tents over bunks,
 *       storage crates, kitchen cauldron, and an interactive hot wooden bath tub beside the keeper.</li>
 * </ul>
 * Plan blocks are vanilla stand-ins (unit tests cannot register blocks), converted to {@code l8_} blocks on the way into
 * the world by {@link Level8ChunkGenerator#placed(BlockState, int, int, int)}.
 */
public final class Level8Outpost {
	/** One settlement hall: its cave cell, avenue center, feet height, bounding box, and interior furnisher. */
	public record Hall(String name, int[] cave, int cx, int cz, int floor, int halfX, int depthZ, int maxH, Furnisher furnisher) {
		public int minX() {
			return cx - halfX;
		}

		public int maxX() {
			return cx + halfX;
		}

		public int minY() {
			return floor - 1;
		}

		public int maxY() {
			return floor + maxH;
		}

		/** Two off the line: clear of the walkway (half 1.5 wide), the wall beside it. */
		public int minZ() {
			return cz + 2;
		}

		public int maxZ() {
			return cz + 2 + depthZ;
		}

		/** Inside the bounding box (walls included). */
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

	/** What stands at a spot inside a hall: lx, lz from its west and north bounds, dx from the doorway's middle, h above the floor. */
	@FunctionalInterface
	interface Furnisher {
		@Nullable BlockState at(int lx, int lz, int dx, int h);
	}

	public static final Hall NEST = hall("nest", Level8Avenue.outpost(), 7, 10, 5, Level8Outpost::nest);
	public static final Hall HAMMOTZ = hall("hammotz", Level8Avenue.stopAfter(Level8Avenue.outpost(), 1), 7, 10, 6, Level8Outpost::hammotz);
	public static final Hall BONFIRE = hall("bonfire", Level8Avenue.stopAfter(HAMMOTZ.cave(), 5), 9, 12, 8, Level8Outpost::bonfire);
	public static final List<Hall> HALLS = List.of(NEST, HAMMOTZ, BONFIRE);
	/** The bonfire community's fires {dx, lz}: the first always burns, the others only while the camp has food. */
	static final int[][] FIRES = {{-3, 5}, {-2, 5}, {3, 8}};

	/** The Empty Nest's box, kept by name for the code and tests written against it (B12). */
	static final int CX = NEST.cx, CZ = NEST.cz, FLOOR = NEST.floor;
	static final int MIN_X = NEST.minX(), MAX_X = NEST.maxX(), MIN_Y = NEST.minY(), MAX_Y = NEST.maxY(), MIN_Z = NEST.minZ(), MAX_Z = NEST.maxZ();
	/** Rock under a hall, so it never hangs over an open cave floor. */
	private static final int FOUNDATION = 6;
	/** Plan stand-ins (converted in Level8ChunkGenerator.placed). */
	private static final BlockState ROCK = Blocks.STONE.defaultBlockState(), RUBBLE = Blocks.GRAVEL.defaultBlockState(),
			AIR = Blocks.AIR.defaultBlockState(),
			FLOOR_SLAB = Blocks.SMOOTH_STONE.defaultBlockState(), STEEL = Blocks.IRON_BLOCK.defaultBlockState(),
			BARS = Blocks.IRON_BARS.defaultBlockState(), CHAIN = Blocks.IRON_CHAIN.defaultBlockState(),
			BARREL = Blocks.BARREL.defaultBlockState(), MAP_P0 = Blocks.CARTOGRAPHY_TABLE.defaultBlockState(),
			MAP_P1 = Blocks.FLETCHING_TABLE.defaultBlockState(), RADIO = Blocks.NOTE_BLOCK.defaultBlockState(),
			COUNTER = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X),
			MED_RACK = Blocks.BOOKSHELF.defaultBlockState(), GEAR_RACK = Blocks.ANVIL.defaultBlockState(),
			FOUNDER_FRAME = Blocks.LECTERN.defaultBlockState(),
			STOVE = Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false),
			LANTERN = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true),
			WEB = Blocks.COBWEB.defaultBlockState(), LOOM = Blocks.LOOM.defaultBlockState(),
			LAB_P0 = Blocks.BREWING_STAND.defaultBlockState(), LAB_P1 = Blocks.SMITHING_TABLE.defaultBlockState(),
			POT = Blocks.CAULDRON.defaultBlockState(), SMOKER = Blocks.SMOKER.defaultBlockState(),
			WATER_BUTT = Blocks.WATER_CAULDRON.defaultBlockState(), RUG = Blocks.CARPET.red().defaultBlockState(),
			TUB_P0 = Blocks.GLAZED_TERRACOTTA.white().defaultBlockState(),
			TUB_P1 = Blocks.GLAZED_TERRACOTTA.lightGray().defaultBlockState(),
			TENT_POST = Blocks.OAK_FENCE.defaultBlockState(),
			TENT_ORANGE = Blocks.WOOL.orange().defaultBlockState(),
			TENT_GREEN = Blocks.WOOL.green().defaultBlockState(),
			TENT_DIRTY = Blocks.WOOL.brown().defaultBlockState(),
			SPIKE_DOWN = Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.DOWN);

	private Level8Outpost() {
	}

	private static Hall hall(String name, int[] cave, int halfX, int depthZ, int maxH, Furnisher furnisher) {
		int cx = cave[0] * Level8Caves.CELL + Level8Caves.CELL / 2;
		int cz = cave[2] * Level8Caves.CELL + Level8Caves.CELL / 2;
		// The walkway's feet: two under the avenue's line (Level8Caves.walkway).
		int floor = (int) Math.floor(cave[1] * Level8Caves.CELL + Level8Caves.CELL / 2.0 - 5) - 2;
		return new Hall(name, cave, cx, cz, floor, halfX, depthZ, maxH, furnisher);
	}

	/** Inside any hall's bounds (walls included). */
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
		if (hall == BONFIRE) return bonfireShell(hall, lx, lz, dx, h);
		if (hall == HAMMOTZ) return hammotzShell(hall, lx, lz, dx, h);
		return nestShell(hall, lx, lz, dx, h);
	}

	/** Empty Nest: reinforced M.E.G. forward outpost box with steel posts and beams. */
	private static BlockState nestShell(Hall hall, int lx, int lz, int dx, int h) {
		boolean wallX = lx == 0 || lx == hall.halfX() * 2, wallZ = lz == 0 || lz == hall.depthZ();
		if (h == -1) return FLOOR_SLAB;
		if (h == hall.maxH()) return lx % 4 == 3 ? STEEL : ROCK;
		if (wallX || wallZ) {
			if (lz == 0 && Math.abs(dx) <= 1 && h <= 2) return AIR;
			if (lz == 0 && Math.abs(dx) <= 2 && h <= 3) return STEEL;
			boolean post = wallZ && lx % 4 == 3 || wallX && lz % 5 == 0;
			return post ? STEEL : ROCK;
		}
		BlockState inside = hall.furnisher().at(lx, lz, dx, h);
		return inside == null ? AIR : inside;
	}

	/** Hammotz: half-natural cavern shell with arched upper rock walls and only two steel support frames. */
	private static BlockState hammotzShell(Hall hall, int lx, int lz, int dx, int h) {
		boolean wallX = lx == 0 || lx == hall.halfX() * 2, wallZ = lz == 0 || lz == hall.depthZ();
		if (h == -1) return Math.abs(dx) <= 5 ? FLOOR_SLAB : (lx + lz) % 3 == 0 ? RUBBLE : ROCK;
		boolean rib = lz == 3 || lz == 7;
		if (h == hall.maxH()) return rib ? STEEL : ROCK;
		if (wallX || wallZ) {
			if (lz == 0 && Math.abs(dx) <= 1 && h <= 2) return AIR;
			if (lz == 0 && Math.abs(dx) <= 2 && h <= 3) return STEEL;
			if (wallX && rib && h <= 4) return STEEL;
			return ROCK;
		}
		// Natural cave arching along the upper side edges.
		if (h >= 5 && Math.abs(dx) == 6) return ROCK;
		if (h == 5 && Math.abs(dx) == 5 && (lx + lz) % 2 == 0) return ROCK;
		BlockState inside = hall.furnisher().at(lx, lz, dx, h);
		return inside == null ? AIR : inside;
	}

	/** Bonfire Community: irregular natural limestone cavern hall (no steel shell, no artificial lights). */
	private static BlockState bonfireShell(Hall hall, int lx, int lz, int dx, int h) {
		if (lz == 0) {
			if (Math.abs(dx) <= 1 && h >= 0 && h <= 2) return AIR;
			return ROCK;
		}
		if (!bonfireOpen(dx, lz)) return ROCK;
		if (h == -1) {
			// Natural cave floor: limestone with scattered rubble around the outer edges.
			double edge = Math.hypot(dx / 8.6, (lz - 6.2) / 6.2);
			return edge > 0.72 && Math.floorMod(dx * 13 + lz * 7, 4) == 0 ? RUBBLE : ROCK;
		}
		int dome = bonfireDome(dx, lz);
		if (h > dome) return ROCK;
		if (h == dome) {
			if (Math.abs(dx) > 2 && Math.floorMod(dx * 17 + lz * 23, 9) == 0) return SPIKE_DOWN;
			if (Math.hypot(dx / 8.6, (lz - 6.2) / 6.2) > 0.7 && Math.floorMod(dx * 11 + lz * 19, 7) == 0) return WEB;
			return AIR;
		}
		BlockState inside = hall.furnisher().at(lx, lz, dx, h);
		return inside == null ? AIR : inside;
	}

	/** Natural elliptical footprint of the bonfire cavern (always clear of the bounds so solid rock seals it). */
	static boolean bonfireOpen(int dx, int lz) {
		if (lz <= 0 || lz >= 12 || Math.abs(dx) >= 9) return false;
		if (lz <= 2 && Math.abs(dx) <= 2) return true;
		double nx = dx / 8.6, nz = (lz - 6.2) / 6.2;
		double wobble = 0.04 * Math.sin(dx * 0.75 + lz * 0.55);
		return nx * nx + nz * nz <= 1.0 + wobble;
	}

	/** Undulating natural ceiling height inside the bonfire cavern (5..8 blocks above the floor). */
	static int bonfireDome(int dx, int lz) {
		double r = Math.hypot(dx / 8.6, (lz - 6.2) / 6.2);
		int h = (int) Math.round(7.8 - 2.6 * r * r + 0.7 * Math.sin(dx * 0.65) + 0.6 * Math.cos(lz * 0.7));
		return Math.clamp(h, 5, 8);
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
		// The headquarters door, two high, framed by steel pillars, its face along X.
		if (dx == 0 && lz == 9 && h <= 1) {
			return Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.HALF, h == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
					.setValue(DoorBlock.FACING, Direction.NORTH);
		}
		if (lz == 9 && (Math.abs(dx) == 1 && h <= 2 || dx == 0 && h == 2)) return STEEL;
		// Work lamps and cobwebs in dark corners.
		if (h == 4) {
			if (lx == 1 && lz == 9 || lx == 13 && lz == 1) return WEB;
			return lantern(lx, lz, h);
		}
		// West medical isolation partition (open walkways at lz = 3..4 and 6..7).
		if (dx == -3) {
			if ((lz == 1 || lz == 8) && h <= 3) return STEEL;
			if ((lz == 2 || lz == 5 || lz == 9) && h <= 2) return BARS;
		}
		// Cots along the west wall inside the medical bay.
		for (int row : COT_LZ) if (lz == row && h == 0 && cot(lx, 1) != null) return cot(lx, 1);
		// Medical supply racks and sick bay stove.
		if (lx == 1 && (lz == 1 || lz == 8) && h <= 1) return MED_RACK;
		if (lx == 3 && lz == 8 && h == 0) return STOVE;
		// Supply crate stacks along the east wall, gear rack by the front corner.
		if (dx == 5 && lz == 1 && h == 0) return GEAR_RACK;
		if (lx == 13 && lz == 1 && h <= 1) return BARREL;
		if (lx == 13 && lz >= 2 && lz <= 8 && h <= (lz % 2 == 0 ? 2 : 1)) return BARREL;
		// Tactical reception desk inside the doorway, east of the aisle.
		if (lz == 2 && h == 0 && dx >= 2 && dx <= 4) return COUNTER;
		// 2x1 tactical map table and radio desk in the middle.
		if (lz == 5 && h == 0 && dx == -2) return MAP_P0;
		if (lz == 5 && h == 0 && dx == -1) return MAP_P1;
		if (lz == 5 && dx == 3 && h == 0) return RADIO;
		if (lz == 5 && dx == 4 && h <= 1) return BARREL;
		// Logistics stove in the back east corner.
		if (lz == 8 && dx == 4 && h == 0) return STOVE;
		return null;
	}

	private static @Nullable BlockState hammotz(int lx, int lz, int dx, int h) {
		// Work lamps along the two structural steel frames.
		if (h == 4 && (lz == 3 || lz == 7) && (dx == -3 || dx == 3)) return LANTERN;
		// Founder photo frame mounted on the north wall over the survey table.
		if (lz == 1 && dx == -3 && h == 1) return FOUNDER_FRAME;
		// Bunks along the east wall.
		for (int row : COT_LZ) if (lz == row + 1 && h == 0 && cot(lx, 12) != null) return cot(lx, 12);
		// Supply crates along the west wall.
		if (lx == 1 && lz >= 2 && lz <= 8 && h <= (lz % 2 == 0 ? 2 : 1)) return BARREL;
		// 2x1 survey map table + leader's desk west of the doorway.
		if (lz == 2 && h == 0 && dx == -4) return MAP_P0;
		if (lz == 2 && h == 0 && dx == -3) return MAP_P1;
		if (lz == 2 && h == 0 && dx == -2) return COUNTER;
		// Tailor workshop corner east of the doorway + spare caving gear rack.
		if (lz == 2 && h == 0 && dx == 3) return LOOM;
		if (lz == 2 && h == 0 && dx == 4) return BARREL;
		if (lz == 1 && h == 0 && dx == 4) return GEAR_RACK;
		// 2x1 mystery laboratory bench + kitchen soup cauldron and smoker with exhaust pipe.
		if (lz == 6 && h == 0 && dx == -4) return LAB_P0;
		if (lz == 6 && h == 0 && dx == -3) return LAB_P1;
		if (lz == 6 && h == 0 && dx == 2) return POT;
		if (lz == 6 && dx == 3) return h == 0 ? SMOKER : h <= 5 ? BARS : null;
		// Stove at the back.
		if (lz == 9 && dx == -2 && h == 0) return STOVE;
		return null;
	}

	private static @Nullable BlockState bonfire(int lx, int lz, int dx, int h) {
		// Three campfires (with a kettle chain hanging down over the central fire).
		for (int[] f : FIRES) if (dx == f[0] && lz == f[1] && h == 0) return STOVE;
		if (dx == -3 && lz == 5 && h >= 3 && h < bonfireDome(dx, lz)) return CHAIN;
		// Bunks along the east side (dx = 5..6 -> lx = 14..15) sheltered under pitched canvas tents.
		for (int row = 2; row <= 8; row += 2) if (lz == row && h == 0 && cot(lx, 14) != null) return cot(lx, 14);
		if (h <= 1 && (dx == 4 || dx == 7) && (lz == 1 || lz == 5 || lz == 9)) return TENT_POST;
		if (h == 2 && dx >= 4 && dx <= 7) {
			if (lz >= 1 && lz <= 5) return TENT_GREEN;
			if (lz >= 6 && lz <= 9) return TENT_ORANGE;
		}
		// Fish & supply crate stacks along the west cavern wall with a dirty tarp shelter.
		if (dx == -6 && lz >= 2 && lz <= 7 && h <= (lz % 2 == 0 ? 2 : 1)) return BARREL;
		if (dx == -5 && (lz == 3 || lz == 6) && h <= 2) return TENT_POST;
		if (h == 3 && dx >= -7 && dx <= -5 && lz >= 3 && lz <= 6) return TENT_DIRTY;
		// Kitchen inside the doorway (east), water butt and 2x1 hot wooden bath tub by the keeper (west).
		if (lz == 2 && h == 0 && dx == 3) return POT;
		if (lz == 2 && h == 0 && dx == 4) return SMOKER;
		if (lz == 2 && h == 0 && dx == -3) return WATER_BUTT;
		if (lz == 2 && h == 0 && dx == -4) return TUB_P0;
		if (lz == 2 && h == 0 && dx == -5) return TUB_P1;
		// Kara's play rug & crate corner (keeps dx = -3, lz = 7..8 clear for Kara and clicking).
		if (lz == 7 && h == 0 && dx == -4) return RUG;
		if (lz == 7 && h == 0 && dx == -5) return BARREL;
		return null;
	}
}
