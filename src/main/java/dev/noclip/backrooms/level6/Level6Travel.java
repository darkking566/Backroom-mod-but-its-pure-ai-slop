package dev.noclip.backrooms.level6;

import dev.noclip.backrooms.core.LevelExits;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Arriving in Level 6 ("Lights Out"): lands the player safely in the Middle-tier entry buffer room
 * (Decision 1A: beneath-the-tundra corridor buffer with return access to Level 4 &amp; Level 5).
 */
final class Level6Travel {
	private static final Logger LOGGER = LoggerFactory.getLogger(Level6.MOD_ID);
	private static final int TRIES = 8;

	private Level6Travel() {
	}

	static boolean enter(ServerPlayer player) {
		if (player.isRemoved() || player.hasDisconnected() || !player.isAlive()) return false;
		ServerLevel level6 = Level6.open(player.level().getServer());
		if (level6 == null) return false;

		long seed = Level6ChunkGenerator.planSeed(level6.getChunkSource().randomState());
		int[] at = LevelExits.anchor(player);
		int x = at[0], z = at[1];
		for (int i = 0; i < TRIES; i++) {
			int[] spot = Level6Layout.landing(seed, x + i * Level6Layout.REGION_SIZE, z);
			Vec3 landing = new Vec3(spot[0] + 0.5, Level6Layout.MID_FLOOR_Y + 1, spot[1] + 0.5);
			BlockPos floor = BlockPos.containing(landing).below();
			level6.getChunk(floor);
			if (level6.getBlockState(floor).getCollisionShape(level6, floor).isEmpty()) continue;
			if (!level6.noCollision(player.getDimensions(player.getPose()).makeBoundingBox(landing))) continue;
			player.stopRiding();
			player.teleportTo(level6, landing.x, landing.y, landing.z, Set.of(), player.getYRot(), 0, true);
			player.setDeltaMovement(Vec3.ZERO);
			player.resetFallDistance();
			return true;
		}
		LOGGER.warn("No free landing spot in Level 6 near {}, {}", x, z);
		return false;
	}
}
