package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.gravity.StillWaterBlock;
import dev.noclip.backrooms.props.BigPropBlock;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ColorRGBA;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Level 8's own blocks (docs/5-樓層/015-Level8-洞穴系統.md 二.2). Rock and rubble drop materials (tools/make_level_block_drops.py). */
public final class Level8Blocks {
	/** B05: still water for caves whose floor is not down; its pull is the cave's down. Generated only, no item. */
	public static final Block STILL_WATER = registerNoItem("l8_still_water", Properties.of().mapColor(MapColor.WATER)
			.strength(-1.0F, 3600000.0F).noCollision().noOcclusion().noLootTable().replaceable().sound(SoundType.EMPTY),
			StillWaterBlock::new);

	// B07 rock, one per height band (Level8ChunkGenerator): wet grey limestone above, dark brown mudstone in the old
	// layers, frosted blue-grey rock by the cold pools at the bottom.
	public static final Block LIMESTONE = register("l8_limestone", rock(MapColor.STONE), Block::new);
	public static final Block MUDSTONE = register("l8_mudstone", rock(MapColor.TERRACOTTA_BROWN), Block::new);
	public static final Block FROST_ROCK = register("l8_frost_rock", rock(MapColor.ICE).friction(0.8F), Block::new);
	/** Loose rubble: falls the cave's way (mixin FallingBlockGravity). */
	public static final Block RUBBLE = register("l8_rubble", Properties.of().mapColor(MapColor.STONE).strength(0.6F)
			.sound(SoundType.GRAVEL), p -> new ColoredFallingBlock(new ColorRGBA(0xFF5B5852), p));
	/** Stone spike: grows out of any face, so sideways caves have them too (vanilla dripstone only points up or down). */
	public static final Block SPIKE = register("l8_spike", rock(MapColor.STONE).noOcclusion().pushReaction(PushReaction.DESTROY),
			Level8SpikeBlock::new);
	/** B09 Ninth Avenue marker: glowing paint on the tunnel wall. Generated only, no item, and it stays (the way out). */
	public static final Block WAYMARK = registerNoItem("l8_waymark", Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN)
			.strength(-1.0F, 3600000.0F).noCollision().noOcclusion().noLootTable().lightLevel(s -> 9 - 2 * s.getValue(Level8WaymarkBlock.FADE)).sound(SoundType.EMPTY),
			Level8WaymarkBlock::new);
	/** A camp cot (Empty Nest sick bay, B12): two cells long; part of the outpost, so it cannot be broken or taken. */
	public static final Block COT = registerNoItem("l8_cot", Properties.of().mapColor(MapColor.COLOR_GREEN)
			.strength(-1.0F, 3600000.0F).noOcclusion().noLootTable().sound(SoundType.WOOL), Level8CotBlock::new);
	/** B16/Entity 35 stream-bed Xenon Marble deposit (Multidimensional Path): glowing blue orb submerged in water. */
	public static final Block XENON_MARBLE = registerNoItem("l8_xenon_marble", Properties.of().mapColor(MapColor.COLOR_CYAN)
			.strength(0.2F).noOcclusion().lightLevel(s -> 9).sound(SoundType.GLASS), Level8XenonMarbleBlock::new);

	// Phase 1 settlement & camp construction kit (8 blocks)
	public static final Block OUTPOST_FLOOR = register("l8_outpost_floor", metal(MapColor.METAL, 3.0F), Block::new);
	public static final Block STEEL_STRUT = register("l8_steel_strut", metal(MapColor.COLOR_GRAY, 3.5F), Block::new);
	public static final Block WORK_LAMP = register("l8_work_lamp", metal(MapColor.COLOR_YELLOW, 1.0F)
			.noOcclusion().lightLevel(s -> s.getValue(Level8WorkLampBlock.LIT) ? 13 : 0), Level8WorkLampBlock::new);
	public static final Block TENT_CANVAS = register("l8_tent_canvas", cloth(MapColor.COLOR_ORANGE).noOcclusion(), Level8TentCanvasBlock::new);
	public static final Block TENT_CANVAS_DIRTY = register("l8_tent_canvas_dirty", cloth(MapColor.COLOR_BROWN).noOcclusion(),
			p -> new ShapedBlock(p, Block.box(0, 0, 0, 16, 10, 16)));
	public static final Block TENT_FRAME = register("l8_tent_frame", Properties.of().mapColor(MapColor.WOOD)
			.strength(1.2F).noOcclusion().sound(SoundType.WOOD), p -> new ShapedBlock(p, Block.box(6, 0, 6, 10, 16, 10)));
	public static final Block TATTERED_SHEET = register("l8_tattered_sheet", cloth(MapColor.TERRACOTTA_WHITE)
			.noCollision().noOcclusion().pushReaction(PushReaction.DESTROY), p -> new ShapedBlock(p, Block.box(0, 0, 0, 16, 1.5, 16)));
	public static final Block CRATE_STACK = register("l8_crate_stack", Properties.of().mapColor(MapColor.WOOD)
			.strength(1.5F, 3.0F).sound(SoundType.WOOD), Block::new);

	// Phase 1 settlement & entrance pool props (9 blocks)
	public static final Block WELCOME_SIGN = registerNoItem("l8_welcome_sign", Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN)
			.strength(-1.0F, 3600000.0F).noOcclusion().noLootTable().lightLevel(s -> 9).sound(SoundType.METAL), Level8WelcomeSignBlock::new);
	public static final Block RADIO_DESK = register("l8_radio_desk", metal(MapColor.COLOR_GREEN, 1.5F)
			.noOcclusion().lightLevel(s -> 3), p -> new Level8PropBlock(p, 1, 0, 2, 15, 13, 14));
	public static final Block MAP_TABLE = register("l8_map_table", Properties.of().mapColor(MapColor.WOOD)
			.strength(1.5F).noOcclusion().sound(SoundType.WOOD), p -> new BigPropBlock(p, 2, 1, 15));
	public static final Block LAB_BENCH = register("l8_lab_bench", metal(MapColor.COLOR_LIGHT_GRAY, 2.0F)
			.noOcclusion(), p -> new BigPropBlock(p, 2, 1, 16));
	public static final Block SOUP_CAULDRON = register("l8_soup_cauldron", metal(MapColor.COLOR_BLACK, 2.0F)
			.noOcclusion().lightLevel(s -> 7), p -> new Level8PropBlock(p, 1, 0, 1, 15, 14, 15));
	public static final Block HOT_BATH_TUB = register("l8_hot_bath_tub", Properties.of().mapColor(MapColor.WOOD)
			.strength(2.0F).noOcclusion().sound(SoundType.WOOD), Level8BathTubBlock::new);
	public static final Block GEAR_RACK = register("l8_gear_rack", metal(MapColor.COLOR_ORANGE, 1.8F)
			.noOcclusion(), p -> new Level8PropBlock(p, 2, 0, 3, 14, 16, 13));
	public static final Block FOUNDER_FRAME = register("l8_founder_frame", Properties.of().mapColor(MapColor.WOOD)
			.strength(0.6F).noOcclusion().sound(SoundType.WOOD), Level8FounderFrameBlock::new);
	public static final Block FIELD_DESK = register("l8_field_desk", Properties.of().mapColor(MapColor.WOOD)
			.strength(1.5F).noOcclusion().sound(SoundType.WOOD), Level8FieldDeskBlock::new);

	// Phase 2 geological, danger-zone & landmark surface blocks (12 blocks)
	public static final Block TAR_SURFACE = register("l8_tar_surface", rock(MapColor.COLOR_BLACK).friction(0.45F), Block::new);
	public static final Block ASPHALT = register("l8_asphalt", rock(MapColor.COLOR_BLACK), Block::new);
	public static final Block ASPHALT_LINE = register("l8_asphalt_line", rock(MapColor.COLOR_YELLOW), RotatedPillarBlock::new);
	public static final Block SULFUR_MAT = register("l8_sulfur_mat", Properties.of().mapColor(MapColor.COLOR_YELLOW)
			.strength(0.8F).sound(SoundType.WET_GRASS), Level8VariantBlock::new);
	public static final Block MOTH_COCOON = register("l8_moth_cocoon", cloth(MapColor.TERRACOTTA_WHITE), Level8VariantBlock::new);
	public static final Block MOTH_EGG_FILM = register("l8_moth_egg_film", cloth(MapColor.TERRACOTTA_WHITE)
			.noCollision().noOcclusion().pushReaction(PushReaction.DESTROY), p -> new ShapedBlock(p, Block.box(0, 0, 0, 16, 1.5, 16)));
	public static final Block FLESH_WALL = register("l8_flesh_wall", Properties.of().mapColor(MapColor.NETHER)
			.strength(1.4F, 4.0F).sound(SoundType.WART_BLOCK), Block::new);
	public static final Block FLESH_TENDON = register("l8_flesh_tendon", Properties.of().mapColor(MapColor.COLOR_RED)
			.strength(1.6F, 4.5F).sound(SoundType.WART_BLOCK), Block::new);
	public static final Block DARK_MUD = register("l8_dark_mud", Properties.of().mapColor(MapColor.TERRACOTTA_BROWN)
			.strength(0.7F).sound(SoundType.MUD), Block::new);
	public static final Block CAVE_BASALT = register("l8_cave_basalt", rock(MapColor.DEEPSLATE), Block::new);
	public static final Block RAZOR_WIRE = register("l8_razor_wire", metal(MapColor.COLOR_GRAY, 2.5F)
			.noOcclusion(), Level8RazorWireBlock::new);
	public static final Block SEARCHLIGHT = register("l8_searchlight", metal(MapColor.COLOR_YELLOW, 2.0F)
			.noOcclusion().lightLevel(s -> 15), p -> new Level8PropBlock(p, 2, 0, 2, 14, 15, 14));

	// Phase 2 iconic wonders & ruins 3D carved props (13 blocks)
	public static final Block STONE_VIOLIN = register("l8_stone_violin", rock(MapColor.STONE).noOcclusion(),
			p -> new Level8InstrumentBlock(p, 3, 0, 10, 13, 16, 16, SoundEvents.NOTE_BLOCK_CHIME.value(), 1.0F));
	public static final Block STONE_GUITAR = register("l8_stone_guitar", rock(MapColor.STONE).noOcclusion(),
			p -> new Level8InstrumentBlock(p, 2, 0, 10, 14, 16, 16, SoundEvents.NOTE_BLOCK_GUITAR.value(), 0.9F));
	public static final Block STONE_TROMBONE = register("l8_stone_trombone", rock(MapColor.STONE).noOcclusion(),
			p -> new Level8InstrumentBlock(p, 1, 2, 10, 15, 14, 16, SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), 0.75F));
	public static final Block STONE_WINDCHIME = register("l8_stone_windchime", rock(MapColor.STONE).noOcclusion(),
			p -> new Level8InstrumentBlock(p, 4, 2, 4, 12, 16, 12, Level8Sounds.CHIME_RESONANCE, 0.95F));
	public static final Block STONE_TOILET = register("l8_stone_toilet", rock(MapColor.STONE).noOcclusion(),
			p -> new Level8PropBlock(p, 3, 0, 2, 13, 14, 15));
	public static final Block STONE_BONGO = register("l8_stone_bongo", rock(MapColor.STONE).noOcclusion(),
			p -> new Level8InstrumentBlock(p, 3, 0, 3, 13, 12, 13, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 1.1F));
	public static final Block ARM_PILLAR = register("l8_arm_pillar", rock(MapColor.QUARTZ).noOcclusion(),
			p -> new ShapedBlock(p, Block.box(2, 0, 2, 14, 16, 14)));
	public static final Block ARM_HAND = register("l8_arm_hand", rock(MapColor.QUARTZ).noOcclusion(),
			p -> new ShapedBlock(p, Block.box(1, 0, 1, 15, 16, 15)));
	public static final Block BLOOD_MOSS = register("l8_blood_moss", Properties.of().mapColor(MapColor.CRIMSON_NYLIUM)
			.strength(0.8F).lightLevel(s -> s.getValue(Level8BloodMossBlock.FLAT) ? 4 : 6).sound(SoundType.NYLIUM), Level8BloodMossBlock::new);
	public static final Block FACE_RELIEF = register("l8_face_relief", rock(MapColor.STONE), Level8FaceReliefBlock::new);
	public static final Block MINER_LAMP_POST = register("l8_miner_lamp_post", metal(MapColor.COLOR_BLACK, 1.5F).noOcclusion(),
			p -> new ShapedBlock(p, Block.box(4, 2, 4, 12, 16, 12)));
	public static final Block MASKED_STELE = register("l8_masked_stele", rock(MapColor.STONE).noOcclusion(),
			p -> new Level8PropBlock(p, 2, 0, 4, 14, 16, 12));
	public static final Block CURSED_PEDESTAL = register("l8_cursed_pedestal", rock(MapColor.DEEPSLATE)
			.noOcclusion().lightLevel(s -> 3), p -> new Level8PropBlock(p, 1, 0, 1, 15, 15, 15));

	// Phase 3 lost-cave holds, old plank bridges, scattered spider glyphs, field notes & packs (5 blocks)
	public static final Block CLIMB_HOLD = register("l8_climb_hold", rock(MapColor.STONE).noOcclusion(),
			Level8ClimbHoldBlock::new);
	public static final Block OLD_PLANK_BRIDGE = register("l8_old_plank_bridge", Properties.of().mapColor(MapColor.WOOD)
			.strength(1.0F).noOcclusion().sound(SoundType.WOOD), Level8OldPlankBridgeBlock::new);
	public static final Block SPIDER_GLYPH = register("l8_spider_glyph", Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN)
			.strength(-1.0F, 3600000.0F).noCollision().noOcclusion().noLootTable().lightLevel(s -> 7).sound(SoundType.STONE),
			Level8SpiderGlyphBlock::new);
	public static final Block FIELD_NOTE = register("l8_field_note", Properties.of().mapColor(MapColor.SAND)
			.strength(0.2F).noCollision().noOcclusion().sound(SoundType.WOOL), Level8FieldNoteBlock::new);
	public static final Block ABANDONED_PACK = register("l8_abandoned_pack", cloth(MapColor.COLOR_BROWN)
			.noOcclusion(), Level8AbandonedPackBlock::new);

	private Level8Blocks() {
	}

	public static void register() {
		// loads the fields above
	}

	private static Properties rock(MapColor color) {
		return Properties.of().mapColor(color).strength(2.0F, 6.0F).sound(SoundType.STONE);
	}

	private static Properties metal(MapColor color, float strength) {
		return Properties.of().mapColor(color).strength(strength, 6.0F).sound(SoundType.METAL);
	}

	private static Properties cloth(MapColor color) {
		return Properties.of().mapColor(color).strength(0.6F).sound(SoundType.WOOL);
	}

	private static final class ShapedBlock extends Block {
		private final VoxelShape shape;

		ShapedBlock(Properties properties, VoxelShape shape) {
			super(properties);
			this.shape = shape;
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return shape;
		}
	}

	private static Block registerNoItem(String name, Properties properties, Function<Properties, Block> factory) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Level8.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	private static Block register(String name, Properties properties, Function<Properties, Block> factory) {
		Block block = registerNoItem(name, properties, factory);
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, Level8.id(name));
		Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		return block;
	}
}
