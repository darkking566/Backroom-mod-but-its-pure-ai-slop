package dev.noclip.backrooms.level10;

import dev.noclip.backrooms.core.PlayerTicks;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Level 10's per-player work, run from each player's own tick (core.PlayerTicks): worms, exits, the small events. */
final class Level10Events {
	private Level10Events() {
	}

	static void register() {
		Level10Sounds.register();
		Level10Worms.register();
		Level10Exits.register();
		Level10Micro.register();
		PlayerTicks.register(Level10Events::tick);
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> {
			if (Level10.is(origin) && !Level10.is(destination)) {
				Level10Exits.leave(player);
				Level10Micro.leave(player);
			}
		});
	}

	static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level10.is(level)) return;
		Level10Worms.tick(player, level);
		Level10Micro.tick(player, level);
		if (player.tickCount % 20 == 0) Level10Exits.second(player, level);
	}
}
