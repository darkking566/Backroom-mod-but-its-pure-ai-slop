package dev.noclip.backrooms.level1;

import dev.noclip.backrooms.core.floors.FloorDifficulty;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.cannibalcuisine.CannibalCuisine;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;

/**
 * Very rarely places an idle Entity 36 ("人製品售貨機" / "Cannibal Cuisine") in Level 1
 * maintenance corners outside settlements, matching Incident Report 1.
 */
final class CannibalCuisines {
	private static final int CHECK_INTERVAL = 20 * 110;
	private static final int MIN_DIST = 18, MAX_DIST = 34;

	private CannibalCuisines() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(CannibalCuisines::tick);
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % CHECK_INTERVAL != 0) return;
		ServerLevel level = Level1.active(server);
		if (level == null) return;
		long seed = Level1ChunkGenerator.planSeed(level.getChunkSource().randomState());
		RandomSource random = level.getRandom();
		for (ServerPlayer player : level.players()) {
			if (player.isCreative() || player.isSpectator()) continue;
			if (random.nextInt(100) >= FloorDifficulty.scaledChance(player, 8)) continue;
			AABB near = player.getBoundingBox().inflate(112, 24, 112);
			if (!level.getEntitiesOfClass(CannibalCuisine.class, near).isEmpty()) continue;
			spawnNear(level, seed, player, random);
		}
	}

	private static void spawnNear(ServerLevel level, long seed, ServerPlayer player, RandomSource random) {
		int baseY = player.getBlockY();
		for (int attempt = 0; attempt < 24; attempt++) {
			double angle = random.nextDouble() * Math.PI * 2;
			double dist = MIN_DIST + random.nextDouble() * (MAX_DIST - MIN_DIST);
			int bx = (int) Math.floor(player.getX() + Math.cos(angle) * dist);
			int bz = (int) Math.floor(player.getZ() + Math.sin(angle) * dist);
			if (!Level1Layout.tile(seed, bx, bz).walkable() || Marauders.nearSettlement(seed, bx, bz)) continue;
			BlockPos feet = Spots.feet(level, Monsters.CANNIBAL_CUISINE.getDimensions(), bx, baseY, bz);
			if (feet == null) continue;
			CannibalCuisine mob = Monsters.CANNIBAL_CUISINE.create(level, EntitySpawnReason.NATURAL);
			if (mob == null) return;
			float yaw = random.nextInt(4) * 90.0F;
			mob.snapTo(bx + 0.5, feet.getY(), bz + 0.5, yaw, 0);
			mob.snapToCardinalYaw(yaw);
			mob.finalizeSpawn(level, level.getCurrentDifficultyAt(feet), EntitySpawnReason.NATURAL, null);
			level.addFreshEntity(mob);
			return;
		}
	}
}
