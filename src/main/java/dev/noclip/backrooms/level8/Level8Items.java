package dev.noclip.backrooms.level8;

import dev.noclip.backrooms.core.Cold;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.Level;

/**
 * What Hammotz sells (附件 #14, B13): the orange caving suit its tailor sews (Wikidot: worn against hypothermia) and the
 * hot soup from its kitchen; the kazoo of the bonfire community's story (B14).
 * <p>shortcut: all wear vanilla art (a leather chestplate dyed orange, the mushroom stew bowl, the goat horn), no 64px
 * textures of their own yet.
 */
public final class Level8Items {
	private static final ResourceKey<CreativeModeTab> GEAR_TAB = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Level8.id("tools_props_and_gear"));
	/** The suit's orange. */
	static final int SUIT_ORANGE = 0xE0701E;
	/** Cold a bowl of soup takes away. */
	static final double SOUP_WARMTH = 40.0;

	private static final ArmorMaterial SUIT_MATERIAL = new ArmorMaterial(12, defense(), 10, SoundEvents.ARMOR_EQUIP_LEATHER, 0.0F, 0.0F,
			ItemTags.REPAIRS_LEATHER_ARMOR, EquipmentAssets.LEATHER);

	public static final Item CAVING_SUIT = register("l8_caving_suit", new Item.Properties().humanoidArmor(SUIT_MATERIAL, ArmorType.CHESTPLATE)
			.component(DataComponents.DYED_COLOR, new DyedItemColor(SUIT_ORANGE)), Item::new);
	public static final Item HOT_SOUP = register("l8_hot_soup", new Item.Properties().stacksTo(1)
			.food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.6F).build()).usingConvertsTo(Items.BOWL), SoupItem::new);
	/** The kazoo Kara wishes for (B14's story). */
	public static final Item KAZOO = register("l8_kazoo", new Item.Properties().stacksTo(1), Item::new);

	private Level8Items() {
	}

	public static void register() {
		CreativeModeTabEvents.modifyOutputEvent(GEAR_TAB).register(output -> {
			output.accept(CAVING_SUIT);
			output.accept(HOT_SOUP);
			output.accept(KAZOO);
		});
	}

	public static boolean wearingSuit(Player player) {
		return player.getItemBySlot(EquipmentSlot.CHEST).is(CAVING_SUIT);
	}

	private static Map<ArmorType, Integer> defense() {
		Map<ArmorType, Integer> map = new EnumMap<>(ArmorType.class);
		for (ArmorType type : ArmorType.values()) map.put(type, 0);
		map.put(ArmorType.CHESTPLATE, 2);
		return map;
	}

	private static Item register(String name, Item.Properties properties, Function<Item.Properties, Item> factory) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Level8.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	/** Hot soup: food, and the cold leaves you when the bowl is empty. */
	private static final class SoupItem extends Item {
		SoupItem(Properties properties) {
			super(properties);
		}

		@Override
		public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
			if (!level.isClientSide() && entity instanceof Player player) Cold.set(player, Math.max(0.0, Cold.get(player) - SOUP_WARMTH));
			return super.finishUsingItem(stack, level, entity);
		}
	}
}
