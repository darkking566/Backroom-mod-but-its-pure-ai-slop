package dev.noclip.backrooms.skybreak;

import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.world.level.material.PushReaction;

/**
 * Skybreak scenic blocks: storm-shadowed meadow turf, transitional penumbra turf, glowing golden sunlit turf,
 * wind-swept grass blades, and distant steel lattice power pylon frames.
 */
public final class SkybreakBlocks {
	public static final List<Block> ALL = new ArrayList<>();

	public static final Block SHADOW_TURF = register("sb_shadow_turf",
			Properties.of().mapColor(MapColor.COLOR_GREEN).strength(0.6F).sound(SoundType.GRASS));
	public static final Block EDGE_TURF = register("sb_edge_turf",
			Properties.of().mapColor(MapColor.GRASS).strength(0.6F).sound(SoundType.GRASS).lightLevel(s -> 9));
	public static final Block SUNLIT_TURF = register("sb_sunlit_turf",
			Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.6F).sound(SoundType.GRASS).lightLevel(s -> 15));

	public static final Block SHADOW_GRASS = register("sb_shadow_grass", grassProps(MapColor.COLOR_GREEN, 0));
	public static final Block SHADOW_TALL_GRASS = register("sb_shadow_tall_grass", grassProps(MapColor.COLOR_GREEN, 0));
	public static final Block EDGE_GRASS = register("sb_edge_grass", grassProps(MapColor.GRASS, 8));
	public static final Block SUNLIT_GRASS = register("sb_sunlit_grass", grassProps(MapColor.COLOR_YELLOW, 15));

	public static final Block PYLON_LATTICE = register("sb_pylon_lattice",
			Properties.of().mapColor(MapColor.METAL).strength(3.0F, 6.0F).sound(SoundType.METAL)
					.noOcclusion().isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false));
	public static final Block PYLON_CROSSARM = register("sb_pylon_crossarm",
			Properties.of().mapColor(MapColor.METAL).strength(3.0F, 6.0F).sound(SoundType.METAL)
					.noOcclusion().isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false));

	private SkybreakBlocks() {
	}

	public static void register() {
		// Triggers static initialization of all block & item registrations.
	}

	private static Properties grassProps(MapColor color, int light) {
		return Properties.of()
				.mapColor(color)
				.replaceable()
				.noCollision()
				.instabreak()
				.noOcclusion()
				.sound(SoundType.GRASS)
				.lightLevel(s -> light)
				.pushReaction(PushReaction.DESTROY);
	}

	private static Block register(String name, Properties properties) {
		return register(name, properties, Block::new);
	}

	private static Block register(String name, Properties properties, Function<Properties, Block> factory) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, Skybreak.id(name));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, Skybreak.id(name));
		Block block = factory.apply(properties.setId(blockKey));
		Registry.register(BuiltInRegistries.BLOCK, blockKey, block);
		Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		ALL.add(block);
		return block;
	}
}
