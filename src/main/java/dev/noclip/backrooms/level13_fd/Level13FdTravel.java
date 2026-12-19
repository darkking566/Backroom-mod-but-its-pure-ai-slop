package dev.noclip.backrooms.level13_fd;

import dev.noclip.backrooms.level13_fd.Level13FdPlan.LandmarkKind;
import dev.noclip.backrooms.level13_fd.Level13FdPlan.LandmarkPlacement;
import dev.noclip.backrooms.level13_fd.Level13FdPlan.SpaceKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Arrival and staggered-isolation placement for Level 13_fd
 * (docs/5-樓層/019c-Level13_fd-幻境溫室.md 四.2 / 六.1).
 *
 * <p>All teammates share the same dynamic dimension so Foxlin-style death/revive stays compatible,
 * while each new arrival is placed 300–500 blocks away from everyone already inside.
 */
public final class Level13FdTravel {
	private Level13FdTravel() {
	}

	static boolean enter(ServerPlayer player) {
		if (player.isRemoved() || player.hasDisconnected() || !player.isAlive()) return false;
		ServerLevel target = Level13Fd.open(player.level().getServer());
		if (target == null) return false;
		long seed = Level13FdChunkGenerator.planSeed(target.getChunkSource().randomState());
		List<int[]> occupied = new ArrayList<>();
		for (ServerPlayer other : target.players()) {
			if (other == player || !other.isAlive()) continue;
			occupied.add(new int[] {Level13FdPlan.cellOf(other.getBlockX()), Level13FdPlan.cellOf(other.getBlockZ())});
		}
		int[] cell = Level13FdPlan.pickStaggeredCell(seed, occupied);
		double[] pos = Level13FdPlan.arrivalCenter(cell[0], cell[1]);
		teleport(player, target, pos[0], pos[1], pos[2]);
		return true;
	}

	public static boolean teleportToSpace(ServerPlayer player, ServerLevel target, SpaceKind kind) {
		return teleportToSpaceVariant(player, target, kind, -1);
	}

	public static boolean teleportToSpaceVariant(ServerPlayer player, ServerLevel target, SpaceKind kind, int variant) {
		long seed = Level13FdChunkGenerator.planSeed(target.getChunkSource().randomState());
		int fromX = Level13Fd.is(player.level()) ? Level13FdPlan.cellOf(player.getBlockX()) : 0;
		int fromZ = Level13Fd.is(player.level()) ? Level13FdPlan.cellOf(player.getBlockZ()) : 0;
		int[] cell = Level13FdPlan.findNearestSpaceVariant(seed, fromX, fromZ, kind, variant, 64);
		if (cell == null) return false;
		double[] pos = Level13FdPlan.safeVisitPosition(cell[0], cell[1], kind);
		teleport(player, target, pos[0], pos[1], pos[2]);
		return true;
	}

	public static boolean teleportToLandmark(ServerPlayer player, ServerLevel target, LandmarkKind kind) {
		long seed = Level13FdChunkGenerator.planSeed(target.getChunkSource().randomState());
		int fromX = Level13Fd.is(player.level()) ? Level13FdPlan.cellOf(player.getBlockX()) : 0;
		int fromZ = Level13Fd.is(player.level()) ? Level13FdPlan.cellOf(player.getBlockZ()) : 0;
		LandmarkPlacement lm = Level13FdPlan.findNearestLandmark(seed, fromX, fromZ, kind, 8);
		if (lm == null) return false;
		double[] pos = Level13FdPlan.safeLandmarkVisitPosition(lm);
		player.stopRiding();
		player.teleportTo(target, pos[0], pos[1], pos[2], Set.of(), 180.0F, -8.0F, true);
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		return true;
	}

	private static void teleport(ServerPlayer player, ServerLevel target, double x, double y, double z) {
		player.stopRiding();
		player.teleportTo(target, x, y, z, Set.of(), 0.0F, 0.0F, true);
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
	}
}
