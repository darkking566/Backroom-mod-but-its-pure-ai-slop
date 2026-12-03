package dev.noclip.backrooms.monsters.shadowsecretary;

import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.level0.Level0;
import dev.noclip.backrooms.level1.Level1;
import dev.noclip.backrooms.level4.Level4;
import dev.noclip.backrooms.monsters.Monsters;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;

/**
 * Low-frequency natural appearances of the Shadow Secretary across quiet architectural Backrooms levels
 * with >= 3-block ceiling clearance (Level 0, Level 1, and Level 4).
 */
public final class ShadowSecretarySpawns {
	public static final String TAG = "noclip_backrooms_shadow_secretary";
	private static final int CHECK_INTERVAL_TICKS = 20 * 45;
	private static final int SPAWN_CHANCE_PERCENT = 4;
	private static final double EXCLUSION_RADIUS = 128.0;
	private static final int MIN_DIST = 18;
	private static final int MAX_DIST = 34;

	private ShadowSecretarySpawns() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(ShadowSecretarySpawns::tick);
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % CHECK_INTERVAL_TICKS != 0) return;
		ServerLevel[] candidateLevels = {
				Level0.active(server),
				Level1.active(server),
				Level4.active(server)
		};
		for (ServerLevel level : candidateLevels) {
			if (level != null) {
				trySpawnInLevel(level);
			}
		}
	}

	private static void trySpawnInLevel(ServerLevel level) {
		RandomSource rng = level.getRandom();
		for (ServerPlayer player : level.players()) {
			if (player.isCreative() || player.isSpectator()) continue;

			AABB nearBox = player.getBoundingBox().inflate(EXCLUSION_RADIUS, 32.0, EXCLUSION_RADIUS);
			if (!level.getEntities(Monsters.SHADOW_SECRETARY, nearBox, Entity::isAlive).isEmpty()) continue;
			if (rng.nextInt(100) >= SPAWN_CHANCE_PERCENT) continue;

			spawnNearPlayer(level, player, rng);
		}
	}

	public static ShadowSecretary spawnNearPlayer(ServerLevel level, ServerPlayer player, RandomSource rng) {
		ShadowSecretary mob = Monsters.SHADOW_SECRETARY.create(level, EntitySpawnReason.NATURAL);
		if (mob == null) return null;

		int baseY = player.getBlockY();
		for (int attempt = 0; attempt < 32; attempt++) {
			double angle = rng.nextDouble() * Math.PI * 2.0;
			double dist = MIN_DIST + rng.nextDouble() * (MAX_DIST - MIN_DIST);
			int x = (int) Math.floor(player.getX() + Math.cos(angle) * dist);
			int z = (int) Math.floor(player.getZ() + Math.sin(angle) * dist);
			if (!level.hasChunk(x >> 4, z >> 4)) continue;

			for (int dy = -3; dy <= 3; dy++) {
				int y = baseY + dy;
				BlockPos ground = new BlockPos(x, y - 1, z);
				if (!level.getBlockState(ground).isSolidRender()) continue;

				// Stay outside inhabited NPC camps so she remains a solitary corridor apparition
				AABB campCheck = new AABB(x - 18, y - 6, z - 18, x + 18, y + 6, z + 18);
				if (!level.getEntitiesOfClass(Person.class, campCheck, Entity::isAlive).isEmpty()) continue;

				mob.snapTo(x + 0.5, y, z + 0.5, rng.nextFloat() * 360.0F, 0.0F);
				if (!level.noCollision(mob)) continue;

				// Add to world FIRST, then add tag (per CLAUDE.md entity load cleanup rule!)
				if (level.addFreshEntity(mob)) {
					mob.addTag(TAG);
					return mob;
				}
				return null;
			}
		}
		return null;
	}
}
