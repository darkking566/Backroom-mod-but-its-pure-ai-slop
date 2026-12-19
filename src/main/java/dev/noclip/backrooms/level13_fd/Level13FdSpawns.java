package dev.noclip.backrooms.level13_fd;

import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.monsters.phyllodoce.Phyllodoce;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

/**
 * Rare Greenhouse Phyllodoce spawner and 7-block corridor planter ecology for Level 13_fd:
 * max 3 active worms per level instance, emerging from exposed {@code l13f_planter_deep} soil
 * pockets along corridor edges and quietly foraging toward nearby {@code l13f_toxic_flora}.
 */
public final class Level13FdSpawns {
	public static final int MAX_ACTIVE = 3;
	private static final Map<UUID, Long> SPAWN_CD = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> FORAGE_CD = ServerState.track(new HashMap<>());

	private Level13FdSpawns() {
	}

	static void tick(ServerPlayer player, ServerLevel level) {
		if (player.isSpectator()) return;
		long now = level.getGameTime();
		if (now >= FORAGE_CD.getOrDefault(player.getUUID(), 0L)) {
			FORAGE_CD.put(player.getUUID(), now + 80);
			tickCorridorForage(player, level);
		}
		if (player.isCreative()) return;
		if (now < SPAWN_CD.getOrDefault(player.getUUID(), now + 400)) return;
		SPAWN_CD.put(player.getUUID(), now + 900 + level.getRandom().nextInt(600));

		List<Phyllodoce> nearby = level.getEntitiesOfClass(Phyllodoce.class,
				new AABB(player.blockPosition()).inflate(96.0));
		if (nearby.size() >= MAX_ACTIVE) return;

		// Search an exposed deep planter soil pocket along the 7-block corridor edges (14/18)
		for (int attempt = 0; attempt < 20; attempt++) {
			int dx = level.getRandom().nextInt(41) - 20;
			int dz = level.getRandom().nextInt(41) - 20;
			if (dx * dx + dz * dz < 64) continue;
			BlockPos soil = new BlockPos(player.getBlockX() + dx, Level13FdPlan.DECK_Y, player.getBlockZ() + dz);
			if (level.getBlockState(soil).is(Level13FdBlocks.PLANTER_DEEP)
					&& level.getBlockState(soil.above()).isAir()) {
				level.sendParticles(ParticleTypes.CRIT, soil.getX() + 0.5, soil.getY() + 1.05, soil.getZ() + 0.5,
						8, 0.25, 0.1, 0.25, 0.02);
				spawnAt(level, soil.above());
				return;
			}
		}
	}

	private static void tickCorridorForage(ServerPlayer player, ServerLevel level) {
		List<Phyllodoce> worms = level.getEntitiesOfClass(Phyllodoce.class,
				new AABB(player.blockPosition()).inflate(28.0));
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (Phyllodoce w : worms) {
			if (w.state() != Phyllodoce.State.HIDE_FORAGE) continue;
			double distSqr = w.distanceToSqr(player);
			if (distSqr < 49.0 || distSqr > 576.0) continue; // retreat < 7 blocks is handled by Phyllodoce AI
			BlockPos base = w.blockPosition();
			for (int dx = -4; dx <= 4; dx += 2) {
				for (int dz = -4; dz <= 4; dz += 2) {
					m.set(base.getX() + dx, Level13FdPlan.DECK_Y + 1, base.getZ() + dz);
					if (level.getBlockState(m).is(Level13FdBlocks.TOXIC_FLORA)) {
						w.getNavigation().moveTo(m.getX() + 0.5, m.getY(), m.getZ() + 0.5, 0.6);
						break;
					}
				}
			}
		}
	}

	public static Phyllodoce spawnAt(ServerLevel level, BlockPos pos) {
		Phyllodoce worm = new Phyllodoce(Phyllodoce.type(), level);
		worm.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		// Add to world first, then tag per CLAUDE.md rule
		level.addFreshEntity(worm);
		worm.addTag("l13f_spawned");
		return worm;
	}

	static void leave(ServerPlayer player) {
		SPAWN_CD.remove(player.getUUID());
		FORAGE_CD.remove(player.getUUID());
	}
}
