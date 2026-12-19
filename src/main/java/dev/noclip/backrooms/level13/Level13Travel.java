package dev.noclip.backrooms.level13;

import dev.noclip.backrooms.core.BackroomsDimensions;
import dev.noclip.backrooms.level13.Level13Plan.Band;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Arrival points for Level 13 (docs/5-樓層/019b-Level13-溫水煮青蛙.md 五.1):
 * <ul>
 *   <li>Coming from Level 12 puts the player on the top floor (290F).</li>
 *   <li>All other entrances and {@code /backrooms tp 13} arrive in the 277F main corridor.</li>
 * </ul>
 */
public final class Level13Travel {
	public static final double ARRIVAL_X = 1.5;
	public static final double ARRIVAL_Z = 1.5;

	private Level13Travel() {
	}

	static boolean enter(ServerPlayer player) {
		if (player.isRemoved() || player.hasDisconnected() || !player.isAlive()) return false;
		boolean from12 = BackroomsDimensions.is(player.level(), "12");
		ServerLevel level = Level13.open(player.level().getServer());
		if (level == null) return false;
		int story = from12 ? Level13Plan.STORIES - 1 : Level13Plan.storyForFloor(Band.HIGH, 277);
		teleportToStory(player, level, Band.HIGH, story);
		return true;
	}

	public static void teleportToStory(ServerPlayer player, ServerLevel level, Band band, int story) {
		player.stopRiding();
		double x = band.anchorX() + ARRIVAL_X;
		double y = Level13Plan.floorY(story) + 1;
		player.teleportTo(level, x, y, ARRIVAL_Z, Set.of(), 0.0F, 0.0F, true);
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
	}
}
