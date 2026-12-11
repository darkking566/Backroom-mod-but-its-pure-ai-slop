package dev.noclip.backrooms.level9;

import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;

import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.core.sickness.Diseases;
import dev.noclip.backrooms.core.sickness.Sickness;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** Level 9's own items. */
public final class Level9Items {
	/**
	 * Almond water that has sat in a kitchen past its date (四.9): it looks and tastes like the good kind, steadies the
	 * mind the same, and carries the Mandela virus. The label's date is the only tell.
	 */
	public static final Item EXPIRED_ALMOND_WATER = register("l9_expired_almond_water");
	/**
	 * The Ninth Medical Center's waterproof suit (四.9): worn, damp never builds up (core.sickness.Diseases.waterproof
	 * knows it by its id). shortcut: vanilla art, a leather chestplate dyed hazard yellow; no 64px texture of its own yet.
	 */
	public static final Item HAZMAT_SUIT = registerItem("l9_hazmat_suit", new Item.Properties().humanoidArmor(new ArmorMaterial(10,
			java.util.Map.of(ArmorType.HELMET, 0, ArmorType.CHESTPLATE, 1, ArmorType.LEGGINGS, 0, ArmorType.BOOTS, 0, ArmorType.BODY, 0),
			5, SoundEvents.ARMOR_EQUIP_LEATHER, 0.0F, 0.0F, ItemTags.REPAIRS_LEATHER_ARMOR, EquipmentAssets.LEATHER), ArmorType.CHESTPLATE)
			.component(DataComponents.DYED_COLOR, new DyedItemColor(0xE4E400)));

	private Level9Items() {
	}

	public static void register() {
		// loads the fields above
	}

	private static Item registerItem(String name, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Level9.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(properties.setId(key)));
	}

	private static Item register(String name) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Level9.id(name));
		Item.Properties p = new Item.Properties().setId(key).stacksTo(16)
				.food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.6F).alwaysEdible().build(), Consumables.defaultDrink().build())
				.usingConvertsTo(Items.GLASS_BOTTLE);
		return Registry.register(BuiltInRegistries.ITEM, key, new Expired(p));
	}

	private static final class Expired extends Item {
		Expired(Properties properties) {
			super(properties);
		}

		@Override
		public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
			ItemStack result = super.finishUsingItem(stack, level, entity);
			if (entity instanceof ServerPlayer player) {
				PlayerRpg.restoreSanity(player, 35.0F);
				Sickness.infect(player, Diseases.MANDELA);
			}
			return result;
		}

		@Override
		public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
			tooltip.accept(Component.translatable("tooltip.noclip_backrooms.l9_expired_almond_water").withStyle(ChatFormatting.GRAY));
		}
	}
}
