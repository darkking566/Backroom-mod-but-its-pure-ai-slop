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
import dev.noclip.backrooms.props.BackroomsProps;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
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
	static final BlockState WATER = Blocks.WATER.defaultBlockState();
	static final BlockState SILT = Blocks.MUD.defaultBlockState();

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

	/**
	 * What one column is: its nearest street, band, top block (and a half block over it), whether it is paved (0 road,
	 * 1 sidewalk, 2 a roundabout's island, -1 not), a lake's water top, the cave mouth it belongs to and where it is
	 * along that street, whether a cave trail runs over it, and the trees that reach it.
	 */
	record Column(int x, int z, @Nullable Street street, Band band, int ground, boolean half, int paved, boolean crossing,
			int water, @Nullable Mouth mouth, int offset, int along, boolean trail, List<Level9Forest.Tree> trees,
			Level9Sites.@Nullable Site site) {
	}

	static Column column(long seed, int x, int z) {
		return column(seed, x, z, true);
	}

	static Column column(long seed, int x, int z, boolean withTrees) {
		Street street = Level9Layout.street(seed, x, z);
		Band band = Level9Layout.band(street);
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
		boolean half = false, crossing = false;
		int paved = -1;
		int[] cross = Level9Streets.crossingSurface(seed, x, z);
		int halves = Integer.MIN_VALUE;
		if (cross != null) {
			crossing = true;
			paved = cross[0];
			halves = cross[1];
		} else if (band == Band.ROAD || band == Band.SIDEWALK) {
			paved = band == Band.ROAD ? 0 : 1;
			halves = Level9Layout.roadHalves(seed, street, x, z) + paved;
		}
		if (halves != Integer.MIN_VALUE) {
			ground = Math.floorDiv(halves, 2);
			half = Math.floorMod(halves, 2) == 1;
		}
		if (paved < 0 && street != null && band == Band.LOTS) {
			int[] lot = Level9Houses.lotOf(new Column(x, z, street, band, ground, false, -1, false, Level9Layout.NO_LAKE, mouth, offset,
					along, false, List.of(), null));
			Level9Houses.House house = lot == null ? null : Level9Houses.house(seed, street, lot[0]);
			if (house != null) ground = house.floor();
		}
		int water = paved >= 0 ? Level9Layout.NO_LAKE : Level9Layout.lake(seed, x, z, street == null ? 400 : street.d());
		boolean trail = mouth != null && Math.abs(along - mouth.trailAlong()) <= 1 && offset >= Level9Layout.LOT_NEAR
				&& offset < Level9Layout.MOUTH_DEPTH;
		List<Level9Forest.Tree> trees = withTrees && street == null || withTrees && street.d() > Level9Layout.BACK - Level9Forest.REACH
				? Level9Forest.near(seed, x, z) : List.of();
		Column c = new Column(x, z, street, band, ground, half, paved, crossing, water, mouth, offset, along, trail, trees, null);
		Level9Sites.Site site = Level9Sites.site(seed, c);
		if (site == null) return c;
		if (site.kind() == Level9Sites.Kind.AIRPORT || site.kind() == Level9Sites.Kind.PLACE
				|| site.kind() == Level9Sites.Kind.ABANDONED_POST || site.kind() == Level9Sites.Kind.HIGHWAY_CAMP
				|| Level9Back.is(site.kind())) ground = site.floor();
		if (site.kind() == Level9Sites.Kind.AIRPORT || site.kind() == Level9Sites.Kind.CRACK || site.kind() == Level9Sites.Kind.PLACE
				|| site.kind() == Level9Sites.Kind.ABANDONED_POST || site.kind() == Level9Sites.Kind.HIGHWAY_CAMP
				|| Level9Back.is(site.kind())) water = Level9Layout.NO_LAKE;
		return new Column(x, z, street, band, ground, half, paved, crossing, water, mouth, offset, along, trail, trees, site);
	}

	static BlockState blockAt(long seed, int x, int y, int z) {
		return blockAt(seed, column(seed, x, z), y);
	}

	static BlockState blockAt(long seed, Column c, int y) {
		if (y <= Level9Layout.MIN_Y) return BEDROCK;
		BlockState cave = mouth(seed, c, y);
		if (cave != null) return cave;
		if (c.site() != null) {
			BlockState place = Level9Sites.at(seed, c, y);
			if (place != null) return place;
		}
		int g = c.ground();
		if (c.band() == Band.LOTS && y >= g) {
			BlockState house = Level9Houses.at(seed, c, y);
			if (house != null) return house;
		}
		if (y > g) {
			if (c.paved() >= 0) {
				BlockState above = Level9Streets.above(seed, c, y);
				if (above != null) return above;
			}
			BlockState lamp = trailLamp(c, y);
			if (lamp != null) return lamp;
			if (y <= c.water()) return WATER;
			for (Level9Forest.Tree t : c.trees()) {
				BlockState wood = t.at(c.x(), y, c.z());
				if (wood != null) return wood;
			}
			if (y == g + 1 && c.water() == Level9Layout.NO_LAKE) {
				BlockState plant = Level9Forest.undergrowth(seed, c);
				if (plant != null && c.trees().stream().noneMatch(t -> t.x() == c.x() && t.z() == c.z())) return plant;
			}
			return AIR;
		}
		if (y < g - 3) return STONE;
		if (y < g) return DIRT;
		return surface(seed, c);
	}

	private static BlockState surface(long seed, Column c) {
		if (c.trail()) return c.offset() > Level9Layout.MOUTH_DEPTH - 30 ? GRAVEL : TRAIL;
		if (c.paved() >= 0) {
			BlockState paved = Level9Streets.surface(seed, c);
			if (paved != null) return paved;
		}
		if (c.water() != Level9Layout.NO_LAKE) return SILT;
		return switch (c.band()) {
			case ROAD -> ASPHALT;
			case SIDEWALK -> SIDEWALK;
			case LOTS, BACK -> GRASS;
			case FOREST -> FOREST_FLOOR;
		};
	}

	private static @Nullable BlockState trailLamp(Column c, int y) {
		Mouth m = c.mouth();
		if (m == null || c.along() != m.trailAlong() + 2) return null;
		boolean first = c.offset() == Level9Layout.MOUTH_DEPTH - 13;
		if (!first && c.offset() != 78) return null;
		int dy = y - c.ground();
		if (dy == 1) return Level9Streets.FOOT;
		if (dy > 1 && dy <= Level9Streets.POST) return Level9Streets.POLE;
		if (dy == Level9Streets.POST + 1) {
			Direction facing = Level9Houses.along(m.street()).getOpposite();
			return first ? Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.FACING, facing)
					.setValue(RedstoneWallTorchBlock.LIT, true)
					: Blocks.SOUL_WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, facing);
		}
		return null;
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
		if (plan.is(Blocks.LEVER)) return Level9Blocks.PORCH_LIGHT.defaultBlockState()
				.setValue(Level9PorchLightBlock.FACING, plan.getValue(net.minecraft.world.level.block.LeverBlock.FACING))
				.setValue(Level9PorchLightBlock.LIT, plan.getValue(net.minecraft.world.level.block.LeverBlock.POWERED));
		// Site 9.3's door to M.E.G.'s headquarters (an own case: withPropertiesOf would leave its organisation unset)
		if (plan.is(Blocks.IRON_DOOR)) return dev.noclip.backrooms.headquarters.OutpostDoorBlock.of("meg",
				plan.getValue(net.minecraft.world.level.block.DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER,
				plan.getValue(net.minecraft.world.level.block.DoorBlock.FACING).getAxis());
		if (plan.is(Blocks.BIRCH_DOOR)) return Level9Blocks.FRONT_DOOR.withPropertiesOf(plan).setValue(Level9DoorBlock.LOCKED, false);
		if (plan.is(Blocks.GLAZED_TERRACOTTA.white())) return Level9Blocks.BATHTUB.withPropertiesOf(plan).setValue(dev.noclip.backrooms.props.BigPropBlock.PART, 0);
		if (plan.is(Blocks.GLAZED_TERRACOTTA.lightGray())) return Level9Blocks.BATHTUB.withPropertiesOf(plan).setValue(dev.noclip.backrooms.props.BigPropBlock.PART, 1);
		if (plan.is(Blocks.GLAZED_TERRACOTTA.cyan())) return Level9Blocks.BATH_SINK.withPropertiesOf(plan).setValue(dev.noclip.backrooms.props.BigPropBlock.PART, 0);
		if (plan.is(Blocks.GLAZED_TERRACOTTA.lightBlue())) return Level9Blocks.BATH_SINK.withPropertiesOf(plan).setValue(dev.noclip.backrooms.props.BigPropBlock.PART, 1);
		if (plan.is(Blocks.FURNACE)) return Level9Blocks.MEAT_FREEZER.withPropertiesOf(plan).setValue(dev.noclip.backrooms.props.BigPropBlock.PART, 0);
		if (plan.is(Blocks.ENDER_CHEST)) return Level9Blocks.MEAT_FREEZER.withPropertiesOf(plan).setValue(dev.noclip.backrooms.props.BigPropBlock.PART, 1);
		Block own = Own.MAP.get(plan.getBlock());
		if (own == null) return plan;
		BlockState state = own.withPropertiesOf(plan);
		return own == Level9Blocks.NIGHTWOOD_LEAVES ? state.setValue(LeavesBlock.PERSISTENT, true) : state;
	}

	/** Stand-in block → Level 9's own (B06); properties (slab type, waterlogging, log axis) carry over. */
	private static final class Own {
		// a holder, so the plan's unit tests (no registry) never load Level9Blocks
		static final java.util.Map<Block, Block> MAP = java.util.Map.ofEntries(
			java.util.Map.entry(Blocks.CONCRETE.black(), Level9Blocks.ASPHALT),
			java.util.Map.entry(Blocks.POLISHED_BLACKSTONE_SLAB, Level9Blocks.ASPHALT_SLAB),
			java.util.Map.entry(Blocks.CONCRETE.white(), Level9Blocks.ROAD_PAINT),
			java.util.Map.entry(Blocks.SMOOTH_QUARTZ_SLAB, Level9Blocks.ROAD_PAINT_SLAB),
			java.util.Map.entry(Blocks.SMOOTH_STONE, Level9Blocks.SIDEWALK),
			java.util.Map.entry(Blocks.SMOOTH_STONE_SLAB, Level9Blocks.CURB),
			java.util.Map.entry(Blocks.POLISHED_BASALT, Level9Blocks.STORM_DRAIN),
			java.util.Map.entry(Blocks.GRASS_BLOCK, Level9Blocks.LAWN),
			java.util.Map.entry(Blocks.DIRT, Level9Blocks.SOIL),
			java.util.Map.entry(Blocks.PODZOL, Level9Blocks.FOREST_FLOOR),
			java.util.Map.entry(Blocks.MUD, Level9Blocks.SILT),
			java.util.Map.entry(Blocks.DARK_OAK_LOG, Level9Blocks.NIGHTWOOD_LOG),
			java.util.Map.entry(Blocks.PALE_OAK_LOG, Level9Blocks.DEAD_LOG),
			java.util.Map.entry(Blocks.DARK_OAK_LEAVES, Level9Blocks.NIGHTWOOD_LEAVES),
			// B07: the houses (Level9Houses' stand-ins)
			java.util.Map.entry(Blocks.WARPED_PLANKS, Level9Blocks.SIDING),
			java.util.Map.entry(Blocks.CRIMSON_PLANKS, Level9Blocks.SIDING_SLATE_GRAY),
			java.util.Map.entry(Blocks.MANGROVE_PLANKS, Level9Blocks.SIDING_PALE_SAGE),
			java.util.Map.entry(Blocks.DEEPSLATE_TILES, Level9Blocks.SHINGLES),
			java.util.Map.entry(Blocks.DEEPSLATE_TILE_STAIRS, Level9Blocks.SHINGLE_STAIRS),
			java.util.Map.entry(Blocks.DEEPSLATE_TILE_SLAB, Level9Blocks.SHINGLE_SLAB),
			java.util.Map.entry(Blocks.SPRUCE_PLANKS, Level9Blocks.PORCH_PLANKS),
			java.util.Map.entry(Blocks.SANDSTONE, Level9Blocks.BEIGE_CARPET),
			java.util.Map.entry(Blocks.CUT_SANDSTONE, Level9Blocks.WALLPAPER),
			java.util.Map.entry(Blocks.POLISHED_DIORITE, Level9Blocks.KITCHEN_TILE),
			java.util.Map.entry(Blocks.ANDESITE, Level9Blocks.FOUNDATION),
			java.util.Map.entry(Blocks.GLASS, Level9Blocks.WINDOW),
			java.util.Map.entry(Blocks.IRON_BLOCK, Level9Blocks.GARAGE_DOOR),
			java.util.Map.entry(Blocks.SPRUCE_DOOR, Level9Blocks.FRONT_DOOR),
			java.util.Map.entry(Blocks.LANTERN, Level9Blocks.CEILING_LIGHT),
			java.util.Map.entry(Blocks.LECTERN, Level9Blocks.TV),
			java.util.Map.entry(Blocks.GLAZED_TERRACOTTA.green(), Level9Blocks.ARROW_SIGN),
			java.util.Map.entry(Blocks.CRACKED_STONE_BRICKS, Level9Blocks.CRACKED_ASPHALT),
			java.util.Map.entry(Blocks.DARK_OAK_TRAPDOOR, Level9Blocks.CELLAR_DOOR),
			java.util.Map.entry(Blocks.CHISELED_BOOKSHELF, Level9Blocks.CUPBOARD),
			java.util.Map.entry(Blocks.GLAZED_TERRACOTTA.magenta(), Level9Blocks.TOILET),
			java.util.Map.entry(Blocks.GLAZED_TERRACOTTA.brown(), Level9Blocks.KITCHEN_COUNTER),
			java.util.Map.entry(Blocks.GLAZED_TERRACOTTA.gray(), Level9Blocks.STOVE_RANGE),
			java.util.Map.entry(Blocks.GLAZED_TERRACOTTA.black(), Level9Blocks.OLD_PHOTO_FRAME),
			java.util.Map.entry(Blocks.GLAZED_TERRACOTTA.lime(), Level9Blocks.SPECIMEN_JAR),
			java.util.Map.entry(Blocks.GLAZED_TERRACOTTA.yellow(), Level9Blocks.STOPPED_CLOCK),
			java.util.Map.entry(Blocks.GLAZED_TERRACOTTA.blue(), Level9Blocks.MAILBOX),
			java.util.Map.entry(Blocks.GLAZED_TERRACOTTA.orange(), Level9Blocks.PORCH_BUCKET),
			java.util.Map.entry(Blocks.GLAZED_TERRACOTTA.red(), Level9Blocks.BACKYARD_GRILL),
			java.util.Map.entry(Blocks.GLAZED_TERRACOTTA.pink(), Level9Blocks.FIRE_HYDRANT),
			java.util.Map.entry(Blocks.GLAZED_TERRACOTTA.purple(), Level9Blocks.LAWN_STATUE),
			java.util.Map.entry(Blocks.BLAST_FURNACE, Level9Blocks.WRONG_ROAD_SIGN),
			java.util.Map.entry(Blocks.BED.red(), Level9Blocks.BED),
			java.util.Map.entry(Blocks.LOOM, BackroomsProps.PROP_SOFA),
			java.util.Map.entry(Blocks.SMOKER, BackroomsProps.PROP_FRIDGE),
			java.util.Map.entry(Blocks.STONECUTTER, BackroomsProps.PROP_FOLDING_TABLE),
			java.util.Map.entry(Blocks.BEEHIVE, BackroomsProps.PROP_WOOD_CHAIR),
			java.util.Map.entry(Blocks.CARTOGRAPHY_TABLE, BackroomsProps.PROP_CARDBOARD_PILE),
			java.util.Map.entry(Blocks.BARRIER, BackroomsProps.PROP_PART),
			// Phase 2: settlements & treehouse bar
			java.util.Map.entry(Blocks.OAK_FENCE_GATE, Level9Blocks.SERVICE_COUNTER),
			java.util.Map.entry(Blocks.BIRCH_FENCE_GATE, Level9Blocks.RADIO_CONSOLE),
			java.util.Map.entry(Blocks.JUNGLE_FENCE_GATE, Level9Blocks.CLINIC_BED_SIDE),
			java.util.Map.entry(Blocks.ACACIA_FENCE_GATE, Level9Blocks.IV_STAND),
			java.util.Map.entry(Blocks.CHERRY_FENCE_GATE, Level9Blocks.LAB_EQUIPMENT),
			java.util.Map.entry(Blocks.BAMBOO_FENCE_GATE, Level9Blocks.MARKET_SHELF),
			java.util.Map.entry(Blocks.MANGROVE_FENCE_GATE, Level9Blocks.SANDBAG),
			java.util.Map.entry(Blocks.CRIMSON_FENCE_GATE, Level9Blocks.BAR_COUNTER),
			java.util.Map.entry(Blocks.WARPED_FENCE_GATE, Level9Blocks.BOTTLE_RACK),
			java.util.Map.entry(Blocks.PALE_OAK_FENCE_GATE, Level9Blocks.EYE_JAR),
			java.util.Map.entry(Blocks.TUFF_BRICKS, Level9Blocks.OUTPOST_CONCRETE),
			java.util.Map.entry(Blocks.RED_NETHER_BRICKS, Level9Blocks.AEG_PANEL),
			java.util.Map.entry(Blocks.POLISHED_BLACKSTONE_BRICKS, Level9Blocks.GOTHIC_ARCH),
			// Phase 3: back-band anomalies, old cottage & airport terminal
			java.util.Map.entry(Blocks.HONEYCOMB_BLOCK, Level9Blocks.MOTH_COCOON),
			java.util.Map.entry(Blocks.MUD_BRICKS, Level9Blocks.CORRODED_WOOD),
			java.util.Map.entry(Blocks.PACKED_MUD, Level9Blocks.CLUMP_FLESH),
			java.util.Map.entry(Blocks.NETHERRACK, Level9Blocks.CLUMP_FLESH),
			java.util.Map.entry(Blocks.BONE_BLOCK, Level9Blocks.CLUMP_LIMB),
			java.util.Map.entry(Blocks.QUARTZ_BLOCK, Level9Blocks.PLAY_TUBE),
			java.util.Map.entry(Blocks.PEARLESCENT_FROGLIGHT, Level9Blocks.PLAY_TUBE_WINDOW),
			java.util.Map.entry(Blocks.CONCRETE.yellow(), Level9Blocks.PLAY_METAL),
			java.util.Map.entry(Blocks.CALCITE, Level9Blocks.TIMBER_DAUB),
			java.util.Map.entry(Blocks.DRIED_KELP_BLOCK, Level9Blocks.THATCH_ROOF),
			java.util.Map.entry(Blocks.STAINED_GLASS.gray(), Level9Blocks.TERMINAL_GLASS),
			java.util.Map.entry(Blocks.POLISHED_TUFF, Level9Blocks.TERMINAL_PANEL),
			java.util.Map.entry(Blocks.ACACIA_TRAPDOOR, Level9Blocks.DEPARTURE_BOARD),
			java.util.Map.entry(Blocks.BIRCH_TRAPDOOR, Level9Blocks.RUNWAY_LIGHT));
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
