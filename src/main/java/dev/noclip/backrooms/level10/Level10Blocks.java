package dev.noclip.backrooms.level10;

import java.util.function.Function;
import net.fabricmc.fabric.api.object.builder.v1.block.type.BlockSetTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.MudBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TintedParticleLeavesBlock;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Level 10's own blocks (docs/5-樓層/017-Level10-豐裕麥田.md 二, 三); all ids start with l10_. */
public final class Level10Blocks {
	// the ground (二.1)
	public static final Block SOIL = register("l10_soil", soil(MapColor.DIRT), Block::new);
	/** Under a metre of soil, the worms' ground (四.3): digging into it wakes them. */
	public static final Block WORM_SOIL = register("l10_worm_soil", soil(MapColor.TERRACOTTA_BROWN).sound(SoundType.ROOTED_DIRT), Block::new);
	public static final Block FIELD_SOIL = register("l10_field_soil", soil(MapColor.DIRT), Block::new);
	public static final Block MEADOW = register("l10_meadow", soil(MapColor.GRASS).sound(SoundType.GRASS), Block::new);
	public static final Block RUT = register("l10_rut", soil(MapColor.DIRT).strength(0.8F), Level10RutBlock::new);
	public static final Block LAKE_MUD = register("l10_lake_mud", soil(MapColor.TERRACOTTA_CYAN).sound(SoundType.MUD), MudBlock::new);
	public static final Block ASPHALT_PATCH = register("l10_asphalt_patch", stone(MapColor.COLOR_GRAY), Block::new);
	public static final Block FIELDSTONE = register("l10_fieldstone", stone(MapColor.STONE), Block::new);

	// what grows (二.1); none of it grows any further
	public static final Block WHEAT = register("l10_wheat", plant(MapColor.COLOR_YELLOW), p -> new Level10PlantBlock(p, Block.column(14, 0, 16)));
	public static final Block LODGED_WHEAT = register("l10_lodged_wheat", plant(MapColor.COLOR_YELLOW),
			p -> new Level10PlantBlock(p, Block.column(16, 0, 7)));
	public static final Block STUBBLE = register("l10_stubble", plant(MapColor.SAND), p -> new Level10PlantBlock(p, Block.column(14, 0, 5)));
	public static final Block CANOLA = register("l10_canola", plant(MapColor.COLOR_YELLOW), p -> new Level10PlantBlock(p, Block.column(12, 0, 16)));
	public static final Block MEADOW_GRASS = register("l10_meadow_grass", plant(MapColor.GRASS), p -> new Level10PlantBlock(p, Block.column(12, 0, 10)));

	// the hedgerows (二.2)
	public static final Block HEDGE_LOG = register("l10_hedge_log", wood(MapColor.COLOR_BROWN), RotatedPillarBlock::new);
	public static final Block HEDGE_LEAVES = register("l10_hedge_leaves", Blocks.leavesProperties(SoundType.GRASS).mapColor(MapColor.PLANT),
			p -> new TintedParticleLeavesBlock(0.01F, p));

	// out in the field (二.4, 七.1): road furniture cannot be broken
	public static final Block WAYMARK_POST = registerNoItem("l10_waymark_post", fixture(MapColor.WOOD).noOcclusion(), FenceBlock::new);
	public static final Block POLE = registerNoItem("l10_pole", fixture(MapColor.COLOR_BROWN), RotatedPillarBlock::new);
	public static final Block POLE_TOP = registerNoItem("l10_pole_top", fixture(MapColor.COLOR_BROWN).noOcclusion(), FenceBlock::new);
	public static final Block FIELD_POST = register("l10_field_post", wood(MapColor.WOOD).noOcclusion(), FenceBlock::new);
	/** The post by a canola patch, a yellow rag knotted round its top (docs 七.2, exit 184): no item, it is a marker. */
	public static final Block RAG_POST = registerNoItem("l10_rag_post", wood(MapColor.COLOR_YELLOW).noOcclusion(),
			p -> new Level10PropBlock(p, Block.column(6, 0, 16)));
	public static final Block SCARECROW = register("l10_scarecrow", Properties.of().mapColor(MapColor.WOOL).strength(0.8F).sound(SoundType.WOOL)
			.noOcclusion(), p -> new Level10PropBlock(p, Block.box(2, 0, 3, 14, 14, 13)));
	public static final Block PAW_PRINTS = registerNoItem("l10_paw_prints", Properties.of().mapColor(MapColor.DIRT).strength(0.2F)
			.sound(SoundType.GRAVEL).noCollision().noOcclusion().replaceable().pushReaction(PushReaction.DESTROY), CarpetBlock::new);

	// the barns' walls and roofs (三.1)
	public static final Block BARN_PLANKS = register("l10_barn_planks", wood(MapColor.COLOR_RED), Block::new);
	public static final Block SOOTY_PLANKS = register("l10_sooty_planks", wood(MapColor.COLOR_BLACK), Block::new);
	public static final Block OLD_PLANKS = register("l10_old_planks", wood(MapColor.WOOD), Block::new);
	public static final Block OLD_PLANK_SLAB = register("l10_old_plank_slab", wood(MapColor.WOOD), SlabBlock::new);
	public static final Block FLOORBOARDS = register("l10_floorboards", wood(MapColor.WOOD), Block::new);
	public static final Block FLOORBOARD_STAIRS = register("l10_floorboard_stairs", wood(MapColor.WOOD),
			p -> new StairBlock(FLOORBOARDS.defaultBlockState(), p));
	public static final Block SIDING = register("l10_siding", wood(MapColor.QUARTZ), Block::new);
	public static final Block WALLPAPER = register("l10_wallpaper", Properties.of().mapColor(MapColor.SAND).strength(1.0F).sound(SoundType.WOOD),
			Block::new);
	public static final Block TIMBER = register("l10_timber", wood(MapColor.COLOR_BROWN), RotatedPillarBlock::new);
	public static final Block BARN_SHINGLES = register("l10_barn_shingles", wood(MapColor.COLOR_GRAY), Block::new);
	public static final Block BARN_SHINGLE_STAIRS = register("l10_barn_shingle_stairs", wood(MapColor.COLOR_GRAY),
			p -> new StairBlock(BARN_SHINGLES.defaultBlockState(), p));
	public static final Block BARN_SHINGLE_SLAB = register("l10_barn_shingle_slab", wood(MapColor.COLOR_GRAY), SlabBlock::new);
	public static final Block TIN_ROOF = register("l10_tin_roof", metal(MapColor.COLOR_LIGHT_GRAY), Block::new);
	public static final Block TIN_ROOF_STAIRS = register("l10_tin_roof_stairs", metal(MapColor.COLOR_LIGHT_GRAY),
			p -> new StairBlock(TIN_ROOF.defaultBlockState(), p));
	public static final Block TIN_ROOF_SLAB = register("l10_tin_roof_slab", metal(MapColor.COLOR_LIGHT_GRAY), SlabBlock::new);
	public static final Block STAINED_STEP = register("l10_stained_step", wood(MapColor.TERRACOTTA_BROWN), Block::new);
	public static final Block RAIL_FENCE = register("l10_rail_fence", wood(MapColor.WOOD).noOcclusion(), FenceBlock::new);
	public static final Block RAIL_GATE = register("l10_rail_gate", wood(MapColor.WOOD).noOcclusion(), p -> new FenceGateBlock(WoodType.SPRUCE, p));
	public static final Block WINDOW = register("l10_window", Properties.of().mapColor(MapColor.COLOR_GRAY).strength(0.6F).sound(SoundType.GLASS)
			.noOcclusion(), IronBarsBlock::new);
	private static final BlockSetType FARM = BlockSetTypeBuilder.copyOf(BlockSetType.SPRUCE).register(Level10.id("farm"));
	public static final Block SHED_DOOR = register("l10_shed_door", wood(MapColor.WOOD).strength(3.0F).noOcclusion(), p -> new DoorBlock(FARM, p));
	public static final Block FARMHOUSE_DOOR = register("l10_farmhouse_door", wood(MapColor.QUARTZ).strength(3.0F).noOcclusion(),
			p -> new DoorBlock(FARM, p));
	/** 七.4: a farmhouse's inner door that hums; it opens onto Level 5. It cannot be taken down. */
	public static final Block QUIET_DOOR = registerNoItem("l10_quiet_door", fixture(MapColor.COLOR_BROWN).sound(SoundType.WOOD).noOcclusion(),
			p -> new Level10QuietDoorBlock(FARM, p));

	// what is kept in them (三.2–三.4)
	public static final Block HAY_BALE = register("l10_hay_bale", Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.5F)
			.sound(SoundType.GRASS).instrument(NoteBlockInstrument.BANJO), RotatedPillarBlock::new);
	public static final Block LOOSE_HAY = register("l10_loose_hay", Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.1F)
			.sound(SoundType.GRASS).replaceable().noOcclusion(), CarpetBlock::new);
	public static final Block WHEAT_SHEAF = register("l10_wheat_sheaf", Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.5F)
			.sound(SoundType.GRASS), Block::new);
	public static final Block LUMBER_PILE = register("l10_lumber_pile", wood(MapColor.WOOD), RotatedPillarBlock::new);
	public static final Block NAIL_KEG = register("l10_nail_keg", wood(MapColor.WOOD).noOcclusion(),
			p -> new Level10SearchBlock(p, Level10SearchBlock.Find.KEG, Block.column(12, 0, 14)));
	public static final Block MEG_CRATE = register("l10_meg_crate", wood(MapColor.COLOR_GREEN).noOcclusion(),
			p -> new Level10SearchBlock(p, Level10SearchBlock.Find.MEG, Block.box(1, 0, 2, 15, 12, 14)));
	public static final Block CUPBOARD = register("l10_cupboard", wood(MapColor.WOOD).noOcclusion(),
			p -> new Level10SearchBlock(p, Level10SearchBlock.Find.CUPBOARD, Block.box(0, 0, 3, 16, 16, 16)));
	public static final Block CART = register("l10_cart", wood(MapColor.WOOD).noOcclusion(), p -> new Level10PropBlock(p, Block.box(0, 0, 1, 16, 12, 15)));
	public static final Block MILK_CAN = register("l10_milk_can", metal(MapColor.METAL).noOcclusion(), p -> new Level10PropBlock(p, Block.column(9, 0, 14)));
	public static final Block FEED_SACK = register("l10_feed_sack", Properties.of().mapColor(MapColor.SAND).strength(0.6F).sound(SoundType.WOOL)
			.noOcclusion(), p -> new Level10PropBlock(p, Block.box(2, 0, 3, 14, 10, 13)));
	public static final Block TOOL_RACK = register("l10_tool_rack", wood(MapColor.WOOD).noOcclusion(),
			p -> new Level10PropBlock(p, Block.box(0, 0, 13, 16, 16, 16)));
	public static final Block TROUGH = register("l10_trough", wood(MapColor.WOOD).noOcclusion(), p -> new Level10PropBlock(p, Block.box(0, 0, 3, 16, 8, 13)));
	public static final Block TABLE = register("l10_table", wood(MapColor.WOOD).noOcclusion(), p -> new Level10PropBlock(p, Block.box(0, 0, 0, 16, 14, 16)));
	public static final Block BEDROLL = register("l10_bedroll", Properties.of().mapColor(MapColor.COLOR_GREEN).strength(0.3F).sound(SoundType.WOOL),
			CarpetBlock::new);
	/** 三.3: M.E.G.'s notice, nailed up where you come in; what it says is read off it (Level10Hints). */
	public static final Block NOTICE_BOARD = register("l10_notice_board", wood(MapColor.WOOD).noOcclusion(),
			p -> new Level10PropBlock(p, Block.box(0, 2, 14, 16, 14, 16)));
	public static final Block BURNT_POT = register("l10_burnt_pot", metal(MapColor.COLOR_BLACK).noOcclusion(),
			p -> new Level10PropBlock(p, Block.column(10, 0, 7)));
	public static final Block DOG_BOWL = register("l10_dog_bowl", metal(MapColor.METAL).noOcclusion(), p -> new Level10PropBlock(p, Block.column(8, 0, 3)));
	public static final Block STOVE = register("l10_stove", metal(MapColor.COLOR_BLACK).noOcclusion(), Level10StoveBlock::new);
	/** 二.3: the oil lamps, lit in M.E.G.'s barns, dead or fallen elsewhere. */
	public static final Block OIL_LAMP = register("l10_oil_lamp", metal(MapColor.METAL).strength(0.5F).noOcclusion()
			.lightLevel(s -> s.getValue(Level10LampBlock.MODE) == Level10LampBlock.Mode.LIT ? 12 : 0), Level10LampBlock::new);
	/** M.E.G.'s battery work lamp, on the barn's beam: their barns are the only bright ones. */
	public static final Block WORK_LAMP = register("l10_work_lamp", metal(MapColor.COLOR_YELLOW).strength(0.8F).noOcclusion().lightLevel(s -> 14),
			p -> new Level10PropBlock(p, Block.box(4, 0, 4, 12, 10, 12)));

	private Level10Blocks() {
	}

	public static void register() {
		// loads the fields above
	}

	static Properties stone(MapColor color) {
		return Properties.of().mapColor(color).strength(1.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE);
	}

	static Properties soil(MapColor color) {
		return Properties.of().mapColor(color).strength(0.5F).sound(SoundType.GRAVEL);
	}

	static Properties wood(MapColor color) {
		return Properties.of().mapColor(color).strength(2.0F).sound(SoundType.WOOD);
	}

	static Properties metal(MapColor color) {
		return Properties.of().mapColor(color).strength(2.5F).sound(SoundType.METAL);
	}

	static Properties plant(MapColor color) {
		return Properties.of().mapColor(color).noCollision().instabreak().sound(SoundType.CROP).replaceable().pushReaction(PushReaction.DESTROY)
				.offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ);
	}

	static Properties fixture(MapColor color) {
		return Properties.of().mapColor(color).strength(-1.0F, 3600000.0F).noLootTable().sound(SoundType.WOOD);
	}

	static Block registerNoItem(String name, Properties properties, Function<Properties, Block> factory) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Level10.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	static Block register(String name, Properties properties, Function<Properties, Block> factory) {
		Block block = registerNoItem(name, properties, factory);
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, Level10.id(name));
		Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		return block;
	}
}
