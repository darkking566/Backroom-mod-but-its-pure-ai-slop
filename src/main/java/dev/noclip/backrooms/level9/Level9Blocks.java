package dev.noclip.backrooms.level9;

import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;

/** Level 9's own blocks (docs/5-樓層/016-Level9-黑暗郊區.md 二.3); all ids start with l9_. */
public final class Level9Blocks {
	// B03: the sodium street lamps, the street's main light (二.3). Street furniture: it cannot be broken or taken.
	public static final Block LAMP_POST = registerNoItem("l9_lamp_post", fixture(MapColor.COLOR_GREEN).noOcclusion(), Level9PostBlock::new);
	public static final Block SODIUM_LAMP = registerNoItem("l9_sodium_lamp", fixture(MapColor.COLOR_GREEN).noOcclusion()
			.lightLevel(s -> s.getValue(Level9LampBlock.LIT) ? 15 : 0), Level9LampBlock::new);

	private Level9Blocks() {
	}

	public static void register() {
		// loads the fields above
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
