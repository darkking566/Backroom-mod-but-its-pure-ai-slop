package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.gravity.StillWaterBlock;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ColorRGBA;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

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

	private Level8Blocks() {
	}

	public static void register() {
		// loads the fields above
	}

	private static Properties rock(MapColor color) {
		return Properties.of().mapColor(color).strength(2.0F, 6.0F).sound(SoundType.STONE);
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
