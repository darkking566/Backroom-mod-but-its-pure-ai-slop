package dev.noclip.backrooms.core.economy;

import com.mojang.serialization.Codec;
import dev.noclip.backrooms.BackroomsMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * There are no credits any more (the user, 2026-12-01): all money is the Backrooms common currency, coins carried in the
 * pocket (Economy.LOST_COIN). What was priced in credits is charged and paid in coins, ten credits to the coin, rounded
 * up when paying and down when being paid. {@link #CREDITS} is kept only so old worlds still load; nothing reads it.
 */
public final class Wallet {
	public static final AttachmentType<Long> CREDITS = AttachmentRegistry.create(BackroomsMod.id("credits"),
			builder -> builder
					.initializer(() -> 0L)
					.persistent(Codec.LONG)
					.copyOnDeath()
					.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.targetOnly()));

	private Wallet() {
	}

	/** A price that was in credits, in coins: ten to the coin, at least one. */
	public static int coinsFor(long credits) {
		return credits <= 0 ? 0 : (int) Math.max(1, (credits + Economy.CREDITS_PER_COIN - 1) / Economy.CREDITS_PER_COIN);
	}

	/** What the coins in the pocket are worth in old credits (for code that still compares credit prices). */
	public static long of(Player player) {
		return (long) Economy.coins(player.getInventory()) * Economy.CREDITS_PER_COIN;
	}

	/** Pays out what was a credit amount, in coins (ten to the coin, rounded down). */
	public static void add(ServerPlayer player, long credits) {
		int coins = (int) (credits / Economy.CREDITS_PER_COIN);
		if (coins > 0) Economy.giveCoins(player, coins);
	}

	/** For tests: the pocket holds exactly this many credits' worth of coins. */
	public static void set(ServerPlayer player, long credits) {
		Economy.takeCoins(player.getInventory(), Economy.coins(player.getInventory()));
		add(player, credits);
	}

	/** Takes what was a credit price, in coins, if the pocket holds them; returns whether it did. */
	public static boolean take(ServerPlayer player, long credits) {
		if (credits < 0) return false;
		return Economy.takeCoins(player.getInventory(), coinsFor(credits));
	}
}
