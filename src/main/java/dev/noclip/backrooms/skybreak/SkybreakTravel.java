package dev.noclip.backrooms.skybreak;

import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Teleports a player into the Skybreak meadow facing the sunlit cloud rift and receding horizon pylons. */
final class SkybreakTravel {
	private SkybreakTravel() {
	}

	static boolean enter(ServerPlayer player) {
		if (player.isRemoved() || player.hasDisconnected() || !player.isAlive()) return false;
		ServerLevel level = Skybreak.open(player.level().getServer());
		if (level == null) return false;
		// Pre-load spawn and anchor chunks so the sky phenomenon is immediately synced to the client
		level.getChunk((int) Math.floor(SkybreakLayout.SPAWN_X) >> 4, (int) Math.floor(SkybreakLayout.SPAWN_Z) >> 4);
		level.getChunk((int) Math.floor(SkybreakLayout.ANCHOR_X) >> 4, (int) Math.floor(SkybreakLayout.ANCHOR_Z) >> 4);
		player.stopRiding();
		player.teleportTo(level, SkybreakLayout.SPAWN_X, SkybreakLayout.SPAWN_Y, SkybreakLayout.SPAWN_Z,
				Set.of(), SkybreakLayout.SPAWN_YAW, SkybreakLayout.SPAWN_PITCH, true);
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		SkybreakPhenomenonEntity.ensurePresent(level);
		return true;
	}
}
