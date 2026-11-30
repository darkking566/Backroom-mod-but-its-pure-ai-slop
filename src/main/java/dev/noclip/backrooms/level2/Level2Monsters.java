package dev.noclip.backrooms.level2;

import dev.noclip.backrooms.core.floors.FloorDifficulty;
import dev.noclip.backrooms.level2.Level2Layout.Kind;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.cannibalcuisine.CannibalCuisine;
import dev.noclip.backrooms.monsters.photoshop.Photoshop;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;

/**
 * Spawns the rest of Level 2's documented entities alongside {@link Level2Hounds}:
 * Smilers in the dark (most common after the blackout), Crawlers near tunnels/pipes,
 * Deathmoths, Clumps, Facelings, Wretches, Skin-Stealers, Shrieks, and Nguithr'xurhs in the dark.
 * The Shepherd Snake is boss-grade and has its own slow timer.
 */
final class Level2Monsters {
	static final String TAG = "noclip_backrooms_level2_monster";
	private static final int INTERVAL = 20 * 15;
	private static final int DARK = 4;
	private static final int NEAR = 44, MIN_DIST = 14, MAX_DIST = 30;
	private static final int MAX_MONSTERS_NEAR = 5;
	private static final int SNAKE_INTERVAL = 20 * 140, SNAKE_CHANCE = 14, SNAKE_NEAR = 96;
	private static int heldOffUntil;

	record Entry(EntityType<? extends Mob> type, int weight, boolean darkOnly, boolean allowPeaceful) {
	}

	static final List<Entry> POOL = List.of(
			// Smilers are the most common entity in dark stretches after the Great Blackout.
			new Entry(Monsters.SMILER, 30, true, false),
			new Entry(Monsters.CRAWLER, 20, false, false),
			new Entry(Monsters.DEATHMOTH, 16, true, false),
			new Entry(Monsters.CLUMP, 12, true, false),
			new Entry(Monsters.WRETCH, 10, false, false),
			new Entry(Monsters.SKIN_STEALER, 8, false, false),
			new Entry(Monsters.FACELING, 10, false, true),
			// Shrieks start small and common here; Nguithr'xurhs are few and wait in the dark.
			new Entry(Monsters.SHRIEK, 10, false, false),
			new Entry(Monsters.NGUITHRXURH, 5, true, false),
			new Entry(Monsters.JERRY, 3, false, true),
			new Entry(Monsters.DEATH_RAT, 14, false, true),
			new Entry(Monsters.CANNIBAL_CUISINE, 3, false, true),
			new Entry(Monsters.PHOTOSHOP, 3, false, true)
	);

	private Level2Monsters() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Level2Monsters::tick);
		ServerTickEvents.END_SERVER_TICK.register(Level2Monsters::tickSnake);
		ServerLifecycleEvents.SERVER_STARTED.register(server -> heldOffUntil = 0);
	}

	/** Pauses natural spawns for a while, for tests. */
	static void holdOff(MinecraftServer server, int ticks) {
		heldOffUntil = server.getTickCount() + ticks;
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		if (now % INTERVAL != 0 || now < heldOffUntil) return;
		ServerLevel level = Level2.active(server);
		if (level == null) return;
		boolean peaceful = level.getDifficulty() == Difficulty.PEACEFUL;
		RandomSource random = level.getRandom();
		for (ServerPlayer player : level.players()) {
			if (player.isCreative() || player.isSpectator()) continue;
			if (countNear(level, player) >= FloorDifficulty.scaledCap(player, MAX_MONSTERS_NEAR)) continue;
			boolean inDark = level.getBrightness(LightLayer.BLOCK, player.blockPosition()) < DARK;
			int chance = FloorDifficulty.scaledChance(player, inDark ? 45 : 22);
			if (random.nextInt(100) >= chance) continue;
			Entry picked = pick(random, inDark, peaceful);
			if (picked != null) {
				if (picked.type() == Monsters.JERRY) {
					AABB jerryNear = player.getBoundingBox().inflate(80, 24, 80);
					if (!level.getEntities(Monsters.JERRY, jerryNear, Entity::isAlive).isEmpty()) continue;
				}
				if (picked.type() == Monsters.CANNIBAL_CUISINE) {
					AABB machineNear = player.getBoundingBox().inflate(96, 24, 96);
					if (!level.getEntities(Monsters.CANNIBAL_CUISINE, machineNear, Entity::isAlive).isEmpty()) continue;
				}
				if (picked.type() == Monsters.PHOTOSHOP) {
					AABB psNear = player.getBoundingBox().inflate(96, 24, 96);
					if (!level.getEntities(Monsters.PHOTOSHOP, psNear, Entity::isAlive).isEmpty()) continue;
				}
				spawnOne(player, picked.type());
			}
		}
	}

	private static void tickSnake(MinecraftServer server) {
		int now = server.getTickCount();
		if (now % SNAKE_INTERVAL != 0 || now < heldOffUntil) return;
		ServerLevel level = Level2.active(server);
		if (level == null || level.getDifficulty() == Difficulty.PEACEFUL) return;
		for (ServerPlayer player : level.players()) {
			if (player.isCreative() || player.isSpectator()) continue;
			if (level.getRandom().nextInt(100) >= FloorDifficulty.scaledChance(player, SNAKE_CHANCE)) continue;
			AABB near = player.getBoundingBox().inflate(SNAKE_NEAR, 24, SNAKE_NEAR);
			if (level.getEntities(Monsters.SHEPHERD_SNAKE, near, Entity::isAlive).isEmpty()) spawnOne(player, Monsters.SHEPHERD_SNAKE);
		}
	}

	private static int countNear(ServerLevel level, ServerPlayer player) {
		AABB box = new AABB(player.blockPosition()).inflate(NEAR);
		int count = 0;
		for (Entry entry : POOL) {
			count += level.getEntities(entry.type(), box, Entity::isAlive).size();
		}
		return count;
	}

	private static Entry pick(RandomSource random, boolean inDark, boolean peaceful) {
		int total = 0;
		for (Entry entry : POOL) {
			if (peaceful && !entry.allowPeaceful()) continue;
			if (entry.darkOnly() && !inDark) continue;
			total += entry.weight();
		}
		if (total <= 0) return null;
		int roll = random.nextInt(total);
		for (Entry entry : POOL) {
			if (peaceful && !entry.allowPeaceful()) continue;
			if (entry.darkOnly() && !inDark) continue;
			roll -= entry.weight();
			if (roll < 0) return entry;
		}
		return null;
	}

	/** Spawns one entity of the given type in a walkable Level 2 spot near the player. */
	static <T extends Mob> T spawnOne(ServerPlayer player, EntityType<T> type) {
		ServerLevel level = player.level();
		long seed = Level2ChunkGenerator.planSeed(level.getChunkSource().randomState());
		RandomSource random = level.getRandom();
		T mob = type.create(level, EntitySpawnReason.NATURAL);
		if (mob == null) return null;
		// The snake only fits these tunnels stooped; check the room it needs that way.
		if (type == Monsters.SHEPHERD_SNAKE) mob.setPose(Pose.CROUCHING);
		mob.refreshDimensions();
		for (int attempt = 0; attempt < 40; attempt++) {
			double angle = random.nextDouble() * Math.PI * 2;
			double distance = MIN_DIST + random.nextDouble() * (MAX_DIST - MIN_DIST);
			int x = (int) Math.floor(player.getX() + Math.cos(angle) * distance);
			int z = (int) Math.floor(player.getZ() + Math.sin(angle) * distance);
			Kind kind = Level2Layout.tile(seed, x, z).kind();
			if ((kind != Kind.FLOOR && kind != Kind.ROOM) || Level2Layout.noSpawn(seed, x, z)) continue;
			BlockPos spot = new BlockPos(x, Level2ChunkGenerator.FLOOR_Y + 1, z);
			if (!level.isLoaded(spot) || !level.getBlockState(spot).isAir() || !level.getBlockState(spot.above()).isAir()) continue;
			float yaw = (mob instanceof CannibalCuisine || mob instanceof Photoshop) ? random.nextInt(4) * 90.0F : random.nextFloat() * 360;
			mob.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, yaw, 0);
			if (mob instanceof CannibalCuisine cc) cc.snapToCardinalYaw(yaw);
			if (mob instanceof Photoshop ps) ps.snapToCardinalYaw(yaw);
			if (!level.noCollision(mob)) continue;
			mob.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), EntitySpawnReason.NATURAL, null);
			level.addFreshEntity(mob);
			mob.addTag(TAG);
			return mob;
		}
		mob.discard();
		return null;
	}
}
