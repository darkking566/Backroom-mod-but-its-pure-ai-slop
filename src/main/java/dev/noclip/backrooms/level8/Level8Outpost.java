package dev.noclip.backrooms.level8;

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
 * M.E.G.'s Empty Nest outpost (docs/5-樓層/015-Level8-洞穴系統（結構與地標）.md #13, B12): a steel-framed hall built
 * into the rock beside the Ninth Avenue, in the avenue cave {@link Level8Avenue#outpost()}. The avenue runs east along
 * its north side (its waymarks are on the far, north wall); the hall opens onto it through a doorway in the middle of
 * its north wall. Inside: a reception counter, the map table, the radio desk, three cots for the sick, supply barrels,
 * a stove to warm up at, warm lanterns, and the door to M.E.G.'s headquarters in the middle of the back wall.
 * <p>Plan blocks are vanilla stand-ins (unit tests cannot register blocks): the iron door is the headquarters door and
 * the red bed an l8_cot ({@link Level8ChunkGenerator#placed}); stone is the band's rock.
 * <p>shortcut: the hall is one fixed box for every world (the avenue never moves); it is not cut to the cave's shape.
 */
public final class Level8Outpost {
	/** The avenue's middle through the outpost cave, and the walkway's feet height there. */
	static final int CX, CZ, FLOOR;
	/** The box {minX, maxX, minY, maxY, minZ, maxZ}: floor and roof included, walls on all sides. */
	static final int MIN_X, MAX_X, MIN_Y, MAX_Y, MIN_Z, MAX_Z;
	/** Rock under the hall, so it never hangs over an open cave floor. */
	private static final int FOUNDATION = 6;
	/** Plan stand-ins. */
	private static final BlockState ROCK = Blocks.STONE.defaultBlockState(), AIR = Blocks.AIR.defaultBlockState(),
			FLOOR_SLAB = Blocks.SMOOTH_STONE.defaultBlockState(), STEEL = Blocks.IRON_BLOCK.defaultBlockState(),
			BARREL = Blocks.BARREL.defaultBlockState(), MAP_TABLE = Blocks.CARTOGRAPHY_TABLE.defaultBlockState(),
			RADIO = Blocks.NOTE_BLOCK.defaultBlockState(),
			COUNTER = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X),
			STOVE = Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false),
			LANTERN = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true),
			WEB = Blocks.COBWEB.defaultBlockState();

	static {
		int[] cave = Level8Avenue.outpost();
		CX = cave[0] * Level8Caves.CELL + Level8Caves.CELL / 2;
		CZ = cave[2] * Level8Caves.CELL + Level8Caves.CELL / 2;
		// The walkway's feet: two under the avenue's line (Level8Caves.walkway).
		FLOOR = (int) Math.floor(cave[1] * Level8Caves.CELL + Level8Caves.CELL / 2.0 - 5) - 2;
		MIN_X = CX - 7;
		MAX_X = CX + 7;
		MIN_Y = FLOOR - 1;
		MAX_Y = FLOOR + 5;
		// Two off the line: clear of the walkway (half 1.5 wide), the wall beside it.
		MIN_Z = CZ + 2;
		MAX_Z = CZ + 12;
	}

	private Level8Outpost() {
	}

	/** Inside the box (walls included). */
	public static boolean inside(int x, int y, int z) {
		return x >= MIN_X && x <= MAX_X && y >= MIN_Y && y <= MAX_Y && z >= MIN_Z && z <= MAX_Z;
	}

	/** The outpost cave's tunnel toward the hall's side would run into its wall: there is none. */
	static boolean closes(int cx, int cy, int cz, Direction d) {
		int[] cave = Level8Avenue.outpost();
		return cx == cave[0] && cy == cave[1] && cz == cave[2] && d == Direction.SOUTH
				|| cx == cave[0] && cy == cave[1] && cz == cave[2] + 1 && d == Direction.NORTH;
	}

	/** The headquarters door's lower half (the middle of the back wall, inside). */
	public static BlockPos door() {
		return new BlockPos(CX, FLOOR, MAX_Z - 1);
	}

	/** The middle of the hall's floor, where its people look for work from. */
	public static BlockPos middle() {
		return new BlockPos(CX, FLOOR, (MIN_Z + MAX_Z) / 2);
	}

	/** Standing in the doorway, on the avenue side. */
	public static Vec3 doorway() {
		return new Vec3(CX + 0.5, FLOOR, MIN_Z - 0.5);
	}

	/** The cots' heads (west wall, feet east). */
	static final int[] COT_Z = {MIN_Z + 2, MIN_Z + 4, MIN_Z + 6};

	/** The hall's plan block here, or null outside it. */
	static @Nullable BlockState at(int x, int y, int z) {
		if (x < MIN_X || x > MAX_X || z < MIN_Z || z > MAX_Z || y > MAX_Y || y < MIN_Y - FOUNDATION) return null;
		if (y < MIN_Y) return ROCK;
		int lx = x - MIN_X, lz = z - MIN_Z, h = y - FLOOR;
		boolean wallX = x == MIN_X || x == MAX_X, wallZ = z == MIN_Z || z == MAX_Z;
		if (y == MIN_Y) return FLOOR_SLAB;
		if (y == MAX_Y) return lx % 4 == 3 ? STEEL : ROCK;
		if (wallX || wallZ) {
			// The doorway onto the avenue, three wide and three high.
			if (z == MIN_Z && Math.abs(x - CX) <= 1 && h <= 2) return AIR;
			// Steel posts at the corners and every four blocks.
			boolean post = wallZ && lx % 4 == 3 || wallX && lz % 5 == 0;
			return post ? STEEL : ROCK;
		}
		BlockState inside = furniture(x, z, h);
		return inside == null ? AIR : inside;
	}

	/** What stands at this spot inside, h above the floor. */
	private static @Nullable BlockState furniture(int x, int z, int h) {
		// The headquarters door, two high, its face along X.
		if (x == CX && z == MAX_Z - 1 && h <= 1) {
			return Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.HALF, h == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
					.setValue(DoorBlock.FACING, Direction.NORTH);
		}
		// Lanterns hanging from the roof, a cobweb in two corners nobody sweeps.
		if (h == 4) {
			if ((x - MIN_X) % 4 == 2 && (z - MIN_Z) % 4 == 2) return LANTERN;
			if (x == MIN_X + 1 && z == MAX_Z - 1 || x == MAX_X - 1 && z == MIN_Z + 1) return WEB;
			return null;
		}
		// Cots along the west wall, head west (an l8_cot facing north lies head west, foot east).
		for (int cz : COT_Z) {
			if (z == cz && h == 0 && (x == MIN_X + 1 || x == MIN_X + 2)) {
				return Blocks.BED.red().defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH)
						.setValue(BedBlock.PART, x == MIN_X + 1 ? BedPart.HEAD : BedPart.FOOT);
			}
		}
		// Supply barrels along the east wall, every other stack three high.
		if (x == MAX_X - 1 && z >= MIN_Z + 2 && z <= MAX_Z - 2 && h <= ((z - MIN_Z) % 2 == 0 ? 2 : 1)) return BARREL;
		// The reception counter inside the doorway, east of the way in.
		if (z == MIN_Z + 2 && h == 0 && x >= CX + 2 && x <= CX + 4) return COUNTER;
		// The map table and the radio desk (a barrel with the set on it) in the middle.
		if (z == MIN_Z + 5 && h == 0 && (x == CX - 2 || x == CX - 1)) return MAP_TABLE;
		if (z == MIN_Z + 5 && x == CX + 3) return h == 0 ? BARREL : h == 1 ? RADIO : null;
		// The stove in the back corner, away from the cots' heads.
		if (z == MAX_Z - 2 && x == MAX_X - 3 && h == 0) return STOVE;
		return null;
	}
}
