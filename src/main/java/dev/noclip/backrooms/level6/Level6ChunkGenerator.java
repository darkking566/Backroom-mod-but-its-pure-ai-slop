package dev.noclip.backrooms.level6;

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
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/**
 * Generates Level 6 ("Lights Out") three-tier vertical height skeleton:
 * <ul>
 *   <li>Lower tier ({@code y=6..34}): Abyssal Mold Caverns &amp; catwalk elevation ({@code y=22}).</li>
 *   <li>Middle tier ({@code y=36..64}): Entry buffer room ({@code y=42}) with return exits to Level 4 &amp; Level 5
 *       and vertical shafts connecting Upper &amp; Lower tiers.</li>
 *   <li>Upper tier ({@code y=68..116}): Undulating Frigid Dim Tundra open to the overcast dark sky.</li>
 * </ul>
 * Batch B01 uses vanilla structural placeholders; custom 128px labPBR blocks and furnished rooms arrive in B03..B12.
 */
final class Level6ChunkGenerator extends ChunkGenerator {
	static final MapCodec<Level6ChunkGenerator> CODEC = BiomeSource.CODEC.fieldOf("biome_source")
			.xmap(Level6ChunkGenerator::new, generator -> generator.biomeSource);

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
	private static final BlockState ROCK = Blocks.DEEPSLATE.defaultBlockState();
	private static final BlockState TUNDRA_TOP = Blocks.TUFF.defaultBlockState();
	private static final BlockState TUNDRA_SUB = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
	private static final BlockState MID_WALL = Blocks.POLISHED_ANDESITE.defaultBlockState();
	private static final BlockState MID_FLOOR = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
	private static final BlockState CATWALK = Blocks.IRON_BLOCK.defaultBlockState();
	private static final BlockState RETURN_L4_MARKER = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
	private static final BlockState LADDER_SOUTH = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
	private static final BlockState LADDER_EAST = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST);
	private static final BlockState LADDER_WEST = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST);

	Level6ChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	static long planSeed(RandomState randomState) {
		return randomState.getOrCreateRandomFactory(Level6.id("level_6_plan")).at(0, 0, 0).nextLong();
	}

	static BlockState blockAt(long seed, int x, int y, int z) {
		if (y <= Level6Layout.MIN_Y) return BEDROCK;

		// M01 Super Megastructure: The Anechoic Monolith Chasm (104x104 octagonal 5-tier replacement)
		BlockState abyss = Level6MonolithAbyss.blockAt(seed, x, y, z);
		if (abyss != null) return abyss;

		int lx = Level6Layout.localCoord(x);
		int lz = Level6Layout.localCoord(z);
		int surfaceY = Level6Layout.tundraSurfaceY(seed, x, z);

		// Upward skeleton shaft (Middle floor -> Upper tundra surface)
		if (lx == Level6Layout.UP_SHAFT_X && lz == Level6Layout.UP_SHAFT_Z
				&& y > Level6Layout.MID_FLOOR_Y && y <= surfaceY + 2) {
			return y <= surfaceY ? LADDER_EAST : AIR;
		}
		// Keep a 1-block landing step beside the upward shaft exit on the tundra
		if (lx == Level6Layout.UP_SHAFT_X + 1 && lz == Level6Layout.UP_SHAFT_Z
				&& y > surfaceY && y <= surfaceY + 2) {
			return AIR;
		}

		// Downward skeleton shaft (Lower catwalk -> Middle floor)
		if (lx == Level6Layout.DOWN_SHAFT_X && lz == Level6Layout.DOWN_SHAFT_Z
				&& y > Level6Layout.LOWER_CATWALK_Y && y <= Level6Layout.MID_FLOOR_Y) {
			return LADDER_WEST;
		}

		// B05 Eerie Stairwell Up (rises vertically from Middle y=42 out onto Upper tundra y=80)
		if (Level6MidB05Builder.ownsColumn(lx, y, lz)) {
			return Level6MidB05Builder.blockAt(seed, x, y, z);
		}
		// B06 Narrative spaces (#07..#09) & branch connectors
		if (Level6MidB06Builder.ownsColumn(lx, y, lz)) {
			return Level6MidB06Builder.blockAt(seed, x, y, z);
		}
		// B07 Centerpiece rooms (#10 Quietest Room & #11 Frozen Blast Door Hall)
		if (Level6MidB07Builder.ownsColumn(lx, y, lz)) {
			return Level6MidB07Builder.blockAt(seed, x, y, z);
		}

		// B08 Fragile tundra sinkhole shafts dropping straight into Middle-tier corridors
		BlockState sink = Level6UpperTundraBuilder.sinkholeAt(seed, x, y, z);
		if (sink != null) return sink;

		// Upper tier: B08 Frigid Dim Tundra (open sky above surfaceY, boulders, crystals, shrubs, snow)
		if (y >= Level6Layout.UPPER_MIN_Y) {
			return Level6UpperTundraBuilder.blockAt(seed, x, y, z);
		}

		// Middle tier: B04 non-grid jogged Tar Pipe Corridors & 3 richly furnished rooms (#01..#03)
		if (y >= Level6Layout.MID_MIN_Y) {
			return Level6MidTarBuilder.blockAt(seed, x, y, z);
		}

		// Lower tier: B12 Dual Exits (#17 Cave Rift -> L8 & #18 Bright Ocean Exit -> L7) take priority at rift ends
		if (Level6LowerExitsBuilder.owns(lx, y, lz)) {
			return Level6LowerExitsBuilder.blockAt(seed, x, y, z);
		}
		// Lower tier: B11 Abyssal Mold Caverns & Rickety Metal Catwalk (y = 6..34, catwalk at y = 22)
		if (Level6LowerCatwalkBuilder.owns(lx, y, lz)) {
			return Level6LowerCatwalkBuilder.blockAt(seed, x, y, z);
		}
		return ROCK;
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
		for (int x = 0; x < 16; x++) {
			int wx = minX + x;
			for (int z = 0; z < 16; z++) {
				int wz = minZ + z;
				for (int y = Level6Layout.MIN_Y; y <= Level6Layout.MAX_Y; y++) {
					BlockState state = blockAt(seed, wx, y, wz);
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
		BlockState[] states = new BlockState[Level6Layout.HEIGHT];
		for (int i = 0; i < Level6Layout.HEIGHT; i++) {
			states[i] = blockAt(seed, x, Level6Layout.MIN_Y + i, z);
		}
		return new NoiseColumn(Level6Layout.MIN_Y, states);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		return Level6Layout.tundraSurfaceY(planSeed(randomState), x, z) + 1;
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
		return Level6Layout.MIN_Y;
	}

	@Override
	public int getGenDepth() {
		return Level6Layout.HEIGHT;
	}

	@Override
	public int getSeaLevel() {
		return 0;
	}
}
