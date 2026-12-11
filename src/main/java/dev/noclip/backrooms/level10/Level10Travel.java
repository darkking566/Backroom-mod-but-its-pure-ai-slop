package dev.noclip.backrooms.level10;

import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.level10.Level10Layout.Column;
import dev.noclip.backrooms.level10.Level10Layout.Road;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Arriving in Level 10 (五.1): always at the start of a long cart road, on its grass strip, facing along it (+z), the
 * wheat to either side; whichever way you came in. The road is the way on (七.1).
 */
final class Level10Travel {
	/** How far in from the road's start to stand. */
	static final int IN = 4;

	private Level10Travel() {
	}

	/** Where to stand: x, z of the block on the road's strip; the first dry one from {@link #IN} on. */
	static int[] spot(long seed, int ax, int az) {
		Road road = Level10Layout.nearestRoad(seed, ax, az);
		for (int k = IN; k < road.length(); k++) {
			int z = road.start() + k, x = Level10Layout.trackXAt(seed, road.line(), z);
			Column c = Level10Layout.column(seed, x, z);
			if (c.water() == Level10Layout.NO_LAKE && c.cover() == Level10Layout.Cover.MEDIAN) return new int[] {x, z};
		}
		return new int[] {Level10Layout.trackXAt(seed, road.line(), road.start() + IN), road.start() + IN};
	}

	static boolean enter(ServerPlayer player) {
		if (player.isRemoved() || player.hasDisconnected() || !player.isAlive()) return false;
		ServerLevel level = Level10.open(player.level().getServer());
		if (level == null) return false;
		long seed = Level10ChunkGenerator.planSeed(level.getChunkSource().randomState());
		int[] anchor = LevelExits.anchor(player);
		int[] at = spot(seed, anchor[0], anchor[1]);
		BlockPos pos = new BlockPos(at[0], Level10ChunkGenerator.groundAt(seed, at[0], at[1]) + 1, at[1]);
		level.getChunk(pos);
		while (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && pos.getY() < Level10Layout.MAX_Y) pos = pos.above();
		player.stopRiding();
		player.teleportTo(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, Set.of(), 0, 0, true);
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		return true;
	}
}
