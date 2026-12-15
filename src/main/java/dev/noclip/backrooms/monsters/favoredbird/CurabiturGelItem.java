package dev.noclip.backrooms.monsters.favoredbird;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Bottled semi-solid lime-green Curabitur Gel: hold or apply to repel Deathmoths,
 * or crouch + right-click to taste it at Dr. Treskosik's hazard.
 */
public class CurabiturGelItem extends Item {
	public CurabiturGelItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(stack)) return InteractionResult.PASS;

		if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
			if (!sp.isCreative()) {
				stack.shrink(1);
				ItemStack empty = new ItemStack(Items.GLASS_BOTTLE);
				if (!sp.getInventory().add(empty)) {
					sp.drop(empty, false);
				}
			}
			if (sp.isShiftKeyDown()) {
				// Dr. Treskosik 1958-11-01 lab entry: "very pungent and acidic — inedible! (Tried it myself!)"
				sp.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 140, 0));
				sp.hurtServer(sl, sl.damageSources().magic(), 1.0F);
				sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 0.9F, 1.35F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.curabitur_gel.taste"));
			} else {
				CurabiturGel.applyCoat(sp);
				sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.PLAYERS, 0.95F, 1.15F);
				sl.sendParticles(CurabiturGel.LIME_DUST, sp.getX(), sp.getEyeY(), sp.getZ(), 16, 0.4, 0.45, 0.4, 0.02);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.curabitur_gel.applied"));
			}
			sp.getCooldowns().addCooldown(stack, 15);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> adder, TooltipFlag flag) {
		adder.accept(Component.translatable("lore.noclip_backrooms.curabitur_gel").withStyle(ChatFormatting.GREEN));
		adder.accept(Component.translatable("lore.noclip_backrooms.curabitur_gel.note").withStyle(ChatFormatting.GRAY));
	}
}
