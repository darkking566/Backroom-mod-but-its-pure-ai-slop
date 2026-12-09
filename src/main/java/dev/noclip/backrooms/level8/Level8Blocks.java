package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.gravity.StillWaterBlock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;

/** Level 8's own blocks (B07 adds the rock and materials). */
public final class Level8Blocks {
	/** B05: still water for caves whose floor is not down; its pull is the cave's down. Generated only, no item. */
	public static final Block STILL_WATER = register("l8_still_water", Properties.of().mapColor(MapColor.WATER)
			.strength(-1.0F, 3600000.0F).noCollision().noOcclusion().noLootTable().replaceable().sound(SoundType.EMPTY));

	private Level8Blocks() {
	}

	public static void register() {
		// loads the fields above
	}

	private static Block register(String name, Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Level8.id(name));
		Block block = new StillWaterBlock(properties.setId(key));
		return Registry.register(BuiltInRegistries.BLOCK, key, block);
	}
}
