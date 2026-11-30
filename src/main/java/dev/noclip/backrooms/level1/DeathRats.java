package dev.noclip.backrooms.level1;

import dev.noclip.backrooms.core.floors.FloorDifficulty;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.deathrat.DeathRat;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;

/**
 * Spawns Entity 24 ("Death Rat" / 屍鼠) in Level 1 corridors and dim warehouse corners
 * outside settlements, in small packs of 1-2.
 */
final class DeathRats {
	private static final int CHECK_INTERVAL = 20 * 35;
	private static final int MIN_DIST = 14, MAX_DIST = 28;
	private static final int MAX_NEAR = 3;

	private DeathRats() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(DeathRats::tick);
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % CHECK_INTERVAL != 0) return;
		ServerLevel level = Level1.active(server);
		if (level == null || level.getDifficulty() == Difficulty.PEACEFUL) return;
		long seed = Level1ChunkGenerator.planSeed(level.getChunkSource().randomState());
		RandomSource random = level.getRandom();
		for (ServerPlayer player : level.players()) {
			if (player.isCreative() || player.isSpectator()) continue;
			if (random.nextInt(100) >= FloorDifficulty.scaledChance(player, 24)) continue;
			AABB near = player.getBoundingBox().inflate(48, 16, 48);
			int existing = level.getEntitiesOfClass(DeathRat.class, near).size();
			if (existing >= FloorDifficulty.scaledCap(player, MAX_NEAR)) continue;
			int pack = random.nextInt(3) == 0 && existing + 1 < MAX_NEAR ? 2 : 1;
			for (int i = 0; i < pack; i++) {
				spawnNear(level, seed, player, random);
			}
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
			BlockPos feet = Spots.feet(level, Monsters.DEATH_RAT.getDimensions(), bx, baseY, bz);
			if (feet == null) continue;
			DeathRat mob = Monsters.DEATH_RAT.create(level, EntitySpawnReason.NATURAL);
			if (mob == null) return;
			mob.snapTo(bx + 0.5, feet.getY(), bz + 0.5, random.nextFloat() * 360, 0);
			mob.finalizeSpawn(level, level.getCurrentDifficultyAt(feet), EntitySpawnReason.NATURAL, null);
			level.addFreshEntity(mob);
			return;
		}
	}
}
