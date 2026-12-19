package dev.noclip.backrooms.level13;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Regenerating pre-packaged fridge rations for Level 13 (docs/5-樓層/019b-Level13-溫水煮青蛙.md 四.2):
 * mildly sustaining earth-brandless comfort snacks that gradually feed apathy while consumed in the level.
 */
public final class Level13Items {
	private static final ResourceKey<CreativeModeTab> CREATIVE_GEAR_TAB = ResourceKey.create(
			Registries.CREATIVE_MODE_TAB, BackroomsMod.id("tools_props_and_gear"));

	public static final Item MICROWAVE_MEAL = register("l13_microwave_meal",
			new Item.Properties().stacksTo(16).rarity(Rarity.COMMON),
			p -> new SnackItem(p, "lore.noclip_backrooms.l13_microwave_meal", 6, 0.5F, 8.0, 0.0F, false, SoundEvents.GENERIC_EAT.value()));
	public static final Item RETRO_COLA = register("l13_retro_cola",
			new Item.Properties().stacksTo(16).rarity(Rarity.COMMON),
			p -> new SnackItem(p, "lore.noclip_backrooms.l13_retro_cola", 3, 0.3F, 6.0, 0.0F, true, SoundEvents.GENERIC_DRINK.value()));
	public static final Item MINI_ORANGE_JUICE = register("l13_mini_orange_juice",
			new Item.Properties().stacksTo(16).rarity(Rarity.COMMON),
			p -> new SnackItem(p, "lore.noclip_backrooms.l13_mini_orange_juice", 3, 0.3F, 5.0, 4.0F, false, SoundEvents.GENERIC_DRINK.value()));

	private Level13Items() {
	}

	public static void register() {
		CreativeModeTabEvents.modifyOutputEvent(CREATIVE_GEAR_TAB).register(output -> {
			output.accept(MICROWAVE_MEAL);
			output.accept(RETRO_COLA);
			output.accept(MINI_ORANGE_JUICE);
		});
	}

	public static ItemStack randomFridgeSnack(RandomSource random) {
		int pick = random.nextInt(3);
		Item item = switch (pick) {
			case 0 -> MICROWAVE_MEAL;
			case 1 -> RETRO_COLA;
			default -> MINI_ORANGE_JUICE;
		};
		return new ItemStack(item, 1);
	}

	private static Item register(String name, Item.Properties properties, Function<Item.Properties, Item> factory) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BackroomsMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	private static final class SnackItem extends Item {
		private final String loreKey;
		private final int nutrition;
		private final float saturation;
		private final double apathyGain;
		private final float sanityGain;
		private final boolean speedBoost;
		private final SoundEvent sound;

		SnackItem(Properties properties, String loreKey, int nutrition, float saturation,
				double apathyGain, float sanityGain, boolean speedBoost, SoundEvent sound) {
			super(properties);
			this.loreKey = loreKey;
			this.nutrition = nutrition;
			this.saturation = saturation;
			this.apathyGain = apathyGain;
			this.sanityGain = sanityGain;
			this.speedBoost = speedBoost;
			this.sound = sound;
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
				Consumer<Component> adder, TooltipFlag flag) {
			adder.accept(Component.translatable(loreKey).withStyle(ChatFormatting.GRAY));
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (!player.getFoodData().needsFood() && !Level13.is(level) && sanityGain <= 0.0F) {
				return InteractionResult.PASS;
			}
			if (player instanceof ServerPlayer serverPlayer) {
				serverPlayer.getFoodData().eat(nutrition, saturation);
				if (speedBoost) {
					serverPlayer.addEffect(new MobEffectInstance(MobEffects.SPEED, 160, 0, true, false));
				}
				if (sanityGain > 0.0F) {
					PlayerRpg.restoreSanity(serverPlayer, sanityGain);
				}
				if (Level13.is(level)) {
					Level13Apathy.add(serverPlayer, apathyGain);
				}
				level.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, 0.7F, 1.0F);
				if (!player.isCreative()) stack.shrink(1);
				player.getCooldowns().addCooldown(stack, 20);
			}
			return InteractionResult.SUCCESS;
		}
	}
}
