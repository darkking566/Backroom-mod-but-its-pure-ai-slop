package dev.noclip.backrooms.level9;

import com.mojang.serialization.MapCodec;
import dev.noclip.backrooms.level9.Level9Layout.Band;
import dev.noclip.backrooms.level9.Level9Layout.Mouth;
import dev.noclip.backrooms.level9.Level9Layout.Street;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.jspecify.annotations.Nullable;

/**
 * Level 9's ground: the land rolling round y 64, the main streets, sidewalks and lots on it, the forest beyond, and the
 * Level 8 cave mouths with their trails. The plan speaks vanilla stand-ins (unit tests cannot register blocks), swapped
 * for l9_ blocks on the way into the world by {@link #placed}.
 */
final class Level9ChunkGenerator extends ChunkGenerator {
	static final MapCodec<Level9ChunkGenerator> CODEC = BiomeSource.CODEC.fieldOf("biome_source")
			.xmap(Level9ChunkGenerator::new, generator -> generator.biomeSource);

	static final BlockState AIR = Blocks.AIR.defaultBlockState();
	static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
	static final BlockState STONE = Blocks.STONE.defaultBlockState();
	static final BlockState DIRT = Blocks.DIRT.defaultBlockState();
	static final BlockState GRASS = Blocks.GRASS_BLOCK.defaultBlockState();
	static final BlockState FOREST_FLOOR = Blocks.PODZOL.defaultBlockState();
	/** Stand-ins: asphalt, the sidewalk's concrete slabs, the trail's dirt and the gravel nearer the cave. */
	static final BlockState ASPHALT = Blocks.CONCRETE.black().defaultBlockState();
	static final BlockState SIDEWALK = Blocks.SMOOTH_STONE.defaultBlockState();
	static final BlockState TRAIL = Blocks.COARSE_DIRT.defaultBlockState();
	static final BlockState GRAVEL = Blocks.GRAVEL.defaultBlockState();

	Level9ChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	static long planSeed(RandomState randomState) {
		return randomState.getOrCreateRandomFactory(Level9.id("level_9_plan")).at(0, 0, 0).nextLong();
	}

	/** What one column is: its nearest street, band, ground level and any cave mouth it belongs to. */
	record Column(int x, int z, @Nullable Street street, Band band, int ground, @Nullable Mouth mouth, int offset, int along) {
	}

	static Column column(long seed, int x, int z) {
		Street street = Level9Layout.street(seed, x, z);
		int ground = Level9Layout.ground(seed, x, z, street);
		Mouth mouth = null;
		int offset = 0, along = 0;
		if (street != null) {
			int across = street.vertical() ? x : z, at = street.vertical() ? z : x;
			int lineAt = street.line() * Level9Layout.CELL;
			offset = street.side() > 0 ? across - lineAt : lineAt - 1 - across;
			along = at - street.seg() * Level9Layout.CELL;
			mouth = Level9Layout.mouth(seed, street.vertical(), street.line(), street.seg(), street.side());
		}
		return new Column(x, z, street, Level9Layout.band(street), ground, mouth, offset, along);
	}

	static BlockState blockAt(long seed, int x, int y, int z) {
		return blockAt(seed, column(seed, x, z), y);
	}

	static BlockState blockAt(long seed, Column c, int y) {
		if (y <= Level9Layout.MIN_Y) return BEDROCK;
		BlockState cave = mouth(seed, c, y);
		if (cave != null) return cave;
		BlockState street = Level9Streets.at(seed, c, y);
		if (street != null) return street;
		int g = c.ground();
		if (y > g) return AIR;
		if (y < g - 3) return STONE;
		if (y < g) return DIRT;
		return surface(seed, c);
	}

	private static BlockState surface(long seed, Column c) {
		if (c.mouth() != null && Math.abs(c.along() - c.mouth().trailAlong()) <= 1 && c.offset() >= Level9Layout.LOT_NEAR
				&& c.offset() < Level9Layout.MOUTH_DEPTH) {
			return c.offset() > Level9Layout.MOUTH_DEPTH - 30 ? GRAVEL : TRAIL;
		}
		return switch (c.band()) {
			case ROAD -> ASPHALT;
			case SIDEWALK -> SIDEWALK;
			case LOTS, BACK -> GRASS;
			case FOREST -> FOREST_FLOOR;
		};
	}

	/**
	 * A Level 8 cave mouth: a rock knoll rising behind the trail's top end, with a short tunnel into it that ends in a
	 * fall of rubble (the way back down is gone).
	 */
	private static @Nullable BlockState mouth(long seed, Column c, int y) {
		Mouth m = c.mouth();
		if (m == null) return null;
		int o = c.offset() - Level9Layout.MOUTH_DEPTH, a = c.along() - m.trailAlong();
		if (o < -2 || o > 14 || Math.abs(a) > 9) return null;
		int floor = Level9Layout.mouthFloor(seed, m);
		int top = floor + (int) Math.round(Math.min(9, (o + 2) * 1.4) - Math.abs(a) * 0.7);
		if (Math.abs(a) <= 1 && o >= 0 && o <= 8) {
			if (y == floor) return GRAVEL;
			if (y > floor && y <= floor + 3) return o == 8 ? GRAVEL : AIR;
		}
		if (top <= floor) return null;
		if (y > c.ground() && y <= top) return STONE;
		return null;
	}

	/** The plan's stand-ins as they go into the world (B06 swaps in Level 9's own blocks). */
	static BlockState placed(BlockState plan) {
		if (plan == Level9Streets.POLE) return Level9Blocks.LAMP_POST.defaultBlockState();
		if (plan == Level9Streets.FOOT) return Level9Blocks.LAMP_POST.defaultBlockState().setValue(Level9PostBlock.BASE, true);
		if (plan.is(Blocks.REDSTONE_WALL_TORCH)) return lamp(plan.getValue(RedstoneWallTorchBlock.FACING),
				plan.getValue(RedstoneWallTorchBlock.LIT) ? Level9LampBlock.Mode.STEADY : Level9LampBlock.Mode.DEAD);
		if (plan.is(Blocks.SOUL_WALL_TORCH)) return lamp(plan.getValue(WallTorchBlock.FACING), Level9LampBlock.Mode.FLICKER);
		return plan;
	}

	private static BlockState lamp(Direction facing, Level9LampBlock.Mode mode) {
		return Level9Blocks.SODIUM_LAMP.defaultBlockState().setValue(Level9LampBlock.FACING, facing)
				.setValue(Level9LampBlock.MODE, mode).setValue(Level9LampBlock.LIT, mode != Level9LampBlock.Mode.DEAD);
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState,
			StructureManager structureManager, ChunkAccess chunk) {
		long seed = planSeed(randomState);
		Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				Column c = column(seed, minX + x, minZ + z);
				for (int y = Level9Layout.MIN_Y; y <= Level9Layout.MAX_Y; y++) {
					BlockState state = placed(blockAt(seed, c, y));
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
		Column c = column(seed, x, z);
		BlockState[] states = new BlockState[Level9Layout.HEIGHT];
		for (int i = 0; i < Level9Layout.HEIGHT; i++) states[i] = placed(blockAt(seed, c, Level9Layout.MIN_Y + i));
		return new NoiseColumn(Level9Layout.MIN_Y, states);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		long seed = planSeed(randomState);
		Column c = column(seed, x, z);
		for (int y = Level9Layout.MAX_Y; y > Level9Layout.MIN_Y; y--) {
			if (!blockAt(seed, c, y).isAir()) return y + 1;
		}
		return Level9Layout.MIN_Y + 1;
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
		return Level9Layout.MIN_Y;
	}

	@Override
	public int getGenDepth() {
		return Level9Layout.HEIGHT;
	}

	@Override
	public int getSeaLevel() {
		return Level9Layout.GROUND - 8;
	}
}
