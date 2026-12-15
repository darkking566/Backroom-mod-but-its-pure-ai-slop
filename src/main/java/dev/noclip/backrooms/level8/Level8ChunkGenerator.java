package dev.noclip.backrooms.level8;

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
import dev.noclip.backrooms.core.LongBedBlock;
import dev.noclip.backrooms.core.gravity.StillWaterBlock;
import dev.noclip.backrooms.headquarters.OutpostDoorBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/**
 * Level 8 B02 skeleton: 384 blocks of rock between two bedrock layers, hollowed only round the entrance pool, with
 * the welcome sign on the north shore. The plan is in vanilla stand-ins, swapped for l8_ blocks on the way into the world (placed).
 */
final class Level8ChunkGenerator extends ChunkGenerator {
	static final MapCodec<Level8ChunkGenerator> CODEC = BiomeSource.CODEC.fieldOf("biome_source")
			.xmap(Level8ChunkGenerator::new, generator -> generator.biomeSource);

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final BlockState WATER = Blocks.WATER.defaultBlockState();
	/** Plan stand-in for a drowned diving tube's still water (drawn down); unit tests cannot register blocks. */
	private static final BlockState DROWNED = Blocks.BUBBLE_COLUMN.defaultBlockState();
	private static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
	private static final BlockState ROCK = Blocks.STONE.defaultBlockState();
	private static final BlockState RUBBLE = Blocks.GRAVEL.defaultBlockState();
	private static final BlockState SILT = Blocks.CLAY.defaultBlockState();
	private static final BlockState BOARD = Blocks.DARK_OAK_PLANKS.defaultBlockState();
	private static final BlockState POST = Blocks.DARK_OAK_FENCE.defaultBlockState();
	private static final BlockState WEB = Blocks.COBWEB.defaultBlockState();
	/** The sign's faintly glowing paint (Wikidot): an invisible dim light in front of the board until B16's real sign. */
	private static final BlockState PAINT_GLOW = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 5);

	Level8ChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	static long planSeed(RandomState randomState) {
		return randomState.getOrCreateRandomFactory(Level8.id("level_8_plan")).at(0, 0, 0).nextLong();
	}

	/**
	 * The flesh boundary (附件 #32, 原創 as the world's edge): about 1,600 blocks out the rock turns to flesh over the last
	 * {@value #FLESH_BAND}, then there is only flesh; dig as you like, it never ends.
	 * <p>shortcut: the flesh does not pulse and breaks like any block; caves run into it rather than closing before it.
	 */
	static final int FLESH_RADIUS = 1600, FLESH_BAND = 48;

	static boolean flesh(int x, int y, int z, Level8Caves.Fill plan) {
		double r = Math.hypot(x, z);
		if (r >= FLESH_RADIUS) return true;
		return r > FLESH_RADIUS - FLESH_BAND && plan == Level8Caves.Fill.ROCK && Level8Caves.unit(0, x, y, z, 130) < (r - FLESH_RADIUS + FLESH_BAND) / FLESH_BAND;
	}

	static BlockState blockAt(long seed, int x, int y, int z) {
		if (y <= Level8Layout.MIN_Y || y >= Level8Layout.MAX_Y) return BEDROCK;
		if (y < Level8Caves.ENTRANCE_MIN_Y || !Level8Layout.inCavern(seed, x, z)) {
			BlockState outpost = Level8Outpost.at(x, y, z);
			if (outpost != null) return outpost;
			BlockState landmark = Level8Landmarks.at(x, y, z);
			if (landmark == null) landmark = Level8Jungle.at(x, y, z);
			if (landmark == null) landmark = Level8SideCaves.at(x, y, z);
			if (landmark != null) return landmark;
			if (Level8Caves.inLink(x, y, z)) return AIR;
			BlockState mark = Level8Waymarks.at(seed, x, y, z);
			if (mark != null) return mark;
			// Chunks are always built at version 0; Level8Shuffle rewrites reshuffled caves as they load.
			Level8Caves.Fill plan = Level8Caves.fill(seed, Level8Caves.Versions.NONE, x, y, z);
			if (flesh(x, y, z, plan)) return Blocks.NETHER_WART_BLOCK.defaultBlockState();
			return state(seed, plan, x, y, z);
		}
		int floor = Level8Layout.floorY(seed, x, z);
		BlockState sign = sign(x, y, z, floor);
		if (sign != null) return sign;
		if (y > floor && y < Level8Layout.ceilingY(seed, x, z)) return y <= Level8Layout.POOL_TOP ? WATER : AIR;
		if (y == floor) {
			if (floor < Level8Layout.POOL_TOP) return SILT;
			return Math.floorMod(x * 31 + z * 17 + (int) seed, 3) == 0 ? RUBBLE : ROCK;
		}
		return ROCK;
	}

	/** Plan stand-in for a spike: the end rod faces any way, like l8_spike. */
	private static final BlockState SPIKE = Blocks.END_ROD.defaultBlockState();

	/** The block for one fill of the cave network, as a plan (see {@link #placed}); still water pulls toward its cave's floor. */
	static BlockState state(long seed, Level8Caves.Fill fill, int x, int y, int z) {
		return switch (fill) {
			case AIR -> Level8Caves.flooded(seed, Math.floorDiv(x, Level8Caves.CELL), Math.floorDiv(y, Level8Caves.CELL), Math.floorDiv(z, Level8Caves.CELL))
					? DROWNED : AIR;
			case ROCK -> ROCK;
			case RUBBLE -> RUBBLE;
			case SPIKE_FLOOR -> SPIKE.setValue(EndRodBlock.FACING, gravity(seed, x, y, z).getOpposite());
			case SPIKE_CEILING -> SPIKE.setValue(EndRodBlock.FACING, gravity(seed, x, y, z));
			// Down caves get real water: you swim up and jump out over the rim (still water has no jump-out, and a pool
			// two deep with a block on its rim was a pit you could not leave). Other caves need still water's pull.
			// shortcut: real water can spill where a pool touches a tunnel or a hollow's open edge; check pools stay put if it shows.
			case PUDDLE -> gravity(seed, x, y, z) == Direction.DOWN ? WATER
					: Level8Blocks.STILL_WATER.defaultBlockState().setValue(StillWaterBlock.PULL, gravity(seed, x, y, z));
		};
	}

	private static Direction gravity(long seed, int x, int y, int z) {
		return Level8Caves.gravity(seed, Math.floorDiv(x, Level8Caves.CELL), Math.floorDiv(y, Level8Caves.CELL), Math.floorDiv(z, Level8Caves.CELL));
	}

	/**
	 * The plan's vanilla stand-ins (unit tests cannot register blocks, so {@link #blockAt} and {@link #state} speak
	 * vanilla) swapped for Level 8's own as they go into the world: rock by height band, rubble, spikes.
	 */
	static BlockState placed(BlockState plan, int y) {
		if (plan == ROCK) return y >= Level8Layout.SETTLEMENT_MIN_Y ? Level8Blocks.LIMESTONE.defaultBlockState()
				: y >= Level8Layout.ANCIENT_MIN_Y ? Level8Blocks.MUDSTONE.defaultBlockState() : Level8Blocks.FROST_ROCK.defaultBlockState();
		if (plan == RUBBLE) return Level8Blocks.RUBBLE.defaultBlockState();
		if (plan.is(Blocks.REDSTONE_WALL_TORCH)) return Level8Blocks.WAYMARK.defaultBlockState()
				.setValue(Level8WaymarkBlock.FACING, plan.getValue(RedstoneWallTorchBlock.FACING)).setValue(Level8WaymarkBlock.LEFT, plan.getValue(RedstoneWallTorchBlock.LIT));
		if (plan.is(Blocks.IRON_DOOR)) return OutpostDoorBlock.of("meg", plan.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER, Direction.Axis.X);
		if (plan.is(Blocks.BED.red())) return Level8Blocks.COT.defaultBlockState().setValue(LongBedBlock.FACING, plan.getValue(BedBlock.FACING))
				.setValue(LongBedBlock.PART, plan.getValue(BedBlock.PART));
		if (plan == DROWNED) return Level8Blocks.STILL_WATER.defaultBlockState().setValue(StillWaterBlock.PULL, Direction.DOWN);
		if (plan.is(Blocks.SEA_PICKLE)) return Level8Blocks.XENON_MARBLE.defaultBlockState()
				.setValue(Level8XenonMarbleBlock.WATERLOGGED, plan.getValue(SeaPickleBlock.WATERLOGGED));
		if (plan.is(Blocks.END_ROD)) return Level8Blocks.SPIKE.defaultBlockState().setValue(Level8SpikeBlock.FACING, plan.getValue(EndRodBlock.FACING));
		return plan;
	}

	private static BlockState sign(int x, int y, int z, int floor) {
		int dx = x - Level8Layout.POOL_X;
		if (dx < -1 || dx > 1) return null;
		int sy = Level8Layout.SIGN_Y;
		if (z == Level8Layout.SIGN_Z) {
			if (y == sy || y == sy + 1) return BOARD;
			if (dx != 0 && y > floor && y < sy) return POST;
		} else if (z == Level8Layout.SIGN_Z + 1) {
			if (dx != 0 && y == sy + 1) return WEB;
			if (dx == 0 && y == sy) return PAINT_GLOW;
		}
		return null;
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
		// shortcut: every block re-derives its cave (hashes, six tunnel checks); cache per cell if chunk generation shows up slow.
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				for (int y = Level8Layout.MIN_Y; y <= Level8Layout.MAX_Y; y++) {
					BlockState state = placed(blockAt(seed, minX + x, y, minZ + z), y);
					if (!state.isAir()) chunk.setBlockState(pos.set(x, y, z), state);
				}
				// The bedrock lid is the top of every column; nothing below it can raise the heightmaps.
				oceanFloor.update(x, Level8Layout.MAX_Y, z, BEDROCK);
				surface.update(x, Level8Layout.MAX_Y, z, BEDROCK);
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heightAccessor, RandomState randomState) {
		long seed = planSeed(randomState);
		BlockState[] states = new BlockState[Level8Layout.HEIGHT];
		for (int i = 0; i < Level8Layout.HEIGHT; i++) {
			states[i] = placed(blockAt(seed, x, Level8Layout.MIN_Y + i, z), Level8Layout.MIN_Y + i);
		}
		return new NoiseColumn(Level8Layout.MIN_Y, states);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		return Level8Layout.MAX_Y + 1;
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
		return Level8Layout.MIN_Y;
	}

	@Override
	public int getGenDepth() {
		return Level8Layout.HEIGHT;
	}

	@Override
	public int getSeaLevel() {
		return Level8Layout.POOL_TOP;
	}
}
