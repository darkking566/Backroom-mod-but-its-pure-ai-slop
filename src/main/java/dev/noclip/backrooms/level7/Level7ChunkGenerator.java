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
 * and the entrance house on its concrete ceiling fragment, in the B04 l7_ materials (ladder, post and lamp stay
 * placeholders until B07/B08).
 */
final class Level7ChunkGenerator extends ChunkGenerator {
	static final MapCodec<Level7ChunkGenerator> CODEC = BiomeSource.CODEC.fieldOf("biome_source")
			.xmap(Level7ChunkGenerator::new, generator -> generator.biomeSource);

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final BlockState WATER = Blocks.WATER.defaultBlockState();
	private static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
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

	/**
	 * The l7_ materials the generator places. Unit tests cannot register blocks (the registries are frozen there), so
	 * they pass distinct vanilla stand-ins; the game uses {@link #live()}, loaded only on first use.
	 */
	record Palette(BlockState basalt, BlockState tideRock, BlockState tarRock, BlockState carpetScrap, BlockState slab,
			BlockState carpet, BlockState puddle, BlockState wall, BlockState roof, BlockState beam, BlockState shaft) {
		static Palette live() {
			return Live.PALETTE;
		}

		private static final class Live {
			static final Palette PALETTE = new Palette(Level7Blocks.ISLAND_BASALT.defaultBlockState(),
					Level7Blocks.WET_TIDE_ROCK.defaultBlockState(), Level7Blocks.ABYSS_TAR_ROCK.defaultBlockState(),
					Level7Blocks.SEAFLOOR_CARPET_SCRAP.defaultBlockState(), Level7Blocks.CONCRETE_CEILING_SLAB.defaultBlockState(),
					Level7Blocks.WET_CARPET.defaultBlockState(), Level7Blocks.WET_CARPET_PUDDLE.defaultBlockState(),
					Level7Blocks.DAMP_CONCRETE_WALL.defaultBlockState(), Level7Blocks.DAMP_CEILING.defaultBlockState(),
					Level7Blocks.CEILING_BEAM.defaultBlockState(), Level7Blocks.LIGHT_SHAFT.defaultBlockState());
		}
	}

	static BlockState blockAt(long seed, int x, int y, int z) {
		return blockAt(Palette.live(), seed, x, y, z);
	}

	static BlockState blockAt(Palette m, long seed, int x, int y, int z) {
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
			if (y <= Level7Layout.SEA_TOP) return lightShaft(seed, x, y, z, start, lx, lz) ? m.shaft() : WATER;
			return start ? aboveSea(m, seed, x, y, z, lx, lz) : AIR;
		}
		// The start seamount is scorched basalt with a wet tide-rock skin on the shelf; the deep floor is tar rock,
		// with rotten carpet scraps in patches below the twilight band (Wikidot: the seabed may be carpeted).
		if (start && seabed > Level7Layout.DAYLIGHT_MIN_Y) return y == seabed ? m.tideRock() : m.basalt();
		if (y == seabed && y < Level7Layout.TWILIGHT_MIN_Y && carpetScrap(seed, x, z)) return m.carpetScrap();
		return y > seabed - 4 || !start ? m.tarRock() : m.basalt();
	}

	/**
	 * B05 light shafts where the sea is open to the sky: under the porch hole, in a broken ring around the slab's rim
	 * and, rarely, as a lone column in the open sea (the ship's dome adds its own in B22).
	 */
	static boolean lightShaft(long seed, int x, int y, int z, boolean start, int lx, int lz) {
		int depth = Level7Layout.SEA_TOP - y;
		if (start) {
			if (Level7Layout.inPorchHole(lx, lz)) return depth < 12;
			if (depth >= 8 || Level7Layout.inCeilingSlab(seed, x, z)) return false;
			boolean rim = Level7Layout.inCeilingSlab(seed, x + 1, z) || Level7Layout.inCeilingSlab(seed, x - 1, z)
					|| Level7Layout.inCeilingSlab(seed, x, z + 1) || Level7Layout.inCeilingSlab(seed, x, z - 1);
			return rim && Math.floorMod(columnHash(seed, x, z), 3) == 0;
		}
		return depth < 20 && Math.floorMod(columnHash(seed, x, z), 700) == 0;
	}

	static long columnHash(long seed, int x, int z) {
		long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
		h ^= h >>> 31;
		h *= 0xBF58476D1CE4E5B9L;
		return h ^ (h >>> 29);
	}

	/** Small patches (a few blocks across), about one column in eight. */
	static boolean carpetScrap(long seed, int x, int z) {
		double p = ((seed >>> 32) & 0xFFFFL) / 65535.0 * Math.PI * 2.0;
		return Math.sin(x * 0.37 + p) + Math.cos(z * 0.41 - p) + Math.sin((x - z) * 0.23) > 1.75;
	}

	private static BlockState aboveSea(Palette m, long seed, int x, int y, int z, int lx, int lz) {
		boolean inHouse = lx >= Level7Layout.HOUSE_MIN && lx <= Level7Layout.HOUSE_MAX
				&& lz >= Level7Layout.HOUSE_MIN && lz <= Level7Layout.HOUSE_MAX;
		if (y == Level7Layout.SLAB_Y) {
			if (Level7Layout.inPorchHole(lx, lz)) return AIR;
			if (inHouse) return puddle(lx, lz) ? m.puddle() : m.carpet();
			return Level7Layout.inCeilingSlab(seed, x, z) ? m.slab() : AIR;
		}
		if (!inHouse || y > Level7Layout.HOUSE_ROOF_Y) return AIR;
		if (y == Level7Layout.HOUSE_ROOF_Y) {
			if (lx == Level7Layout.HOUSE_CENTER && lz == Level7Layout.HOUSE_CENTER) return LAMP;
			return lz == Level7Layout.HOUSE_CENTER ? m.beam() : m.roof();
		}
		boolean wall = lx == Level7Layout.HOUSE_MIN || lx == Level7Layout.HOUSE_MAX
				|| lz == Level7Layout.HOUSE_MIN || lz == Level7Layout.HOUSE_MAX;
		if (!wall) return AIR;
		boolean doorway = lx == Level7Layout.DOOR_X && lz == Level7Layout.DOOR_Z && y <= Level7Layout.SLAB_Y + 2;
		return doorway ? AIR : m.wall();
	}

	/** Wikidot: the carpet holds shallow water; the deeper puddles sit by the door and in one back corner. */
	private static boolean puddle(int lx, int lz) {
		int dx = lx - Level7Layout.DOOR_X;
		int dz = lz - (Level7Layout.DOOR_Z - 1);
		return dx * dx + dz * dz <= 2 || (lx >= Level7Layout.HOUSE_MIN + 1 && lx <= Level7Layout.HOUSE_MIN + 2
				&& lz >= Level7Layout.HOUSE_MIN + 1 && lz <= Level7Layout.HOUSE_MIN + 2);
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
