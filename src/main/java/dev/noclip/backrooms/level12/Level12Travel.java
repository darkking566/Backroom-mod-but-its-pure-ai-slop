package dev.noclip.backrooms.level12;

import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Arriving in Level 12 (五.1): always in the room, beside the chair, facing the locked door; whichever way you came in. */
final class Level12Travel {
	/** Beside the chair, on its east side. */
	static final double X = Level12ChunkGenerator.CHAIR_X + 1.5, Z = Level12ChunkGenerator.CHAIR_Z + 0.5;

	private Level12Travel() {
	}

	static boolean enter(ServerPlayer player) {
		if (player.isRemoved() || player.hasDisconnected() || !player.isAlive()) return false;
		ServerLevel level = Level12.open(player.level().getServer());
		if (level == null) return false;
		player.stopRiding();
		// yaw 0 faces +z: the door in the south wall
		player.teleportTo(level, X, Level12ChunkGenerator.FLOOR + 1, Z, Set.of(), 0, 0, true);
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		return true;
	}
}
