package dev.noclip.backrooms.level1;

import dev.noclip.backrooms.core.floors.FloorDifficulty;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.jerry.Jerry;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;

/**
 * Very rarely spawns Entity 7 ("Jerry") in Level 1 corridors/warehouses outside settlements.
 * Honors the lore's "avatar / singular presence" rule by capping to at most 1 Jerry within 96 blocks.
 */
final class Jerrys {
	private static final int CHECK_INTERVAL = 20 * 95;
	private static final int MIN_DIST = 18, MAX_DIST = 34;

	private Jerrys() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Jerrys::tick);
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % CHECK_INTERVAL != 0) return;
		ServerLevel level = Level1.active(server);
		if (level == null) return;
		long seed = Level1ChunkGenerator.planSeed(level.getChunkSource().randomState());
		RandomSource random = level.getRandom();
		for (ServerPlayer player : level.players()) {
			if (player.isCreative() || player.isSpectator()) continue;
			if (random.nextInt(100) >= FloorDifficulty.scaledChance(player, 12)) continue;
			AABB near = player.getBoundingBox().inflate(96, 24, 96);
			if (!level.getEntitiesOfClass(Jerry.class, near).isEmpty()) continue;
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
			BlockPos feet = Spots.feet(level, Monsters.JERRY.getDimensions(), bx, baseY, bz);
			if (feet == null) continue;
			Jerry mob = Monsters.JERRY.create(level, EntitySpawnReason.NATURAL);
			if (mob == null) return;
			mob.snapTo(bx + 0.5, feet.getY(), bz + 0.5, random.nextFloat() * 360, 0);
			level.addFreshEntity(mob);
			return;
		}
	}
}
