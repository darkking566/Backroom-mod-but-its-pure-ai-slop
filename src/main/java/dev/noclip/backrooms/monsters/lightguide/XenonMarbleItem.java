package dev.noclip.backrooms.monsters.lightguide;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.Monsters;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Object 69 - Xenon Marble (氙彈珠):
 * A 2.5 cm condensed-xenon crystal orb that acts as the "egg" of Light Guides.
 * <ul>
 *   <li>Unsealed: glows dimly in hand, throws to shatter and release 1–3 Light Guides, and counts down in dry air
 *       until it hatches on its own (paused underwater or when crafted with Almond Water into a sealed vial).</li>
 *   <li>Sealed: safe to carry or trade with B.N.T.G.; Sneak + Right-click unseals back into a raw marble + Almond Water,
 *       while normal Right-click throws it directly in an emergency.</li>
 * </ul>
 */
public class XenonMarbleItem extends Item {
	private final boolean sealed;

	public XenonMarbleItem(Properties properties, boolean sealed) {
		super(properties);
		this.sealed = sealed;
	}

	public boolean isSealed() {
		return sealed;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(stack)) return InteractionResult.PASS;

		if (sealed && player.isShiftKeyDown()) {
			if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
				if (!sp.isCreative()) stack.shrink(1);
				ItemStack raw = new ItemStack(Monsters.XENON_MARBLE);
				ItemStack almond = new ItemStack(BuiltInRegistries.ITEM.getValue(BackroomsMod.id("almond_water")));
				if (!sp.getInventory().add(raw)) sp.drop(raw, false);
				if (!almond.isEmpty() && !sp.getInventory().add(almond)) sp.drop(almond, false);
				sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 0.85F, 1.2F);
				sl.sendParticles(new DustParticleOptions(0x3FE0C8, 0.8F), sp.getX(), sp.getEyeY(), sp.getZ(), 8, 0.25, 0.25, 0.25, 0.02);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.xenon_marble.unsealed"));
				sp.getCooldowns().addCooldown(stack, 10);
			}
			return InteractionResult.SUCCESS;
		}

		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.ENDER_PEARL_THROW, SoundSource.PLAYERS, 0.6F, 1.35F);
		if (level instanceof ServerLevel sl) {
			ItemStack thrownStack = new ItemStack(this);
			Projectile.spawnProjectileFromRotation(
					(srv, owner, item) -> new XenonMarbleProjectile(srv, owner, item, sealed),
					sl, thrownStack, player, 0.0F, 1.35F, 1.0F);
			if (!player.isCreative()) stack.shrink(1);
			player.getCooldowns().addCooldown(stack, 10);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> adder, TooltipFlag flag) {
		if (sealed) {
			adder.accept(Component.translatable("lore.noclip_backrooms.xenon_marble_sealed").withStyle(ChatFormatting.AQUA));
			return;
		}
		adder.accept(Component.translatable("lore.noclip_backrooms.xenon_marble").withStyle(ChatFormatting.AQUA));
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		int sec = data == null ? 0 : data.copyTag().getIntOr(XenonMarbleHatching.TAG_HATCH_SEC, 0);
		int left = Math.max(0, XenonMarbleHatching.HATCH_SECONDS - sec);
		adder.accept(Component.translatable("lore.noclip_backrooms.xenon_marble.timer", left)
				.withStyle(left <= 30 ? ChatFormatting.YELLOW : ChatFormatting.GRAY));
	}
}
