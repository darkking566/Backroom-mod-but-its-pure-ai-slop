package dev.noclip.backrooms.level9;

import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TintedParticleLeavesBlock;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.fabricmc.fabric.api.object.builder.v1.block.type.BlockSetTypeBuilder;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;

/** Level 9's own blocks (docs/5-樓層/016-Level9-黑暗郊區.md 二.3); all ids start with l9_. */
public final class Level9Blocks {
	// B03: the sodium street lamps, the street's main light (二.3). Street furniture: it cannot be broken or taken.
	public static final Block LAMP_POST = registerNoItem("l9_lamp_post", fixture(MapColor.COLOR_GREEN).noOcclusion(), Level9PostBlock::new);
	public static final Block SODIUM_LAMP = registerNoItem("l9_sodium_lamp", fixture(MapColor.COLOR_GREEN).noOcclusion()
			.lightLevel(s -> s.getValue(Level9LampBlock.LIT) ? 15 : 0), Level9LampBlock::new);

	// B06: the base materials (二.3), 128px labPBR; broken, they give materials (tools/make_level_block_drops.py).
	public static final Block ASPHALT = register("l9_asphalt", stone(MapColor.COLOR_BLACK), Block::new);
	public static final Block ASPHALT_SLAB = register("l9_asphalt_slab", stone(MapColor.COLOR_BLACK), SlabBlock::new);
	public static final Block ROAD_PAINT = register("l9_road_paint", stone(MapColor.SNOW), Block::new);
	public static final Block ROAD_PAINT_SLAB = register("l9_road_paint_slab", stone(MapColor.SNOW), SlabBlock::new);
	public static final Block SIDEWALK = register("l9_sidewalk", stone(MapColor.STONE), Block::new);
	public static final Block CURB = register("l9_curb", stone(MapColor.STONE), SlabBlock::new);
	public static final Block STORM_DRAIN = register("l9_storm_drain", stone(MapColor.METAL).sound(SoundType.METAL), Block::new);
	public static final Block LAWN = register("l9_lawn", soil(MapColor.GRASS).sound(SoundType.GRASS), Block::new);
	public static final Block SOIL = register("l9_soil", soil(MapColor.DIRT), Block::new);
	public static final Block FOREST_FLOOR = register("l9_forest_floor", soil(MapColor.PODZOL), Block::new);
	public static final Block SILT = register("l9_silt", soil(MapColor.CLAY).sound(SoundType.MUD), Block::new);
	public static final Block NIGHTWOOD_LOG = register("l9_nightwood_log", wood(MapColor.COLOR_BLACK), RotatedPillarBlock::new);
	public static final Block DEAD_LOG = register("l9_dead_log", wood(MapColor.COLOR_LIGHT_GRAY), RotatedPillarBlock::new);
	public static final Block NIGHTWOOD_LEAVES = register("l9_nightwood_leaves", Blocks.leavesProperties(SoundType.GRASS)
			.mapColor(MapColor.COLOR_BLACK), p -> new TintedParticleLeavesBlock(0.01F, p));
	public static final Block SIDING = register("l9_siding", wood(MapColor.COLOR_GREEN), Block::new);
	public static final Block SHINGLES = register("l9_shingles", stone(MapColor.COLOR_GRAY), Block::new);
	public static final Block SHINGLE_STAIRS = register("l9_shingle_stairs", stone(MapColor.COLOR_GRAY),
			p -> new StairBlock(SHINGLES.defaultBlockState(), p));
	public static final Block SHINGLE_SLAB = register("l9_shingle_slab", stone(MapColor.COLOR_GRAY), SlabBlock::new);
	public static final Block PORCH_PLANKS = register("l9_porch_planks", wood(MapColor.WOOD), Block::new);
	public static final Block BEIGE_CARPET = register("l9_beige_carpet", Properties.of().mapColor(MapColor.SAND).strength(0.8F)
			.sound(SoundType.WOOL), Block::new);
	public static final Block WALLPAPER = register("l9_wallpaper", Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).strength(1.0F)
			.sound(SoundType.WOOD), Block::new);
	public static final Block FOUNDATION = register("l9_foundation", stone(MapColor.STONE), Block::new);

	// B07: the houses (四.3).
	private static final BlockSetType HOUSE = BlockSetTypeBuilder.copyOf(BlockSetType.OAK).register(Level9.id("house"));
	public static final Block FRONT_DOOR = register("l9_front_door", wood(MapColor.COLOR_GREEN).strength(4.0F).noOcclusion(),
			p -> new Level9DoorBlock(HOUSE, p));
	public static final Block WINDOW = register("l9_window", Properties.of().mapColor(MapColor.COLOR_GRAY).strength(0.6F)
			.sound(SoundType.GLASS).noOcclusion().isViewBlocking((s, l, pos) -> false), Block::new);
	public static final Block GARAGE_DOOR = register("l9_garage_door", stone(MapColor.COLOR_LIGHT_GRAY).sound(SoundType.METAL), Block::new);
	public static final Block KITCHEN_TILE = register("l9_kitchen_tile", stone(MapColor.QUARTZ), Block::new);
	public static final Block CEILING_LIGHT = register("l9_ceiling_light", Properties.of().mapColor(MapColor.QUARTZ).strength(0.5F)
			.sound(SoundType.GLASS).noOcclusion().noCollision(), Block::new);
	public static final Block PORCH_LIGHT = register("l9_porch_light", Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.5F)
			.sound(SoundType.GLASS).noOcclusion().lightLevel(s -> s.getValue(Level9PorchLightBlock.LIT) ? 10 : 0), Level9PorchLightBlock::new);
	public static final Block TV = register("l9_tv", Properties.of().mapColor(MapColor.COLOR_BROWN).strength(1.8F)
			.sound(SoundType.GLASS).noOcclusion(), Level9TvBlock::new);
	public static final Block BED = register("l9_bed", Properties.of().mapColor(MapColor.WOOL).strength(0.8F).sound(SoundType.WOOD)
			.noOcclusion(), p -> new dev.noclip.backrooms.core.LongBedBlock(p, 9, false));

	// B09: the ways out (五.2).
	public static final Block ARROW_SIGN = register("l9_arrow_sign", Properties.of().mapColor(MapColor.COLOR_GREEN).strength(1.5F)
			.sound(SoundType.METAL).noOcclusion(), Level9ArrowSignBlock::new);
	public static final Block CRACKED_ASPHALT = register("l9_cracked_asphalt", stone(MapColor.COLOR_BLACK), Block::new);
	public static final Block CELLAR_DOOR = register("l9_cellar_door", wood(MapColor.COLOR_BROWN).strength(3.0F).noOcclusion(),
			p -> new Level9CellarDoorBlock(HOUSE, p));

	// B11: the kitchen cupboard, where expired almond water turns up (四.9).
	public static final Block CUPBOARD = register("l9_cupboard", wood(MapColor.WOOD).strength(2.0F), Level9CupboardBlock::new);

	private Level9Blocks() {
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

	static Properties fixture(MapColor color) {
		return Properties.of().mapColor(color).strength(-1.0F, 3600000.0F).noLootTable().sound(SoundType.METAL);
	}

	static Block registerNoItem(String name, Properties properties, Function<Properties, Block> factory) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Level9.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	static Block register(String name, Properties properties, Function<Properties, Block> factory) {
		Block block = registerNoItem(name, properties, factory);
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, Level9.id(name));
		Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		return block;
	}
}
