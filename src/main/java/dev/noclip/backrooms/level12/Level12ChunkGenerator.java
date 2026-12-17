package dev.noclip.backrooms.level12;

import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/**
 * Level 12's room and the white around it (docs/5-樓層/019-Level12-矩陣.md 二.1): the same white floor everywhere at
 * {@link #FLOOR}; around the origin a 7×7, 4-high white room, desk and chair in the middle, the door in the south wall,
 * and the north-east corner missing, so its two walls run out into the white; out there the door and the furniture of
 * {@link Level12Plan}. The structure speaks vanilla stand-ins (unit tests cannot register blocks), swapped for l12_
 * blocks on the way into the world by {@link #placed}.
 */
final class Level12ChunkGenerator extends ChunkGenerator {
	static final MapCodec<Level12ChunkGenerator> CODEC = BiomeSource.CODEC.fieldOf("biome_source")
			.xmap(Level12ChunkGenerator::new, generator -> generator.biomeSource);

	static final int MIN_Y = 0, HEIGHT = 96, FLOOR = 32;
	/** The room's inside runs -HALF..HALF; the walls stand at ±(HALF + 1); inside it is ROOM_H high. */
	static final int HALF = 3, WALL = HALF + 1, ROOM_H = 4, CEILING = FLOOR + ROOM_H + 1;
	/** The north-east corner (x > 0, z < 0) has no walls this close to it: {@code GAP} blocks along each wall. */
	static final int GAP = 3;

	static final BlockState AIR = Blocks.AIR.defaultBlockState();
	/** The room's walls and ceiling. */
	static final BlockState WHITE = Blocks.CONCRETE.white().defaultBlockState();
	/** The room's floor. */
	static final BlockState FLOOR_PAINT = Blocks.QUARTZ_BLOCK.defaultBlockState();
	/** The white beyond the corner, and under everything. */
	static final BlockState GROUND = Blocks.SNOW_BLOCK.defaultBlockState();
	static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
	/** The hole under the desk (原文: under the table, out of reach). */
	static final BlockState HOLE = Blocks.CONCRETE.black().defaultBlockState();
	static final BlockState DOOR = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);

	/** Desk at (0, 1) over the hole; chair at (0, 0) facing the door across it; door in the south wall at x = 0. */
	static final int DESK_X = 0, DESK_Z = 1, CHAIR_X = 0, CHAIR_Z = 0, DOOR_X = 0, DOOR_Z = WALL;

	Level12ChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	static final BlockState LIGHT = Blocks.LIGHT.defaultBlockState();

	static boolean inRoom(int x, int z) {
		return Math.abs(x) <= WALL && Math.abs(z) <= WALL;
	}

	/** True where a wall would stand but the north-east corner opens out into the white. */
	static boolean openCorner(int x, int z) {
		return x >= WALL - GAP + 1 && z <= -(WALL - GAP + 1);
	}

	static long planSeed(RandomState randomState) {
		return randomState.getOrCreateRandomFactory(dev.noclip.backrooms.BackroomsMod.id("level_12_plan")).at(0, 0, 0).nextLong();
	}

	/** The structure (stand-ins); furniture is {@link Level12Plan#piece}. */
	static BlockState blockAt(long seed, int x, int y, int z) {
		if (y <= MIN_Y) return BEDROCK;
		if (y < FLOOR) return GROUND;
		if (y == FLOOR) return x == DESK_X && z == DESK_Z ? HOLE : inRoom(x, z) && !openCorner(x, z) ? FLOOR_PAINT : GROUND;
		if (!inRoom(x, z)) {
			Level12Plan.Door door = Level12Plan.door(seed);
			if (x == door.x() && z == door.z() && y <= FLOOR + 2) {
				return DOOR.setValue(DoorBlock.FACING, door.facing()).setValue(DoorBlock.HALF, y == FLOOR + 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
			}
			return AIR;
		}
		if (y > CEILING) return AIR;
		boolean wall = Math.abs(x) == WALL || Math.abs(z) == WALL;
		if (y == CEILING) return openCorner(x, z) && wall ? AIR : WHITE;
		if (wall) {
			if (openCorner(x, z)) return AIR;
			if (x == DOOR_X && z == DOOR_Z && y <= FLOOR + 2) {
				return DOOR.setValue(DoorBlock.HALF, y == FLOOR + 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
			}
			return WHITE;
		}
		// unseen lamps under the ceiling: shaders light the room by block light only (B06)
		return y == CEILING - 1 && Math.abs(x) == 2 && Math.abs(z) == 2 ? LIGHT : AIR;
	}

	/** The structure in its own blocks. */
	static BlockState placed(BlockState plan) {
		if (plan == WHITE) return Level12Blocks.WALL.defaultBlockState();
		if (plan == FLOOR_PAINT) return Level12Blocks.FLOOR.defaultBlockState();
		if (plan == GROUND) return Level12Blocks.GROUND.defaultBlockState();
		if (plan == HOLE) return Level12Blocks.HOLE.defaultBlockState();
		if (plan.is(Blocks.IRON_DOOR)) return Level12Blocks.DOOR.withPropertiesOf(plan);
		return plan;
	}

	static BlockState furniture(Level12Plan.Piece piece) {
		return Level12Blocks.FURNITURE.get(piece.kind()).defaultBlockState().setValue(Level12FurnitureBlock.FACING, piece.facing())
				.setValue(Level12FurnitureBlock.POSE, piece.pose()).setValue(Level12FurnitureBlock.WORN, piece.worn());
	}

	/** What the world holds at a block, in Level 12's own blocks. */
	static BlockState stateAt(long seed, int x, int y, int z) {
		if (y == FLOOR + 1) {
			Level12Plan.Piece piece = Level12Plan.piece(seed, x, z);
			if (piece != null) return furniture(piece);
		}
		return placed(blockAt(seed, x, y, z));
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState,
			StructureManager structureManager, ChunkAccess chunk) {
		Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		long seed = planSeed(randomState);
		int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				int top = inRoom(minX + x, minZ + z) ? CEILING : FLOOR + 2;
				for (int y = MIN_Y; y <= top; y++) {
					BlockState state = stateAt(seed, minX + x, y, minZ + z);
					if (state.isAir()) continue;
					chunk.setBlockState(pos.set(x, y, z), state);
					oceanFloor.update(x, y, z, state);
					surface.update(x, y, z, state);
				}
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heightAccessor, RandomState randomState) {
		long seed = planSeed(randomState);
		BlockState[] states = new BlockState[HEIGHT];
		for (int i = 0; i < HEIGHT; i++) states[i] = stateAt(seed, x, MIN_Y + i, z);
		return new NoiseColumn(MIN_Y, states);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		long seed = planSeed(randomState);
		for (int y = CEILING; y > MIN_Y; y--) {
			if (!blockAt(seed, x, y, z).isAir()) return y + 1;
		}
		return MIN_Y + 1;
	}

	@Override
	public void applyCarvers(WorldGenRegion region, long seed, RandomState randomState, BiomeManager biomeManager,
			StructureManager structureManager, ChunkAccess chunk) {
	}

	@Override
	public void buildSurface(WorldGenRegion region, StructureManager structureManager, RandomState randomState, ChunkAccess chunk) {
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
	}

	@Override
	public void addDebugScreenInfo(List<String> result, RandomState randomState, BlockPos feetPos) {
	}

	@Override
	public int getMinY() {
		return MIN_Y;
	}

	@Override
	public int getGenDepth() {
		return HEIGHT;
	}

	@Override
	public int getSeaLevel() {
		return MIN_Y;
	}
}
