package dev.noclip.backrooms.level12;

import dev.noclip.backrooms.BackroomsMod;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.object.builder.v1.block.type.BlockSetTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.MapColor;

/**
 * Level 12's blocks (docs/5-樓層/019-Level12-矩陣.md 二.3), all l12_, made by tools/make_level12_assets.py. Nothing here
 * can be broken and nothing has an item: the room and the white are a puzzle, not a quarry.
 */
public final class Level12Blocks {
	public static final Block WALL = register("l12_wall", white(), Block::new);
	public static final Block FLOOR = register("l12_floor", white(), Block::new);
	/** The white beyond the room's open corner, plainer than the room. */
	public static final Block GROUND = register("l12_ground", white(), Block::new);
	/** Under the desk: black, and no way in (原文). */
	public static final Block HOLE = register("l12_hole", fixed(MapColor.COLOR_BLACK, SoundType.STONE), Block::new);

	/** Neither the room's door nor the one out in the white opens by hand: the way out does that (B04). */
	private static final BlockSetType SHUT = BlockSetTypeBuilder.copyOf(BlockSetType.OAK).openableByHand(false).register(BackroomsMod.id("l12_shut"));
	public static final Block DOOR = register("l12_door", fixed(MapColor.SNOW, SoundType.WOOD).noOcclusion(), p -> new DoorBlock(SHUT, p));

	public static final Map<Level12Kind, Block> FURNITURE = new EnumMap<>(Level12Kind.class);

	static {
		for (Level12Kind kind : Level12Kind.values()) {
			FURNITURE.put(kind, register(kind.id(), fixed(kind == Level12Kind.OLD_TV || kind == Level12Kind.MIRROR ? MapColor.COLOR_GRAY : MapColor.WOOD, SoundType.WOOD)
					.noOcclusion(), p -> new Level12FurnitureBlock(p, kind.north)));
		}
	}

	private Level12Blocks() {
	}

	static void register() {
		// loads the class
	}

	static Properties white() {
		return fixed(MapColor.SNOW, SoundType.STONE);
	}

	static Properties fixed(MapColor color, SoundType sound) {
		return Properties.of().mapColor(color).strength(-1.0F, 3600000.0F).noLootTable().sound(sound);
	}

	static Block register(String name, Properties properties, Function<Properties, Block> factory) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, BackroomsMod.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}
}
