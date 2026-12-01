package dev.noclip.backrooms.core.economy;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Money found in the Backrooms: the common currency (and the static tape, a collectible that sells well). */
public final class CoinItem extends Item {
	private final int value;

	public CoinItem(Properties properties, int value) {
		super(properties);
		this.value = value;
	}

	public int value() {
		return value;
	}

	/**
	 * No longer paid into the account by a right click (the user, 2026-11-29): the common currency is traded in the
	 * Backrooms as it is, and only M.E.G.'s exchanger (the buyer) turns it into credits.
	 */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer serverPlayer) {
			serverPlayer.sendOverlayMessage(Component.translatable("message.noclip_backrooms.currency_hint"));
		}
		return InteractionResult.PASS;
	}
}
