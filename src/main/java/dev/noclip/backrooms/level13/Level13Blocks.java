package dev.noclip.backrooms.level13;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.LongBedBlock;
import java.util.function.Function;
import net.fabricmc.fabric.api.object.builder.v1.block.type.BlockSetTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.MapColor;

/**
 * All Level 13 blocks (docs/5-樓層/019b-Level13-溫水煮青蛙.md 二.3), prefixed {@code l13_}.
 * Assets and labPBR maps come from {@code tools/make_level13_assets.py}; drops are updated by
 * {@code tools/make_level_block_drops.py}.
 */
public final class Level13Blocks {
	// B04: 128px architectural blocks
	public static final Block CEILING_POPCORN = register("l13_ceiling_popcorn", stone(MapColor.QUARTZ), Block::new);
	public static final Block WALL_CMU = register("l13_wall_cmu", stone(MapColor.STONE), Block::new);
	public static final Block WALL_DRYWALL = register("l13_wall_drywall", stone(MapColor.SNOW), Block::new);
	public static final Block WALL_WARM = register("l13_wall_warm", stone(MapColor.SAND), Block::new);
	public static final Block WALL_MOTEL_SAGE = register("l13_wall_motel_sage", stone(MapColor.COLOR_GREEN), Block::new);
	public static final Block WALL_OLIVE_DIM = register("l13_wall_olive_dim", stone(MapColor.TERRACOTTA_GREEN), Block::new);
	public static final Block WALL_RUINED = register("l13_wall_ruined", stone(MapColor.COLOR_GRAY), Block::new);
	public static final Block WALL_YELLOW_DEEP = register("l13_wall_yellow_deep", stone(MapColor.COLOR_YELLOW), Block::new);

	public static final Block FLOOR_TERRAZZO_CENTER = register("l13_floor_terrazzo_center", stone(MapColor.COLOR_LIGHT_GRAY), Block::new);
	public static final Block FLOOR_TERRAZZO_BORDER = register("l13_floor_terrazzo_border", stone(MapColor.COLOR_GRAY), Block::new);
	public static final Block CARPET_BROWN = register("l13_carpet_brown", soft(MapColor.COLOR_BROWN), Block::new);
	public static final Block CARPET_MOTEL = register("l13_carpet_motel", soft(MapColor.COLOR_YELLOW), Block::new);
	public static final Block FLOOR_HARDWOOD = register("l13_floor_hardwood", wood(MapColor.WOOD), Block::new);
	public static final Block FLOOR_TILE_ENTRY = register("l13_floor_tile_entry", stone(MapColor.QUARTZ), Block::new);
	public static final Block FLOOR_LINOLEUM_WHITE = register("l13_floor_linoleum_white", stone(MapColor.SNOW), Block::new);

	public static final Block STAIR_SLAB = register("l13_stair_slab", stone(MapColor.STONE), Block::new);
	public static final Block STAIR_STEPS = register("l13_stair_steps", stone(MapColor.STONE),
			p -> new StairBlock(STAIR_SLAB.defaultBlockState(), p));
	public static final Block ELEVATOR_FRAME = register("l13_elevator_frame", metal(MapColor.COLOR_GRAY), Block::new);
	public static final Block RUBBLE = register("l13_rubble",
			Properties.of().mapColor(MapColor.STONE).strength(1.0F).sound(SoundType.GRAVEL), Block::new);

	// 4-state flush ceiling lamps
	public static final Block BATTEN_LIGHT = register("l13_batten_light",
			stone(MapColor.QUARTZ).lightLevel(Level13LampBlock::light), Level13LampBlock.Axial::new);
	public static final Block DOME_LIGHT = register("l13_dome_light",
			stone(MapColor.TERRACOTTA_GREEN).lightLevel(Level13LampBlock::light), Level13LampBlock::new);
	public static final Block ROOM_LIGHT = register("l13_room_light",
			stone(MapColor.QUARTZ).lightLevel(Level13LampBlock::light), Level13LampBlock::new);

	// Doors & architectural trims
	private static final BlockSetType DOOR_WOOD_TYPE = BlockSetTypeBuilder.copyOf(BlockSetType.OAK)
			.register(BackroomsMod.id("l13_door_wood"));
	private static final BlockSetType DOOR_METAL_TYPE = BlockSetTypeBuilder.copyOf(BlockSetType.IRON)
			.openableByHand(false).register(BackroomsMod.id("l13_door_metal"));
	public static final Block DOOR_WHITE = register("l13_door_white",
			wood(MapColor.SNOW).strength(2.5F).noOcclusion(), p -> new DoorBlock(DOOR_WOOD_TYPE, p));
	public static final Block DOOR_ELEVATOR = register("l13_door_elevator",
			metal(MapColor.COLOR_LIGHT_GRAY).strength(4.0F).noOcclusion(), p -> new DoorBlock(DOOR_METAL_TYPE, p));

	public static final Block CROWN_MOLDING = register("l13_crown_molding",
			wood(MapColor.SNOW).noOcclusion().noCollision(), p -> new Level13PropBlock(p, 0, 13, 0, 16, 16, 2));
	public static final Block SMOKE_DETECTOR = register("l13_smoke_detector",
			Properties.of().mapColor(MapColor.SNOW).strength(0.4F).sound(SoundType.METAL).noOcclusion().noCollision(),
			p -> new Block(p) {
				private static final net.minecraft.world.phys.shapes.VoxelShape DISC = Block.box(5, 13.8, 5, 11, 16, 11);

				@Override
				protected net.minecraft.world.phys.shapes.VoxelShape getShape(net.minecraft.world.level.block.state.BlockState state,
						net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos,
						net.minecraft.world.phys.shapes.CollisionContext context) {
					return DISC;
				}
			});
	public static final Block EXIT_SIGN_RED = register("l13_exit_sign_red",
			Properties.of().mapColor(MapColor.COLOR_RED).strength(0.5F).sound(SoundType.GLASS).noOcclusion().noCollision()
					.lightLevel(s -> 7),
			p -> new Level13PropBlock(p, 3, 8, 7, 13, 16, 9));
	public static final Block OUTLET = register("l13_outlet",
			Properties.of().mapColor(MapColor.SNOW).strength(0.4F).sound(SoundType.WOOD).noOcclusion().noCollision(),
			p -> new Level13PropBlock(p, 6, 3, 0, 10, 7, 1));

	// B05: Furniture, two-cell beds, and S05 4-tier openable fridge
	public static final Block FRIDGE = register("l13_fridge",
			metal(MapColor.SNOW).strength(2.5F).noOcclusion(), Level13FridgeBlock::new);
	public static final Block RESIDENT_BED = register("l13_resident_bed",
			wood(MapColor.COLOR_GREEN).strength(1.0F).noOcclusion(), p -> new LongBedBlock(p, 12, false));
	public static final Block BNTG_BED = register("l13_bntg_bed",
			wood(MapColor.COLOR_ORANGE).strength(1.0F).noOcclusion(), p -> new LongBedBlock(p, 12, false));

	public static final Block TAB_CURTAIN = register("l13_tab_curtain",
			soft(MapColor.SNOW).noOcclusion().noCollision(), p -> new Level13PropBlock(p, 0, 2, 0, 16, 15, 2));
	public static final Block SWING_LAMP = register("l13_swing_lamp",
			metal(MapColor.COLOR_BLACK).strength(0.8F).noOcclusion().lightLevel(s -> 12),
			p -> new Level13PropBlock(p, 5, 0, 4, 11, 11, 15));
	public static final Block WICKER_LAMP = register("l13_wicker_lamp",
			wood(MapColor.COLOR_YELLOW).strength(1.0F).noOcclusion().lightLevel(s -> 12),
			p -> new Level13PropBlock(p, 2, 0, 2, 14, 16, 14));
	public static final Block PLASTIC_BIN = register("l13_plastic_bin",
			Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(0.7F).sound(SoundType.WOOD).noOcclusion(),
			p -> new Level13PropBlock(p, 2, 0, 2, 14, 16, 14));
	public static final Block LAUNDRY_BASKET = register("l13_laundry_basket",
			Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(0.6F).sound(SoundType.WOOD).noOcclusion(),
			p -> new Level13PropBlock(p, 2, 0, 2, 14, 11, 14));
	public static final Block MOVING_BOX_OPEN = register("l13_moving_box_open",
			soft(MapColor.COLOR_BROWN).noOcclusion(), p -> new Level13PropBlock(p, 2, 0, 2, 14, 12, 14));
	public static final Block MOVING_BOX_CLOSED = register("l13_moving_box_closed",
			soft(MapColor.COLOR_BROWN).noOcclusion(), p -> new Level13PropBlock(p, 1, 0, 1, 15, 9, 14));
	public static final Block BLACK_SATCHEL = register("l13_black_satchel",
			soft(MapColor.COLOR_BLACK).noOcclusion(), p -> new Level13PropBlock(p, 2, 0, 5, 14, 9, 11));
	public static final Block FLOOR_SHOES = register("l13_floor_shoes",
			soft(MapColor.COLOR_BLACK).noOcclusion().noCollision(), p -> new Level13PropBlock(p, 2, 0, 3, 15, 5, 14));
	public static final Block DRAPED_SOFA = register("l13_draped_sofa",
			soft(MapColor.SNOW).strength(1.2F).noOcclusion(), p -> new Level13PropBlock(p, 0, 0, 2, 16, 15, 15));
	public static final Block MOTEL_TABLE = register("l13_motel_table",
			wood(MapColor.WOOD).strength(1.4F).noOcclusion(), p -> new Level13PropBlock(p, 1, 0, 1, 15, 12, 15));
	public static final Block TEAL_CHAIR = register("l13_teal_chair",
			wood(MapColor.COLOR_CYAN).strength(1.1F).noOcclusion(), p -> new Level13PropBlock(p, 2, 0, 2, 14, 16, 14));
	public static final Block KITCHENETTE = register("l13_kitchenette",
			metal(MapColor.SNOW).strength(2.0F).noOcclusion(), p -> new Level13PropBlock(p, 0, 0, 1, 16, 16, 15));
	public static final Block WALL_CABINET_WHITE = register("l13_wall_cabinet_white",
			wood(MapColor.SNOW).strength(1.5F).noOcclusion(), p -> new Level13PropBlock(p, 1, 2, 5, 15, 15, 16));
	public static final Block TV = register("l13_tv",
			metal(MapColor.COLOR_BROWN).strength(1.6F).noOcclusion().lightLevel(s -> s.getValue(Level13TvBlock.ON) ? 7 : 0),
			Level13TvBlock::new);
	public static final Block BATHTUB = register("l13_bathtub",
			stone(MapColor.SNOW).strength(2.0F).noOcclusion(), p -> new Level13PropBlock(p, 1, 0, 1, 15, 12, 15));
	public static final Block CHESS_BOARD = register("l13_chess_board",
			wood(MapColor.COLOR_BROWN).strength(1.2F).noOcclusion(), p -> new Level13PropBlock(p, 1, 0, 1, 15, 14, 15));
	public static final Block REALLIANCE_POSTER = register("l13_realliance_poster",
			soft(MapColor.SNOW).strength(0.3F).noOcclusion().noCollision(), p -> new Level13PropBlock(p, 2, 2, 0, 14, 14, 1));

	// Phase 1 upgrade: bathroom fixtures & 20th-century apartment staples
	public static final Block TOILET = register("l13_toilet",
			stone(MapColor.SNOW).strength(1.6F).noOcclusion(), p -> new Level13PropBlock(p, 3, 0, 2, 13, 14, 15));
	public static final Block BATH_VANITY = register("l13_bath_vanity",
			wood(MapColor.SNOW).strength(1.6F).noOcclusion(), p -> new Level13PropBlock(p, 1, 0, 1, 15, 16, 15));
	public static final Block TOWEL_RACK = register("l13_towel_rack",
			metal(MapColor.SNOW).strength(0.5F).noOcclusion().noCollision(), p -> new Level13PropBlock(p, 2, 5, 12, 14, 14, 16));
	public static final Block WARDROBE_LOWER = register("l13_wardrobe_lower",
			wood(MapColor.WOOD).strength(1.6F).noOcclusion(), p -> new Level13PropBlock(p, 1, 0, 1, 15, 16, 16));
	public static final Block WARDROBE_UPPER = register("l13_wardrobe_upper",
			wood(MapColor.WOOD).strength(1.6F).noOcclusion(), p -> new Level13PropBlock(p, 1, 0, 1, 15, 15, 16));
	public static final Block BOOKSHELF = register("l13_bookshelf",
			wood(MapColor.WOOD).strength(1.5F).noOcclusion(), p -> new Level13PropBlock(p, 1, 0, 2, 15, 16, 16));
	public static final Block MICROWAVE = register("l13_microwave",
			metal(MapColor.SNOW).strength(1.4F).noOcclusion(), p -> new Level13PropBlock(p, 2, 0, 2, 14, 15, 14));
	public static final Block RADIATOR = register("l13_radiator",
			metal(MapColor.COLOR_LIGHT_GRAY).strength(2.0F).noOcclusion(), p -> new Level13PropBlock(p, 1, 0, 11, 15, 11, 16));
	public static final Block DINETTE_TABLE = register("l13_dinette_table",
			wood(MapColor.WOOD).strength(1.4F).noOcclusion(), p -> new Level13PropBlock(p, 1, 0, 1, 15, 14, 15));

	// Phase 2 upgrade: lived-in / decade-vanished narrative details
	public static final Block MEAL_CLUTTER = register("l13_meal_clutter",
			soft(MapColor.COLOR_LIGHT_GRAY).strength(0.4F).noOcclusion().noCollision(), p -> new Level13PropBlock(p, 2, 0, 2, 14, 4, 14));
	public static final Block TIPPED_CUP = register("l13_tipped_cup",
			soft(MapColor.COLOR_ORANGE).strength(0.4F).noOcclusion().noCollision(), p -> new Level13PropBlock(p, 3, 0, 3, 13, 4, 13));
	public static final Block OLD_BOOKS_STACK = register("l13_old_books_stack",
			wood(MapColor.COLOR_BROWN).strength(0.6F).noOcclusion(), p -> new Level13PropBlock(p, 3, 0, 3, 13, 6, 13));
	public static final Block WALL_CALENDAR = register("l13_wall_calendar",
			soft(MapColor.SNOW).strength(0.3F).noOcclusion().noCollision(), p -> new Level13PropBlock(p, 3, 3, 15, 13, 14, 16));

	// Phase 3 upgrade: corridor details, public utility rooms, and clustered disaster props
	public static final Block APT_PLATE = register("l13_apt_plate",
			metal(MapColor.TERRACOTTA_YELLOW).strength(0.5F).noOcclusion().noCollision(),
			p -> new Level13PropBlock(p, 2, 5, 15, 14, 11, 16));
	public static final Block ELEVATOR_INDICATOR = register("l13_elevator_indicator",
			metal(MapColor.COLOR_GRAY).strength(0.8F).noOcclusion().noCollision().lightLevel(Level13IndicatorBlock::light),
			Level13IndicatorBlock::new);
	public static final Block FIRE_HOSE_BOX = register("l13_fire_hose_box",
			metal(MapColor.COLOR_RED).strength(1.5F).noOcclusion().noCollision(),
			p -> new Level13PropBlock(p, 2, 2, 13, 14, 14, 16));
	public static final Block TRASH_CHUTE = register("l13_trash_chute",
			metal(MapColor.COLOR_GRAY).strength(1.8F).noOcclusion().noCollision(),
			p -> new Level13PropBlock(p, 2, 1, 13, 14, 15, 16));
	public static final Block BREAKER_PANEL = register("l13_breaker_panel",
			metal(MapColor.COLOR_GRAY).strength(1.5F).noOcclusion().noCollision(),
			p -> new Level13PropBlock(p, 3, 2, 14, 13, 15, 16));
	public static final Block WASHER_DRYER = register("l13_washer_dryer",
			metal(MapColor.SNOW).strength(2.5F).noOcclusion(),
			p -> new Level13PropBlock(p, 1, 0, 1, 15, 16, 15));
	public static final Block ICE_MACHINE = register("l13_ice_machine",
			metal(MapColor.SNOW).strength(2.5F).noOcclusion().lightLevel(s -> 5),
			p -> new Level13PropBlock(p, 1, 0, 1, 15, 16, 15));
	public static final Block VENDING_MACHINE = register("l13_vending_machine",
			metal(MapColor.COLOR_CYAN).strength(2.5F).noOcclusion().lightLevel(s -> 6),
			Level13VendingBlock::new);
	public static final Block MOP_BUCKET = register("l13_mop_bucket",
			soft(MapColor.COLOR_YELLOW).strength(0.6F).noOcclusion(),
			p -> new Level13PropBlock(p, 3, 0, 3, 13, 14, 13));
	public static final Block REGISTRY_LEDGER = register("l13_registry_ledger",
			wood(MapColor.COLOR_BROWN).strength(0.5F).noOcclusion(),
			Level13LedgerBlock::new);
	public static final Block MAILBOX_BANK = register("l13_mailbox_bank",
			metal(MapColor.COLOR_LIGHT_GRAY).strength(2.2F).noOcclusion(),
			p -> new Level13PropBlock(p, 0, 0, 12, 16, 16, 16));
	public static final Block REBAR_RUBBLE = register("l13_rebar_rubble",
			stone(MapColor.COLOR_GRAY).strength(1.6F).noOcclusion(),
			p -> new Level13PropBlock(p, 1, 0, 1, 15, 11, 15));
	public static final Block RESCUE_MARK = register("l13_rescue_mark",
			soft(MapColor.COLOR_ORANGE).strength(0.2F).noOcclusion().noCollision(),
			p -> new Level13PropBlock(p, 1, 1, 15, 15, 15, 16));
	public static final Block CAUTION_TAPE = register("l13_caution_tape",
			soft(MapColor.COLOR_YELLOW).strength(0.2F).noOcclusion().noCollision(),
			p -> new Level13PropBlock(p, 0, 6, 14, 16, 13, 16));

	private Level13Blocks() {
	}

	static void register() {
		// Triggers static initialization of all l13_* blocks and items.
	}

	private static Properties stone(MapColor color) {
		return Properties.of().mapColor(color).strength(1.8F, 6.0F).sound(SoundType.STONE);
	}

	private static Properties wood(MapColor color) {
		return Properties.of().mapColor(color).strength(1.4F, 4.0F).sound(SoundType.WOOD);
	}

	private static Properties soft(MapColor color) {
		return Properties.of().mapColor(color).strength(0.8F, 2.0F).sound(SoundType.WOOL);
	}

	private static Properties metal(MapColor color) {
		return Properties.of().mapColor(color).strength(2.5F, 8.0F).sound(SoundType.METAL);
	}

	private static Block register(String name, Properties properties, Function<Properties, Block> factory) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, BackroomsMod.id(name));
		Block block = Registry.register(BuiltInRegistries.BLOCK, blockKey, factory.apply(properties.setId(blockKey)));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, BackroomsMod.id(name));
		Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey)));
		return block;
	}
}
