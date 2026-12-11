package dev.noclip.backrooms.core.story;

import dev.noclip.backrooms.core.Home;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.core.rpg.PlayerStats;
import dev.noclip.backrooms.level0.Level0;
import dev.noclip.backrooms.level0.Level0Space;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Thoughts in the chat (docs/1-遊戲玩法/README.md, "聊天欄的低語"; the user, 2026-11-30): now and then, in grey italics
 * and signed by nobody, a line like "something is watching me". More often the worse the player's sanity. The lines are
 * our own, written after the feel of the Wikidot pages and 狐霖's Backrooms, not copied from them.
 *
 * <p>Also, for anyone in Level 0 the wanderer has not yet shown the way: every few minutes a hint toward him, by
 * walkie-talkie if someone carries one, else written on a wall nearby (core.story.Omens).
 */
public final class Whispers {
	/** How many lines there are (whisper.noclip_backrooms.n). */
	static final int LINES = 24;
	/** Between whispers, in ticks: five to nine minutes, two to four below half sanity. */
	static final int MIN_GAP = 20 * 300, MAX_GAP = 20 * 540, LOW_MIN_GAP = 20 * 120, LOW_MAX_GAP = 20 * 240;
	/** Between hints toward the wanderer: three to five minutes, not in the first one. */
	static final int WANDERER_MIN_GAP = 20 * 180, WANDERER_MAX_GAP = 20 * 300;
	private static final Map<UUID, Integer> NEXT = new HashMap<>();
	private static final Map<UUID, Integer> NEXT_HINT = new HashMap<>();

	private Whispers() {
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			NEXT.clear();
			NEXT_HINT.clear();
		});
		ServerTickEvents.END_SERVER_TICK.register(Whispers::tick);
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		if (now % 20 != 11) return;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			UUID id = player.getUUID();
			if (player.isSpectator() || !Home.inBackrooms(player.level().dimension())) {
				NEXT.remove(id);
				NEXT_HINT.remove(id);
				continue;
			}
			boolean low = low(player);
			Integer next = NEXT.get(id);
			if (next == null || next < now - MAX_GAP * 2) {
				NEXT.put(id, now + gap(player, low));
			} else if (now >= next) {
				NEXT.put(id, now + gap(player, low));
				whisper(player);
			}
			if (Level0.is(player.level()) && !Wanderer.led(player)) {
				Integer hint = NEXT_HINT.get(id);
				if (hint == null || hint < now - WANDERER_MAX_GAP * 2) {
					NEXT_HINT.put(id, now + WANDERER_MIN_GAP + player.getRandom().nextInt(WANDERER_MAX_GAP - WANDERER_MIN_GAP));
				} else if (now >= hint) {
					NEXT_HINT.put(id, now + WANDERER_MIN_GAP + player.getRandom().nextInt(WANDERER_MAX_GAP - WANDERER_MIN_GAP));
					towardWanderer(player);
				}
			}
		}
	}

	private static boolean low(ServerPlayer player) {
		PlayerStats stats = PlayerRpg.get(player);
		return stats.maxSanity() > 0 && stats.sanity() / stats.maxSanity() < 0.5F;
	}

	private static int gap(ServerPlayer player, boolean low) {
		int min = low ? LOW_MIN_GAP : MIN_GAP, max = low ? LOW_MAX_GAP : MAX_GAP;
		return min + player.getRandom().nextInt(max - min + 1);
	}

	/** Levels with lines of their own (level key -> how many: whisper.noclip_backrooms.level&lt;key&gt;.n); fixed at start-up. */
	private static final Map<String, Integer> OWN = new HashMap<>();

	/** A level's own lines, said in its voice half the time there. */
	public static void ownLines(String levelKey, int count) {
		OWN.put(levelKey, count);
	}

	/** One thought, in grey italics, signed by nobody. */
	public static void whisper(ServerPlayer player) {
		String level = dev.noclip.backrooms.core.BackroomsDimensions.key(player.level());
		Integer own = level == null ? null : OWN.get(level);
		String key = own != null && player.getRandom().nextBoolean()
				? "whisper.noclip_backrooms.level" + level + "." + player.getRandom().nextInt(own)
				: "whisper.noclip_backrooms." + player.getRandom().nextInt(LINES);
		player.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
	}

	/** Which way the wanderer is from the player, by walkie-talkie or on a wall. Returns whether a hint was given. */
	public static boolean towardWanderer(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) return false;
		BlockPos at = Wanderer.placed(level);
		if (at == null) return false;
		double dx = Level0Space.nearest(at.getX() - player.getX()), dz = Level0Space.nearest(at.getZ() - player.getZ());
		if (dx * dx + dz * dz < 20 * 20) return false;
		Component way = Component.translatable("wanderer.noclip_backrooms.dir." + Wanderer.compass(dx, dz));
		ServerPlayer carrier = Omens.carrier(level, player);
		if (carrier != null) {
			carrier.sendSystemMessage(Component.translatable("radio.noclip_backrooms.prefix").withStyle(ChatFormatting.DARK_AQUA)
					.append(" ").append(Component.translatable("omen.noclip_backrooms.wanderer.radio", way).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)));
			return true;
		}
		return Omens.write(level, player, Component.translatable("omen.noclip_backrooms.wanderer.wall", way)) != null;
	}
}
