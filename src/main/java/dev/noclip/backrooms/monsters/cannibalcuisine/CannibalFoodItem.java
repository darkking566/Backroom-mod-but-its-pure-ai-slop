package dev.noclip.backrooms.monsters.cannibalcuisine;

import dev.noclip.backrooms.core.rpg.PlayerRpg;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Products dispensed by Entity 36 ("人製品售貨機" / "Cannibal Cuisine"):
 * organ-based snacks and half-full blood soda bottles spiked with extreme dopamine.
 * Grants a short physical rush while draining sanity and binding the wanderer into addiction.
 */
public final class CannibalFoodItem extends Item {
	private final String loreKey;

	public CannibalFoodItem(Properties properties, String loreKey) {
		super(properties);
		this.loreKey = loreKey;
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		ItemStack result = super.finishUsingItem(stack, level, entity);
		if (entity instanceof ServerPlayer player) {
			// High-dopamine euphoria + slight pain numbing, paired with sanity erosion and addiction.
			player.addEffect(new MobEffectInstance(MobEffects.SPEED, 20 * 12, 0));
			player.addEffect(new MobEffectInstance(MobEffects.HASTE, 20 * 12, 0));
			player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 12, 0));
			PlayerRpg.drainSanity(player, 14.0F);
			CannibalAddiction.onConsume(player);
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.cannibal_cuisine.consumed")
					.withStyle(ChatFormatting.DARK_RED));
		}
		return result;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> tooltip, TooltipFlag flag) {
		super.appendHoverText(stack, context, display, tooltip, flag);
		tooltip.accept(Component.translatable(loreKey).withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
	}
}
