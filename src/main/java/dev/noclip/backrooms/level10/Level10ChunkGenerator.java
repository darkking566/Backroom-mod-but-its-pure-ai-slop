package dev.noclip.backrooms.level10;

import static dev.noclip.backrooms.core.PlanNoise.unit;

import com.mojang.serialization.MapCodec;
import dev.noclip.backrooms.level10.Level10Layout.Column;
import dev.noclip.backrooms.level10.Level10Layout.Cover;
import dev.noclip.backrooms.level10.Level10Layout.Road;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.jspecify.annotations.Nullable;

/**
 * Level 10's ground (docs/5-樓層/017-Level10-豐裕麥田.md 二): wheat over tilled soil, hedgerows of trees and bushes,
 * lakes in the low places, cart tracks of two ruts and a strip of grass, the buildings, and under it all, from the
 * second block down, the worms' soil (四.3). The plan speaks vanilla stand-ins (unit tests cannot register blocks),
 * swapped for l10_ blocks on the way into the world by {@link #placed}.
 */
final class Level10ChunkGenerator extends ChunkGenerator {
	static final MapCodec<Level10ChunkGenerator> CODEC = BiomeSource.CODEC.fieldOf("biome_source")
			.xmap(Level10ChunkGenerator::new, generator -> generator.biomeSource);

	static final BlockState AIR = Blocks.AIR.defaultBlockState();
	static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
	static final BlockState STONE = Blocks.STONE.defaultBlockState();
	static final BlockState SOIL = Level10Buildings.SOIL;
	static final BlockState WORM_SOIL = Blocks.ROOTED_DIRT.defaultBlockState();
	static final BlockState FIELD_SOIL = Blocks.FARMLAND.defaultBlockState();
	static final BlockState MEADOW = Blocks.GRASS_BLOCK.defaultBlockState();
	static final BlockState RUT = Blocks.COARSE_DIRT.defaultBlockState();
	static final BlockState MUD = Blocks.MUD.defaultBlockState();
	static final BlockState PATCH = Blocks.CONCRETE.gray().defaultBlockState();
	static final BlockState WATER = Blocks.WATER.defaultBlockState();
	static final BlockState WHEAT = Blocks.WHEAT.defaultBlockState().setValue(BlockStateProperties.AGE_7, 7);
	static final BlockState LODGED = Blocks.FERN.defaultBlockState();
	static final BlockState STUBBLE = Blocks.DEAD_BUSH.defaultBlockState();
	static final BlockState CANOLA = Blocks.DANDELION.defaultBlockState();
	static final BlockState GRASS = Blocks.SHORT_GRASS.defaultBlockState();
	static final BlockState HEDGE_LOG = Blocks.OAK_LOG.defaultBlockState();
	static final BlockState HEDGE_LEAVES = Blocks.OAK_LEAVES.defaultBlockState();
	static final BlockState WAYMARK = Blocks.OAK_FENCE.defaultBlockState();
	static final BlockState POLE = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
	static final BlockState POLE_TOP = Blocks.DARK_OAK_FENCE.defaultBlockState();
	static final BlockState FIELD_POST = Blocks.SPRUCE_FENCE.defaultBlockState();
	/** The canola post's top, the rag's tails blowing north: the words on its east face stay clear. */
	static final BlockState RAG_POST = Blocks.LOOM.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
	static final Block SCARECROW = Blocks.CARVED_PUMPKIN;
	static final BlockState PAW_PRINTS = Blocks.SNOW.defaultBlockState();
	/** Utility poles stand this far off the long road's track centre near its city end. */
	static final int POLE_OFF = 4, POLE_H = 8;

	Level10ChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	static long planSeed(RandomState randomState) {
		return randomState.getOrCreateRandomFactory(Level10.id("level_10_plan")).at(0, 0, 0).nextLong();
	}

	static Column column(long seed, int x, int z) {
		return Level10Layout.column(seed, x, z);
	}

	static BlockState blockAt(long seed, int x, int y, int z) {
		return blockAt(seed, column(seed, x, z), y);
	}

	/** The ground a column was planned with (worm digging is judged from this, not from what is there now, 九.8). */
	static int groundAt(long seed, int x, int z) {
		return column(seed, x, z).ground();
	}

	static BlockState blockAt(long seed, Column c, int y) {
		if (y <= Level10Layout.MIN_Y) return BEDROCK;
		int g = c.ground();
		if (c.cover() == Cover.BUILDING) {
			Level10Buildings.Building b = c.building();
			int dy = y - b.pad();
			if (dy >= 0) {
				BlockState s = Level10Buildings.at(b, c.u(), c.v(), dy);
				return s != null ? s : dy == 0 ? SOIL : AIR;
			}
			return under(g, y);
		}
		if (y < g) return under(g, y);
		if (y == g) return surface(c);
		// above ground
		if (c.water() != Level10Layout.NO_LAKE && y <= c.water()) return WATER;
		BlockState tree = hedgeTree(seed, c, y);
		if (tree != null) return tree;
		BlockState extra = extras(seed, c, y);
		if (extra != null) return extra;
		if (y == g + 1) return plant(seed, c);
		if ((c.cover() == Cover.HEDGE) && y <= g + Level10Layout.BUSH) return HEDGE_LEAVES;
		return AIR;
	}

	/** Under the ground: a block of soil, then the worms' soil (四.3: about a metre down), then stone. */
	private static BlockState under(int g, int y) {
		if (y < g - 7) return STONE;
		if (y <= g - 2) return WORM_SOIL;
		return SOIL;
	}

	private static BlockState surface(Column c) {
		return switch (c.cover()) {
			case WHEAT, LODGED, STUBBLE, CANOLA -> FIELD_SOIL;
			case MUD, WATER -> MUD;
			case RUT -> RUT;
			case PUDDLE -> WATER;
			case PATCH -> PATCH;
			case YARD -> c.building() != null && c.building().kind() == Level10Buildings.Kind.BARN ? RUT : MEADOW;
			default -> MEADOW;
		};
	}

	private static BlockState plant(long seed, Column c) {
		int x = c.x(), z = c.z();
		double r = unit(seed, x, z, 501);
		return switch (c.cover()) {
			case WHEAT -> WHEAT;
			case LODGED -> LODGED;
			case STUBBLE -> r < 0.08 ? WHEAT : STUBBLE;
			case CANOLA -> CANOLA;
			case MEADOW -> r < 0.45 ? GRASS : AIR;
			case MEDIAN -> r < 0.55 ? GRASS : AIR;
			case VERGE, GAP -> r < 0.3 ? GRASS : AIR;
			case MUD -> r < 0.06 ? GRASS : AIR;
			case YARD -> r < 0.08 ? GRASS : AIR;
			case HEDGE -> HEDGE_LEAVES;
			default -> AIR;
		};
	}

	/** The hedgerow's trees: a trunk on the line, a round crown, all the same height (Wikidot). */
	private static @Nullable BlockState hedgeTree(long seed, Column c, int y) {
		BlockState s = treeOn(seed, c, y, true);
		return s != null ? s : treeOn(seed, c, y, false);
	}

	private static @Nullable BlockState treeOn(long seed, Column c, int y, boolean alongZ) {
		int off = alongZ ? c.offX() : c.offZ();
		if (Math.abs(off) > 2) return null;
		int line = alongZ ? c.nearX() : c.nearZ();
		int along = alongZ ? c.z() : c.x();
		for (int a = along - 2; a <= along + 2; a++) {
			if (!Level10Layout.tree(seed, line, alongZ, a)) continue;
			int tx = alongZ ? Level10Layout.lineX(seed, line, a) : a, tz = alongZ ? a : Level10Layout.lineZ(seed, line, a);
			if (Level10Layout.gap(seed, tx, tz, alongZ, line, alongZ ? Level10Layout.plotZ(seed, tx, tz) : Level10Layout.plotX(seed, tx, tz))) continue;
			int base = Level10Layout.rolling(seed, tx, tz);
			int dx = c.x() - tx, dz = c.z() - tz, k = y - base;
			if (dx == 0 && dz == 0 && k >= 1 && k <= Level10Layout.TRUNK) return HEDGE_LOG;
			int top = Level10Layout.TRUNK + 1;
			if (k < top - 3 || k > top) continue;
			int r = k >= top - 1 ? 1 : 2;
			if (Math.abs(dx) <= r && Math.abs(dz) <= r && !(Math.abs(dx) == 2 && Math.abs(dz) == 2) && (dx != 0 || dz != 0 || k == top)) {
				return HEDGE_LEAVES;
			}
		}
		return null;
	}

	/**
	 * Things standing in the field: the corner posts and scarecrows, the cleared stone piles, the long roads' waymarks
	 * and (near the city end) the utility poles, and the dog's tracks away from the story barn.
	 */
	private static @Nullable BlockState extras(long seed, Column c, int y) {
		int g = c.ground(), dy = y - g;
		int x = c.x(), z = c.z();
		boolean field = c.cover() == Cover.WHEAT || c.cover() == Cover.LODGED || c.cover() == Cover.STUBBLE || c.cover() == Cover.MEADOW;
		if (dy == 1 && Level10Layout.lakeStone(seed, c)) return Level10Buildings.FIELDSTONE;
		if (field && dy <= 2) {
			int[] canola = Level10Layout.canola(seed, c.pi(), c.pj());
			if (canola != null) {
				int[] cp = Level10Layout.canolaPost(canola);
				if (cp[0] == x && cp[1] == z) return dy == 2 ? RAG_POST : FIELD_POST;
			}
		}
		if (field) {
			int[] post = Level10Layout.fieldPost(seed, c.pi(), c.pj());
			if (post != null && post[0] == x && post[1] == z && dy <= 3) {
				if (dy <= 2) return FIELD_POST;
				return SCARECROW.defaultBlockState().setValue(CarvedPumpkinBlock.FACING,
						Direction.from2DDataValue(Level10Layout.variantRoll(seed, c.pi(), c.pj() + 3, 4)));
			}
			int[] st = Level10Layout.stones(seed, c.pi(), c.pj());
			if (st != null) {
				int d = Math.max(Math.abs(x - st[0]), Math.abs(z - st[1]));
				if (dy == 1 && d <= st[2] && unit(seed, x, z, 503) < 0.85 || dy == 2 && d == 0) return Level10Buildings.FIELDSTONE;
			}
			if (dy == 1) {
				BlockState prints = pawPrints(seed, c);
				if (prints != null) return prints;
			}
		}
		// long-road furniture, on the far side of the track
		if (dy >= 1 && dy <= POLE_H + 1) {
			int tx = Level10Layout.trackXAt(seed, c.pi(), z);
			Road road = Level10Layout.roadAt(seed, c.pi(), z);
			if (road != null && c.water() == Level10Layout.NO_LAKE) {
				int p = (int) Math.round(road.progress(z));
				if (x == tx + Level10Layout.TRACK_HALF + 1 && dy <= 2 && (p == 2 || p % Level10Layout.WAYMARK_EVERY == 3 || p == road.length() - 1)) {
					return WAYMARK;
				}
				if (x == tx + POLE_OFF && road.length() - p < Level10Layout.ROAD_NEAR && p % Level10Layout.POLE_EVERY == 0) {
					return dy <= POLE_H ? POLE : POLE_TOP;
				}
			}
		}
		return null;
	}

	/** The dog's tracks: out of the story barn's door toward the nearest lake, through the wheat (四.7). */
	private static @Nullable BlockState pawPrints(long seed, Column c) {
		Level10Buildings.Building b = Level10Buildings.of(seed, c.pi(), c.pj());
		if (b == null || b.variant() != Level10Buildings.Variant.STORY) return null;
		double[] trail = Level10Story.trail(seed, b);
		double px = c.x() + 0.5 - trail[0], pz = c.z() + 0.5 - trail[1];
		double t = px * trail[2] + pz * trail[3], side = px * -trail[3] + pz * trail[2];
		if (t < 0 || t > Level10Story.TRAIL) return null;
		double bend = Math.sin(t / 9.0 + trail[4]) * 1.5;
		return Math.abs(side - bend) < 0.55 && Math.floorMod((int) Math.floor(t), 2) == 0 ? PAW_PRINTS : null;
	}

	// --- stand-ins to Level 10's own blocks --------------------------------------------------------------------------

	/** The plan's stand-ins as they go into the world. */
	static BlockState placed(BlockState plan) {
		if (plan.isAir() || plan == WATER) return plan;
		if (plan.is(Blocks.LANTERN) || plan.is(Blocks.SOUL_LANTERN)) return Level10Blocks.OIL_LAMP.defaultBlockState()
				.setValue(Level10LampBlock.MODE, plan.is(Blocks.LANTERN) ? Level10LampBlock.Mode.LIT : Level10LampBlock.Mode.DEAD);
		if (plan.is(Blocks.CANDLE)) return Level10Blocks.OIL_LAMP.defaultBlockState().setValue(Level10LampBlock.MODE, Level10LampBlock.Mode.FALLEN);
		if (plan.is(Blocks.BLAST_FURNACE)) return Level10Blocks.STOVE.defaultBlockState()
				.setValue(Level10StoveBlock.FACING, plan.getValue(BlockStateProperties.HORIZONTAL_FACING))
				.setValue(Level10StoveBlock.TIPPED, plan.getValue(BlockStateProperties.LIT));
		if (plan.is(Blocks.OAK_LEAVES)) return Level10Blocks.HEDGE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
		if (plan.is(Blocks.WHEAT)) return Level10Blocks.WHEAT.defaultBlockState();
		Block own = Own.MAP.get(plan.getBlock());
		if (own == null) return plan;
		return own.withPropertiesOf(plan);
	}

	/** Stand-in block → Level 10's own; properties (facing, axis, slab type, connections) carry over. */
	private static final class Own {
		// a holder, so the plan's unit tests (no registry) never load Level10Blocks
		static final Map<Block, Block> MAP = Map.ofEntries(
				Map.entry(Blocks.DIRT, Level10Blocks.SOIL),
				Map.entry(Blocks.ROOTED_DIRT, Level10Blocks.WORM_SOIL),
				Map.entry(Blocks.FARMLAND, Level10Blocks.FIELD_SOIL),
				Map.entry(Blocks.GRASS_BLOCK, Level10Blocks.MEADOW),
				Map.entry(Blocks.COARSE_DIRT, Level10Blocks.RUT),
				Map.entry(Blocks.MUD, Level10Blocks.LAKE_MUD),
				Map.entry(Blocks.CONCRETE.gray(), Level10Blocks.ASPHALT_PATCH),
				Map.entry(Blocks.FERN, Level10Blocks.LODGED_WHEAT),
				Map.entry(Blocks.DEAD_BUSH, Level10Blocks.STUBBLE),
				Map.entry(Blocks.DANDELION, Level10Blocks.CANOLA),
				Map.entry(Blocks.SHORT_GRASS, Level10Blocks.MEADOW_GRASS),
				Map.entry(Blocks.OAK_LOG, Level10Blocks.HEDGE_LOG),
				Map.entry(Blocks.OAK_FENCE, Level10Blocks.WAYMARK_POST),
				Map.entry(Blocks.STRIPPED_DARK_OAK_LOG, Level10Blocks.POLE),
				Map.entry(Blocks.DARK_OAK_FENCE, Level10Blocks.POLE_TOP),
				Map.entry(Blocks.SPRUCE_FENCE, Level10Blocks.FIELD_POST),
				Map.entry(Blocks.LOOM, Level10Blocks.RAG_POST),
				Map.entry(Blocks.CARVED_PUMPKIN, Level10Blocks.SCARECROW),
				Map.entry(Blocks.SNOW, Level10Blocks.PAW_PRINTS),
				// the buildings (Level10Buildings' stand-ins)
				Map.entry(Blocks.COBBLESTONE, Level10Blocks.FIELDSTONE),
				Map.entry(Blocks.CRIMSON_PLANKS, Level10Blocks.BARN_PLANKS),
				Map.entry(Blocks.POLISHED_BLACKSTONE_BRICKS, Level10Blocks.SOOTY_PLANKS),
				Map.entry(Blocks.SPRUCE_PLANKS, Level10Blocks.OLD_PLANKS),
				Map.entry(Blocks.SPRUCE_SLAB, Level10Blocks.OLD_PLANK_SLAB),
				Map.entry(Blocks.OAK_PLANKS, Level10Blocks.FLOORBOARDS),
				Map.entry(Blocks.OAK_STAIRS, Level10Blocks.FLOORBOARD_STAIRS),
				Map.entry(Blocks.BIRCH_PLANKS, Level10Blocks.SIDING),
				Map.entry(Blocks.CUT_SANDSTONE, Level10Blocks.WALLPAPER),
				Map.entry(Blocks.STRIPPED_SPRUCE_LOG, Level10Blocks.TIMBER),
				Map.entry(Blocks.DEEPSLATE_TILES, Level10Blocks.BARN_SHINGLES),
				Map.entry(Blocks.DEEPSLATE_TILE_STAIRS, Level10Blocks.BARN_SHINGLE_STAIRS),
				Map.entry(Blocks.DEEPSLATE_TILE_SLAB, Level10Blocks.BARN_SHINGLE_SLAB),
				Map.entry(Blocks.PRISMARINE_BRICKS, Level10Blocks.TIN_ROOF),
				Map.entry(Blocks.PRISMARINE_BRICK_STAIRS, Level10Blocks.TIN_ROOF_STAIRS),
				Map.entry(Blocks.PRISMARINE_BRICK_SLAB, Level10Blocks.TIN_ROOF_SLAB),
				Map.entry(Blocks.HAY_BLOCK, Level10Blocks.HAY_BALE),
				Map.entry(Blocks.CARPET.yellow(), Level10Blocks.LOOSE_HAY),
				Map.entry(Blocks.PACKED_MUD, Level10Blocks.STAINED_STEP),
				Map.entry(Blocks.BAMBOO_BLOCK, Level10Blocks.LUMBER_PILE),
				Map.entry(Blocks.BARREL, Level10Blocks.NAIL_KEG),
				Map.entry(Blocks.SMITHING_TABLE, Level10Blocks.CART),
				Map.entry(Blocks.BREWING_STAND, Level10Blocks.MILK_CAN),
				Map.entry(Blocks.TARGET, Level10Blocks.FEED_SACK),
				Map.entry(Blocks.REDSTONE_LAMP, Level10Blocks.WORK_LAMP),
				Map.entry(Blocks.CARPET.white(), Level10Blocks.BEDROLL),
				Map.entry(Blocks.BEE_NEST, Level10Blocks.MEG_CRATE),
				Map.entry(Blocks.ENDER_CHEST, Level10Blocks.CUPBOARD),
				Map.entry(Blocks.FLOWER_POT, Level10Blocks.BURNT_POT),
				Map.entry(Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE, Level10Blocks.DOG_BOWL),
				Map.entry(Blocks.DRIED_KELP_BLOCK, Level10Blocks.WHEAT_SHEAF),
				Map.entry(Blocks.BIRCH_FENCE, Level10Blocks.RAIL_FENCE),
				Map.entry(Blocks.BIRCH_FENCE_GATE, Level10Blocks.RAIL_GATE),
				Map.entry(Blocks.GLASS_PANE, Level10Blocks.WINDOW),
				Map.entry(Blocks.SPRUCE_DOOR, Level10Blocks.SHED_DOOR),
				Map.entry(Blocks.BIRCH_DOOR, Level10Blocks.FARMHOUSE_DOOR),
				Map.entry(Blocks.DARK_OAK_DOOR, Level10Blocks.QUIET_DOOR),
				Map.entry(Blocks.CHISELED_BOOKSHELF, Level10Blocks.TOOL_RACK),
				Map.entry(Blocks.FURNACE, Level10Blocks.NOTICE_BOARD),
				Map.entry(Blocks.LECTERN, Level10Blocks.TROUGH),
				Map.entry(Blocks.STONECUTTER, Level10Blocks.TABLE),
				Map.entry(Blocks.BEEHIVE, dev.noclip.backrooms.props.BackroomsProps.PROP_WOOD_CHAIR));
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
				int top = Math.min(Level10Layout.MAX_Y, Math.max(c.ground(), c.building() != null ? c.building().pad() + c.building().kind().h : 0)
						+ Level10Layout.TRUNK + 3);
				for (int y = Level10Layout.MIN_Y; y <= top; y++) {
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
		BlockState[] states = new BlockState[Level10Layout.HEIGHT];
		for (int i = 0; i < Level10Layout.HEIGHT; i++) states[i] = placed(blockAt(seed, c, Level10Layout.MIN_Y + i));
		return new NoiseColumn(Level10Layout.MIN_Y, states);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		long seed = planSeed(randomState);
		Column c = column(seed, x, z);
		for (int y = Level10Layout.MAX_Y; y > Level10Layout.MIN_Y; y--) {
			if (!blockAt(seed, c, y).isAir()) return y + 1;
		}
		return Level10Layout.MIN_Y + 1;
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
		return Level10Layout.MIN_Y;
	}

	@Override
	public int getGenDepth() {
		return Level10Layout.HEIGHT;
	}

	@Override
	public int getSeaLevel() {
		return Level10Layout.WATER_TOP;
	}
}
