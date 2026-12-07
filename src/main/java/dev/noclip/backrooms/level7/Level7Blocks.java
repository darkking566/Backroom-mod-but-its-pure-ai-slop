package dev.noclip.backrooms.level7;

import dev.noclip.backrooms.core.LongBedBlock;
import dev.noclip.backrooms.props.BigPropBlock;
import dev.noclip.backrooms.props.SunkenBigPropBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;

/**
 * Level 7 ("Thalassophobia") B04 base material pack, docs/5-樓層/014-Level7-深海恐懼症（物件與材質）.md: the entrance
 * house, metal cabin and rock/seabed groups. Textures come from tools/make_level7_b04_assets.py; breaking one gives
 * materials through tools/make_level_block_drops.py.
 */
public final class Level7Blocks {
	public static final List<Block> ALL = new ArrayList<>();

	// Entrance house
	public static final Block WET_CARPET = register("l7_wet_carpet", soft(MapColor.COLOR_YELLOW));
	public static final Block WET_CARPET_PUDDLE = register("l7_wet_carpet_puddle", soft(MapColor.COLOR_YELLOW));
	public static final Block DAMP_CONCRETE_WALL = register("l7_damp_concrete_wall", concrete(MapColor.STONE));
	public static final Block DAMP_CEILING = register("l7_damp_ceiling", concrete(MapColor.STONE));
	public static final Block CEILING_BEAM = register("l7_ceiling_beam", concrete(MapColor.COLOR_GRAY));
	public static final Block CONCRETE_CEILING_SLAB = register("l7_concrete_ceiling_slab", concrete(MapColor.COLOR_LIGHT_GRAY));
	// Metal cabin
	public static final Block RUSTED_HULL_PLATE = register("l7_rusted_hull_plate", metal(MapColor.TERRACOTTA_BROWN));
	public static final Block RIVETED_IRON_WALL = register("l7_riveted_iron_wall", metal(MapColor.COLOR_GRAY));
	public static final Block HULL_GRATE_FLOOR = register("l7_hull_grate_floor", metal(MapColor.COLOR_GRAY));
	public static final Block BUOY_STEEL = register("l7_buoy_steel", metal(MapColor.COLOR_RED));
	// Rock islands, fortress and seabed
	public static final Block ISLAND_BASALT = register("l7_island_basalt", rock(MapColor.COLOR_BLACK));
	public static final Block WET_TIDE_ROCK = register("l7_wet_tide_rock", rock(MapColor.DEEPSLATE));
	public static final Block ABYSS_TAR_ROCK = register("l7_abyss_tar_rock", rock(MapColor.COLOR_BLACK));
	public static final Block SEAFLOOR_CARPET_SCRAP = register("l7_seafloor_carpet_scrap",
			Properties.of().mapColor(MapColor.COLOR_GREEN).strength(1.2F, 4.0F).sound(SoundType.MUD));

	// B07 entrance: the rope ladder from the threshold to the sea
	public static final Block ROPE_LADDER = register("l7_rope_ladder", Properties.of().mapColor(MapColor.WOOD)
			.strength(0.4F).sound(SoundType.LADDER).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY),
			Level7RopeLadderBlock::new);
	// B08 entrance house furnishing (props.BigPropBlock: one block model per cell)
	public static final Block HOUSE_BOOKCASE = register("l7_house_bookcase", furniture(MapColor.WOOD, SoundType.WOOD, 2.0F),
			Level7BookcaseBlock::new);
	public static final Block COFFEE_TABLE = register("l7_coffee_table", furniture(MapColor.WOOD, SoundType.WOOD, 1.5F),
			p -> new BigPropBlock(p, 2, 1, 8));
	public static final Block HOUSE_CHAIR = register("l7_house_chair", furniture(MapColor.WOOD, SoundType.WOOD, 1.2F),
			p -> new BigPropBlock(p, 1, 1, 15));
	public static final Block FLUORESCENT_LAMP = register("l7_fluorescent_lamp", Properties.of().mapColor(MapColor.METAL)
			.strength(0.6F).sound(SoundType.GLASS).noOcclusion().lightLevel(Level7LampBlock::light), Level7LampBlock::new);

	// B09 metal cabin furnishing
	public static final Block METAL_BUNK_BED = register("l7_metal_bunk_bed", furniture(MapColor.COLOR_GRAY, SoundType.METAL, 2.0F),
			p -> new LongBedBlock(p, 16, false));
	public static final Block FOLDING_CHAIR = register("l7_folding_chair", furniture(MapColor.COLOR_GRAY, SoundType.METAL, 1.2F),
			p -> new BigPropBlock(p, 1, 1, 14));
	public static final Block CABIN_BOOKSHELF = register("l7_cabin_bookshelf", furniture(MapColor.WOOD, SoundType.WOOD, 1.8F),
			Level7BookcaseBlock::new);
	public static final Block RICKETY_STAIRS = register("l7_rickety_stairs", metal(MapColor.TERRACOTTA_BROWN).noOcclusion(),
			p -> new StairBlock(Blocks.IRON_BLOCK.defaultBlockState(), p));
	public static final Block HULL_HATCH = register("l7_hull_hatch", metal(MapColor.TERRACOTTA_BROWN).noOcclusion(),
			Level7HatchBlock::new);

	// B10 island litter, and the tarred furniture that sinks from the drift wreckage
	public static final Block DRIFTWOOD_PILE = register("l7_driftwood_pile", furniture(MapColor.WOOD, SoundType.WOOD, 1.0F),
			p -> new BigPropBlock(p, 1, 1, 9));
	public static final Block SCRAP_PILE = register("l7_scrap_pile", furniture(MapColor.METAL, SoundType.METAL, 1.6F),
			p -> new BigPropBlock(p, 1, 1, 8));
	public static final Block CAMPFIRE_ASH = register("l7_campfire_ash", furniture(MapColor.COLOR_GRAY, SoundType.SAND, 0.5F)
			.lightLevel(s -> 3), p -> new BigPropBlock(p, 1, 1, 4));
	public static final Block STACKED_WARDROBE = register("l7_stacked_wardrobe", furniture(MapColor.WOOD, SoundType.WOOD, 2.2F),
			p -> new BigPropBlock(p, 1, 1, 32));
	public static final Block TAR_BEDFRAME = register("l7_tar_bedframe", furniture(MapColor.WOOD, SoundType.WOOD, 1.8F),
			p -> new BigPropBlock(p, 2, 1, 10));

	// B11 gravity anomaly: no items, generated only
	public static final Block GRAVITY_WATER = registerNoItem("l7_gravity_water", Properties.of().mapColor(MapColor.WATER)
			.strength(-1.0F, 3600000.0F).noCollision().noOcclusion().noLootTable().replaceable().sound(SoundType.EMPTY),
			Level7GravityWaterBlock::new);
	public static final Block GLITCH_SHARD = registerNoItem("l7_glitch_shard", Properties.of().mapColor(MapColor.DIAMOND)
			.strength(-1.0F, 3600000.0F).noCollision().noOcclusion().noLootTable().lightLevel(s -> 6).sound(SoundType.AMETHYST),
			Level7GlitchShardBlock::new);
	public static final Block SIDEWAYS_BOAT = register("l7_sideways_boat", furniture(MapColor.WOOD, SoundType.WOOD, 1.5F),
			p -> new BigPropBlock(p, 3, 1, 16));

	// B12 drift wreckage: the crate is treasure, opened (not broken) for its loot (core.Treasure)
	// every skiff sits in water (the sea's top block, the wreck's promenade): it keeps it, no dry box round it
	public static final Block BROKEN_SKIFF = register("l7_broken_skiff", furniture(MapColor.WOOD, SoundType.WOOD, 1.5F),
			p -> new SunkenBigPropBlock(p, 3, 1, 8));
	public static final Block WRECK_CRATE = register("l7_wreck_crate", furniture(MapColor.WOOD, SoundType.WOOD, 1.5F),
			p -> new BigPropBlock(p, 1, 1, 14));

	// B13 twilight bone ledges: bones lie under water (sunken cells keep their water); scrap to hide behind
	public static final Block JAWED_SKULL = register("l7_jawed_skull", bone(), p -> new SunkenBigPropBlock(p, 2, 2, 28));
	public static final Block GIANT_RIBCAGE = register("l7_giant_ribcage", bone(), p -> new SunkenBigPropBlock(p, 3, 2, 24));
	public static final Block FINNED_LEG = register("l7_finned_leg", bone(), p -> new SunkenBigPropBlock(p, 3, 1, 6));
	public static final Block FISH_SKULL = register("l7_fish_skull", bone(), p -> new SunkenBigPropBlock(p, 3, 2, 26));
	public static final Block FISH_SPINE = register("l7_fish_spine", bone(), p -> new SunkenBigPropBlock(p, 4, 1, 22));
	public static final Block FISH_TAIL = register("l7_fish_tail", bone(), p -> new SunkenBigPropBlock(p, 2, 1, 44));
	public static final Block TWISTED_I_BEAM = register("l7_twisted_i_beam", furniture(MapColor.COLOR_BROWN, SoundType.METAL, 3.0F),
			p -> new SunkenBigPropBlock(p, 3, 1, 8));
	public static final Block ELECTRICAL_BOX = register("l7_electrical_box", furniture(MapColor.COLOR_GRAY, SoundType.METAL, 2.0F),
			p -> new SunkenBigPropBlock(p, 1, 1, 14));
	public static final Block BONE_FRAGMENTS = register("l7_bone_fragments", Properties.of().mapColor(MapColor.SAND)
			.strength(0.4F).sound(SoundType.BONE_BLOCK).noCollision().noOcclusion(), Level7BoneFragmentsBlock::new);

	// B14 midnight and abyss: green carpet fibres, bubbling seams, sunken tables and chairs
	public static final Block CARPET_FIBER = register("l7_carpet_fiber", soft(MapColor.COLOR_GREEN).noCollision().noOcclusion()
			.strength(0.2F), Level7CarpetFiberBlock::new);
	public static final Block BUBBLE_VENT = register("l7_bubble_vent", rock(MapColor.COLOR_BLACK), Level7BubbleVentBlock::new);
	public static final Block BURIED_TABLE = register("l7_buried_table", furniture(MapColor.WOOD, SoundType.WOOD, 1.5F),
			p -> new SunkenBigPropBlock(p, 2, 1, 9));
	// B22 the sunken colossus: the captain's safe (treasure, opened), the drain valve (#08), the car hanging in the hold
	public static final Block CAPTAIN_SAFE = register("l7_captain_safe", furniture(MapColor.COLOR_GRAY, SoundType.METAL, 3.0F),
			p -> new BigPropBlock(p, 1, 1, 15));
	public static final Block DRAIN_VALVE = register("l7_drain_valve", furniture(MapColor.COLOR_BROWN, SoundType.METAL, 3.0F),
			Level7DrainValveBlock::new);
	public static final Block HOLD_CAR = register("l7_hold_car", furniture(MapColor.COLOR_RED, SoundType.METAL, 3.0F),
			p -> new SunkenBigPropBlock(p, 3, 2, 26));
	// the wreck refit: the bridge's helm and telegraph, the promenade's davits, the banquet chandelier and chairs, the
	// engine room's pipes, the hold's containers; the emergency lamps and the pages of the ship's story
	public static final Block HELM_WHEEL = register("l7_helm_wheel", furniture(MapColor.COLOR_BROWN, SoundType.WOOD, 2.0F),
			p -> new SunkenBigPropBlock(p, 1, 1, 32));
	public static final Block ENGINE_TELEGRAPH = register("l7_engine_telegraph", furniture(MapColor.GOLD, SoundType.METAL, 2.5F),
			p -> new SunkenBigPropBlock(p, 1, 1, 32));
	public static final Block LIFEBOAT_DAVIT = register("l7_lifeboat_davit", furniture(MapColor.COLOR_GRAY, SoundType.METAL, 3.0F),
			p -> new SunkenBigPropBlock(p, 1, 2, 38));
	public static final Block CRYSTAL_CHANDELIER = register("l7_crystal_chandelier", furniture(MapColor.GOLD, SoundType.GLASS, 1.5F)
			.lightLevel(s -> 7), p -> new SunkenBigPropBlock(p, 2, 2, 32));
	public static final Block VELVET_CHAIR = register("l7_velvet_chair", furniture(MapColor.COLOR_RED, SoundType.WOOL, 1.2F),
			p -> new SunkenBigPropBlock(p, 1, 1, 16));
	public static final Block SHIP_PIPE = register("l7_ship_pipe", furniture(MapColor.COLOR_GRAY, SoundType.METAL, 2.5F),
			p -> new SunkenBigPropBlock(p, 1, 1, 9));
	public static final Block SHIPPING_CONTAINER = register("l7_shipping_container", furniture(MapColor.COLOR_BLUE, SoundType.METAL, 4.0F),
			p -> new SunkenBigPropBlock(p, 3, 2, 32));
	public static final Block WRECKED_BUNK = register("l7_wrecked_bunk", furniture(MapColor.COLOR_GRAY, SoundType.METAL, 2.0F),
			p -> new SunkenBigPropBlock(p, 1, 2, 16));
	/** The wreck's crates keep their water (the drift crate does not): opened by using it, like it (core.Treasure). */
	public static final Block SHIP_CRATE = register("l7_ship_crate", furniture(MapColor.WOOD, SoundType.WOOD, 1.5F),
			p -> new SunkenBigPropBlock(p, 1, 1, 14));
	public static final Block EMERGENCY_LIGHT = register("l7_emergency_light", Properties.of().mapColor(MapColor.METAL)
			.strength(0.6F).sound(SoundType.GLASS).noOcclusion().lightLevel(Level7EmergencyLightBlock::light), Level7EmergencyLightBlock::new);
	public static final Block SHIP_LOG = registerNoItem("l7_ship_log", Properties.of().mapColor(MapColor.WOOL)
			.strength(-1.0F, 3600000.0F).noCollision().noOcclusion().noLootTable().sound(SoundType.WOOL), Level7ShipLogBlock::new);
	public static final Block BURIED_CHAIR = register("l7_buried_chair", furniture(MapColor.WOOD, SoundType.WOOD, 1.2F),
			p -> new SunkenBigPropBlock(p, 1, 1, 12));

	// 2026-12-07 island kinds, each with its own cache (core.Treasure: opened by using it)
	public static final Block OFFICE_CABINET = register("l7_office_cabinet", furniture(MapColor.METAL, SoundType.METAL, 2.0F),
			p -> new BigPropBlock(p, 1, 1, 15));
	public static final Block HOUSE_CHEST = register("l7_house_chest", furniture(MapColor.WOOD, SoundType.WOOD, 1.5F),
			p -> new SunkenBigPropBlock(p, 1, 1, 11));
	public static final Block TOWER_LOCKER = register("l7_tower_locker", furniture(MapColor.COLOR_BLUE, SoundType.METAL, 1.8F),
			p -> new BigPropBlock(p, 1, 1, 12));
	public static final Block REEF_CACHE = register("l7_reef_cache", furniture(MapColor.WOOL, SoundType.WOOL, 1.0F),
			p -> new BigPropBlock(p, 1, 1, 11));

	// B15 ways out (generated only, unbreakable) and the fog's buoys
	public static final Block L8_CREVICE = exitDoor("l7_level8_crevice", "8");
	public static final Block NOT_AN_EXIT_DOOR = exitDoor("l7_not_an_exit_door", "4");
	public static final Block RING_DOOR = exitDoor("l7_ring_door", "9");
	public static final Block HOSPITAL_DOOR = exitDoor("l7_hospital_door", "49");
	public static final Block MODERN_DOOR = exitDoor("l7_modern_house_door", "833");
	public static final Block RUSTED_CAR = registerNoItem("l7_rusted_car", Properties.of().mapColor(MapColor.COLOR_BROWN)
			.strength(-1.0F, 3600000.0F).noOcclusion().noLootTable().sound(SoundType.METAL), Level7ExitCarBlock::new);
	public static final Block WARNING_BUOY = register("l7_warning_buoy", furniture(MapColor.COLOR_ORANGE, SoundType.METAL, 2.0F)
			.lightLevel(s -> 7), p -> new SunkenBigPropBlock(p, 1, 1, 26));
	public static final Block FALSE_FLOOR = touch("l7_false_floor", "7.5", -1, false, 0, 0);
	public static final Block ORANGE_HAZE = touch("l7_orange_haze", null, 0xD8762A, true, 0, 0);
	public static final Block FOG_CORE = touch("l7_fog_core", "38", 0xE8842E, true, 0, 0);
	public static final Block ARCH_GATE = touch("l7_arch_gate", "128", -1, true, 0, 0);
	public static final Block GLARE = touch("l7_glare", "7.7", -1, false, 600, 15);

	// B05 atmosphere: no item, nothing to break or pick up
	public static final Block LIGHT_SHAFT = registerNoItem("l7_light_shaft", Properties.of().mapColor(MapColor.NONE)
			.strength(-1.0F, 3600000.0F).noCollision().noOcclusion().noLootTable().lightLevel(state -> 3)
			.replaceable().sound(SoundType.GLASS), Level7LightShaftBlock::new);

	private Level7Blocks() {
	}

	/** Loads the class, so the static fields above register. */
	public static void register() {
	}

	private static Properties soft(MapColor color) {
		return Properties.of().mapColor(color).strength(0.8F, 1.0F).sound(SoundType.WOOL);
	}

	private static Properties furniture(MapColor color, SoundType sound, float strength) {
		return Properties.of().mapColor(color).strength(strength, strength * 1.5F).sound(sound).noOcclusion();
	}

	private static Block exitDoor(String name, String level) {
		return registerNoItem(name, Properties.of().mapColor(MapColor.WOOD).strength(-1.0F, 3600000.0F).noOcclusion().noLootTable()
				.sound(SoundType.WOOD), p -> new Level7ExitDoorBlock(p, level));
	}

	private static Block touch(String name, String level, int haze, boolean invisible, int lifetime, int light) {
		return registerNoItem(name, Properties.of().mapColor(MapColor.NONE).strength(-1.0F, 3600000.0F).noCollision().noOcclusion()
				.noLootTable().replaceable().lightLevel(s -> light).sound(SoundType.EMPTY),
				p -> new Level7TouchExitBlock(p, level, haze, invisible, lifetime));
	}

	private static Properties bone() {
		return Properties.of().mapColor(MapColor.SAND).strength(1.2F, 2.0F).sound(SoundType.BONE_BLOCK).noOcclusion();
	}

	private static Properties concrete(MapColor color) {
		return Properties.of().mapColor(color).strength(2.0F, 6.0F).sound(SoundType.STONE);
	}

	private static Properties metal(MapColor color) {
		return Properties.of().mapColor(color).strength(2.6F, 7.0F).sound(SoundType.METAL);
	}

	private static Properties rock(MapColor color) {
		return Properties.of().mapColor(color).strength(2.2F, 6.0F).sound(SoundType.BASALT);
	}

	private static Block registerNoItem(String name, Properties properties,
			java.util.function.Function<Properties, Block> factory) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, Level7.id(name));
		Block block = factory.apply(properties.setId(blockKey));
		Registry.register(BuiltInRegistries.BLOCK, blockKey, block);
		return block;
	}

	private static Block register(String name, Properties properties) {
		return register(name, properties, Block::new);
	}

	private static Block register(String name, Properties properties, java.util.function.Function<Properties, Block> factory) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, Level7.id(name));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, Level7.id(name));
		Block block = factory.apply(properties.setId(blockKey));
		Registry.register(BuiltInRegistries.BLOCK, blockKey, block);
		Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		ALL.add(block);
		return block;
	}
}
