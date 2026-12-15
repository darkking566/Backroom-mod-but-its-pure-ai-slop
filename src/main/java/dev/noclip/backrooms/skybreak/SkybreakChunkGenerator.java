package dev.noclip.backrooms.skybreak;

import com.mojang.serialization.MapCodec;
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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/**
 * Generates the Skybreak flat meadow plain, its glowing golden sunlit grass patch, and the receding line of five
 * steel power transmission pylons on the right horizon.
 */
final class SkybreakChunkGenerator extends ChunkGenerator {
	static final MapCodec<SkybreakChunkGenerator> CODEC = BiomeSource.CODEC.fieldOf("biome_source")
			.xmap(SkybreakChunkGenerator::new, generator -> generator.biomeSource);

	private static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
	private static final BlockState DIRT = Blocks.DIRT.defaultBlockState();
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	record Palette(BlockState shadowTurf, BlockState edgeTurf, BlockState sunlitTurf,
			BlockState shadowGrass, BlockState shadowTallGrass, BlockState edgeGrass, BlockState sunlitGrass,
			BlockState pylonLattice, BlockState pylonCrossarm) {
		static Palette live() {
			return Live.PALETTE;
		}

		private static final class Live {
			static final Palette PALETTE = new Palette(
					SkybreakBlocks.SHADOW_TURF.defaultBlockState(),
					SkybreakBlocks.EDGE_TURF.defaultBlockState(),
					SkybreakBlocks.SUNLIT_TURF.defaultBlockState(),
					SkybreakBlocks.SHADOW_GRASS.defaultBlockState(),
					SkybreakBlocks.SHADOW_TALL_GRASS.defaultBlockState(),
					SkybreakBlocks.EDGE_GRASS.defaultBlockState(),
					SkybreakBlocks.SUNLIT_GRASS.defaultBlockState(),
					SkybreakBlocks.PYLON_LATTICE.defaultBlockState(),
					SkybreakBlocks.PYLON_CROSSARM.defaultBlockState());
		}
	}

	SkybreakChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState,
			StructureManager structureManager, ChunkAccess chunk) {
		fillChunk(chunk, Palette.live());
		return CompletableFuture.completedFuture(chunk);
	}

	static void fillChunk(ChunkAccess chunk, Palette p) {
		int minX = chunk.getPos().getMinBlockX();
		int minZ = chunk.getPos().getMinBlockZ();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

		for (int lx = 0; lx < 16; lx++) {
			int wx = minX + lx;
			for (int lz = 0; lz < 16; lz++) {
				int wz = minZ + lz;
				int gy = SkybreakLayout.groundY(wx, wz);
				chunk.setBlockState(pos.set(wx, 0, wz), BEDROCK, 0);
				for (int y = 1; y < gy; y++) {
					chunk.setBlockState(pos.set(wx, y, wz), DIRT, 0);
				}

				SkybreakLayout.TurfZone zone = SkybreakLayout.turfZone(wx, wz);
				BlockState turf = switch (zone) {
					case SUNLIT -> p.sunlitTurf();
					case EDGE -> p.edgeTurf();
					case SHADOW -> p.shadowTurf();
				};
				chunk.setBlockState(pos.set(wx, gy, wz), turf, 0);

				int grass = SkybreakLayout.grassKind(wx, wz);
				if (grass > 0) {
					BlockState blade = switch (zone) {
						case SUNLIT -> p.sunlitGrass();
						case EDGE -> p.edgeGrass();
						case SHADOW -> grass == 2 ? p.shadowTallGrass() : p.shadowGrass();
					};
					chunk.setBlockState(pos.set(wx, gy + 1, wz), blade, 0);
				}

				// Colossal 68-block-tall 500kV steel power transmission pylons on the right horizon
				for (int dy = 0; dy < 70; dy++) {
					int wy = SkybreakLayout.GROUND_Y + 1 + dy;
					SkybreakLayout.PylonPart part = SkybreakLayout.pylonPartAt(wx, wy, wz);
					if (part == SkybreakLayout.PylonPart.LATTICE) {
						chunk.setBlockState(pos.set(wx, wy, wz), p.pylonLattice(), 0);
					} else if (part == SkybreakLayout.PylonPart.CROSSARM) {
						chunk.setBlockState(pos.set(wx, wy, wz), p.pylonCrossarm(), 0);
					}
				}
			}
		}
	}

	@Override
	public void applyCarvers(WorldGenRegion level, long seed, RandomState random, BiomeManager biomeManager,
			StructureManager structureManager, ChunkAccess chunk) {
	}

	@Override
	public void buildSurface(WorldGenRegion level, StructureManager structureManager, RandomState random, ChunkAccess chunk) {
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion level) {
	}

	@Override
	public int getGenDepth() {
		return SkybreakLayout.HEIGHT;
	}

	@Override
	public int getSeaLevel() {
		return SkybreakLayout.GROUND_Y;
	}

	@Override
	public int getMinY() {
		return SkybreakLayout.MIN_Y;
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
		return SkybreakLayout.GROUND_Y + 1;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
		BlockState[] col = new BlockState[SkybreakLayout.HEIGHT];
		col[0] = BEDROCK;
		for (int y = 1; y <= SkybreakLayout.GROUND_Y; y++) col[y] = DIRT;
		for (int y = SkybreakLayout.GROUND_Y + 1; y < SkybreakLayout.HEIGHT; y++) col[y] = AIR;
		return new NoiseColumn(SkybreakLayout.MIN_Y, col);
	}

	@Override
	public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
		info.add("Backrooms: Skybreak (Turf=" + SkybreakLayout.turfZone(pos.getX(), pos.getZ()) + ")");
	}
}
