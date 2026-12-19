package dev.noclip.backrooms.level13_fd;

import com.mojang.serialization.MapCodec;
import dev.noclip.backrooms.BackroomsMod;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * All Level 13_fd ("The Illusion Greenhouse") blocks, prefixed {@code l13f_}.
 * Assets and labPBR maps come from {@code tools/make_level13_fd_assets.py}; drops are updated by
 * {@code tools/make_level_block_drops.py}.
 */
public final class Level13FdBlocks {
	// Interaction hooks attached by B08/B09 classes
	static @Nullable BiConsumer<ServerPlayer, BlockPos> onEatPlate;
	static @Nullable BiConsumer<ServerPlayer, BlockPos> onEatFlora;
	static @Nullable BiConsumer<ServerPlayer, Integer> onReadLore;
	static @Nullable BiConsumer<ServerPlayer, BlockPos> onTouchBreach;
	static @Nullable BiConsumer<ServerPlayer, BlockPos> onTouchThreshold;

	// Architectural blocks (128px labPBR)
	public static final Block GREENHOUSE_GLASS = register("l13f_greenhouse_glass",
			Properties.of().mapColor(MapColor.QUARTZ).strength(-1.0F, 3600000.0F).sound(SoundType.GLASS)
					.noOcclusion().isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false),
			TransparentBlock::new);
	public static final Block BRIDGE_GLASS = register("l13f_bridge_glass",
			Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(-1.0F, 3600000.0F).sound(SoundType.GLASS)
					.noOcclusion().isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false),
			TransparentBlock::new);
	public static final Block STEEL_FRAME = register("l13f_steel_frame",
			metal(MapColor.QUARTZ).strength(-1.0F, 3600000.0F), Block::new);
	public static final Block UNDERDECK_STONE = register("l13f_underdeck_stone",
			stone(MapColor.STONE).strength(-1.0F, 3600000.0F), Block::new);
	public static final Block STONE_PATH = register("l13f_stone_path", stone(MapColor.STONE), Block::new);
	public static final Block STONE_PATH_ANOMALY = register("l13f_stone_path_anomaly",
			stone(MapColor.COLOR_LIGHT_BLUE).strength(-1.0F, 3600000.0F), Block::new);
	public static final Block BANQUET_TILE = register("l13f_banquet_tile", stone(MapColor.QUARTZ), Block::new);
	public static final Block PLANTER_SOIL = register("l13f_planter_soil",
			Properties.of().mapColor(MapColor.DIRT).strength(0.8F).sound(SoundType.GRAVEL), Block::new);
	public static final Block PLANTER_DEEP = register("l13f_planter_deep",
			Properties.of().mapColor(MapColor.COLOR_GREEN).strength(0.9F).sound(SoundType.GRAVEL), Block::new);
	public static final Block PLANTER_CURB = register("l13f_planter_curb", stone(MapColor.TERRACOTTA_GREEN), Block::new);
	public static final Block MACHINE_BOARD = register("l13f_machine_board",
			wood(MapColor.WOOD).strength(-1.0F, 3600000.0F), Block::new);
	public static final Block MACHINE_CASING = register("l13f_machine_casing", metal(MapColor.COLOR_GRAY), Block::new);
	public static final Block MACHINE_VENT = register("l13f_machine_vent", metal(MapColor.COLOR_GRAY), Block::new);
	public static final Block MACHINE_PIPE = register("l13f_machine_pipe", metal(MapColor.COLOR_ORANGE), Block::new);
	public static final Block SHOP_WOOD_WALL = register("l13f_shop_wood_wall", wood(MapColor.WOOD), Block::new);
	public static final Block SHOP_PILLAR = register("l13f_shop_pillar", wood(MapColor.COLOR_BROWN), Block::new);
	public static final Block OUTPOST_WALL = register("l13f_outpost_wall", stone(MapColor.COLOR_GRAY), Block::new);
	public static final Block OUTPOST_FLOOR = register("l13f_outpost_floor", stone(MapColor.STONE), Block::new);
	public static final Block ROOF_BREACH = register("l13f_roof_breach",
			Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0F, 3600000.0F).sound(SoundType.GLASS).noOcclusion(),
			p -> new HookBlock(p, (sp, pos) -> {
				if (onTouchBreach != null) onTouchBreach.accept(sp, pos);
			}));
	public static final Block WHITE_THRESHOLD = register("l13f_white_threshold",
			stone(MapColor.SNOW).strength(-1.0F, 3600000.0F).lightLevel(s -> 9),
			p -> new HookBlock(p, (sp, pos) -> {
				if (onTouchThreshold != null) onTouchThreshold.accept(sp, pos);
			}));

	// Four-state lighting fixtures
	public static final Block LED_STRING = register("l13f_led_string",
			Properties.of().mapColor(MapColor.QUARTZ).strength(0.4F).sound(SoundType.GLASS)
					.noOcclusion().noCollision().lightLevel(Level13FdLampBlock::light),
			Level13FdLampBlock.LedString::new);
	public static final Block GREENHOUSE_LAMP = register("l13f_greenhouse_lamp",
			metal(MapColor.QUARTZ).strength(0.8F).noOcclusion().lightLevel(Level13FdLampBlock::light),
			Level13FdLampBlock::new);

	// Props & furniture (64px labPBR)
	public static final Block EVENT_CHAIR = register("l13f_event_chair",
			wood(MapColor.SNOW).strength(0.8F).noOcclusion(), p -> new Level13FdPropBlock(p, 3, 0, 3, 13, 16, 13));
	public static final Block BANQUET_TABLE = register("l13f_banquet_table",
			Properties.of().mapColor(MapColor.SNOW).strength(1.0F).sound(SoundType.WOOL), Block::new);
	public static final Block LEFTOVER_PLATE = register("l13f_leftover_plate",
			Properties.of().mapColor(MapColor.SNOW).strength(0.4F).sound(SoundType.GLASS).noOcclusion(),
			p -> new Level13FdPropBlock(p, 2, 0, 2, 14, 3, 14).withInteract((sp, pos) -> {
				if (onEatPlate != null) onEatPlate.accept(sp, pos);
			}));
	public static final Block TOXIC_FLORA = register("l13f_toxic_flora",
			Properties.of().mapColor(MapColor.COLOR_PINK).strength(0.2F).sound(SoundType.GRASS)
					.noOcclusion().noCollision(),
			p -> new FloraBlock(p));
	public static final Block FLOWER_POT_LUSH = register("l13f_flower_pot_lush",
			Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(0.6F).sound(SoundType.STONE).noOcclusion(),
			p -> new Level13FdPropBlock(p, 4, 0, 4, 12, 16, 12));
	public static final Block FLOWER_SHELF = register("l13f_flower_shelf",
			wood(MapColor.WOOD).strength(1.2F).noOcclusion(), p -> new Level13FdPropBlock(p, 0, 0, 1, 16, 16, 15));
	public static final Block BLANK_SIGN = register("l13f_blank_sign",
			wood(MapColor.SNOW).strength(0.5F).noOcclusion().noCollision(), p -> new Level13FdPropBlock(p, 1, 3, 14, 15, 13, 16));
	public static final Block PIXEL_PRICE_TAG = register("l13f_pixel_price_tag",
			wood(MapColor.SNOW).strength(0.3F).noOcclusion().noCollision(), p -> new Level13FdPropBlock(p, 4, 0, 5, 12, 6, 11));
	public static final Block BLANK_PAINTING = register("l13f_blank_painting",
			wood(MapColor.COLOR_GREEN).strength(0.5F).noOcclusion().noCollision(), p -> new Level13FdPropBlock(p, 1, 1, 14, 15, 15, 16));
	public static final Block OUTPOST_CRATE = register("l13f_outpost_crate", metal(MapColor.COLOR_GRAY), Block::new);
	public static final Block OUTPOST_BOARD = register("l13f_outpost_board",
			metal(MapColor.SNOW).strength(0.8F).noOcclusion().noCollision(), p -> new Level13FdPropBlock(p, 1, 2, 14, 15, 14, 16));
	public static final Block SANDBAG = register("l13f_sandbag",
			Properties.of().mapColor(MapColor.SAND).strength(1.4F).sound(SoundType.WOOL).noOcclusion(),
			p -> new Level13FdPropBlock(p, 1, 0, 3, 15, 11, 13));
	public static final Block LORE_PAGE = register("l13f_lore_page",
			Properties.of().mapColor(MapColor.SAND).strength(0.2F).sound(SoundType.WOOL).noOcclusion().noCollision(),
			LorePageBlock::new);

	// Phase 1 botanical, florist & industrial grate expansion (10 new l13f_ blocks)
	public static final Block HANGING_VINE = register("l13f_hanging_vine",
			Properties.of().mapColor(MapColor.PLANT).strength(0.2F).sound(SoundType.GRASS).noOcclusion().noCollision(),
			HangingVineBlock::new);
	public static final Block HANGING_BASKET = register("l13f_hanging_basket",
			wood(MapColor.PLANT).strength(0.4F).noOcclusion().noCollision(),
			p -> new ShapeBlock(p, Level13FdShapes.HANGING_BASKET));
	public static final Block FLOWER_ARCH = register("l13f_flower_arch",
			Properties.of().mapColor(MapColor.COLOR_PINK).strength(0.3F).sound(SoundType.GRASS).noOcclusion().noCollision(),
			p -> new Level13FdPropBlock(p, 0, 10, 0, 16, 16, 16));
	public static final Block TALL_FERN = register("l13f_tall_fern",
			Properties.of().mapColor(MapColor.PLANT).strength(0.5F).sound(SoundType.GRASS).noOcclusion(),
			p -> new Level13FdPropBlock(p, 2, 0, 2, 14, 16, 14));
	public static final Block ROSE_CLUSTER = register("l13f_rose_cluster",
			Properties.of().mapColor(MapColor.COLOR_PINK).strength(0.2F).sound(SoundType.GRASS).noOcclusion().noCollision(),
			p -> new ShapeBlock(p, Level13FdShapes.FLORA_BUSH));
	public static final Block HYDRANGEA_BUSH = register("l13f_hydrangea_bush",
			Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0.2F).sound(SoundType.GRASS).noOcclusion().noCollision(),
			p -> new ShapeBlock(p, Level13FdShapes.FLORA_BUSH));
	public static final Block STEEL_GRATE = register("l13f_steel_grate",
			metal(MapColor.COLOR_GRAY).strength(-1.0F, 3600000.0F).noOcclusion()
					.isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false),
			Block::new);
	public static final Block SHOP_COUNTER = register("l13f_shop_counter",
			wood(MapColor.WOOD).strength(1.4F),
			p -> new Level13FdPropBlock(p, 0, 0, 0, 16, 16, 16));
	public static final Block EMPTY_VASE = register("l13f_empty_vase",
			Properties.of().mapColor(MapColor.QUARTZ).strength(0.3F).sound(SoundType.GLASS).noOcclusion(),
			p -> new Level13FdPropBlock(p, 5, 0, 5, 11, 12, 11));
	public static final Block WATERING_CAN = register("l13f_watering_can",
			metal(MapColor.COLOR_ORANGE).strength(0.5F).noOcclusion(),
			p -> new Level13FdPropBlock(p, 3, 0, 4, 13, 10, 12));

	// Phase 2 banquet, machine, florist & ghost-outpost props (11 new l13f_ blocks, total 56)
	public static final Block TABLE_CENTERPIECE = register("l13f_table_centerpiece",
			wood(MapColor.COLOR_PINK).strength(0.5F).noOcclusion().lightLevel(s -> 6),
			p -> new Level13FdPropBlock(p, 4, 0, 4, 12, 13, 12));
	public static final Block DRAPE_CANOPY = register("l13f_drape_canopy",
			Properties.of().mapColor(MapColor.SNOW).strength(0.3F).sound(SoundType.WOOL).noOcclusion().noCollision(),
			p -> new Level13FdPropBlock(p, 0, 10, 0, 16, 16, 16));
	public static final Block CHAMPAGNE_STAND = register("l13f_champagne_stand",
			Properties.of().mapColor(MapColor.GOLD).strength(0.8F).sound(SoundType.GLASS).noOcclusion(),
			p -> new Level13FdPropBlock(p, 2, 0, 2, 14, 16, 14));
	public static final Block BOILER_CORE = register("l13f_boiler_core",
			metal(MapColor.COLOR_GRAY).strength(-1.0F, 3600000.0F).lightLevel(s -> 3),
			Block::new);
	public static final Block GAUGE_PANEL = register("l13f_gauge_panel",
			metal(MapColor.COLOR_GRAY).strength(-1.0F, 3600000.0F).lightLevel(s -> 4),
			p -> new Level13FdPropBlock(p, 0, 0, 0, 16, 16, 16));
	public static final Block FLOOR_PUDDLE = register("l13f_floor_puddle",
			Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0.2F).sound(SoundType.GLASS)
					.noOcclusion().noCollision(),
			p -> new ShapeBlock(p, Level13FdShapes.FLOOR_PUDDLE));
	public static final Block DRIED_BOUQUET = register("l13f_dried_bouquet",
			Properties.of().mapColor(MapColor.COLOR_BROWN).strength(0.3F).sound(SoundType.GRASS)
					.noOcclusion().noCollision(),
			p -> new ShapeBlock(p, Level13FdShapes.HANGING_BASKET));
	public static final Block EMPTY_SHELF = register("l13f_empty_shelf",
			metal(MapColor.COLOR_GRAY).strength(1.2F).noOcclusion(),
			p -> new Level13FdPropBlock(p, 1, 0, 2, 15, 16, 14));
	public static final Block DEAD_RADIO = register("l13f_dead_radio",
			metal(MapColor.COLOR_GREEN).strength(0.8F).noOcclusion(),
			p -> new Level13FdPropBlock(p, 3, 0, 4, 13, 10, 12));
	public static final Block FOLDED_CHAIR = register("l13f_folded_chair",
			wood(MapColor.SNOW).strength(0.6F).noOcclusion(),
			p -> new Level13FdPropBlock(p, 2, 0, 2, 14, 6, 14));
	public static final Block BLANK_SHEET_STACK = register("l13f_blank_sheet_stack",
			Properties.of().mapColor(MapColor.SNOW).strength(0.2F).sound(SoundType.WOOL).noOcclusion(),
			p -> new Level13FdPropBlock(p, 3, 0, 3, 13, 6, 13));

	// Monumental landmark hero blocks (3 new l13f_ blocks, total 59)
	public static final Block CRYSTAL_CHANDELIER = register("l13f_crystal_chandelier",
			metal(MapColor.GOLD).strength(1.0F).noOcclusion().noCollision().lightLevel(s -> 15),
			p -> new ShapeBlock(p, Level13FdShapes.CHANDELIER));
	public static final Block ANCIENT_BARK = register("l13f_ancient_bark",
			wood(MapColor.COLOR_LIGHT_GRAY).strength(2.2F), Block::new);
	public static final Block GRAND_STAIR = register("l13f_grand_stair",
			stone(MapColor.QUARTZ).strength(2.0F).noOcclusion(),
			p -> new StairBlock(BANQUET_TILE.defaultBlockState(), p));

	private Level13FdBlocks() {
	}

	private static Properties stone(MapColor color) {
		return Properties.of().mapColor(color).strength(2.0F).sound(SoundType.STONE);
	}

	private static Properties wood(MapColor color) {
		return Properties.of().mapColor(color).strength(1.6F).sound(SoundType.WOOD);
	}

	private static Properties metal(MapColor color) {
		return Properties.of().mapColor(color).strength(3.0F).sound(SoundType.IRON);
	}

	private static <B extends Block> B register(String id, Properties properties, Function<Properties, B> factory) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, BackroomsMod.id(id));
		B block = Registry.register(BuiltInRegistries.BLOCK, blockKey, factory.apply(properties.setId(blockKey)));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, BackroomsMod.id(id));
		Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		return block;
	}

	public static void register() {
		// Triggers static initialization
	}

	private static final class ShapeBlock extends Block {
		private final VoxelShape shape;

		ShapeBlock(Properties properties, VoxelShape shape) {
			super(properties);
			this.shape = shape;
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return shape;
		}
	}

	private static final class HookBlock extends Block {
		private final BiConsumer<ServerPlayer, BlockPos> action;

		HookBlock(Properties properties, BiConsumer<ServerPlayer, BlockPos> action) {
			super(properties);
			this.action = action;
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				action.accept(sp, pos);
			}
			return InteractionResult.SUCCESS;
		}
	}

	private static final class FloraBlock extends Block {
		FloraBlock(Properties properties) {
			super(properties);
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return Level13FdShapes.TOXIC_FLORA;
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp && onEatFlora != null) {
				onEatFlora.accept(sp, pos);
			}
			return InteractionResult.SUCCESS;
		}
	}

	public static final class HangingVineBlock extends Block {
		public static final IntegerProperty PART = IntegerProperty.create("part", 0, 2);
		public static final MapCodec<HangingVineBlock> CODEC = simpleCodec(HangingVineBlock::new);
		private static final VoxelShape UPPER_SHAPE = Block.box(1.0D, 0.0D, 1.0D, 15.0D, 16.0D, 15.0D);

		public HangingVineBlock(Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any().setValue(PART, 0));
		}

		@Override
		protected MapCodec<? extends Block> codec() {
			return CODEC;
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(PART);
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return state.getValue(PART) == 1 ? UPPER_SHAPE : Level13FdShapes.HANGING_VINE;
		}
	}

	public static final class LorePageBlock extends Block {
		public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 2);
		public static final MapCodec<LorePageBlock> CODEC = simpleCodec(LorePageBlock::new);

		public LorePageBlock(Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any().setValue(VARIANT, 0));
		}

		@Override
		protected MapCodec<? extends Block> codec() {
			return CODEC;
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(VARIANT);
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return Level13FdShapes.LORE_PAGE;
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp && onReadLore != null) {
				onReadLore.accept(sp, state.getValue(VARIANT));
			}
			return InteractionResult.SUCCESS;
		}
	}
}
