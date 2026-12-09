package dev.noclip.backrooms.level7;

import dev.noclip.backrooms.props.SunkenBigPropBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.fabricmc.fabric.api.object.builder.v1.block.type.BlockSetTypeBuilder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.PushReaction;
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

	// rope ladder: up the metal cabin and the islands (the one under the entrance door went on 2026-12-08)
	public static final Block ROPE_LADDER = register("l7_rope_ladder", Properties.of().mapColor(MapColor.WOOD)
			.strength(0.4F).sound(SoundType.LADDER).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY),
			Level7RopeLadderBlock::new);
	// B08 entrance house furnishing (props.SunkenBigPropBlock: one block model per cell, waterlogged when placed in water)
	public static final Block HOUSE_BOOKCASE = register("l7_house_bookcase", furniture(MapColor.WOOD, SoundType.WOOD, 2.0F),
			Level7BookcaseBlock::new);
	public static final Block COFFEE_TABLE = register("l7_coffee_table", furniture(MapColor.WOOD, SoundType.WOOD, 1.5F),
			p -> new SunkenBigPropBlock(p, 2, 1, 8));
	public static final Block HOUSE_CHAIR = register("l7_house_chair", furniture(MapColor.WOOD, SoundType.WOOD, 1.2F),
			p -> new SunkenBigPropBlock(p, 1, 1, 15));
	public static final Block FLUORESCENT_LAMP = register("l7_fluorescent_lamp", Properties.of().mapColor(MapColor.METAL)
			.strength(0.6F).sound(SoundType.GLASS).noOcclusion().lightLevel(Level7LampBlock::light), Level7LampBlock::new);

	// B09 metal cabin furnishing
	public static final Block METAL_BUNK_BED = register("l7_metal_bunk_bed", furniture(MapColor.COLOR_GRAY, SoundType.METAL, 2.0F),
			p -> new Level7SunkenBunkBedBlock(p, 16, false));
	public static final Block FOLDING_CHAIR = register("l7_folding_chair", furniture(MapColor.COLOR_GRAY, SoundType.METAL, 1.2F),
			p -> new SunkenBigPropBlock(p, 1, 1, 14));
	public static final Block CABIN_BOOKSHELF = register("l7_cabin_bookshelf", furniture(MapColor.WOOD, SoundType.WOOD, 1.8F),
			Level7BookcaseBlock::new);
	public static final Block RICKETY_STAIRS = register("l7_rickety_stairs", metal(MapColor.TERRACOTTA_BROWN).noOcclusion(),
			p -> new StairBlock(Blocks.IRON_BLOCK.defaultBlockState(), p));
	public static final Block HULL_HATCH = register("l7_hull_hatch", metal(MapColor.TERRACOTTA_BROWN).noOcclusion(),
			Level7HatchBlock::new);

	// B10 island litter, and the tarred furniture that sinks from the drift wreckage
	public static final Block DRIFTWOOD_PILE = register("l7_driftwood_pile", furniture(MapColor.WOOD, SoundType.WOOD, 1.0F),
			p -> new SunkenBigPropBlock(p, 1, 1, 9));
	public static final Block SCRAP_PILE = register("l7_scrap_pile", furniture(MapColor.METAL, SoundType.METAL, 1.6F),
			p -> new SunkenBigPropBlock(p, 1, 1, 8));
	public static final Block CAMPFIRE_ASH = register("l7_campfire_ash", furniture(MapColor.COLOR_GRAY, SoundType.SAND, 0.5F)
			.lightLevel(s -> 3), p -> new SunkenBigPropBlock(p, 1, 1, 4));
	public static final Block STACKED_WARDROBE = register("l7_stacked_wardrobe", furniture(MapColor.WOOD, SoundType.WOOD, 2.2F),
			p -> new SunkenBigPropBlock(p, 1, 1, 32));
	public static final Block TAR_BEDFRAME = register("l7_tar_bedframe", furniture(MapColor.WOOD, SoundType.WOOD, 1.8F),
			p -> new SunkenBigPropBlock(p, 2, 1, 10));

	// B11 gravity anomaly: no items, generated only
	public static final Block GRAVITY_WATER = registerNoItem("l7_gravity_water", Properties.of().mapColor(MapColor.WATER)
			.strength(-1.0F, 3600000.0F).noCollision().noOcclusion().noLootTable().replaceable().sound(SoundType.EMPTY),
			dev.noclip.backrooms.core.gravity.StillWaterBlock::new);
	public static final Block GLITCH_SHARD = registerNoItem("l7_glitch_shard", Properties.of().mapColor(MapColor.DIAMOND)
			.strength(-1.0F, 3600000.0F).noCollision().noOcclusion().noLootTable().lightLevel(s -> 6).sound(SoundType.AMETHYST),
			Level7GlitchShardBlock::new);
	public static final Block SIDEWAYS_BOAT = register("l7_sideways_boat", furniture(MapColor.WOOD, SoundType.WOOD, 1.5F),
			p -> new SunkenBigPropBlock(p, 3, 1, 16));

	// B12 drift wreckage: the crate is treasure, opened (not broken) for its loot (core.Treasure)
	// every skiff sits in water (the sea's top block, the wreck's promenade): it keeps it, no dry box round it
	public static final Block BROKEN_SKIFF = register("l7_broken_skiff", furniture(MapColor.WOOD, SoundType.WOOD, 1.5F),
			p -> new SunkenBigPropBlock(p, 3, 1, 8));
	public static final Block WRECK_CRATE = register("l7_wreck_crate", furniture(MapColor.WOOD, SoundType.WOOD, 1.5F),
			p -> new Level7CacheBlock(p, 14, "blocks/l7_wreck_crate", SoundEvents.BARREL_OPEN, SoundEvents.BARREL_CLOSE,
					"message.noclip_backrooms.l7_cache.crate.opened", "message.noclip_backrooms.l7_cache.crate.empty"));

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
			Level7CaptainSafeBlock::new);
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
	/** The wreck's crates keep their water: non-destructive per-player cache. */
	public static final Block SHIP_CRATE = register("l7_ship_crate", furniture(MapColor.WOOD, SoundType.WOOD, 1.5F),
			p -> new Level7CacheBlock(p, 14, "blocks/l7_ship_crate", SoundEvents.BARREL_OPEN, SoundEvents.BARREL_CLOSE,
					"message.noclip_backrooms.l7_cache.crate.opened", "message.noclip_backrooms.l7_cache.crate.empty"));
	public static final Block EMERGENCY_LIGHT = register("l7_emergency_light", Properties.of().mapColor(MapColor.METAL)
			.strength(0.6F).sound(SoundType.GLASS).noOcclusion().lightLevel(Level7EmergencyLightBlock::light), Level7EmergencyLightBlock::new);
	public static final Block SHIP_LOG = registerNoItem("l7_ship_log", Properties.of().mapColor(MapColor.WOOL)
			.strength(-1.0F, 3600000.0F).noCollision().noOcclusion().noLootTable().sound(SoundType.WOOL), Level7ShipLogBlock::new);
	public static final Block BURIED_CHAIR = register("l7_buried_chair", furniture(MapColor.WOOD, SoundType.WOOD, 1.2F),
			p -> new SunkenBigPropBlock(p, 1, 1, 12));

	// 2026-12-07 island kinds, each with its own non-destructive per-player cache
	public static final Block OFFICE_CABINET = register("l7_office_cabinet", furniture(MapColor.METAL, SoundType.METAL, 2.0F),
			p -> new Level7CacheBlock(p, 15, "blocks/l7_office_cabinet", SoundEvents.IRON_TRAPDOOR_OPEN, SoundEvents.IRON_TRAPDOOR_CLOSE,
					"message.noclip_backrooms.l7_cache.cabinet.opened", "message.noclip_backrooms.l7_cache.cabinet.empty"));
	public static final Block HOUSE_CHEST = register("l7_house_chest", furniture(MapColor.WOOD, SoundType.WOOD, 1.5F),
			p -> new Level7CacheBlock(p, 11, "blocks/l7_house_chest", SoundEvents.CHEST_OPEN, SoundEvents.CHEST_CLOSE,
					"message.noclip_backrooms.l7_cache.chest.opened", "message.noclip_backrooms.l7_cache.chest.empty"));
	public static final Block TOWER_LOCKER = register("l7_tower_locker", furniture(MapColor.COLOR_BLUE, SoundType.METAL, 1.8F),
			p -> new Level7CacheBlock(p, 12, "blocks/l7_tower_locker", SoundEvents.IRON_TRAPDOOR_OPEN, SoundEvents.IRON_TRAPDOOR_CLOSE,
					"message.noclip_backrooms.l7_cache.locker.opened", "message.noclip_backrooms.l7_cache.locker.empty"));
	public static final Block REEF_CACHE = register("l7_reef_cache", furniture(MapColor.WOOL, SoundType.WOOL, 1.0F),
			p -> new Level7CacheBlock(p, 11, "blocks/l7_reef_cache", SoundEvents.WOOL_BREAK, SoundEvents.WOOL_HIT,
					"message.noclip_backrooms.l7_cache.reef.opened", "message.noclip_backrooms.l7_cache.reef.empty"));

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

	// Batch B: architectural materials, glass and 3D shipwreck / cabin fittings (de-vanillafying landmarks and colossus)
	public static final Block SHIP_GLASS = register("l7_ship_glass", glass(MapColor.COLOR_GRAY), TransparentBlock::new);
	public static final Block MODERN_GLASS = register("l7_modern_glass", glass(MapColor.COLOR_LIGHT_BLUE), TransparentBlock::new);
	public static final Block MODERN_STUCCO = register("l7_modern_stucco", concrete(MapColor.QUARTZ));
	public static final Block PINK_ARCH_STONE = register("l7_pink_arch_stone", concrete(MapColor.TERRACOTTA_PINK));
	public static final Block HOSPITAL_TILE = register("l7_hospital_tile", concrete(MapColor.COLOR_LIGHT_GRAY));
	public static final Block VERDIGRIS_BRONZE = register("l7_verdigris_bronze", metal(MapColor.WARPED_NYLIUM));
	public static final Block ENGINE_BLOCK = register("l7_engine_block", metal(MapColor.COLOR_GRAY));
	public static final Block ENGINE_PISTON = register("l7_engine_piston", furniture(MapColor.COLOR_GRAY, SoundType.METAL, 3.0F),
			p -> new SunkenBigPropBlock(p, 1, 1, 32));
	public static final Block SHIP_PHONOGRAPH = register("l7_ship_phonograph", furniture(MapColor.WOOD, SoundType.WOOD, 1.8F),
			Level7PhonographBlock::new);
	public static final Block HULL_PORTHOLE = register("l7_hull_porthole", metal(MapColor.COLOR_GRAY).noOcclusion(),
			p -> new SunkenBigPropBlock(p, 1, 1, 16));
	public static final Block BIOLUM_BARNACLE = register("l7_biolum_barnacle", Properties.of().mapColor(MapColor.COLOR_CYAN)
			.strength(0.4F).sound(SoundType.CALCITE).noCollision().noOcclusion().lightLevel(s -> 5),
			p -> new SunkenBigPropBlock(p, 1, 1, 5));
	public static final Block SHIP_STAIR = register("l7_ship_stair", furniture(MapColor.WOOD, SoundType.WOOD, 2.0F),
			p -> new StairBlock(Blocks.DARK_OAK_PLANKS.defaultBlockState(), p));
	public static final Block RUSTED_GIRDER = register("l7_rusted_girder", metal(MapColor.TERRACOTTA_BROWN).noOcclusion(),
			p -> new SunkenBigPropBlock(p, 1, 1, 16));
	public static final Block BRONZE_STAIR = register("l7_bronze_stair", metal(MapColor.WARPED_NYLIUM).noOcclusion(),
			p -> new StairBlock(Blocks.IRON_BLOCK.defaultBlockState(), p));
	/** Rounds off the pink arch's stepped curve, inside and out. */
	public static final Block PINK_ARCH_STAIR = register("l7_pink_arch_stair", concrete(MapColor.TERRACOTTA_PINK).noOcclusion(),
			p -> new StairBlock(Blocks.STONE.defaultBlockState(), p));

	// 2026-12-08 the entrance house as a house (user: not two rectangles): shingled gable roof, board trim, windows, door
	public static final Block HOUSE_SHINGLES = register("l7_house_shingles", concrete(MapColor.COLOR_GRAY).sound(SoundType.WOOD));
	public static final Block HOUSE_SHINGLE_STAIR = register("l7_house_shingle_stair",
			concrete(MapColor.COLOR_GRAY).sound(SoundType.WOOD).noOcclusion(), p -> new StairBlock(Blocks.STONE.defaultBlockState(), p));
	public static final Block HOUSE_TRIM = register("l7_house_trim", furniture(MapColor.TERRACOTTA_WHITE, SoundType.WOOD, 1.5F));
	public static final Block HOUSE_WINDOW = register("l7_house_window", glass(MapColor.COLOR_GRAY), TransparentBlock::new);
	private static final BlockSetType HOUSE_DOOR_SET = BlockSetTypeBuilder.copyOf(BlockSetType.OAK).register(Level7.id("l7_house_door"));
	public static final Block HOUSE_DOOR = register("l7_house_door", Properties.of().mapColor(MapColor.WOOD).strength(2.0F)
			.sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.DESTROY), p -> new DoorBlock(HOUSE_DOOR_SET, p));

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

	private static Properties glass(MapColor color) {
		return Properties.of().mapColor(color).strength(0.8F).sound(SoundType.GLASS).noOcclusion()
				.isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false);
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
