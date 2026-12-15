package dev.noclip.backrooms.level11;

import dev.noclip.backrooms.core.BackroomsDimensions;
import dev.noclip.backrooms.core.LevelExits;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Arriving in Level 11 (主檔第五節 1): where depends on the way you came. From anywhere without a place of its own you
 * stand on the capital's boulevard (W01), on the sidewalk, looking down the avenue.
 */
final class Level11Travel {
	private Level11Travel() {
	}

	/** {x, z, yaw}: where to stand for a player coming from this level. */
	static int[] spot(long seed, @Nullable String from, int ax, int az) {
		int[] site = Level11Places.landing(seed, from);
		if (site != null) return site;
		// the boulevard on x line 0 through the capital: its west sidewalk, a little south of the centre
		return new int[] {-8, 40, 0};
	}

	static boolean enter(ServerPlayer player) {
		if (player.isRemoved() || player.hasDisconnected() || !player.isAlive()) return false;
		String from = BackroomsDimensions.key(player.level());
		ServerLevel level = Level11.open(player.level().getServer());
		if (level == null) return false;
		long seed = Level11ChunkGenerator.planSeed(level.getChunkSource().randomState());
		int[] anchor = LevelExits.anchor(player);
		int[] at = spot(seed, from, anchor[0], anchor[1]);
		BlockPos pos = new BlockPos(at[0], Level11Layout.GROUND + 1, at[1]);
		level.getChunk(pos);
		while (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && pos.getY() < Level11Layout.MAX_Y) pos = pos.above();
		player.stopRiding();
		player.teleportTo(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, Set.of(), at[2], 0, true);
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		return true;
	}
}
