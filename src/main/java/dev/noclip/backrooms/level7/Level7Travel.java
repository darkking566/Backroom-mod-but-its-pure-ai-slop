package dev.noclip.backrooms.level7;

import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Arriving in Level 7: always inside the one entrance house above the sea (Wikidot: the way down from Level 6). */
final class Level7Travel {
	private Level7Travel() {
	}

	static boolean enter(ServerPlayer player) {
		if (player.isRemoved() || player.hasDisconnected() || !player.isAlive()) return false;
		ServerLevel level7 = Level7.open(player.level().getServer());
		if (level7 == null) return false;
		double[] at = Level7Layout.arrival();
		level7.getChunk((int) Math.floor(at[0]) >> 4, (int) Math.floor(at[2]) >> 4);
		Level7Rafts.ensureLifeboat(level7);
		player.stopRiding();
		player.teleportTo(level7, at[0], at[1], at[2], Set.of(), 0, 0, true);
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		return true;
	}
}
