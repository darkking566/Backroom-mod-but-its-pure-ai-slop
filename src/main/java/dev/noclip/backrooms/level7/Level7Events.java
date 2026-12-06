package dev.noclip.backrooms.level7;

import com.mojang.serialization.Codec;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Level 7's per-player server tick, once a second. B05: the bone fog settles on bare skin (Fandom: the fog is bone
 * dust that settles on skin; the longer you stay, the worse it gets). Standing out on the open surface raises the
 * deposit, going indoors slowly clears it and getting into the water washes it off; a heavy deposit drains sanity.
 * The deposit lives on the player (synced to their own client for the edge grit), so there is no static state.
 */
public final class Level7Events {
	public static final AttachmentType<Integer> SKIN_DEPOSIT = AttachmentRegistry.create(Level7.id("l7_skin_deposit"),
			builder -> builder.initializer(() -> 0).persistent(Codec.INT)
					.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	private Level7Events() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Level7Events::tick);
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 20 != 0) return;
		for (ServerLevel level : Level7.activeLevels(server)) {
			for (ServerPlayer player : level.players()) {
				if (player.isSpectator()) continue;
				int before = deposit(player);
				int after = Level7SkinDeposit.next(before, player.isInWater(), outdoorsAboveSea(level, player));
				if (after != before) player.setAttached(SKIN_DEPOSIT, after);
				float drain = Level7SkinDeposit.sanityDrain(after);
				if (drain > 0.0F && !player.isCreative()) PlayerRpg.drainSanity(player, drain);
			}
		}
	}

	public static int deposit(net.minecraft.world.entity.player.Player player) {
		Integer d = player.getAttached(SKIN_DEPOSIT);
		return d == null ? 0 : d;
	}

	private static boolean outdoorsAboveSea(ServerLevel level, ServerPlayer player) {
		return player.getY() > Level7Layout.SEA_TOP && level.canSeeSky(player.blockPosition().above());
	}
}
