package dev.noclip.backrooms.level11;

import com.mojang.serialization.MapCodec;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/**
 * Level 11's chunks: the ground and streets ({@link Level11Streets}), then every building over them
 * ({@link Level11Buildings}), then the fixed sites. All of it is written straight into the chunk's sections; the
 * heightmaps are primed once at the end.
 */
final class Level11ChunkGenerator extends ChunkGenerator {
	static final MapCodec<Level11ChunkGenerator> CODEC = BiomeSource.CODEC.fieldOf("biome_source")
			.xmap(Level11ChunkGenerator::new, generator -> generator.biomeSource);
	Level11ChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	static long planSeed(RandomState randomState) {
		return randomState.getOrCreateRandomFactory(Level11.id("level_11_plan")).at(0, 0, 0).nextLong();
	}

	/** Writes into a chunk's sections. */
	static final class ChunkSink implements L11.Sink {
		private final ChunkAccess chunk;
		private final int minX, minZ;

		ChunkSink(ChunkAccess chunk) {
			this.chunk = chunk;
			this.minX = chunk.getPos().getMinBlockX();
			this.minZ = chunk.getPos().getMinBlockZ();
		}

		@Override
		public void set(int x, int y, int z, int code) {
			if (code == L11.AIR || x < minX || x > minX + 15 || z < minZ || z > minZ + 15 || y < Level11Layout.MIN_Y || y > Level11Layout.MAX_Y) return;
			LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
			section.setBlockState(x & 15, y & 15, z & 15, Level11Blocks.state(code), false);
		}

		@Override
		public void clear(int x, int y, int z) {
			if (x < minX || x > minX + 15 || z < minZ || z > minZ + 15 || y < Level11Layout.MIN_Y || y > Level11Layout.MAX_Y) return;
			LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
			if (section.hasOnlyAir()) return;
			section.setBlockState(x & 15, y & 15, z & 15, Blocks.AIR.defaultBlockState(), false);
		}

		@Override
		public int minX() {
			return minX;
		}

		@Override
		public int minZ() {
			return minZ;
		}

		@Override
		public int maxX() {
			return minX + 15;
		}

		@Override
		public int maxZ() {
			return minZ + 15;
		}
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState, StructureManager structureManager,
			ChunkAccess chunk) {
		Level11Plan.fill(planSeed(randomState), new ChunkSink(chunk));
		Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
		return CompletableFuture.completedFuture(chunk);
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heightAccessor, RandomState randomState) {
		Level11Plan.ColumnSink c = Level11Plan.column(planSeed(randomState), x, z);
		BlockState[] states = new BlockState[Level11Layout.HEIGHT];
		for (int i = 0; i < Level11Layout.HEIGHT; i++) states[i] = c.codes[i] == L11.AIR ? Blocks.AIR.defaultBlockState() : Level11Blocks.state(c.codes[i]);
		return new NoiseColumn(Level11Layout.MIN_Y, states);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		Level11Plan.ColumnSink c = Level11Plan.column(planSeed(randomState), x, z);
		for (int i = Level11Layout.HEIGHT - 1; i > 0; i--) {
			if (c.codes[i] != L11.AIR) return Level11Layout.MIN_Y + i + 1;
		}
		return Level11Layout.MIN_Y + 1;
	}

	@Override
	public void applyCarvers(WorldGenRegion region, long seed, RandomState randomState, BiomeManager biomeManager, StructureManager structureManager,
			ChunkAccess chunk) {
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
		return Level11Layout.MIN_Y;
	}

	@Override
	public int getGenDepth() {
		return Level11Layout.HEIGHT;
	}

	@Override
	public int getSeaLevel() {
		return Level11Streets.CANAL_WATER;
	}
}
