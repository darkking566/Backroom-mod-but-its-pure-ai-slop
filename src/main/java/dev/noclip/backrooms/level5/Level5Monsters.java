package dev.noclip.backrooms.level5;

import dev.noclip.backrooms.core.floors.FloorDifficulty;
import dev.noclip.backrooms.level5.Level5Layout.Kind;
import dev.noclip.backrooms.level5.Level5Layout.Tile;
import dev.noclip.backrooms.level5.Level5Plan.ZoneKind;
import dev.noclip.backrooms.level5.Level5PoiPlan.PlacedPoi;
import dev.noclip.backrooms.level5.Level5PoiPlan.PoiKind;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.antcolony.AntColony;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Natural entity ecology for Level 5 ("Terror Hotel"):
 * - Safe-zone bans inside Beverly Room, M.E.G. Housekeeping Outpost, Hotel Home, Originals table, and Lost Hallways Study
 * - Boiler Room: moth larvae too, and in the hive at most one praetor, leashed like the rest
 * - Boiler Room: Deathmoth colonies with a ~22-block nest-leash (guards hives without roaming into the hotel),
 *   Death Rats, rare Hounds, and ultra-rare Shepherd Snakes in deep wide machinery/catwalk bays
 * - Main Hall: now and then a swarm of moths out of the dark, or Samantha passing through
 * - Main Hall: low-density dark-wing predators (Hound, Skin-Stealer, Nguithr'xurh, Death Rat) + neutral Faceling guests
 */
final class Level5Monsters {
	static final String TAG = "noclip_backrooms_level5_monster";
	static final String MOTH_TAG = "noclip_backrooms_level5_nest_moth";
	/** Not MOTH_TAG: swarm moths have no nest to be leashed back to. */
	static final String SWARM_TAG = "noclip_backrooms_level5_swarm_moth";
	static final String STRAY_CAT_TAG = "noclip_backrooms_level5_stray_cat";
	private static final int STRAY_CAT_TICKS = 20 * 150;

	private static final int SPAWN_INTERVAL = 140;
	private static final int LEASH_INTERVAL = 40;
	private static final double MOTH_LEASH_DIST = 22.0;
	private static final double MOTH_HARD_LEASH_DIST = 28.0;
	private static final Map<UUID, BlockPos> MOTH_NESTS = new HashMap<>();

	private Level5Monsters() {
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> MOTH_NESTS.clear());
		ServerTickEvents.END_SERVER_TICK.register(Level5Monsters::tick);
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		if (now % LEASH_INTERVAL == 0 && !MOTH_NESTS.isEmpty()) {
			tickMothLeashes(server);
		}
		if (now % SPAWN_INTERVAL != 0) return;
		for (ServerLevel level : Level5.activeLevels(server)) dismissStrayCats(level);

		for (ServerLevel level : Level5.activeLevels(server)) {
			if (level.getDifficulty() == Difficulty.PEACEFUL) continue;
			long seed = Level5ChunkGenerator.planSeed(level.getChunkSource().randomState());
			RandomSource rng = level.getRandom();

			for (ServerPlayer player : level.players()) {
				if (player.isCreative() || player.isSpectator()) continue;
				if (isSafeZone(level, seed, player.blockPosition())) continue;

				// Ants are barely a threat: their own small cap, outside the hostile ones.
				if (rng.nextInt(100) < 12 && level.getEntities(Monsters.ANT_COLONY, new AABB(player.blockPosition()).inflate(32),
						Entity::isAlive).size() < 2) {
					trySpawnAnts(level, seed, player, 24);
				}

				boolean inBoiler = Level5.inBoilerRoom(level, player.getBlockX(), player.getBlockZ());
				if (inBoiler) {
					if (countBoilerHostiles(level, player.blockPosition()) >= FloorDifficulty.scaledCap(player, 6)) continue;
					if (rng.nextInt(100) >= FloorDifficulty.scaledChance(player, 42)) continue;
					trySpawnBoiler(level, seed, player, rng);
				} else {
					if (rng.nextInt(100) < FloorDifficulty.scaledChance(player, 4)) trySpawnSwarm(level, seed, player);
					if (rng.nextInt(100) < 3) trySpawnStrayCat(level, seed, player);
					if (countMainHostiles(level, player.blockPosition()) >= FloorDifficulty.scaledCap(player, 3)) continue;
					if (rng.nextInt(100) >= FloorDifficulty.scaledChance(player, 22)) continue;
					trySpawnMainHall(level, seed, player, rng);
				}
			}
		}
	}

	static boolean isSafeZone(ServerLevel level, long seed, BlockPos pos) {
		Tile tile = Level5Layout.tile(seed, pos.getX(), pos.getZ());
		if (tile.zone() == ZoneKind.BEVERLY) return true;

		int rx = Math.floorDiv(pos.getX(), Level5Plan.SIZE);
		int rz = Math.floorDiv(pos.getZ(), Level5Plan.SIZE);
		int bevCx = rx * Level5Plan.SIZE + 7 * Level5Plan.CELL + 3;
		int bevCz = rz * Level5Plan.SIZE + 7 * Level5Plan.CELL + 3;
		double bevDx = pos.getX() - bevCx, bevDz = pos.getZ() - bevCz;
		if (bevDx * bevDx + bevDz * bevDz <= 22.0 * 22.0) return true;

		PlacedPoi poi = Level5PoiPlan.atCell(seed, pos.getX(), pos.getZ());
		if (poi != null && isProtectedPoi(poi.kind())) return true;

		Level5PoiPlan poiPlan = Level5PoiPlan.of(seed, rx, rz);
		for (PlacedPoi near : poiPlan.pois) {
			if (near.kind() != PoiKind.MEG_HOUSEKEEPING && near.kind() != PoiKind.HOTEL_HOME) continue;
			int px = rx * Level5Plan.SIZE + near.cellI() * Level5Plan.CELL + 3;
			int pz = rz * Level5Plan.SIZE + near.cellJ() * Level5Plan.CELL + 3;
			double dx = pos.getX() - px, dz = pos.getZ() - pz;
			if (dx * dx + dz * dz <= 14.0 * 14.0) return true;
		}
		return false;
	}

	private static boolean isProtectedPoi(PoiKind kind) {
		return switch (kind) {
			case MEG_HOUSEKEEPING, HOTEL_HOME, ORIGINALS_TABLE, LOST_HALLWAYS_STUDY, VESTIBULE -> true;
			default -> false;
		};
	}

	private static void tickMothLeashes(MinecraftServer server) {
		Iterator<Map.Entry<UUID, BlockPos>> it = MOTH_NESTS.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, BlockPos> entry = it.next();
			Mob moth = findEntityInLevel5(server, entry.getKey());
			if (moth == null || !moth.isAlive() || !(moth.level() instanceof ServerLevel sl)) {
				it.remove();
				continue;
			}
			BlockPos home = entry.getValue();
			boolean leftBoiler = !Level5.inBoilerRoom(sl, moth.getBlockX(), moth.getBlockZ());
			double distSq = moth.blockPosition().distSqr(home);
			if (leftBoiler || distSq > MOTH_LEASH_DIST * MOTH_LEASH_DIST) {
				if (leftBoiler || distSq > MOTH_HARD_LEASH_DIST * MOTH_HARD_LEASH_DIST) {
					moth.setTarget(null);
				}
				moth.getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1.15);
			}
		}
	}

	private static @Nullable Mob findEntityInLevel5(MinecraftServer server, UUID uuid) {
		for (ServerLevel sl : Level5.activeLevels(server)) {
			Entity e = sl.getEntity(uuid);
			if (e instanceof Mob m) return m;
		}
		return null;
	}

	private static int countBoilerHostiles(ServerLevel level, BlockPos center) {
		AABB box = new AABB(center).inflate(32);
		return level.getEntities(Monsters.DEATHMOTH, box, Entity::isAlive).size()
				+ level.getEntities(Monsters.MOTH_LARVA, box, Entity::isAlive).size()
				+ level.getEntities(Monsters.PRAETOR_MOTH, box, Entity::isAlive).size()
				+ level.getEntities(Monsters.DEATH_RAT, box, Entity::isAlive).size()
				+ level.getEntities(Monsters.HOUND, box, Entity::isAlive).size()
				+ level.getEntities(Monsters.SHEPHERD_SNAKE, box, Entity::isAlive).size();
	}

	private static int countMainHostiles(ServerLevel level, BlockPos center) {
		AABB box = new AABB(center).inflate(36);
		return level.getEntities(Monsters.HOUND, box, Entity::isAlive).size()
				+ level.getEntities(Monsters.SKIN_STEALER, box, Entity::isAlive).size()
				+ level.getEntities(Monsters.NGUITHRXURH, box, Entity::isAlive).size()
				+ level.getEntities(Monsters.DEATH_RAT, box, Entity::isAlive).size();
	}

	private static boolean trySpawnBoiler(ServerLevel level, long seed, ServerPlayer player, RandomSource rng) {
		if (Math.hypot(player.getX(), player.getZ()) >= 60.0 && rng.nextFloat() < 0.04F) {
			AABB wide = new AABB(player.blockPosition()).inflate(64);
			if (level.getEntities(Monsters.SHEPHERD_SNAKE, wide, Entity::isAlive).isEmpty()) {
				Mob snake = spawnCandidate(level, seed, player, Monsters.SHEPHERD_SNAKE, true, 14, 28, 12, true);
				if (snake != null) return true;
			}
		}
		AABB hive = new AABB(player.blockPosition()).inflate(64);
		if (rng.nextInt(100) < 20 && level.getEntities(Monsters.PRAETOR_MOTH, hive, Entity::isAlive).isEmpty()
				&& nested(spawnCandidate(level, seed, player, Monsters.PRAETOR_MOTH, true, 10, 28, 24, false))) {
			return true;
		}
		int roll = rng.nextInt(100);
		if (roll < 40) {
			return nested(spawnCandidate(level, seed, player, Monsters.DEATHMOTH, true, 10, 26, 16, false));
		} else if (roll < 58) {
			return nested(spawnCandidate(level, seed, player, Monsters.MOTH_LARVA, true, 8, 24, 16, false));
		} else if (roll < 86) {
			return spawnCandidate(level, seed, player, Monsters.DEATH_RAT, true, 10, 24, 16, false) != null;
		} else {
			return spawnCandidate(level, seed, player, Monsters.HOUND, true, 12, 26, 16, false) != null;
		}
	}

	/** Entity 89 huddles in the darkest corners. */
	static @Nullable Mob trySpawnAnts(ServerLevel level, long seed, ServerPlayer player, int attempts) {
		RandomSource rng = level.getRandom();
		for (int i = 0; i < attempts * 8; i++) {
			BlockPos pos = new BlockPos(player.getBlockX() + rng.nextInt(49) - 24, Level5ChunkGenerator.FLOOR_Y + 1,
					player.getBlockZ() + rng.nextInt(49) - 24);
			if (pos.distSqr(player.blockPosition()) < 64 || !level.isLoaded(pos) || !AntColony.darkCorner(level, pos)) continue;
			if (isSafeZone(level, seed, pos)) continue;
			if (!level.getBlockState(pos.below()).isSolidRender()) continue;
			Mob ants = Monsters.ANT_COLONY.create(level, EntitySpawnReason.NATURAL);
			if (ants == null) return null;
			ants.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, rng.nextFloat() * 360.0F, 0.0F);
			if (!level.noCollision(ants)) continue;
			level.addFreshEntity(ants);
			ants.addTag(TAG);
			return ants;
		}
		return null;
	}

	/** Three moths out of the dark rooms; no second swarm while one is still about. */
	static int trySpawnSwarm(ServerLevel level, long seed, ServerPlayer player) {
		if (!level.getEntities(Monsters.DEATHMOTH, new AABB(player.blockPosition()).inflate(48),
				moth -> moth.isAlive() && moth.entityTags().contains(SWARM_TAG)).isEmpty()) return 0;
		int spawned = 0;
		for (int i = 0; i < 3; i++) {
			Mob moth = spawnCandidate(level, seed, player, Monsters.DEATHMOTH, false, 8, 20, 18, false);
			if (moth == null) continue;
			moth.addTag(SWARM_TAG);
			spawned++;
		}
		if (spawned > 0) {
			level.playSound(null, player.blockPosition(), Level5Sounds.MOTH_WINGS, SoundSource.HOSTILE, 1.0F, 1.0F);
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level5.moth_swarm"));
		}
		return spawned;
	}

	/** Samantha strolling the hall, away from her nook: one at a time, and gone again after a while. */
	static boolean trySpawnStrayCat(ServerLevel level, long seed, ServerPlayer player) {
		if (!level.getEntities(Monsters.SAMANTHA, new AABB(player.blockPosition()).inflate(80), Entity::isAlive).isEmpty()) {
			return false;
		}
		Mob cat = spawnCandidate(level, seed, player, Monsters.SAMANTHA, false, 8, 20, 18, false);
		if (cat == null) return false;
		cat.setCustomName(Component.literal("Samantha"));
		cat.addTag(STRAY_CAT_TAG);
		return true;
	}

	private static void dismissStrayCats(ServerLevel level) {
		for (Entity cat : level.getEntities(Monsters.SAMANTHA, c -> c.entityTags().contains(STRAY_CAT_TAG)
				&& c.tickCount > STRAY_CAT_TICKS)) {
			if (level.players().stream().noneMatch(p -> p.distanceToSqr(cat) < 8 * 8)) cat.discard();
		}
	}

	/** Moths stay near where they hatched. */
	private static boolean nested(@Nullable Mob moth) {
		if (moth == null) return false;
		moth.addTag(MOTH_TAG);
		MOTH_NESTS.put(moth.getUUID(), moth.blockPosition().immutable());
		return true;
	}

	private static boolean trySpawnMainHall(ServerLevel level, long seed, ServerPlayer player, RandomSource rng) {
		if (rng.nextInt(100) < 28) {
			AABB box = new AABB(player.blockPosition()).inflate(40);
			if (level.getEntities(Monsters.FACELING, box, Entity::isAlive).size() < 3) {
				if (spawnCandidate(level, seed, player, Monsters.FACELING, false, 12, 28, 16, false) != null) {
					return true;
				}
			}
		}
		int roll = rng.nextInt(100);
		EntityType<? extends Mob> type = roll < 38 ? Monsters.HOUND
				: roll < 65 ? Monsters.SKIN_STEALER
				: roll < 84 ? Monsters.NGUITHRXURH
				: Monsters.DEATH_RAT;
		return spawnCandidate(level, seed, player, type, false, 14, 30, 18, false) != null;
	}

	private static <T extends Mob> @Nullable T spawnCandidate(
			ServerLevel level, long seed, ServerPlayer player, EntityType<T> type,
			boolean requireBoiler, int minDist, int maxDist, int attempts, boolean requireTallBay) {
		RandomSource rng = level.getRandom();
		T mob = type.create(level, EntitySpawnReason.NATURAL);
		if (mob == null) return null;

		for (int i = 0; i < attempts; i++) {
			double angle = rng.nextDouble() * Math.PI * 2.0;
			double dist = minDist + rng.nextDouble() * (maxDist - minDist);
			int x = (int) Math.floor(player.getX() + Math.cos(angle) * dist);
			int z = (int) Math.floor(player.getZ() + Math.sin(angle) * dist);
			boolean inBoiler = Level5.inBoilerRoom(level, x, z);
			if (inBoiler != requireBoiler) continue;

			BlockPos probe = new BlockPos(x, Level5ChunkGenerator.FLOOR_Y + 1, z);
			if (isSafeZone(level, seed, probe)) continue;

			Tile tile = Level5Layout.tile(seed, x, z);
			if (tile.kind() != Kind.AIR) continue;
			if (requireTallBay && tile.zone() != ZoneKind.BOILER_MACHINERY && tile.zone() != ZoneKind.CATWALK
					&& tile.zone() != ZoneKind.BOILER_PIT && tile.zone() != ZoneKind.FURNACE_ROOM) {
				continue;
			}
			if (type == Monsters.PRAETOR_MOTH && tile.zone() != ZoneKind.HIVE) continue;
			if (type == Monsters.FACELING && (tile.zone() == ZoneKind.GUEST_ROOM || tile.zone() == ZoneKind.SUITE_ROOM)) {
				continue;
			}

			int y = tile.zone() == ZoneKind.BOILER_PIT ? Level5Layout.PIT_FLOOR_Y + 1 : Level5ChunkGenerator.FLOOR_Y + 1;
			BlockPos pos = new BlockPos(x, y, z);
			if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir()) continue;
			if (!level.getBlockState(pos.below()).isSolidRender() && !level.getBlockState(pos.below()).is(Blocks.IRON_BARS)) continue;
			if (requireTallBay && (!level.getBlockState(pos.above(2)).isAir() || !level.getBlockState(pos.above(3)).isAir())) continue;

			if (!inBoiler && type != Monsters.FACELING && type != Monsters.SAMANTHA && level.getMaxLocalRawBrightness(pos) > 10 && rng.nextFloat() >= 0.25F) {
				continue;
			}

			mob.snapTo(x + 0.5, y, z + 0.5, rng.nextFloat() * 360.0F, 0.0F);
			if (!level.noCollision(mob)) continue;
			mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.NATURAL, null);
			level.addFreshEntity(mob);
			mob.addTag(TAG);
			return mob;
		}
		mob.discard();
		return null;
	}

	static int trySpawnNearForTest(ServerLevel level, ServerPlayer player, int attempts) {
		long seed = Level5ChunkGenerator.planSeed(level.getChunkSource().randomState());
		if (isSafeZone(level, seed, player.blockPosition())) return 0;
		int spawned = 0;
		boolean inBoiler = Level5.inBoilerRoom(level, player.getBlockX(), player.getBlockZ());
		if (inBoiler) {
			Mob moth = spawnCandidate(level, seed, player, Monsters.DEATHMOTH, true, 4, 18, attempts, false);
			if (moth != null) {
				moth.addTag(MOTH_TAG);
				MOTH_NESTS.put(moth.getUUID(), moth.blockPosition().immutable());
				spawned++;
			}
			if (spawned == 0 && spawnCandidate(level, seed, player, Monsters.DEATH_RAT, true, 4, 18, attempts, false) != null) {
				spawned++;
			}
		} else {
			if (spawnCandidate(level, seed, player, Monsters.HOUND, false, 6, 20, attempts, false) != null) {
				spawned++;
			}
		}
		return spawned;
	}
}
