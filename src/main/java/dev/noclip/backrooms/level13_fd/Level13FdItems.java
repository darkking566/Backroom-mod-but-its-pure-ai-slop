package dev.noclip.backrooms.level13_fd;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Custom items for Level 13_fd: deceptive toxic edibles and bottled Phyllodoce specimen.
 */
public final class Level13FdItems {
	public static final Item LEFTOVER_MEAL = registerToxic("l13f_leftover_meal",
			new Item.Properties().stacksTo(8)
					.food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.2F).alwaysEdible().build()));
	public static final Item TOXIC_PETAL = registerToxic("l13f_toxic_petal",
			new Item.Properties().stacksTo(16)
					.food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.1F).alwaysEdible().build()));
	public static final Item BOTTLED_PHYLLODOCE = register("l13f_bottled_phyllodoce",
			new Item.Properties().stacksTo(1));

	private Level13FdItems() {
	}

	private static Item register(String id, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BackroomsMod.id(id));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(properties.setId(key)));
	}

	private static Item registerToxic(String id, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BackroomsMod.id(id));
		return Registry.register(BuiltInRegistries.ITEM, key, new ToxicFoodItem(properties.setId(key)));
	}

	public static void register() {
		// Triggers static initialization
	}

	private static final class ToxicFoodItem extends Item {
		ToxicFoodItem(Properties properties) {
			super(properties);
		}

		@Override
		public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
			ItemStack result = super.finishUsingItem(stack, level, entity);
			if (!level.isClientSide() && entity instanceof ServerPlayer sp) {
				Level13FdToxin.ingest(sp);
			}
			return result;
		}
	}
}
