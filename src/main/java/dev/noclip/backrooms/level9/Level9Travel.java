package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.core.BackroomsDimensions;
import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.level9.Level9Layout.Landing;
import dev.noclip.backrooms.level9.Level9Layout.Spot;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import dev.noclip.backrooms.core.ServerState;

/**
 * Arriving in Level 9 (五.1). The exit runs while the player still stands where they left, so where they came from
 * picks the landing: out of Level 7's ring door onto a house's porch (the door shuts and locks behind them); up Level 8's
 * Ninth Avenue to a cave mouth in the woods, the trail running down to a street; down Level 8's crack onto a street,
 * soaked; anything else (commands, falling in) onto a street.
 */
final class Level9Travel {
	/** How each player last arrived, for tests and for B11's soaking. */
	private static final Map<UUID, Landing> LAST = ServerState.track(new HashMap<>());

	private Level9Travel() {
	}

	static Landing landingFor(ServerPlayer player) {
		if (BackroomsDimensions.is(player.level(), "7")) return Landing.PORCH;
		if (BackroomsDimensions.is(player.level(), "8")) {
			// Level 8's crack is the only way to "9" stood on suspicious gravel; its road end is plain cave floor.
			return player.level().getBlockState(player.blockPosition().below()).is(Blocks.SUSPICIOUS_GRAVEL) ? Landing.STREET : Landing.CAVE;
		}
		return Landing.STREET;
	}

	/** The top of a block's collision, or -infinity when nothing there stops you. */
	private static double top(ServerLevel level, BlockPos pos) {
		var shape = level.getBlockState(pos).getCollisionShape(level, pos);
		return shape.isEmpty() ? Double.NEGATIVE_INFINITY : pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
	}

	static Landing last(ServerPlayer player) {
		return LAST.getOrDefault(player.getUUID(), Landing.STREET);
	}

	static boolean enter(ServerPlayer player) {
		if (player.isRemoved() || player.hasDisconnected() || !player.isAlive()) return false;
		Landing kind = landingFor(player);
		ServerLevel level9 = Level9.open(player.level().getServer());
		if (level9 == null) return false;
		long seed = Level9ChunkGenerator.planSeed(level9.getChunkSource().randomState());
		int[] anchor = LevelExits.anchor(player);
		Spot spot = Level9Layout.landing(seed, kind, anchor[0], anchor[1]);
		BlockPos at = BlockPos.containing(spot.x(), spot.y(), spot.z());
		level9.getChunk(at);
		// Stand on whatever is there (a porch deck is a block higher than the ground it was planned on; roads have half blocks).
		double y = spot.y();
		for (int k = 0; k < 400 && y < Level9Layout.MAX_Y - 2; k++) {
			BlockPos feet = BlockPos.containing(spot.x(), y, spot.z());
			double top = top(level9, feet);
			if (top > y + 1e-6) {
				y = top;
				continue;
			}
			double head = top(level9, feet.above());
			if (head != Double.NEGATIVE_INFINITY) {
				y = head;
				continue;
			}
			break;
		}
		player.stopRiding();
		player.teleportTo(level9, spot.x(), y, spot.z(), Set.of(), spot.yaw(), 0, true);
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		LAST.put(player.getUUID(), kind);
		return true;
	}
}
