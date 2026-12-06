package dev.noclip.backrooms.level7;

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
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/**
 * Level 7 B02 skeleton: the 192-high sea, the start shelf with its near-vertical drop, the undulating deep floor,
 * and the entrance house on its concrete ceiling fragment. Vanilla placeholder blocks; B04 brings the l7_ textures.
 */
final class Level7ChunkGenerator extends ChunkGenerator {
	static final MapCodec<Level7ChunkGenerator> CODEC = BiomeSource.CODEC.fieldOf("biome_source")
			.xmap(Level7ChunkGenerator::new, generator -> generator.biomeSource);

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final BlockState WATER = Blocks.WATER.defaultBlockState();
	private static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
	private static final BlockState ROCK = Blocks.DEEPSLATE.defaultBlockState();
	private static final BlockState SHELF_ROCK = Blocks.TUFF.defaultBlockState();
	private static final BlockState TAR_ROCK = Blocks.BLACKSTONE.defaultBlockState();
	private static final BlockState SLAB = Blocks.CONCRETE.lightGray().defaultBlockState();
	private static final BlockState CARPET_FLOOR = Blocks.CONCRETE.yellow().defaultBlockState();
	private static final BlockState WALL = Blocks.POLISHED_ANDESITE.defaultBlockState();
	private static final BlockState ROOF = Blocks.SMOOTH_STONE.defaultBlockState();
	private static final BlockState LAMP = Blocks.SEA_LANTERN.defaultBlockState();
	private static final BlockState POST = Blocks.DARK_OAK_LOG.defaultBlockState();
	private static final BlockState LADDER = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH);

	Level7ChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	static long planSeed(RandomState randomState) {
		return randomState.getOrCreateRandomFactory(Level7.id("level_7_plan")).at(0, 0, 0).nextLong();
	}

	static BlockState blockAt(long seed, int x, int y, int z) {
		if (y <= Level7Layout.MIN_Y) return BEDROCK;
		int lx = Level7Layout.localCoord(x);
		int lz = Level7Layout.localCoord(z);
		boolean start = Level7Layout.isStartRegion(x, z);
		int seabed = Level7Layout.seabedY(seed, x, z);

		if (start && lx == Level7Layout.DOOR_X) {
			// Placeholder ladder (B07: rope ladder) from the shelf up through the porch hole, on a post under the slab.
			if (lz == Level7Layout.LADDER_Z && y > seabed && y <= Level7Layout.SLAB_Y) {
				return LADDER.setValue(BlockStateProperties.WATERLOGGED, y <= Level7Layout.SEA_TOP);
			}
			if (lz == Level7Layout.POST_Z && y > seabed && y < Level7Layout.SLAB_Y) return POST;
		}
		if (y > seabed) {
			if (y <= Level7Layout.SEA_TOP) return WATER;
			return start ? aboveSea(seed, x, y, z, lx, lz) : AIR;
		}
		if (y == seabed) return start && seabed > Level7Layout.DAYLIGHT_MIN_Y ? SHELF_ROCK : TAR_ROCK;
		return ROCK;
	}

	private static BlockState aboveSea(long seed, int x, int y, int z, int lx, int lz) {
		boolean inHouse = lx >= Level7Layout.HOUSE_MIN && lx <= Level7Layout.HOUSE_MAX
				&& lz >= Level7Layout.HOUSE_MIN && lz <= Level7Layout.HOUSE_MAX;
		if (y == Level7Layout.SLAB_Y) {
			if (Level7Layout.inPorchHole(lx, lz)) return AIR;
			if (inHouse) return CARPET_FLOOR;
			return Level7Layout.inCeilingSlab(seed, x, z) ? SLAB : AIR;
		}
		if (!inHouse || y > Level7Layout.HOUSE_ROOF_Y) return AIR;
		if (y == Level7Layout.HOUSE_ROOF_Y) {
			return lx == Level7Layout.HOUSE_CENTER && lz == Level7Layout.HOUSE_CENTER ? LAMP : ROOF;
		}
		boolean wall = lx == Level7Layout.HOUSE_MIN || lx == Level7Layout.HOUSE_MAX
				|| lz == Level7Layout.HOUSE_MIN || lz == Level7Layout.HOUSE_MAX;
		if (!wall) return AIR;
		boolean doorway = lx == Level7Layout.DOOR_X && lz == Level7Layout.DOOR_Z && y <= Level7Layout.SLAB_Y + 2;
		return doorway ? AIR : WALL;
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState,
			StructureManager structureManager, ChunkAccess chunk) {
		long seed = planSeed(randomState);
		Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int minX = chunk.getPos().getMinBlockX();
		int minZ = chunk.getPos().getMinBlockZ();
		boolean start = Level7Layout.isStartRegion(minX, minZ);
		// Nothing but air above the sea outside the start region, so only the start region pays for the full column.
		int top = start ? Level7Layout.HOUSE_ROOF_Y : Level7Layout.SEA_TOP;
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				for (int y = Level7Layout.MIN_Y; y <= top; y++) {
					BlockState state = blockAt(seed, minX + x, y, minZ + z);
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
		BlockState[] states = new BlockState[Level7Layout.HEIGHT];
		for (int i = 0; i < Level7Layout.HEIGHT; i++) {
			states[i] = blockAt(seed, x, Level7Layout.MIN_Y + i, z);
		}
		return new NoiseColumn(Level7Layout.MIN_Y, states);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		if (type == Heightmap.Types.OCEAN_FLOOR_WG || type == Heightmap.Types.OCEAN_FLOOR) {
			return Level7Layout.seabedY(planSeed(randomState), x, z) + 1;
		}
		return Level7Layout.SURFACE_Y;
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
		return Level7Layout.MIN_Y;
	}

	@Override
	public int getGenDepth() {
		return Level7Layout.HEIGHT;
	}

	@Override
	public int getSeaLevel() {
		return Level7Layout.SURFACE_Y;
	}
}
