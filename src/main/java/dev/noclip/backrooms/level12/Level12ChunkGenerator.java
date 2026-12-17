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
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/**
 * Level 12's room and the white around it (docs/5-樓層/019-Level12-矩陣.md 二.1): the same white floor everywhere at
 * {@link #FLOOR}; around the origin a 7×7, 4-high white room, desk and chair in the middle, the door in the south wall,
 * and the north-east corner missing, so its two walls run out into the white. Pure, no seed: the room is always the same.
 * B02 speaks vanilla stand-ins; B03 swaps them for l12_ blocks.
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
	static final BlockState WHITE = Blocks.CONCRETE.white().defaultBlockState();
	static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
	/** The hole under the desk (原文: under the table, out of reach). */
	static final BlockState HOLE = Blocks.CONCRETE.black().defaultBlockState();
	static final BlockState DESK = Blocks.BIRCH_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, SlabType.TOP);
	/** The chair sits at the desk's north side, facing the door across it (south). */
	static final BlockState CHAIR = Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH).setValue(StairBlock.HALF, Half.BOTTOM);
	static final BlockState DOOR = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);

	/** Desk: two blocks at z = 1 (x = -1, 0); chair at (0, 0); door in the south wall at x = 0. */
	static final int DESK_Z = 1, CHAIR_X = 0, CHAIR_Z = 0, DOOR_X = 0, DOOR_Z = WALL;

	Level12ChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	static boolean inRoom(int x, int z) {
		return Math.abs(x) <= WALL && Math.abs(z) <= WALL;
	}

	/** True where a wall would stand but the north-east corner opens out into the white. */
	static boolean openCorner(int x, int z) {
		return x >= WALL - GAP + 1 && z <= -(WALL - GAP + 1);
	}

	static BlockState blockAt(int x, int y, int z) {
		if (y <= MIN_Y) return BEDROCK;
		if (y < FLOOR) return WHITE;
		if (y == FLOOR) return x == -1 && z == DESK_Z ? HOLE : WHITE;
		if (!inRoom(x, z) || y > CEILING) return AIR;
		boolean wall = Math.abs(x) == WALL || Math.abs(z) == WALL;
		if (y == CEILING) return openCorner(x, z) && wall ? AIR : WHITE;
		if (wall) {
			if (openCorner(x, z)) return AIR;
			if (x == DOOR_X && z == DOOR_Z && y <= FLOOR + 2) {
				return DOOR.setValue(DoorBlock.HALF, y == FLOOR + 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
			}
			return WHITE;
		}
		if (y == FLOOR + 1) {
			if (z == DESK_Z && (x == -1 || x == 0)) return DESK;
			if (x == CHAIR_X && z == CHAIR_Z) return CHAIR;
		}
		return AIR;
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState,
			StructureManager structureManager, ChunkAccess chunk) {
		Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				int top = inRoom(minX + x, minZ + z) ? CEILING : FLOOR;
				for (int y = MIN_Y; y <= top; y++) {
					BlockState state = blockAt(minX + x, y, minZ + z);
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
		BlockState[] states = new BlockState[HEIGHT];
		for (int i = 0; i < HEIGHT; i++) states[i] = blockAt(x, MIN_Y + i, z);
		return new NoiseColumn(MIN_Y, states);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		for (int y = CEILING; y > MIN_Y; y--) {
			if (!blockAt(x, y, z).isAir()) return y + 1;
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
