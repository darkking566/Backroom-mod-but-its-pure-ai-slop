package dev.noclip.backrooms.level11;

import dev.noclip.backrooms.core.PlayerTicks;
import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.level11.Level11Layout.Building;
import dev.noclip.backrooms.level11.Level11Layout.Ring;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.faceling.Faceling;
import dev.noclip.backrooms.monsters.hound.Hound;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Level 11's entities (B18, 主檔第四節 5): Hounds and Facelings are common in the hub and edge (not the dead city),
 * thicker near exits (the exit street most of all) and after dark; the 11th-floor effect keeps them calm until a
 * player hits one or stares close for four seconds (each mob keeps its own grudge); none spawn in the hub bases, and
 * U.E.C.'s guards shoot any entity near Thebes's walls.
 */
public final class Level11Monsters {
	public static final String TAG = "noclip_backrooms_l11_mob";
	static final int STARE_TICKS = 80;
	static final double STARE_RANGE_SQ = 16.0, STARE_DOT = 0.85;
	private static final int UEC_GUARD_RANGE = 40, UEC_COOLDOWN = 20;
	private static final float UEC_DAMAGE = 16.0F;

	private static final Map<UUID, Set<UUID>> GRUDGE = ServerState.track(new HashMap<>());
	private static final Map<UUID, Map<UUID, Integer>> STARE = ServerState.track(new HashMap<>());
	private static final Map<UUID, Long> UEC_SHOT_CD = ServerState.track(new HashMap<>());

	private Level11Monsters() {
	}

	static void register() {
		PlayerTicks.register(Level11Monsters::tick);
	}

	// --- pure rules (unit-testable) ---------------------------------------------------------------------------------

	/** Entities never spawn in the dead city or inside any base cell. */
	public static boolean canSpawnAt(long seed, int x, int z) {
		return Level11Layout.ring(x, z) != Ring.DEAD && Level11Bases.around(x, z) == null;
	}

	/** Exit density in the 3x3 cells around (x, z): higher near the exit street and exit doors. */
	public static int nearbyExitScore(long seed, int x, int z) {
		int ci = Level11Layout.cellOf(x), cj = Level11Layout.cellOf(z);
		int score = 0;
		for (int i = ci - 1; i <= ci + 1; i++) {
			for (int j = cj - 1; j <= cj + 1; j++) {
				if (Level11Exits.onExitStreet(i, j)) score += 3;
				for (Building b : Level11Layout.cell(seed, i, j).buildings()) {
					if (Level11Exits.doorKey(seed, b) != null) score++;
				}
			}
		}
		return score;
	}

	/** Spawn weight at (x, z): 0 where disallowed, scales with nearby exits and doubles at night. */
	public static double spawnWeight(long seed, int x, int z, boolean night) {
		if (!canSpawnAt(seed, x, z)) return 0.0;
		return (1.0 + nearbyExitScore(seed, x, z) * 0.5) * (night ? 2.0 : 1.0);
	}

	/** Close staring (<= 4 blocks, looking straight at it for >= 4s) breaks the Level 11 effect. */
	public static boolean shouldProvokeByStare(double distSq, double lookDot, int stareTicks) {
		return distSq <= STARE_RANGE_SQ && lookDot > STARE_DOT && stareTicks >= STARE_TICKS;
	}

	static boolean isGrudged(UUID mobId, UUID playerId) {
		Set<UUID> set = GRUDGE.get(mobId);
		return set != null && set.contains(playerId);
	}

	// --- runtime loop -----------------------------------------------------------------------------------------------

	private static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || !Level11.is(level)) return;
		long now = level.getGameTime();
		long seed = Level11ExitWatch.seed(level);

		if (now % 10 == 0) enforceEffect(level, player, seed);
		if (now % 20 == 0 && level.players().getFirst() == player) {
			uecGuardsShoot(level, seed, now);
		}
		if (now % 600 == 0 && level.players().getFirst() == player) forgetGone(level);
		if (now % 100 == 0 && !player.isSpectator()) {
			maybeSpawn(level, player, seed);
		}
	}

	static void enforceEffect(ServerLevel level, ServerPlayer player, long seed) {
		AABB box = player.getBoundingBox().inflate(48);
		List<Mob> mobs = level.getEntitiesOfClass(Mob.class, box, m -> m.isAlive() && (m instanceof Hound || m instanceof Faceling));
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		for (Mob mob : mobs) {
			UUID mobId = mob.getUUID();
			if (mob.getLastHurtByMob() instanceof ServerPlayer attacker && !attacker.isCreative() && !attacker.isSpectator()) {
				GRUDGE.computeIfAbsent(mobId, k -> new HashSet<>()).add(attacker.getUUID());
			}
			// Keep safe bases calm (outside U.E.C., where guards shoot)
			Level11Bases.Base inBase = Level11Bases.around(mob.getBlockX(), mob.getBlockZ());
			if (inBase != null && inBase != Level11Bases.Base.UEC) {
				mob.setTarget(null);
				if (mob.entityTags().contains(TAG)) {
					Vec3 center = Vec3.atCenterOf(Level11Camp.middle(seed, inBase));
					Vec3 away = mob.position().subtract(center).multiply(1, 0, 1);
					if (away.lengthSqr() > 0.01) {
						away = away.normalize().scale(0.6);
						mob.setDeltaMovement(away.x, 0.1, away.z);
					}
				}
				continue;
			}
			// Track close staring (4 blocks, looking at the mob)
			Map<UUID, Integer> stareMap = STARE.computeIfAbsent(mobId, k -> new HashMap<>());
			if (!player.isCreative() && !player.isSpectator() && player.isAlive()) {
				Vec3 toMob = mob.getEyePosition().subtract(eye);
				double distSq = toMob.lengthSqr();
				double dot = distSq > 1.0E-4 ? look.dot(toMob.normalize()) : 0.0;
				if (distSq <= STARE_RANGE_SQ && dot > STARE_DOT && player.hasLineOfSight(mob)) {
					int ticks = stareMap.getOrDefault(player.getUUID(), 0) + 10;
					stareMap.put(player.getUUID(), ticks);
					if (shouldProvokeByStare(distSq, dot, ticks)) {
						provoke(mob, player);
					}
				} else {
					stareMap.remove(player.getUUID());
				}
			}
			// Clear unprovoked targets
			if (mob.getTarget() instanceof Player target && !isGrudged(mobId, target.getUUID())) {
				mob.setTarget(null);
			}
		}
	}

	/** Drops the grudges, stares and guard cooldowns of entities no longer in the level (dead or despawned). */
	static void forgetGone(ServerLevel level) {
		GRUDGE.keySet().removeIf(id -> level.getEntity(id) == null);
		STARE.keySet().removeIf(id -> level.getEntity(id) == null);
		UEC_SHOT_CD.keySet().removeIf(id -> level.getEntity(id) == null);
	}

	static void provoke(Mob mob, ServerPlayer player) {
		GRUDGE.computeIfAbsent(mob.getUUID(), k -> new HashSet<>()).add(player.getUUID());
		if (mob instanceof Faceling f) f.provoke(player, 400);
		else mob.setTarget(player);
	}

	static void uecGuardsShoot(ServerLevel level, long seed, long now) {
		BlockPos mid = Level11Camp.middle(seed, Level11Bases.Base.UEC);
		if (!level.isLoaded(mid)) return;
		List<Person> guards = Level11Camp.people(level, seed, Level11Bases.Base.UEC).stream()
				.filter(p -> Level11Camp.is(p, "l11_uec_guard")).toList();
		if (guards.isEmpty()) return;
		List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, new AABB(mid).inflate(UEC_GUARD_RANGE),
				e -> e.isAlive() && (e instanceof Hound || e instanceof Faceling || e instanceof Monster));
		if (targets.isEmpty()) return;
		for (Person guard : guards) {
			long ready = UEC_SHOT_CD.getOrDefault(guard.getUUID(), 0L);
			if (now < ready) continue;
			LivingEntity nearest = null;
			double bestD = Double.MAX_VALUE;
			for (LivingEntity t : targets) {
				if (!t.isAlive() || t.invulnerableTime > 10) continue;
				double d = guard.distanceToSqr(t);
				if (d < bestD) {
					bestD = d;
					nearest = t;
				}
			}
			if (nearest == null) continue;
			UEC_SHOT_CD.put(guard.getUUID(), now + UEC_COOLDOWN);
			Vec3 from = guard.getEyePosition();
			Vec3 to = nearest.getEyePosition();
			level.playSound(null, guard.blockPosition(), SoundEvents.CROSSBOW_SHOOT, SoundSource.HOSTILE, 1.5F, 0.9F);
			for (int k = 1; k <= 6; k++) {
				Vec3 pt = from.lerp(to, k / 6.0);
				level.sendParticles(ParticleTypes.SMOKE, pt.x, pt.y, pt.z, 1, 0.02, 0.02, 0.02, 0.0);
			}
			level.sendParticles(ParticleTypes.CRIT, to.x, to.y, to.z, 6, 0.2, 0.2, 0.2, 0.05);
			nearest.hurtServer(level, level.damageSources().generic(), UEC_DAMAGE);
			nearest.invulnerableTime = 0; // allow multiple guards to volley or follow up next second
		}
	}

	private static void maybeSpawn(ServerLevel level, ServerPlayer player, long seed) {
		int px = player.getBlockX(), pz = player.getBlockZ();
		if (!canSpawnAt(seed, px, pz)) return;
		long time = level.getDefaultClockTime() % 24000;
		boolean night = time >= 13000 && time < 23000;
		int score = nearbyExitScore(seed, px, pz);
		int cap = 4 + Math.min(6, score);
		List<Mob> existing = level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(56),
				m -> m.isAlive() && (m instanceof Hound || m instanceof Faceling));
		if (existing.size() >= cap) return;
		double weight = spawnWeight(seed, px, pz, night);
		double chance = Math.min(0.65, 0.06 * weight);
		if (level.getRandom().nextDouble() >= chance) return;

		for (int attempt = 0; attempt < 8; attempt++) {
			double angle = level.getRandom().nextDouble() * Math.PI * 2;
			int dist = 24 + level.getRandom().nextInt(18);
			int sx = px + (int) Math.round(Math.cos(angle) * dist);
			int sz = pz + (int) Math.round(Math.sin(angle) * dist);
			if (!canSpawnAt(seed, sx, sz) || Level11Layout.buildingAt(seed, sx, sz) != null) continue;
			BlockPos pos = new BlockPos(sx, Level11Layout.GROUND + 1, sz);
			if (!level.isLoaded(pos)) continue;
			if (!level.getBlockState(pos.below()).blocksMotion() || !level.getBlockState(pos).isAir()
					|| !level.getBlockState(pos.above()).isAir()) continue;
			Mob mob = level.getRandom().nextDouble() < 0.45
					? Monsters.HOUND.create(level, EntitySpawnReason.NATURAL)
					: Monsters.FACELING.create(level, EntitySpawnReason.NATURAL);
			if (mob == null) return;
			mob.snapTo(sx + 0.5, Level11Layout.GROUND + 1, sz + 0.5, level.getRandom().nextFloat() * 360.0F, 0);
			// not persistent: like any monster they despawn once no player is near, so walking the city leaves none behind
			// Add to world BEFORE tagging so ENTITY_LOAD cleanup does not remove it
			level.addFreshEntity(mob);
			mob.addTag(TAG);
			return;
		}
	}
}
