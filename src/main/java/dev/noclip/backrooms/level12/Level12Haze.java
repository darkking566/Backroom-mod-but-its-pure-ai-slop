package dev.noclip.backrooms.level12;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * 精神霧霾 (docs/5-樓層/019-Level12-矩陣.md 四.4): for {@link #HAZE} ticks after leaving Level 12, what a player says in
 * chat reaches everyone else with letters missing, while they see it whole; when it lifts, they are told. The message is
 * sent on by hand, so for that while anything else listening for chat (CannibalCuisine's words) does not hear it.
 */
final class Level12Haze {
	static final int HAZE = 3 * 60 * 20;
	/** How much of what is said is lost. */
	static final double LOST = 0.4;

	private static final Map<UUID, Integer> LEFT_AT = ServerState.track(new HashMap<>());

	private Level12Haze() {
	}

	static void register() {
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> {
			if (Level12.is(origin) && !Level12.is(destination)) LEFT_AT.put(player.getUUID(), player.level().getServer().getTickCount());
		});
		PlayerTicks.register(Level12Haze::tick);
		ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) -> {
			if (!hazed(sender)) return true;
			String text = message.signedContent();
			Component name = sender.getDisplayName();
			Component garbled = Component.translatable("chat.type.text", name, garble(text, sender.getRandom().nextLong()));
			for (ServerPlayer other : sender.level().getServer().getPlayerList().getPlayers()) {
				other.sendSystemMessage(other == sender ? Component.translatable("chat.type.text", name, text) : garbled);
			}
			return false;
		});
	}

	static boolean hazed(ServerPlayer player) {
		return LEFT_AT.containsKey(player.getUUID());
	}

	/** For tests: as if the player left Level 12 {@code ago} ticks back. */
	static void leftAgo(ServerPlayer player, int ago) {
		LEFT_AT.put(player.getUUID(), player.level().getServer().getTickCount() - ago);
	}

	static boolean over(int leftAt, int now) {
		return now - leftAt >= HAZE;
	}

	/** {@code text} with about {@link #LOST} of its letters turned to □; spaces kept, length kept. */
	static String garble(String text, long seed) {
		Random random = new Random(seed);
		StringBuilder out = new StringBuilder(text.length());
		text.codePoints().forEach(c -> {
			if (Character.isWhitespace(c) || random.nextDouble() >= LOST) out.appendCodePoint(c);
			else out.append('□');
		});
		return out.toString();
	}

	private static void tick(ServerPlayer player) {
		if (player.tickCount % 20 != 0) return;
		Integer at = LEFT_AT.get(player.getUUID());
		if (at == null || !over(at, player.level().getServer().getTickCount())) return;
		LEFT_AT.remove(player.getUUID());
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.level12.haze_over").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
	}
}
