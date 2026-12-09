package dev.noclip.backrooms.core;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Work that follows a player around, run at the end of each player's own tick (mixin ServerPlayerTick) instead of
 * another server-wide END_SERVER_TICK that loops over everyone. Register once at start-up.
 */
public final class PlayerTicks {
	private static final List<Consumer<ServerPlayer>> LISTENERS = new CopyOnWriteArrayList<>();

	private PlayerTicks() {
	}

	public static void register(Consumer<ServerPlayer> listener) {
		LISTENERS.add(listener);
	}

	public static void run(ServerPlayer player) {
		for (Consumer<ServerPlayer> listener : LISTENERS) listener.accept(player);
	}
}
