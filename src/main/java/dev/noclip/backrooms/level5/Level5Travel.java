package dev.noclip.backrooms.level5;

import dev.noclip.backrooms.core.LevelExits;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Arriving in Level 5 ("Terror Hotel"): lands the player safely in a Main Hall corridor or Column Lobby. */
final class Level5Travel {
	private static final Logger LOGGER = LoggerFactory.getLogger(Level5.MOD_ID);
	private static final int TRIES = 8;

	private Level5Travel() {
	}

	static boolean enter(ServerPlayer player) {
		if (player.isRemoved() || player.hasDisconnected() || !player.isAlive()) return false;
		ServerLevel level5 = Level5.open(player.level().getServer());
		if (level5 == null) return false;

		long seed = Level5ChunkGenerator.planSeed(level5.getChunkSource().randomState());
		int[] at = LevelExits.anchor(player);
		int x = at[0], z = at[1];
		for (int i = 0; i < TRIES; i++) {
			int[] spot = Level5Layout.landing(seed, x + i * Level5Plan.CELL * 3, z);
			Vec3 landing = new Vec3(spot[0] + 0.5, Level5ChunkGenerator.FLOOR_Y + 1, spot[1] + 0.5);
			BlockPos floor = BlockPos.containing(landing).below();
			level5.getChunk(floor);
			if (level5.getBlockState(floor).getCollisionShape(level5, floor).isEmpty()) continue;
			if (!level5.noCollision(player.getDimensions(player.getPose()).makeBoundingBox(landing))) continue;
			player.stopRiding();
			player.teleportTo(level5, landing.x, landing.y, landing.z, Set.of(), player.getYRot(), 0, true);
			player.setDeltaMovement(Vec3.ZERO);
			player.resetFallDistance();
			return true;
		}
		LOGGER.warn("No free landing spot in Level 5 near {}, {}", x, z);
		return false;
	}
}
