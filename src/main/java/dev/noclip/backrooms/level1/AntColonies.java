package dev.noclip.backrooms.level1;

import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.antcolony.AntColony;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/** Entity 89: ant colonies in the dark corners of Level 1, outside settlements. Barely a threat, so at most two nearby. */
public final class AntColonies {
	private static final int CHECK_INTERVAL = 20 * 35;
	private static final int MIN_DIST = 8, MAX_DIST = 24;

	private AntColonies() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(AntColonies::tick);
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % CHECK_INTERVAL != 0) return;
		ServerLevel level = Level1.active(server);
		if (level == null || level.getDifficulty() == Difficulty.PEACEFUL) return;
		for (ServerPlayer player : level.players()) {
			if (player.isCreative() || player.isSpectator()) continue;
			if (level.getRandom().nextInt(100) >= 40) continue;
			if (level.getEntitiesOfClass(AntColony.class, player.getBoundingBox().inflate(32, 16, 32)).size() >= 2) continue;
			trySpawnNear(level, player, 200);
		}
	}

	public static @Nullable AntColony trySpawnNear(ServerLevel level, ServerPlayer player, int attempts) {
		long seed = Level1ChunkGenerator.planSeed(level.getChunkSource().randomState());
		RandomSource random = level.getRandom();
		for (int attempt = 0; attempt < attempts; attempt++) {
			int x = player.getBlockX() + random.nextInt(MAX_DIST * 2 + 1) - MAX_DIST;
			int z = player.getBlockZ() + random.nextInt(MAX_DIST * 2 + 1) - MAX_DIST;
			if (player.distanceToSqr(x + 0.5, player.getY(), z + 0.5) < MIN_DIST * MIN_DIST) continue;
			if (!Level1Layout.tile(seed, x, z).walkable() || Marauders.nearSettlement(seed, x, z)) continue;
			BlockPos feet = Spots.feet(level, Monsters.ANT_COLONY.getDimensions(), x, player.getBlockY(), z);
			if (feet == null || !AntColony.darkCorner(level, feet)) continue;
			AntColony ants = Monsters.ANT_COLONY.create(level, EntitySpawnReason.NATURAL);
			if (ants == null) return null;
			ants.snapTo(x + 0.5, feet.getY(), z + 0.5, random.nextFloat() * 360, 0);
			level.addFreshEntity(ants);
			return ants;
		}
		return null;
	}
}
