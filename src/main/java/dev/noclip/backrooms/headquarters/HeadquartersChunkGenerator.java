package dev.noclip.backrooms.headquarters;

import com.mojang.serialization.MapCodec;
import dev.noclip.backrooms.BackroomsMod;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.blending.Blender;

/**
 * The headquarters dimension: nothing, except each built zone (Headquarters.registerZone), whose plan says every block
 * inside its radius, and a ring of barrier blocks two thick just outside it, from the bottom of the world to the top.
 */
final class HeadquartersChunkGenerator extends ChunkGenerator {
	static final MapCodec<HeadquartersChunkGenerator> CODEC = BiomeSource.CODEC.fieldOf("biome_source")
			.xmap(HeadquartersChunkGenerator::new, generator -> generator.biomeSource);
	/** Must match dimension_type/headquarters.json. */
	static final int HEIGHT = 256;
	private static final BlockState AIR = Blocks.AIR.defaultBlockState(), BARRIER = Blocks.BARRIER.defaultBlockState();

	private HeadquartersChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	/** The seed the zones' terrain noise uses (the same id the Frontrooms used, so M.E.G.'s grounds keep their shape). */
	static long seed(RandomState randomState) {
		return randomState.getOrCreateRandomFactory(BackroomsMod.id("frontrooms_terrain")).at(0, 0, 0).nextLong();
	}

	/** 0 inside a built zone, 1 in its barrier ring, 2 for nothing. */
	private static int where(Headquarters.Zone zone) {
		if (zone == null) return 2;
		double r = Math.hypot(zone.x() + 0.5, zone.z() + 0.5), edge = zone.plan().radius();
		return r < edge ? 0 : r < edge + 2 ? 1 : 2;
	}

	static BlockState blockAt(long seed, int x, int y, int z) {
		Headquarters.Zone zone = Headquarters.zone(x, z);
		return switch (where(zone)) {
			case 0 -> zone.plan().block(seed, zone.x(), y, zone.z());
			case 1 -> BARRIER;
			default -> AIR;
		};
	}

	private static int columnTop(Headquarters.Zone zone) {
		return switch (where(zone)) {
			case 0 -> Math.min(HEIGHT - 1, zone.plan().top(zone.x(), zone.z()));
			case 1 -> HEIGHT - 1;
			default -> -1;
		};
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState, StructureManager structureManager, ChunkAccess chunk) {
		long seed = seed(randomState);
		Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				int wx = minX + x, wz = minZ + z;
				Headquarters.Zone zone = Headquarters.zone(wx, wz);
				int top = columnTop(zone);
				for (int y = 0; y <= top; y++) {
					BlockState state = blockAt(seed, wx, y, wz);
					if (state.isAir()) continue;
					chunk.setBlockState(pos.set(x, y, z), state);
					// The barrier ring is invisible and stands round the world, not on it.
					if (state.is(Blocks.BARRIER)) continue;
					oceanFloor.update(x, y, z, state);
					surface.update(x, y, z, state);
				}
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	@Override
	public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {
		ChunkPos pos = chunk.getPos();
		int x0 = pos.getMinBlockX(), z0 = pos.getMinBlockZ(), x1 = pos.getMaxBlockX(), z1 = pos.getMaxBlockZ();
		Headquarters.Zone a = Headquarters.zone(x0, z0), b = Headquarters.zone(x1, z1);
		// Only chunks wholly inside one zone, and only where its plan lets trees grow.
		if (a == null || b == null || !a.org().equals(b.org()) || where(a) != 0 || where(b) != 0) return;
		Headquarters.Zone c = Headquarters.zone(x1, z0), d = Headquarters.zone(x0, z1);
		if (where(c) != 0 || where(d) != 0) return;
		if (!a.plan().decorate(a.x(), a.z(), b.x(), b.z())) return;
		super.applyBiomeDecoration(level, chunk, structureManager);
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heightAccessor, RandomState randomState) {
		long seed = seed(randomState);
		BlockState[] column = new BlockState[HEIGHT];
		for (int y = 0; y < HEIGHT; y++) column[y] = blockAt(seed, x, y, z);
		return new NoiseColumn(0, column);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		Headquarters.Zone zone = Headquarters.zone(x, z);
		if (where(zone) != 0) return 0;
		boolean water = type == Heightmap.Types.WORLD_SURFACE_WG || type == Heightmap.Types.WORLD_SURFACE || type == Heightmap.Types.MOTION_BLOCKING;
		return zone.plan().baseHeight(seed(randomState), zone.x(), zone.z(), water);
	}

	@Override
	public void applyCarvers(WorldGenRegion region, long seed, RandomState randomState, BiomeManager biomeManager, StructureManager structureManager, ChunkAccess chunk) {
	}

	@Override
	public void buildSurface(WorldGenRegion region, StructureManager structureManager, RandomState randomState, ChunkAccess chunk) {
	}

	/** Animals at first, where a zone's plan has grass for them. */
	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
		ChunkPos pos = region.getCenter();
		Headquarters.Zone zone = Headquarters.zone(pos.getMiddleBlockX(), pos.getMiddleBlockZ());
		if (where(zone) != 0 || !zone.plan().animals(zone.x(), zone.z())) return;
		Holder<Biome> biome = region.getBiome(pos.getWorldPosition().atY(region.getMaxY()));
		WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(RandomSupport.generateUniqueSeed()));
		random.setDecorationSeed(region.getSeed(), pos.getMinBlockX(), pos.getMinBlockZ());
		NaturalSpawner.spawnMobsForChunkGeneration(region, biome, pos, random);
	}

	@Override
	public void addDebugScreenInfo(List<String> result, RandomState randomState, BlockPos feetPos) {
	}

	@Override
	public int getMinY() {
		return 0;
	}

	@Override
	public int getGenDepth() {
		return HEIGHT;
	}

	@Override
	public int getSeaLevel() {
		return 0;
	}
}
