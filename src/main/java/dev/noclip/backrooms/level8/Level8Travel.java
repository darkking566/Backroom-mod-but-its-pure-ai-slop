package dev.noclip.backrooms.level8;

import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Arriving in Level 8: always surfacing in the entrance pool, facing the welcome sign (Wikidot's opening). */
final class Level8Travel {
	private Level8Travel() {
	}

	static boolean enter(ServerPlayer player) {
		if (player.isRemoved() || player.hasDisconnected() || !player.isAlive()) return false;
		ServerLevel level8 = Level8.open(player.level().getServer());
		if (level8 == null) return false;
		double[] at = Level8Layout.arrival();
		level8.getChunk((int) Math.floor(at[0]) >> 4, (int) Math.floor(at[2]) >> 4);
		player.stopRiding();
		player.teleportTo(level8, at[0], at[1], at[2], Set.of(), Level8Layout.ARRIVAL_YAW, 0, true);
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		return true;
	}
}
