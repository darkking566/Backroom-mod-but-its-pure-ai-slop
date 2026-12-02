package dev.noclip.backrooms.level5;

import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.level1.Level1Items;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.object.builder.v1.block.type.BlockSetTypeBuilder;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * All Phase 1 &amp; Phase 2 blocks for Level 5 ("Terror Hotel"):
 * spotless luxury surfaces, 4-state lighting, locked room doors, 1-382 elevator exits,
 * 1920s-1930s hotel furniture, Beverly Room centerpiece, and interactive Boiler Room machinery.
 */
public final class Level5Blocks {
	static final List<Block> ALL = new ArrayList<>();

	private static final Map<Direction, VoxelShape> SCONCE_SHAPE = Level5FacingBlock.northBox(5, 3, 10, 11, 13, 16);
	private static final VoxelShape CHANDELIER_SHAPE = Block.box(1, 2, 1, 15, 16, 15);
	private static final VoxelShape CAGE_LAMP_SHAPE = Block.box(5, 9, 5, 11, 16, 11);
	private static final VoxelShape TABLE_SHAPE = Block.box(1, 0, 1, 15, 13, 15);
	private static final VoxelShape BELL_SHAPE = Block.box(5, 0, 5, 11, 5, 11);
	private static final VoxelShape PALM_SHAPE = Block.box(3, 0, 3, 13, 16, 13);

	private static final BlockSetType ROOM_DOOR_SET = BlockSetTypeBuilder.copyOf(BlockSetType.DARK_OAK)
			.openableByHand(true).register(Level5.id("hotel_room_door"));
	private static final BlockSetType IRON_DOOR_SET = BlockSetTypeBuilder.copyOf(BlockSetType.IRON)
			.openableByHand(true).register(Level5.id("boiler_iron_door"));

	// Main Hall & Beverly Room walls (clean)
	public static final Block HOTEL_DAMASK_RED = register("hotel_damask_red", wall(MapColor.COLOR_RED));
	public static final Block HOTEL_DAMASK_GREEN = register("hotel_damask_green", wall(MapColor.COLOR_GREEN));
	public static final Block HOTEL_DAMASK_CREAM = register("hotel_damask_cream", wall(MapColor.SAND));
	public static final Block HOTEL_WAINSCOT = register("hotel_wainscot", woodWall(MapColor.COLOR_BROWN));
	public static final Block HOTEL_WOOD_PANEL = register("hotel_wood_panel", woodWall(MapColor.COLOR_BROWN));
	public static final Block HOTEL_GILDED_MOLDING = register("hotel_gilded_molding", wall(MapColor.GOLD));
	public static final Block HOTEL_MARBLE_RED = register("hotel_marble_red", wall(MapColor.TERRACOTTA_RED));
	public static final Block HOTEL_MARBLE_WHITE_WALL = register("hotel_marble_white_wall", wall(MapColor.QUARTZ));
	public static final Block BEVERLY_WALL = register("beverly_wall", wall(MapColor.SAND));
	public static final Block BEVERLY_MIRROR_PANEL = register("beverly_mirror_panel",
			Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(1.5F, 4.0F).sound(SoundType.GLASS));

	// Boiler Room walls (grimy)
	public static final Block BOILER_BRICK = register("boiler_brick", stone(MapColor.COLOR_ORANGE));
	public static final Block BOILER_RIVETED_PLATE = register("boiler_riveted_plate", metal(MapColor.COLOR_GRAY));

	// Floors
	public static final Block HOTEL_CARPET_SCARLET = register("hotel_carpet_scarlet", carpet(MapColor.COLOR_RED));
	public static final Block HOTEL_CARPET_BORDER = register("hotel_carpet_border", carpet(MapColor.TERRACOTTA_RED));
	public static final Block HOTEL_CARPET_SAGE = register("hotel_carpet_sage", carpet(MapColor.COLOR_GREEN));
	public static final Block HOTEL_WALNUT_FLOOR = register("hotel_walnut_floor", woodWall(MapColor.COLOR_BROWN));
	public static final Block HOTEL_PARQUET = register("hotel_parquet", woodWall(MapColor.COLOR_BROWN));
	public static final Block HOTEL_MARBLE_WHITE = register("hotel_marble_white", wall(MapColor.QUARTZ));
	public static final Block HOTEL_MARBLE_CHECKER = register("hotel_marble_checker", wall(MapColor.STONE));
	public static final Block BEVERLY_DANCEFLOOR = register("beverly_dancefloor", woodWall(MapColor.GOLD));
	public static final Block BOILER_CONCRETE = register("boiler_concrete", stone(MapColor.COLOR_GRAY));
	public static final Block BOILER_GREEN_WALKWAY = register("boiler_green_walkway", metal(MapColor.COLOR_GREEN));

	// Ceilings
	public static final Block HOTEL_CEILING_OCHRE = register("hotel_ceiling_ochre", wall(MapColor.TERRACOTTA_ORANGE));
	public static final Block HOTEL_BEAM_PAINTED = register("hotel_beam_painted", woodWall(MapColor.GOLD),
			Level5AxisBlock::new);
	public static final Block HOTEL_COFFER = register("hotel_coffer", woodWall(MapColor.GOLD));
	public static final Block BEVERLY_CEILING_GOLD = register("beverly_ceiling_gold", wall(MapColor.GOLD));
	public static final Block BEVERLY_SKYLIGHT = register("beverly_skylight",
			Properties.of().mapColor(MapColor.QUARTZ).strength(1.2F).sound(SoundType.GLASS).lightLevel(s -> 12));
	public static final Block BOILER_CEILING_SLAB = register("boiler_ceiling_slab", stone(MapColor.STONE));

	// Pipes, railings, and architectural details
	public static final Block BOILER_PIPE_LAGGED = register("boiler_pipe_lagged", pipe(MapColor.SAND),
			p -> new Level5PipeBlock(p, 5.0));
	public static final Block BOILER_PIPE_RUST = register("boiler_pipe_rust", pipe(MapColor.TERRACOTTA_ORANGE),
			p -> new Level5PipeBlock(p, 4.0));
	public static final Block BOILER_PIPE_GAS = register("boiler_pipe_gas", pipe(MapColor.COLOR_YELLOW),
			p -> new Level5PipeBlock(p, 3.0));
	public static final Block BOILER_PIPE_LEAK = register("boiler_pipe_leak", pipe(MapColor.TERRACOTTA_ORANGE),
			LeakingPipeBlock::new);
	public static final Block BOILER_RAILING = register("boiler_railing",
			Properties.of().mapColor(MapColor.COLOR_BLACK).strength(2.5F, 6.0F).sound(SoundType.METAL).noOcclusion(),
			Level5BarsBlock::new);
	public static final Block BOILER_FLOOR_GRATE = register("boiler_floor_grate",
			Properties.of().mapColor(MapColor.METAL).strength(2.5F, 6.0F).sound(SoundType.METAL).noOcclusion()
					.isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false),
			TransparentBlock::new);
	public static final Block HOTEL_BRASS_GATE = register("hotel_brass_gate",
			Properties.of().mapColor(MapColor.GOLD).strength(3.0F, 6.0F).sound(SoundType.METAL).noOcclusion(),
			Level5BarsBlock::new);
	public static final Block HOTEL_ARCHED_GLASS = register("hotel_arched_glass",
			Properties.of().mapColor(MapColor.SNOW).strength(1.2F).sound(SoundType.GLASS).noOcclusion()
					.isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false).lightLevel(s -> 4),
			TransparentBlock::new);

	// Doors & Exits
	public static final Block HOTEL_ROOM_DOOR = register("hotel_room_door",
			Properties.of().mapColor(MapColor.COLOR_BROWN).strength(2.5F).sound(SoundType.WOOD).noOcclusion()
					.pushReaction(PushReaction.DESTROY),
			p -> new Level5RoomDoorBlock(ROOM_DOOR_SET, p));
	public static final Block BOILER_IRON_DOOR = register("boiler_iron_door",
			Properties.of().mapColor(MapColor.METAL).strength(3.5F, 8.0F).sound(SoundType.METAL).noOcclusion()
					.pushReaction(PushReaction.DESTROY),
			p -> new DoorBlock(IRON_DOOR_SET, p));
	public static final Block HOTEL_STAIRWELL_4 = register("hotel_stairwell_4",
			unbreakable(MapColor.COLOR_BROWN, SoundType.WOOD),
			p -> new Level5ExitBlock(p, Level5Exit.STAIRS_4));
	public static final Block HOTEL_ELEVATOR_3 = register("hotel_elevator_3",
			unbreakable(MapColor.GOLD, SoundType.METAL).lightLevel(s -> 4),
			p -> new Level5ExitBlock(p, Level5Exit.ELEVATOR_3));

	public static final Block HOTEL_MEG_SIGN = register("hotel_meg_sign", woodWall(MapColor.COLOR_BLUE));

	// Phase 2 carryable furniture (in KEEP)
	public static final Block HOTEL_CHESTERFIELD = register("hotel_chesterfield",
			woodWall(MapColor.COLOR_RED).noOcclusion(),
			p -> new Level5BlenderPropBlock(p, 3, 1, 15));
	public static final Block HOTEL_PEDESTAL_TABLE = register("hotel_pedestal_table",
			woodWall(MapColor.COLOR_BROWN).noOcclusion(),
			p -> shaped(p, TABLE_SHAPE));
	public static final Block HOTEL_BRASS_BED = register("hotel_brass_bed",
			woodWall(MapColor.COLOR_RED).noOcclusion(),
			p -> new Level5BigBlock(p, 2, 3, 9));
	public static final Block HOTEL_WRITING_DESK = register("hotel_writing_desk",
			woodWall(MapColor.COLOR_BROWN).noOcclusion(),
			p -> new Level5FacingBlock(p, Level5FacingBlock.northBox(0, 0, 2, 16, 14, 14)));
	public static final Block HOTEL_WARDROBE = register("hotel_wardrobe",
			woodWall(MapColor.COLOR_BROWN).noOcclusion(),
			p -> new Level5BigBlock(p, 2, 1, 32));
	public static final Block HOTEL_PHONOGRAPH = register("hotel_phonograph",
			woodWall(MapColor.GOLD).noOcclusion(),
			PhonographBlock::new);

	// Phase 2 interactive & decorative props
	public static final Block HOTEL_FRONT_DESK = register("hotel_front_desk",
			woodWall(MapColor.COLOR_BROWN).noOcclusion(),
			p -> new Level5BigBlock(p, 3, 1, 15));
	public static final Block HOTEL_SERVICE_BELL = register("hotel_service_bell",
			metal(MapColor.GOLD).strength(0.8F).noOcclusion(),
			ServiceBellBlock::new);
	public static final Block HOTEL_LUGGAGE_CART = register("hotel_luggage_cart",
			metal(MapColor.GOLD).noOcclusion(),
			p -> new Level5BigBlock(p, 1, 2, 32));
	public static final Block HOTEL_GRANDFATHER_CLOCK = register("hotel_grandfather_clock",
			woodWall(MapColor.COLOR_BROWN).noOcclusion().lightLevel(s -> 3),
			p -> new Level5BlenderPropBlock(p, 1, 1, 32));
	public static final Block HOTEL_PORTRAIT = register("hotel_portrait",
			woodWall(MapColor.GOLD).noOcclusion().noCollision(),
			p -> new Level5FacingBlock(p, Level5FacingBlock.northBox(1, 1, 14, 15, 15, 16)));
	public static final Block BEVERLY_MAHJONG_TABLE = register("beverly_mahjong_table",
			unbreakable(MapColor.COLOR_GREEN, SoundType.WOOD).noOcclusion(),
			MahjongTableBlock::new);
	public static final Block BEVERLY_SILVER_PLAQUE = register("beverly_silver_plaque",
			metal(MapColor.SNOW).strength(1.0F).noOcclusion().noCollision(),
			p -> new Level5FacingBlock(p, Level5FacingBlock.northBox(2, 5, 14.5, 14, 11, 16)));

	// Phase 2 Boiler Room machinery (upgraded to full multi-block machines)
	public static final Block BOILER_HORIZONTAL = register("boiler_horizontal",
			metal(MapColor.COLOR_CYAN).noOcclusion(),
			p -> new Level5BigBlock(p, 2, 1, 30));
	public static final Block BOILER_FURNACE = register("boiler_furnace",
			metal(MapColor.COLOR_ORANGE).noOcclusion().lightLevel(s -> 11),
			p -> new Level5BigBlock(p, 2, 1, 30));
	public static final Block BOILER_HANDWHEEL = register("boiler_handwheel",
			metal(MapColor.COLOR_BLACK).strength(1.5F).noOcclusion(),
			HandwheelBlock::new);

	// Phase 3 iconic hotel props & face-in-wallpaper anomaly
	public static final Block HOTEL_DAMASK_FACE = register("hotel_damask_face", woodWall(MapColor.COLOR_RED));
	public static final Block HOTEL_GRAND_PIANO = register("hotel_grand_piano",
			woodWall(MapColor.COLOR_BLACK).noOcclusion(),
			p -> new Level5BigBlock(p, 2, 2, 16));
	public static final Block HOTEL_BILLIARD_TABLE = register("hotel_billiard_table",
			woodWall(MapColor.COLOR_GREEN).noOcclusion(),
			p -> new Level5BigBlock(p, 2, 3, 14));
	public static final Block HOTEL_CLAWFOOT_TUB = register("hotel_clawfoot_tub",
			metal(MapColor.SNOW).noOcclusion(),
			p -> new Level5BigBlock(p, 1, 2, 13));

	// Phase 3 large-hall furniture & Boiler Room hive growth
	public static final Block HOTEL_BOOKCASE = register("hotel_bookcase", woodWall(MapColor.COLOR_BROWN),
			p -> new Level5FacingBlock(p, Level5FacingBlock.full()));
	public static final Block HOTEL_DINING_TABLE = register("hotel_dining_table",
			woodWall(MapColor.SNOW).noOcclusion(),
			p -> new Level5BigBlock(p, 2, 2, 14));
	public static final Block HOTEL_DINING_CHAIR = register("hotel_dining_chair",
			woodWall(MapColor.COLOR_BROWN).noOcclusion(),
			p -> new Level5FacingBlock(p, Level5FacingBlock.northBox(3, 0, 3, 13, 15, 13)));
	public static final Block HOTEL_BAR_COUNTER = register("hotel_bar_counter",
			woodWall(MapColor.COLOR_BROWN).noOcclusion(),
			p -> new Level5FacingBlock(p, Level5FacingBlock.northBox(0, 0, 0, 16, 16, 14)));
	public static final Block HOTEL_POTTED_PALM = register("hotel_potted_palm",
			woodWall(MapColor.COLOR_GREEN).noOcclusion(),
			p -> new Level5BigBlock(p, 1, 1, 32));
	public static final Block BOILER_MOTH_NEST = register("boiler_moth_nest",
			Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(1.0F, 2.0F).sound(SoundType.HONEY_BLOCK).speedFactor(0.55F));

	// Phase 4 POI fixtures & unbreakable safes
	public static final Block HOTEL_BREAKFAST_CART = register("hotel_breakfast_cart",
			metal(MapColor.SNOW).noOcclusion(),
			p -> new Level5FacingBlock(p, Level5FacingBlock.northBox(1, 0, 1, 15, 14, 15)));
	public static final Block HOTEL_SUITCASE = register("hotel_suitcase",
			woodWall(MapColor.COLOR_BROWN).noOcclusion(),
			p -> new Level5FacingBlock(p, Level5FacingBlock.northBox(2, 0, 4, 14, 8, 12)));
	public static final Block HOTEL_ROTARY_PHONE = register("hotel_rotary_phone",
			metal(MapColor.COLOR_BLACK).strength(1.0F).noOcclusion(),
			p -> new Level5FacingBlock(p, Level5FacingBlock.northBox(4, 0, 4, 12, 8, 12)));
	public static final Block HOTEL_ROOM_SAFE = register("hotel_room_safe",
			unbreakable(MapColor.COLOR_GRAY, SoundType.METAL).noOcclusion(),
			p -> new Level5FacingBlock(p, Level5FacingBlock.northBox(2, 0, 2, 14, 14, 14)));
	public static final Block HOTEL_BANKER_LAMP = register("hotel_banker_lamp",
			woodWall(MapColor.COLOR_GREEN).noOcclusion().lightLevel(s -> 10),
			p -> new Level5FacingBlock(p, Level5FacingBlock.northBox(4, 0, 4, 12, 11, 12)));
	public static final Block HOTEL_MAP_TABLE = register("hotel_map_table",
			woodWall(MapColor.COLOR_BROWN).noOcclusion(),
			p -> new Level5BigBlock(p, 2, 1, 14));
	public static final Block BOILER_TOOLBENCH = register("boiler_toolbench",
			metal(MapColor.COLOR_GRAY).noOcclusion(),
			p -> new Level5BigBlock(p, 2, 1, 15));
	public static final Block BOILER_LOCKER = register("boiler_locker",
			metal(MapColor.COLOR_GRAY).noOcclusion(),
			p -> new Level5FacingBlock(p, Level5FacingBlock.northBox(1, 0, 2, 15, 16, 15)));

	// 4-state lighting fixtures (lit / dim / flicker / broken)
	public static final Block HOTEL_SCONCE_LIT = register("hotel_sconce_lit", fixture(12),
			p -> new Level5FacingBlock(p, SCONCE_SHAPE));
	public static final Block HOTEL_SCONCE_DIM = register("hotel_sconce_dim", fixture(6),
			p -> new Level5FacingBlock(p, SCONCE_SHAPE));
	public static final Block HOTEL_SCONCE_FLICKER = register("hotel_sconce_flicker", fixture(8),
			p -> new Level5FacingBlock(p, SCONCE_SHAPE));
	public static final Block HOTEL_SCONCE_BROKEN = register("hotel_sconce_broken", fixture(0),
			p -> new Level5FacingBlock(p, SCONCE_SHAPE));

	public static final Block HOTEL_CHANDELIER_IRON_LIT = register("hotel_chandelier_iron_lit", fixture(14),
			p -> shaped(p, CHANDELIER_SHAPE));
	public static final Block HOTEL_CHANDELIER_IRON_DIM = register("hotel_chandelier_iron_dim", fixture(7),
			p -> shaped(p, CHANDELIER_SHAPE));
	public static final Block HOTEL_CHANDELIER_IRON_FLICKER = register("hotel_chandelier_iron_flicker", fixture(9),
			p -> shaped(p, CHANDELIER_SHAPE));
	public static final Block HOTEL_CHANDELIER_IRON_BROKEN = register("hotel_chandelier_iron_broken", fixture(0),
			p -> shaped(p, CHANDELIER_SHAPE));

	public static final Block BOILER_CAGE_LAMP_LIT = register("boiler_cage_lamp_lit", fixture(11),
			p -> shaped(p, CAGE_LAMP_SHAPE));
	public static final Block BOILER_CAGE_LAMP_DIM = register("boiler_cage_lamp_dim", fixture(5),
			p -> shaped(p, CAGE_LAMP_SHAPE));
	public static final Block BOILER_CAGE_LAMP_FLICKER = register("boiler_cage_lamp_flicker", fixture(7),
			p -> shaped(p, CAGE_LAMP_SHAPE));
	public static final Block BOILER_CAGE_LAMP_BROKEN = register("boiler_cage_lamp_broken", fixture(0),
			p -> shaped(p, CAGE_LAMP_SHAPE));

	// Realistic hotel back-of-house, kitchen, restroom & laundry architecture (128px labPBR)
	public static final Block HOTEL_TILE_WHITE = register("hotel_tile_white", wall(MapColor.QUARTZ));
	public static final Block HOTEL_TILE_WAINSCOT = register("hotel_tile_wainscot", wall(MapColor.COLOR_GREEN));
	public static final Block HOTEL_KITCHEN_FLOOR = register("hotel_kitchen_floor", stone(MapColor.TERRACOTTA_RED));
	public static final Block HOTEL_SERVICE_WALL = register("hotel_service_wall", wall(MapColor.COLOR_LIGHT_GRAY));
	public static final Block HOTEL_TERRAZZO_FLOOR = register("hotel_terrazzo_floor", stone(MapColor.COLOR_LIGHT_GRAY));
	public static final Block HOTEL_FREEZER_WALL = register("hotel_freezer_wall", metal(MapColor.ICE));
	public static final Block HOTEL_HANGING_SHEET = register("hotel_hanging_sheet",
			carpet(MapColor.SNOW).noOcclusion().noCollision(),
			p -> new Level5FacingBlock(p, Level5FacingBlock.northBox(0, 0, 7, 16, 16, 9)));
	public static final Block HOTEL_KEY_RACK = register("hotel_key_rack",
			woodWall(MapColor.COLOR_BROWN).noOcclusion(),
			p -> new Level5FacingBlock(p, Level5FacingBlock.northBox(0, 0, 11, 16, 16, 16)));
	public static final Block HOTEL_STAFF_SIGN = register("hotel_staff_sign",
			metal(MapColor.GOLD).strength(1.0F).noOcclusion().noCollision(),
			p -> new Level5FacingBlock(p, Level5FacingBlock.northBox(2, 4, 14.5, 14, 12, 16)));
	public static final Block HOTEL_BULKHEAD_LAMP = register("hotel_bulkhead_lamp", fixture(11),
			p -> new Level5FacingBlock(p, Level5FacingBlock.northBox(4, 4, 11, 12, 12, 16)));

	// Realistic hotel 3D Blender multi-block props (rendered via Level5PropRenderer)
	public static final Block HOTEL_HOUSEKEEPING_CART = register("hotel_housekeeping_cart",
			woodWall(MapColor.COLOR_BROWN).noOcclusion(),
			p -> new Level5BlenderPropBlock(p, 1, 2, 24));
	public static final Block HOTEL_LINEN_SHELF = register("hotel_linen_shelf",
			woodWall(MapColor.COLOR_BROWN).noOcclusion(),
			p -> new Level5BlenderPropBlock(p, 2, 1, 32));
	public static final Block HOTEL_KITCHEN_STOVE = register("hotel_kitchen_stove",
			metal(MapColor.COLOR_BLACK).noOcclusion().lightLevel(s -> 5),
			p -> new Level5BlenderPropBlock(p, 2, 1, 28));
	public static final Block HOTEL_PREP_ISLAND = register("hotel_prep_island",
			metal(MapColor.METAL).noOcclusion(),
			p -> new Level5BlenderPropBlock(p, 2, 1, 16));
	public static final Block HOTEL_DUMBWAITER = register("hotel_dumbwaiter",
			woodWall(MapColor.COLOR_BROWN).noOcclusion().lightLevel(s -> 3),
			p -> new Level5BlenderPropBlock(p, 1, 1, 32));
	public static final Block HOTEL_VINTAGE_WASHER = register("hotel_vintage_washer",
			metal(MapColor.QUARTZ).noOcclusion(),
			p -> new Level5BlenderPropBlock(p, 2, 1, 24));
	public static final Block HOTEL_VANITY_SINK = register("hotel_vanity_sink",
			wall(MapColor.QUARTZ).noOcclusion(),
			p -> new Level5BlenderPropBlock(p, 1, 1, 16));
	public static final Block HOTEL_VINTAGE_TOILET = register("hotel_vintage_toilet",
			wall(MapColor.SNOW).noOcclusion(),
			p -> new Level5BlenderPropBlock(p, 1, 1, 16));
	public static final Block HOTEL_SWITCHBOARD = register("hotel_switchboard",
			woodWall(MapColor.COLOR_BROWN).noOcclusion().lightLevel(s -> 5),
			p -> new Level5BlenderPropBlock(p, 2, 1, 24));

	public static final BlockEntityType<Level5PropBlockEntity> PROP_BLOCK_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE,
			Level5.id("hotel_prop_entity"),
			FabricBlockEntityTypeBuilder.create(Level5PropBlockEntity::new,
					HOTEL_CHESTERFIELD, HOTEL_GRANDFATHER_CLOCK, HOTEL_PHONOGRAPH, BEVERLY_MAHJONG_TABLE,
					HOTEL_HOUSEKEEPING_CART, HOTEL_LINEN_SHELF, HOTEL_KITCHEN_STOVE, HOTEL_PREP_ISLAND,
					HOTEL_DUMBWAITER, HOTEL_VINTAGE_WASHER, HOTEL_VANITY_SINK, HOTEL_VINTAGE_TOILET,
					HOTEL_SWITCHBOARD).build());

	private Level5Blocks() {
	}

	static void register() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS).register(output -> ALL.forEach(output::accept));
	}

	private static Block shaped(Properties properties, VoxelShape shape) {
		return new Block(properties) {
			@Override
			protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
				return shape;
			}
		};
	}

	private static Properties carpet(MapColor color) {
		return Properties.of().mapColor(color).strength(0.8F).sound(SoundType.WOOL);
	}

	private static Properties wall(MapColor color) {
		return Properties.of().mapColor(color).strength(1.6F, 4.0F).sound(SoundType.STONE);
	}

	private static Properties woodWall(MapColor color) {
		return Properties.of().mapColor(color).strength(1.8F, 4.0F).sound(SoundType.WOOD);
	}

	private static Properties stone(MapColor color) {
		return Properties.of().mapColor(color).strength(2.2F, 6.0F).sound(SoundType.STONE);
	}

	private static Properties metal(MapColor color) {
		return Properties.of().mapColor(color).strength(3.0F, 6.0F).sound(SoundType.METAL);
	}

	private static Properties pipe(MapColor color) {
		return Properties.of().mapColor(color).strength(2.2F, 6.0F).sound(SoundType.METAL).noOcclusion();
	}

	private static Properties fixture(int light) {
		return Properties.of().mapColor(MapColor.GOLD).strength(0.5F).sound(SoundType.GLASS)
				.noOcclusion().noCollision().lightLevel(s -> light);
	}

	private static Properties unbreakable(MapColor color, SoundType sound) {
		return Properties.of().mapColor(color).strength(-1.0F, 3600000.0F).noLootTable().sound(sound).pushReaction(PushReaction.BLOCK);
	}

	private static Block register(String name, Properties properties) {
		return register(name, properties, Block::new);
	}

	private static <T extends Block> T register(String name, Properties properties, Function<Properties, T> factory) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, Level5.id(name));
		T block = Registry.register(BuiltInRegistries.BLOCK, blockKey, factory.apply(properties.setId(blockKey)));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, Level5.id(name));
		Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		ALL.add(block);
		return block;
	}

	private static final class PhonographBlock extends Level5FacingBlock implements EntityBlock {
		PhonographBlock(Properties properties) {
			super(properties, Level5FacingBlock.northBox(3, 0, 3, 13, 15, 13));
		}

		@Override
		protected RenderShape getRenderShape(BlockState state) {
			return RenderShape.INVISIBLE;
		}

		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
			return new Level5PropBlockEntity(pos, state);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (player instanceof ServerPlayer sp) {
				level.playSound(null, pos, SoundEvents.NOTE_BLOCK_HARP.value(), SoundSource.BLOCKS, 0.85F, 0.9F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.phonograph_toggle"));
			}
			return InteractionResult.SUCCESS;
		}
	}

	private static final class MahjongTableBlock extends Block implements EntityBlock {
		MahjongTableBlock(Properties properties) {
			super(properties);
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return TABLE_SHAPE;
		}

		@Override
		protected RenderShape getRenderShape(BlockState state) {
			return RenderShape.INVISIBLE;
		}

		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
			return new Level5PropBlockEntity(pos, state);
		}
	}

	private static final class ServiceBellBlock extends Block {
		private static final Map<UUID, Integer> COOLDOWNS = ServerState.track(new HashMap<>());

		ServiceBellBlock(Properties properties) {
			super(properties);
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return BELL_SHAPE;
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
				level.playSound(null, pos, Level5Sounds.SERVICE_BELL, SoundSource.BLOCKS, 0.95F, 1.0F);
				int now = sl.getServer().getTickCount();
				int readyAt = COOLDOWNS.getOrDefault(sp.getUUID(), 0);
				if (now < readyAt) return InteractionResult.SUCCESS;
				COOLDOWNS.put(sp.getUUID(), now + 20 * 15);
				if (Level5RoomDoorBlock.unlockNearest(sl, pos, 24)) {
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.bell_unlocked"));
				} else {
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.bell_no_door"));
				}
			}
			return InteractionResult.SUCCESS;
		}
	}

	private static final class HandwheelBlock extends Level5FacingBlock {
		HandwheelBlock(Properties properties) {
			super(properties, Level5FacingBlock.northBox(2, 2, 12, 14, 14, 16));
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
				boolean safe = Level5Items.hasHeatGloves(player) || Level5Events.isHeatProtected(sp);
				if (safe) {
					ItemStack main = player.getMainHandItem();
					ItemStack off = player.getOffhandItem();
					if (!player.isCreative()) {
						if (main.is(Level5Items.BOILER_HEAT_GLOVES)) main.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
						else if (off.is(Level5Items.BOILER_HEAT_GLOVES)) off.hurtAndBreak(1, player, EquipmentSlot.OFFHAND);
					}
					sl.playSound(null, pos, Level5Sounds.STEAM_HISS, SoundSource.BLOCKS, 0.75F, 0.95F);
					sl.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.25, 0.25, 0.25, 0.02);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.valve_turned"));
				} else {
					sl.playSound(null, pos, Level5Sounds.STEAM_HISS, SoundSource.BLOCKS, 0.85F, 1.15F);
					sp.hurtServer(sl, sl.damageSources().onFire(), 2.0F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.valve_hot"));
				}
			}
			return InteractionResult.SUCCESS;
		}
	}

	static final class LeakingPipeBlock extends Level5PipeBlock {
		static final IntegerProperty USES = IntegerProperty.create("uses", 0, 2);

		LeakingPipeBlock(Properties properties) {
			super(properties, 4.0);
			registerDefaultState(defaultBlockState().setValue(USES, 2));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(USES);
		}

		@Override
		public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
			if (state.getValue(USES) > 0 && random.nextInt(3) == 0) {
				level.addParticle(ParticleTypes.DRIPPING_WATER,
						pos.getX() + 0.3 + random.nextDouble() * 0.4,
						pos.getY() + 0.2,
						pos.getZ() + 0.3 + random.nextDouble() * 0.4,
						0, 0, 0);
			}
		}

		@Override
		protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
				Player player, InteractionHand hand, BlockHitResult hit) {
			if (!stack.is(Items.GLASS_BOTTLE)) {
				return InteractionResult.TRY_WITH_EMPTY_HAND;
			}
			if (!level.isClientSide() && level instanceof ServerLevel sl) {
				int uses = state.getValue(USES);
				if (uses <= 0) {
					if (player instanceof ServerPlayer sp) {
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.pipe_empty"));
					}
					return InteractionResult.SUCCESS;
				}
				sl.setBlock(pos, state.setValue(USES, uses - 1), Block.UPDATE_CLIENTS);
				if (!player.isCreative()) stack.shrink(1);
				ItemStack filled = new ItemStack(Level1Items.ALMOND_WATER);
				if (!player.getInventory().add(filled)) {
					player.drop(filled, false);
				}
				sl.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.85F, 1.0F);
				if (player instanceof ServerPlayer sp) {
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.pipe_filled", uses - 1));
				}
			}
			return InteractionResult.SUCCESS;
		}
	}
}
