package dev.noclip.backrooms.level2;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.type.BlockSetTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class Level2Blocks {
	static final List<Block> ALL = new ArrayList<>();

	private static final VoxelShape[] FIXTURE = Level2AxisBlock.turned(0, 10, 4.5, 16, 16, 11.5);
	private static final VoxelShape[] BULB = Level2AxisBlock.turned(5, 4, 5, 11, 16, 11);
	private static final VoxelShape DRUM = Block.box(2.5, 0, 2.5, 13.5, 15, 13.5);
	private static final VoxelShape SCRAP = Block.box(1, 0, 1, 15, 6, 15);
	private static final VoxelShape TOOLBOX_SHAPE = Block.box(2, 0, 4, 14, 7.5, 12);
	private static final VoxelShape REEL_SHAPE = Block.box(2, 0, 2, 14, 12, 14);
	private static final VoxelShape LUMBER_SHAPE = Block.box(1, 0, 1, 15, 8.5, 15);
	private static final Map<Direction, VoxelShape> STANDARD_PIPES_SHAPE = Level2BankBlock.facing(
			new double[] {0, 1.5, 1.5, 16, 6.5, 6.5},
			new double[] {0, 9, 2.5, 16, 14, 7.5},
			new double[] {7.5, 0, 0, 8.5, 16, 1},
			new double[] {7.5, 6.5, 1, 8.5, 7.5, 4}
	);
	private static final Map<Direction, VoxelShape> VALVE_PIPES_SHAPE = Level2BankBlock.facing(
			new double[] {0, 1.5, 1.5, 16, 6.5, 6.5},
			new double[] {0, 9, 2.5, 16, 14, 7.5},
			new double[] {7.5, 0, 0, 8.5, 16, 1},
			new double[] {7.5, 6.5, 1, 8.5, 7.5, 4},
			new double[] {7.5, 10.5, 7.5, 8.5, 11.5, 11},
			new double[] {5, 8, 11, 11, 14, 12}
	);
	private static final Map<Direction, VoxelShape> BLUE_LIGHT_PIPES_SHAPE = Level2BankBlock.facing(
			new double[] {0, 1.5, 1.5, 16, 6.5, 6.5},
			new double[] {0, 9, 2.5, 16, 14, 7.5},
			new double[] {7.5, 0, 0, 8.5, 16, 1},
			new double[] {7.5, 6.5, 1, 8.5, 7.5, 4},
			new double[] {2.5, 6.5, 6.5, 4.5, 8.5, 8.5},
			new double[] {11.5, 6.5, 6.5, 13.5, 8.5, 8.5}
	);
	private static final Map<Direction, VoxelShape> SMALL_PIPES_SHAPE = Level2BankBlock.facing(
			new double[] {0, 2, 1, 16, 4.5, 3.5},
			new double[] {0, 6, 2, 16, 8, 4},
			new double[] {0, 10, 1, 16, 13, 4},
			new double[] {7.5, 0, 0, 8.5, 16, 1}
	);
	private static final Map<Direction, VoxelShape> CONDUIT_TRAY_SHAPE = Level2BankBlock.facing(
			new double[] {0, 5, 0, 16, 9, 11},
			new double[] {3, 9, 0, 4, 12, 1},
			new double[] {12, 9, 0, 13, 12, 1}
	);
	private static final Map<Direction, VoxelShape> BIG_PIPE_SHAPE = Level2BankBlock.facing(
			new double[] {0, 2.5, 1.5, 16, 13.5, 12.5},
			new double[] {7, 0, 3, 9, 2.5, 11}
	);

	private static final BlockSetType STEEL = BlockSetTypeBuilder.copyOf(BlockSetType.IRON).openableByHand(true).register(Level2.id("steel"));
	private static final BlockSetType STEEL_LOCKED = BlockSetTypeBuilder.copyOf(BlockSetType.IRON).register(Level2.id("steel_locked"));

	// The tunnels
	public static final Block UTILITY_WALL = register("utility_wall", concrete(MapColor.QUARTZ));
	public static final Block STAINED_UTILITY_WALL = register("stained_utility_wall", concrete(MapColor.QUARTZ));
	public static final Block MUDDY_BRICK_WALL = register("muddy_brick_wall", brick(MapColor.DIRT));
	public static final Block BLACK_BRICK_WALL = register("black_brick_wall", brick(MapColor.COLOR_BLACK));
	public static final Block PAINTED_BRICK_WALL = register("painted_brick_wall", brick(MapColor.SNOW));
	public static final Block UTILITY_FLOOR = register("utility_floor", concrete(MapColor.STONE));
	public static final Block DEBRIS_UTILITY_FLOOR = register("debris_utility_floor", concrete(MapColor.STONE));
	public static final Block DAMP_UTILITY_FLOOR = register("damp_utility_floor", concrete(MapColor.STONE));
	public static final Block UTILITY_CEILING = register("utility_ceiling", concrete(MapColor.COLOR_GRAY));
	public static final Block VOID_CONCRETE = register("void_concrete", concrete(MapColor.COLOR_BLACK));

	// The pipe banks, bottom to top
	public static final Block INSULATED_PIPE = register("insulated_pipe", pipe(MapColor.SAND), p -> new Level2BankBlock(p, Level2BankBlock.Effect.NONE, BIG_PIPE_SHAPE));
	public static final Block GREEN_PIPE = register("green_pipe", pipe(MapColor.COLOR_LIGHT_GREEN), p -> new Level2BankBlock(p, Level2BankBlock.Effect.NONE, BIG_PIPE_SHAPE));
	public static final Block STEEL_PIPES = register("steel_pipes", pipe(MapColor.METAL), p -> new Level2BankBlock(p, Level2BankBlock.Effect.NONE, STANDARD_PIPES_SHAPE));
	public static final Block VALVE_PIPES = register("valve_pipes", pipe(MapColor.METAL), p -> new Level2BankBlock(p, Level2BankBlock.Effect.NONE, VALVE_PIPES_SHAPE));
	public static final Block LEAKING_PIPES = register("leaking_pipes", pipe(MapColor.METAL), p -> new Level2BankBlock(p, Level2BankBlock.Effect.LEAK, STANDARD_PIPES_SHAPE));
	public static final Block STEAM_PIPES = register("steam_pipes", pipe(MapColor.METAL), p -> new Level2BankBlock(p, Level2BankBlock.Effect.STEAM, STANDARD_PIPES_SHAPE));
	public static final Block BLUE_LIGHT_PIPES = register("blue_light_pipes", pipe(MapColor.COLOR_BLUE).lightLevel(state -> 5),
			p -> new Level2BankBlock(p, Level2BankBlock.Effect.NONE, BLUE_LIGHT_PIPES_SHAPE));
	public static final Block CONDUIT_TRAY = register("conduit_tray", pipe(MapColor.COLOR_GRAY), p -> new Level2BankBlock(p, Level2BankBlock.Effect.NONE, CONDUIT_TRAY_SHAPE));
	public static final Block SMALL_PIPES = register("small_pipes", pipe(MapColor.METAL), p -> new Level2BankBlock(p, Level2BankBlock.Effect.NONE, SMALL_PIPES_SHAPE));
	public static final Block MACHINE_CABINET = register("machine_cabinet", machine(), p -> new Level2FacingBlock(p, true));
	public static final Block MACHINE_PANEL = register("machine_panel", machine(), p -> new Level2FacingBlock(p, true));

	/** The Zero Boiler's windows: dark until it is lit. */
	public static final Block FURNACE_WINDOW = register("furnace_window",
			machine().lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 15 : 0), FurnaceWindow::new);

	private static final class FurnaceWindow extends Block {
		FurnaceWindow(Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.LIT, false));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(BlockStateProperties.LIT);
		}
	}

	// Lights
	public static final Block BROKEN_UTILITY_LIGHT = register("broken_utility_light", fixture(0), p -> new Level2AxisBlock(p, FIXTURE[0], FIXTURE[1]));
	public static final Block UTILITY_LIGHT = register("utility_light", fixture(12), p -> new Level2LightBlock(p, FIXTURE, () -> BROKEN_UTILITY_LIGHT));
	public static final Block WARM_UTILITY_LIGHT = register("warm_utility_light", fixture(11), p -> new Level2LightBlock(p, FIXTURE, () -> BROKEN_UTILITY_LIGHT));
	public static final Block BROKEN_CAGED_BULB = register("broken_caged_bulb", fixture(0), p -> new Level2AxisBlock(p, BULB[0], BULB[1]));
	public static final Block CAGED_BULB = register("caged_bulb", fixture(11), p -> new Level2LightBlock(p, BULB, () -> BROKEN_CAGED_BULB));
	public static final Block EMERGENCY_LIGHT = register("emergency_light", fixture(7), p -> new Level2LightBlock(p, BULB, () -> BROKEN_CAGED_BULB));

	// Doors into rooms
	public static final Block STEEL_DOOR = register("steel_door", door(5.0F), p -> new Level2DoorBlock(STEEL, p, false));
	public static final Block LOCKED_STEEL_DOOR = register("locked_steel_door", door(25.0F), p -> new Level2DoorBlock(STEEL_LOCKED, p, true));

	// What lies around in the rooms
	public static final Block WOODEN_CRATE = register("wooden_crate", Properties.of().mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD));
	public static final Block OIL_DRUM = register("oil_drum", Properties.of().mapColor(MapColor.COLOR_GRAY).strength(2.5F)
			.sound(SoundType.METAL).noOcclusion(), p -> new Level2ShapedBlock(p, DRUM));
	public static final Block SCRAP_HEAP = register("scrap_heap", Properties.of().mapColor(MapColor.METAL).strength(1.0F)
			.sound(SoundType.CHAIN).noOcclusion(), p -> new Level2ShapedBlock(p, SCRAP));
	public static final Block TOOLBOX = register("toolbox", Properties.of().mapColor(MapColor.COLOR_RED).strength(1.5F)
			.sound(SoundType.METAL).noOcclusion(), p -> new Level2ShapedBlock(p, TOOLBOX_SHAPE));
	public static final Block CABLE_REEL = register("cable_reel", Properties.of().mapColor(MapColor.WOOD).strength(1.8F)
			.sound(SoundType.WOOD).noOcclusion(), p -> new Level2ShapedBlock(p, REEL_SHAPE));
	public static final Block LUMBER_STACK = register("lumber_stack", Properties.of().mapColor(MapColor.WOOD).strength(1.6F)
			.sound(SoundType.WOOD).noOcclusion(), p -> new Level2ShapedBlock(p, LUMBER_SHAPE));

	/** Spray-painted marks earlier wanderers left near the standard exits. */
	public static final Block WANDERER_MARK = register("wanderer_mark", Properties.of().mapColor(MapColor.COLOR_RED).strength(0.2F)
			.noLootTable().sound(SoundType.WOOL).noCollision().noOcclusion(), Level2MarkBlock::new);

	/** Windows at the ends of dead-end tunnels, bright as day. Do not go near them (see Level2Windows). */
	public static final Block TUNNEL_WINDOW = register("tunnel_window", Properties.of().mapColor(MapColor.SNOW)
			.strength(-1.0F, 3600000.0F).noLootTable().sound(SoundType.GLASS).lightLevel(state -> 9));

	// Ways to other levels, one block per kind of door
	static final Map<Level2Exit, Block> EXITS = new EnumMap<>(Level2Exit.class);
	public static final Block MARKED_DOOR_1 = exit("marked_door_1", Level2Exit.MARKED_1, SoundType.METAL, 0);
	public static final Block MARKED_DOOR_3 = exit("marked_door_3", Level2Exit.MARKED_3, SoundType.METAL, 0);
	public static final Block MARKED_DOOR_4 = exit("marked_door_4", Level2Exit.MARKED_4, SoundType.METAL, 0);
	public static final Block PLYWOOD_DOOR = exit("plywood_door", Level2Exit.PLYWOOD, SoundType.WOOD, 0);
	public static final Block ENGRAVED_GIANT_DOOR = exit("engraved_giant_door", Level2Exit.ENGRAVED_GIANT, SoundType.METAL, 0);
	public static final Block BOILER_HATCH = exit("boiler_hatch", Level2Exit.BOILER_HATCH, SoundType.METAL, 10);
	public static final Block AGED_WOODEN_DOOR = exit("aged_wooden_door", Level2Exit.AGED_WOOD, SoundType.WOOD, 0);
	public static final Block PLAIN_METAL_DOOR = exit("plain_metal_door", Level2Exit.METAL, SoundType.METAL, 0);
	public static final Block BLUE_DOOR = exit("blue_door", Level2Exit.BLUE, SoundType.METAL, 0);
	public static final Block RAINBOW_GIANT_DOOR = exit("rainbow_giant_door", Level2Exit.RAINBOW_GIANT, SoundType.WOOD, 0);
	public static final Block BLADE_DOOR = exit("blade_door", Level2Exit.BLADE, SoundType.METAL, 0);
	public static final Block BROKEN_KNOB_DOOR = exit("broken_knob_door", Level2Exit.BROKEN_KNOB, SoundType.WOOD, 0);
	public static final Block PINK_DOOR = exit("pink_door", Level2Exit.PINK, SoundType.WOOD, 0);
	public static final Block ELEVATOR_DOOR = exit("level2_elevator_door", Level2Exit.ELEVATOR, SoundType.METAL, 2);
	/** Ways out added 2026-11-30: a door with sand under it (101), a door with a piano behind it (126), a dugout (902). */
	public static final Block DAWN_DOOR = exit("dawn_door", Level2Exit.DAWN, SoundType.METAL, 3);
	public static final Block PIANO_DOOR = exit("piano_door", Level2Exit.PIANO, SoundType.WOOD, 0);
	public static final Block DUGOUT = exit("dugout_passage", Level2Exit.DUGOUT, SoundType.GRAVEL, 0);

	public static final Block BREAKER_BOX = register("breaker_box", wallDetail(),
			p -> new Level2WallDetailBlock(p, 3, 2, 13, 13, 14, 16));
	// What the points of interest stand about (Level2PoiPlan); one use each, remembered by Level2PoiEvents.
	public static final Block PARTS_TROLLEY = register("parts_trolley",
			Properties.of().mapColor(MapColor.METAL).strength(2.0F).sound(SoundType.METAL).noOcclusion(),
			p -> new Level2WallDetailBlock(p, 1, 0, 3, 15, 13, 16));
	public static final Block FOLDING_LADDER = register("folding_ladder",
			Properties.of().mapColor(MapColor.METAL).strength(1.5F).sound(SoundType.METAL).noOcclusion(),
			p -> new Level2WallDetailBlock(p, 2, 0, 2, 14, 16, 16));
	public static final Block FLASHLIGHT_CRATE = register("flashlight_crate",
			Properties.of().mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).noOcclusion(),
			p -> new Level2WallDetailBlock(p, 2, 0, 3, 14, 11, 15));
	public static final Block LABELLED_DRUM = register("labelled_drum",
			Properties.of().mapColor(MapColor.COLOR_GRAY).strength(2.5F).sound(SoundType.METAL).noOcclusion(),
			p -> new Level2WallDetailBlock(p, 3, 0, 3, 13, 14, 13));
	public static final Block STRIPPED_WIRING = register("stripped_wiring", wallDetail(),
			p -> new Level2WallDetailBlock(p, 3, 2, 13, 13, 14, 16));
	public static final Block TUNNEL_MAP = register("tunnel_map", wallDetail(),
			p -> new Level2WallDetailBlock(p, 0, 0, 15, 16, 16, 16));
	public static final Block TUNNEL_MAP_FEATHER = register("tunnel_map_feather", wallDetail(),
			p -> new Level2WallDetailBlock(p, 0, 0, 15, 16, 16, 16));
	public static final Block COT_FRAME = register("cot_frame",
			Properties.of().mapColor(MapColor.METAL).strength(1.2F).sound(SoundType.METAL).noOcclusion(),
			p -> new dev.noclip.backrooms.core.LongBedBlock(p, 7, true));
	public static final Block SUPPLY_NOTICE = register("supply_notice", wallDetail(),
			p -> new Level2WallDetailBlock(p, 2, 1, 15, 14, 15, 16));
	public static final Block PIPE_PILE = register("pipe_pile",
			Properties.of().mapColor(MapColor.METAL).strength(2.5F).sound(SoundType.METAL).noOcclusion(),
			p -> new Level2WallDetailBlock(p, 0, 0, 3, 16, 8, 16));
	public static final Block RAIL_SLEEPERS = register("rail_sleepers",
			Properties.of().mapColor(MapColor.WOOD).strength(1.0F).sound(SoundType.WOOD).noOcclusion().noCollision(),
			p -> new Level2WallDetailBlock(p, 0, 0, 0, 16, 2, 16));
	/** The packing room's numbered crates, 07, 12 and 31. */
	public static final List<Block> PACKING_CRATES = List.of(registerPackingCrate("packing_crate_07"), registerPackingCrate("packing_crate_12"),
			registerPackingCrate("packing_crate_31"));
	public static final Block SHIPPING_LIST = register("shipping_list", wallDetail(),
			p -> new Level2WallDetailBlock(p, 3, 1, 15, 13, 15, 16));
	public static final Block NOOK_TERMINAL = register("nook_terminal",
			Properties.of().mapColor(MapColor.SAND).strength(1.0F).sound(SoundType.METAL).noOcclusion(),
			p -> new Level2WallDetailBlock(p, 1.5, 0, 0.5, 14.5, 13, 14.5));
	public static final Block NOOK_TERMINAL_LIT = register("nook_terminal_lit",
			Properties.of().mapColor(MapColor.SAND).strength(1.0F).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 7),
			p -> new Level2WallDetailBlock(p, 1.5, 0, 0.5, 14.5, 13, 14.5));
	public static final Block VOID_ROPE = register("void_rope",
			Properties.of().mapColor(MapColor.WOOD).strength(0.5F).sound(SoundType.WOOL).noOcclusion().noCollision(),
			p -> new Level2WallDetailBlock(p, 4, 0, 0, 12, 4, 16));
	public static final Block CHALK_TALLY = register("chalk_tally", wallDetail(),
			p -> new Level2WallDetailBlock(p, 1, 2, 15, 15, 14, 16));
	// The rare ones: the wrecked train, the battery, the burst main, the stragglers' hall and the barricade.
	public static final Block LOCO_CAB = registerStanding("loco_cab", MapColor.COLOR_YELLOW, SoundType.METAL, 0, 0, 2, 16, 16, 14);
	public static final Block LOCO_NOSE = registerStanding("loco_nose", MapColor.COLOR_YELLOW, SoundType.METAL, 0, 0, 2, 16, 12, 14);
	public static final Block HOPPER_CAR = registerStanding("hopper_car", MapColor.METAL, SoundType.METAL, 0, 0, 2, 16, 13, 14);
	public static final Block BURNT_BATTERY = registerStanding("burnt_battery", MapColor.COLOR_BLACK, SoundType.METAL, 1, 0, 3, 15, 13, 15);
	public static final Block MELTED_CABLES = registerFlat("melted_cables", SoundType.METAL, 2);
	/** The burst main hisses and sheds grit and moths until its valve is shut; then it is swapped for the closed one. */
	public static final Block BURST_MAIN = register("burst_main",
			Properties.of().mapColor(MapColor.METAL).strength(2.5F).sound(SoundType.METAL).noOcclusion(), Level2BurstBlock::new);
	public static final Block BURST_MAIN_CLOSED = registerStanding("burst_main_closed", MapColor.METAL, SoundType.METAL, 0, 0, 6, 16, 16, 16);
	public static final Block SHUTOFF_WHEEL = registerStanding("shutoff_wheel", MapColor.COLOR_RED, SoundType.METAL, 3, 0, 8, 13, 15, 16);
	public static final Block VALVE_CABINET = registerStanding("valve_cabinet", MapColor.METAL, SoundType.METAL, 2, 0, 8, 14, 13, 16);
	public static final Block SLEEPING_MAT = register("sleeping_mat",
			Properties.of().mapColor(MapColor.COLOR_GRAY).strength(0.6F).sound(SoundType.WOOL).noOcclusion().noCollision(),
			p -> new dev.noclip.backrooms.core.LongBedBlock(p, 2, true));
	public static final Block LESSON_BLACKBOARD = register("lesson_blackboard", wallDetail(),
			p -> new Level2WallDetailBlock(p, 0, 1, 15, 16, 15, 16));
	public static final Block TIPPED_TABLE = registerStanding("tipped_table", MapColor.WOOD, SoundType.WOOD, 0, 0, 5, 16, 14, 12);
	public static final Block CLAW_SCRATCHES = register("claw_scratches", wallDetail(),
			p -> new Level2WallDetailBlock(p, 1, 1, 15, 15, 15, 16));
	public static final Block LOOSE_BOARDS = registerFlat("loose_boards", SoundType.WOOD, 2);
	public static final Block PLANK_BARRICADE = registerStanding("plank_barricade", MapColor.WOOD, SoundType.WOOD, 0, 0, 5, 16, 12, 11);
	public static final Block SURVIVOR_SATCHEL = registerStanding("survivor_satchel", MapColor.COLOR_BROWN, SoundType.WOOL, 3, 0, 6, 13, 9, 14);
	public static final Block DEAD_LANTERN = registerStanding("dead_lantern", MapColor.METAL, SoundType.METAL, 5, 0, 5, 11, 9, 11);
	public static final Block BARBED_COIL = registerFlat("barbed_coil", SoundType.CHAIN, 7);
	public static final Block ACID_STAIN = registerFlat("acid_stain", SoundType.STONE, 1);
	// The very rare ones: the old terminus, the machine child's home and the emptied warehouse.
	public static final Block TRAM_CAB = registerStanding("tram_cab", MapColor.COLOR_YELLOW, SoundType.METAL, 0, 0, 3, 16, 16, 13);
	public static final Block TRAM_NOSE = registerStanding("tram_nose", MapColor.COLOR_YELLOW, SoundType.METAL, 0, 0, 3, 16, 11, 13);
	public static final Block TRAM_HOPPER = registerStanding("tram_hopper", MapColor.METAL, SoundType.METAL, 0, 0, 3, 16, 12, 13);
	public static final Block CABLE_CART = registerStanding("cable_cart", MapColor.METAL, SoundType.METAL, 0, 0, 2, 16, 12, 14);
	public static final Block STATION_TIMETABLE = register("station_timetable", wallDetail(),
			p -> new Level2WallDetailBlock(p, 2, 1, 15, 14, 15, 16));
	public static final Block ARMOR_RACK = registerStanding("armor_rack", MapColor.METAL, SoundType.METAL, 2, 0, 7, 14, 16, 15);
	public static final Block WORK_NOTES_SHEET = register("work_notes_sheet", wallDetail(),
			p -> new Level2WallDetailBlock(p, 3, 2, 15, 13, 14, 16));
	public static final Block PALLET_MARK = registerFlat("pallet_mark", SoundType.STONE, 1);
	public static final Block HOLLOW_CRATE = registerStanding("hollow_crate", MapColor.WOOD, SoundType.WOOD, 1, 0, 1, 15, 12, 15);
	public static final Block PRESSURE_GAUGE = register("pressure_gauge", wallDetail(),
			p -> new Level2WallDetailBlock(p, 4, 0, 14, 12, 12, 16));
	public static final Block HAZARD_SIGN = register("hazard_sign", wallDetail(),
			p -> new Level2WallDetailBlock(p, 2, 3, 15, 14, 13, 16));
	public static final Block DRAIN_GRATE = register("drain_grate",
			Properties.of().mapColor(MapColor.METAL).strength(2.0F, 6.0F).sound(SoundType.METAL));
	public static final Block FLOOR_CABLE_DUCT = register("floor_cable_duct",
			Properties.of().mapColor(MapColor.METAL).strength(2.0F, 6.0F).sound(SoundType.METAL),
			Level2AxisBlock::new);
	public static final Block CEILING_VENT = register("ceiling_vent", ceilingDetail(),
			p -> shaped(p, Block.box(2, 14.5, 2, 14, 16, 14)));
	public static final Block SNAPPED_CABLES = register("snapped_cables", ceilingDetail(),
			p -> shaped(p, Block.box(3, 5, 3, 13, 16, 13)));
	public static final Block FROSTED_UTILITY_WALL = register("frosted_utility_wall", concrete(MapColor.ICE));
	public static final Block FROSTED_UTILITY_FLOOR = register("frosted_utility_floor", concrete(MapColor.ICE).friction(0.75F));
	public static final Block FROSTED_PIPES = register("frosted_pipes", pipe(MapColor.ICE),
			p -> new Level2BankBlock(p, Level2BankBlock.Effect.FROST, STANDARD_PIPES_SHAPE));
	public static final Block BURST_GAS_PIPES = register("burst_gas_pipes", pipe(MapColor.COLOR_GREEN),
			p -> new Level2BankBlock(p, Level2BankBlock.Effect.GAS, STANDARD_PIPES_SHAPE));
	public static final Block PUDDLED_UTILITY_FLOOR = register("puddled_utility_floor",
			concrete(MapColor.WATER).sound(SoundType.MUD));
	public static final Block OVERHEAD_PIPE_BRIDGE = register("overhead_pipe_bridge", pipe(MapColor.COLOR_GRAY),
			p -> new Level2OverheadPipeBlock(p, false));
	public static final Block LEAKING_OVERHEAD_PIPE = register("leaking_overhead_pipe", pipe(MapColor.COLOR_GRAY),
			p -> new Level2OverheadPipeBlock(p, true));
	public static final Block PIPE_RISER = register("pipe_riser", pipe(MapColor.SAND));
	public static final Block NOCLIP_WALL = register("noclip_wall",
			Properties.of().mapColor(MapColor.COLOR_GRAY).strength(-1.0F, 3600000.0F).noCollision().noLootTable().sound(SoundType.STONE),
			Level2NoclipWallBlock::new);

	// Phase 1 realistic utility rooms (Booster Pump, Valve Control, Water Treatment + Signage)
	public static final Block UTILITY_ROOM_SIGN = register("utility_room_sign",
			wallDetail().lightLevel(state -> 2), Level2UtilityBlocks.UtilityRoomSignBlock::new);
	public static final Block CONCRETE_PLINTH = register("concrete_plinth", concrete(MapColor.STONE));
	public static final Block FLOOR_DRAIN_GRATE = register("floor_drain_grate",
			Properties.of().mapColor(MapColor.METAL).strength(2.2F, 6.0F).sound(SoundType.METAL));
	public static final Block BOOSTER_PUMP_BODY = register("booster_pump_body",
			machine().noOcclusion(), Level2UtilityBlocks.BoosterPumpBodyBlock::new);
	public static final Block PUMP_MOTOR_HOUSING = register("pump_motor_housing",
			machine().noOcclusion(), Level2UtilityBlocks.PumpMotorHousingBlock::new);
	public static final Block PUMP_STARTER_CABINET = register("pump_starter_cabinet",
			machine().noOcclusion().lightLevel(state -> state.getValue(Level2UtilityBlocks.STYLE) == 2 ? 2 : 3),
			Level2UtilityBlocks.PumpStarterCabinetBlock::new);
	public static final Block PIPE_SCHEMATIC_BOARD = register("pipe_schematic_board",
			wallDetail().lightLevel(state -> state.getValue(Level2UtilityBlocks.STYLE) == 2 ? 2
					: state.getValue(Level2UtilityBlocks.STYLE) == 1 ? 5 : 4),
			Level2UtilityBlocks.PipeSchematicBoardBlock::new);
	public static final Block VALVE_CONTROL_CONSOLE = register("valve_control_console",
			machine().noOcclusion().lightLevel(state -> state.getValue(Level2UtilityBlocks.STYLE) == 2 ? 2 : 3),
			Level2UtilityBlocks.ValveControlConsoleBlock::new);
	public static final Block HANDWHEEL_MANIFOLD = register("handwheel_manifold",
			machine().noOcclusion(), Level2UtilityBlocks.HandwheelManifoldBlock::new);
	public static final Block LOCKOUT_VALVE_TAG = register("lockout_valve_tag",
			machine().noOcclusion().lightLevel(state -> 1), Level2UtilityBlocks.LockoutValveTagBlock::new);
	public static final Block FILTRATION_TANK_LOWER = register("filtration_tank_lower",
			machine().noOcclusion(), Level2UtilityBlocks.FiltrationTankLowerBlock::new);
	public static final Block FILTRATION_TANK_UPPER = register("filtration_tank_upper",
			machine().noOcclusion().lightLevel(state -> state.getValue(Level2UtilityBlocks.STYLE) == 2 ? 1 : 0),
			Level2UtilityBlocks.FiltrationTankUpperBlock::new);
	public static final Block CHEMICAL_DOSING_DRUM = register("chemical_dosing_drum",
			Properties.of().mapColor(MapColor.COLOR_BLUE).strength(2.0F).sound(SoundType.METAL).noOcclusion(),
			Level2UtilityBlocks.ChemicalDosingDrumBlock::new);
	public static final Block SAMPLING_SINK = register("sampling_sink",
			machine().noOcclusion(), Level2UtilityBlocks.SamplingSinkBlock::new);

	// Phase 2 realistic utility rooms (Maintenance Shop, Crew Booth, Steam Manifold)
	public static final Block HEAVY_WORKBENCH = register("heavy_workbench",
			Properties.of().mapColor(MapColor.WOOD).strength(2.4F, 6.0F).sound(SoundType.WOOD).noOcclusion(),
			Level2UtilityBlocks.HeavyWorkbenchBlock::new);
	public static final Block PEGBOARD_TOOL_RACK = register("pegboard_tool_rack",
			wallDetail(), Level2UtilityBlocks.PegboardToolRackBlock::new);
	public static final Block PARTS_DRAWER_CABINET = register("parts_drawer_cabinet",
			machine().noOcclusion(), Level2UtilityBlocks.PartsDrawerCabinetBlock::new);
	public static final Block GAS_CYLINDER_RACK = register("gas_cylinder_rack",
			machine().noOcclusion(), Level2UtilityBlocks.GasCylinderRackBlock::new);
	public static final Block CREW_LOCKER_LOWER = register("crew_locker_lower",
			machine().noOcclusion(), p -> new Level2UtilityBlocks.CrewLockerBlock(p, false));
	public static final Block CREW_LOCKER_UPPER = register("crew_locker_upper",
			machine().noOcclusion(), p -> new Level2UtilityBlocks.CrewLockerBlock(p, true));
	public static final Block PUNCH_CLOCK_WALL = register("punch_clock_wall",
			wallDetail().lightLevel(state -> state.getValue(Level2UtilityBlocks.STYLE) == 2 ? 1 : 2),
			Level2UtilityBlocks.PunchClockWallBlock::new);
	public static final Block INSPECTION_LOG_DESK = register("inspection_log_desk",
			machine().noOcclusion(), Level2UtilityBlocks.InspectionLogDeskBlock::new);
	public static final Block CREW_COFFEE_TABLE = register("crew_coffee_table",
			Properties.of().mapColor(MapColor.WOOD).strength(1.6F, 4.0F).sound(SoundType.WOOD).noOcclusion(),
			Level2UtilityBlocks.CrewCoffeeTableBlock::new);
	public static final Block STEAM_HEADER_TANK = register("steam_header_tank",
			machine().noOcclusion().lightLevel(state -> state.getValue(Level2UtilityBlocks.STYLE) == 2 ? 1 : 0),
			Level2UtilityBlocks.SteamHeaderTankBlock::new);
	public static final Block STEAM_TRAP_UNIT = register("steam_trap_unit",
			machine().noOcclusion(), Level2UtilityBlocks.SteamTrapUnitBlock::new);
	public static final Block CONDENSATE_TANK = register("condensate_tank",
			machine().noOcclusion(), Level2UtilityBlocks.CondensateTankBlock::new);
	public static final Block HOT_SURFACE_SIGN = register("hot_surface_sign",
			wallDetail().lightLevel(state -> 1), Level2UtilityBlocks.HotSurfaceSignBlock::new);
	public static final Block INSULATED_PIPE_ELBOW = register("insulated_pipe_elbow",
			pipe(MapColor.METAL), Level2UtilityBlocks.InsulatedPipeElbowBlock::new);

	private Level2Blocks() {
	}

	static void register() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS).register(output -> ALL.forEach(output::accept));
	}

	private static Properties concrete(MapColor color) {
		return Properties.of().mapColor(color).strength(1.8F, 6.0F).sound(SoundType.STONE);
	}

	private static Properties brick(MapColor color) {
		return Properties.of().mapColor(color).strength(2.0F, 6.0F).sound(SoundType.STONE);
	}

	// A bank of pipes fills its column: you cannot squeeze past it.
	private static Properties pipe(MapColor color) {
		return Properties.of().mapColor(color).strength(2.0F, 6.0F).sound(SoundType.METAL).noOcclusion();
	}

	private static Properties machine() {
		return Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3.0F, 6.0F).sound(SoundType.METAL);
	}

	// Hung out of reach, so nothing bumps into them.
	private static Properties fixture(int light) {
		return Properties.of().mapColor(MapColor.METAL).strength(0.5F).sound(SoundType.GLASS).noOcclusion().noCollision()
				.lightLevel(state -> light);
	}

	private static Block registerPackingCrate(String name) {
		return register(name, Properties.of().mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).noOcclusion(),
				p -> new Level2WallDetailBlock(p, 1, 0, 1, 15, 14, 15));
	}

	/** Something solid standing about, with the box it fills when facing north. */
	private static Block registerStanding(String name, MapColor color, SoundType sound, double minX, double minY, double minZ,
			double maxX, double maxY, double maxZ) {
		return register(name, Properties.of().mapColor(color).strength(2.0F).sound(sound).noOcclusion(),
				p -> new Level2WallDetailBlock(p, minX, minY, minZ, maxX, maxY, maxZ));
	}

	/** Something lying on the floor that you walk over. */
	private static Block registerFlat(String name, SoundType sound, double height) {
		return register(name, Properties.of().mapColor(MapColor.COLOR_GRAY).strength(0.6F).sound(sound).noOcclusion().noCollision(),
				p -> new Level2WallDetailBlock(p, 0, 0, 0, 16, height, 16));
	}

	private static Properties wallDetail() {
		return Properties.of().mapColor(MapColor.METAL).strength(0.8F).sound(SoundType.METAL).noOcclusion().noCollision();
	}

	private static Properties ceilingDetail() {
		return Properties.of().mapColor(MapColor.METAL).strength(0.5F).sound(SoundType.METAL).noOcclusion().noCollision();
	}

	private static Block shaped(Properties properties, VoxelShape shape) {
		return new Block(properties) {
			@Override
			protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
				return shape;
			}
		};
	}

	private static Properties door(float strength) {
		return Properties.of().mapColor(MapColor.SNOW).strength(strength, 1200.0F).sound(SoundType.METAL).noOcclusion()
				.pushReaction(PushReaction.DESTROY);
	}

	// Ways to other levels cannot be broken or carried off.
	private static Block exit(String name, Level2Exit exit, SoundType sound, int light) {
		Block block = register(name, Properties.of().mapColor(MapColor.METAL).strength(-1.0F, 3600000.0F).noLootTable()
				.sound(sound).lightLevel(state -> light), p -> new Level2ExitBlock(p, exit));
		EXITS.put(exit, block);
		return block;
	}

	private static Block register(String name, Properties properties) {
		return register(name, properties, Block::new);
	}

	private static Block register(String name, Properties properties, Function<Properties, Block> factory) {
		Identifier id = Level2.id(name);
		Block block = Blocks.register(ResourceKey.create(Registries.BLOCK, id), factory, properties);
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
		BlockItem item = new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix());
		item.registerBlocks(Item.BY_BLOCK, item);
		Registry.register(BuiltInRegistries.ITEM, itemKey, item);
		ALL.add(block);
		return block;
	}
}
