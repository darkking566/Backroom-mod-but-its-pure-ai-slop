package dev.noclip.backrooms.level10;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;

/** Level 10's own items. */
public final class Level10Items {
	/** 四.4 (decided 2026-12-11): the wheat of Level 10 hardly feeds at all and leaves you weak; it never spoils. */
	static final int WEAKNESS_TICKS = 400;
	public static final Item WHEAT_BUNDLE = register("l10_wheat_bundle", new Item.Properties().stacksTo(64)
			.food(new FoodProperties.Builder().nutrition(1).saturationModifier(0F).alwaysEdible().build(),
					Consumables.defaultFood().onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.WEAKNESS, WEAKNESS_TICKS))).build()));

	private Level10Items() {
	}

	public static void register() {
		// loads the fields above
	}

	private static Item register(String name, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Level10.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new Tooltip(properties.setId(key)));
	}

	private static final class Tooltip extends Item {
		Tooltip(Properties properties) {
			super(properties);
		}

		@Override
		public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
			tooltip.accept(Component.translatable("tooltip.noclip_backrooms." + BuiltInRegistries.ITEM.getKey(this).getPath())
					.withStyle(ChatFormatting.GRAY));
		}
	}
}
