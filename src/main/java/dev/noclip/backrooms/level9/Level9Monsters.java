package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.floors.FloorDifficulty;
import dev.noclip.backrooms.level9.Level9ChunkGenerator.Column;
import dev.noclip.backrooms.level9.Level9Layout.Band;
import dev.noclip.backrooms.level9.Level9Places.Place;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.bystander.TheBystander;
import dev.noclip.backrooms.monsters.clump.Clump;
import dev.noclip.backrooms.monsters.deathmoth.Deathmoth;
import dev.noclip.backrooms.monsters.duller.Duller;
import dev.noclip.backrooms.monsters.faceling.Faceling;
import dev.noclip.backrooms.monsters.hound.Hound;
import dev.noclip.backrooms.monsters.jovial.Jovial;
import dev.noclip.backrooms.monsters.neighborhoodwatch.NeighborhoodWatch;
import dev.noclip.backrooms.monsters.partygoer.Partygoer;
import dev.noclip.backrooms.monsters.predatorydoor.PredatoryDoor;
import dev.noclip.backrooms.monsters.skinstealer.SkinStealer;
import dev.noclip.backrooms.monsters.smiler.Smiler;
import dev.noclip.backrooms.monsters.warningkite.WarningKite;
import dev.noclip.backrooms.monsters.windowentity.WindowEntity;
import dev.noclip.backrooms.monsters.wretch.Wretch;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Level 9 natural monster ecology & spawning (docs/5-樓層/016-Level9-黑暗郊區.md 四.1 & 四.7).
 * Manages the 12 existing entities' distribution across main streets, house lots, back-band anomalies,
 * and the nightwood forest, respecting safe settlements, Smiler 24h fire scars, and Playground safety.
 */
public final class Level9Monsters {
	public static final String TAG = "noclip_backrooms_l9_mob";
	private static final int INTERVAL_TICKS = 100; // 5 seconds
	private static final int BASE_CAP = 6;
	private static final double CAP_RADIUS = 56.0;
	private static final int BUFFER_AROUND_CAMP = 12;

	public enum SpawnPick {
		HOUND,
		WRETCH_TERRITORIAL,
		DEATHMOTH_GROUP,
		SMILER,
		DULLER,
		FACELING_CALM,
		FACELING_HOSTILE,
		FACELING_PROPERTY,
		PARTYGOER_BANDAGED,
		WINDOW_LURE,
		CLUMP_NEST,
		SKINSTEALER,
		DEATH_RAT,
		JERRY,
		WATCH_WATCHER,
		WATCH_STRIDER,
		WATCH_SWIMMER,
		LUMEN_OF_DARKNESS,
		THE_BYSTANDER,
		TRANSPORTER,
		PREDATORY_DOOR,
		NIGHTWOOD_CRITTER,
		FRANKEN_SPIDER,
		TROGLOSIDAE_WANDERER,
		CAVE_ARACHNID_SWARM,
		JACK_O_LANTERN,
		JOVIAL
	}

	private static final Map<UUID, Long> LAST_SPAWN = ServerState.track(new HashMap<>());

	private Level9Monsters() {
	}

	/** Pure ecological selection by band, site kind, and fire memory (testable without a running server). */
	public static @Nullable SpawnPick pick(Band band, Level9Sites.@Nullable Kind siteKind, boolean fireScarred, double roll) {
		double r = Math.max(0.0, Math.min(0.999999, roll));
		// Site-anchored overrides
		if (siteKind == Level9Sites.Kind.COCOON) return SpawnPick.DEATHMOTH_GROUP;
		if (siteKind == Level9Sites.Kind.CLUMP) return SpawnPick.CLUMP_NEST;
		if (siteKind == Level9Sites.Kind.SUNK) return SpawnPick.DULLER;
		if (siteKind == Level9Sites.Kind.OLD) return SpawnPick.FACELING_PROPERTY;
		if (siteKind == Level9Sites.Kind.PLAYGROUND) {
			// Playground crawl tube (→ 283) must stay clearly distinct from trap windows
			return r < 0.5 ? SpawnPick.WRETCH_TERRITORIAL : SpawnPick.DEATHMOTH_GROUP;
		}

		return switch (band) {
			case ROAD, SIDEWALK -> {
				if (r < 0.52) yield SpawnPick.HOUND;
				if (r < 0.74) yield SpawnPick.WRETCH_TERRITORIAL;
				if (r < 0.86) yield SpawnPick.DEATH_RAT;
				if (r < 0.92) yield SpawnPick.JERRY;
				if (r < 0.97) yield SpawnPick.WATCH_STRIDER;
				yield SpawnPick.WATCH_WATCHER;
			}
			case LOTS -> {
				if (r < 0.32) yield SpawnPick.WRETCH_TERRITORIAL;
				if (r < 0.52) yield SpawnPick.FACELING_CALM;
				if (r < 0.68) yield SpawnPick.FACELING_HOSTILE;
				if (r < 0.78) yield SpawnPick.DEATHMOTH_GROUP;
				if (r < 0.85) yield SpawnPick.SKINSTEALER;
				if (r < 0.90) yield SpawnPick.PARTYGOER_BANDAGED;
				if (r < 0.93) yield SpawnPick.DEATH_RAT;
				if (r < 0.97) yield SpawnPick.PREDATORY_DOOR;
				if (r < 0.985) yield SpawnPick.THE_BYSTANDER;
				yield SpawnPick.TRANSPORTER;
			}
			case BACK -> {
				if (r < 0.21) yield fireScarred ? SpawnPick.DULLER : SpawnPick.SMILER;
				if (r < 0.40) yield SpawnPick.DULLER;
				if (r < 0.55) yield SpawnPick.WINDOW_LURE;
				if (r < 0.68) yield SpawnPick.PARTYGOER_BANDAGED;
				if (r < 0.77) yield SpawnPick.FACELING_HOSTILE;
				if (r < 0.84) yield SpawnPick.CLUMP_NEST;
				if (r < 0.88) yield SpawnPick.WRETCH_TERRITORIAL;
				if (r < 0.92) yield SpawnPick.PREDATORY_DOOR;
				if (r < 0.945) yield SpawnPick.TRANSPORTER;
				if (r < 0.97) yield SpawnPick.LUMEN_OF_DARKNESS;
				if (r < 0.985) yield SpawnPick.THE_BYSTANDER;
				if (r < 0.992) yield SpawnPick.WATCH_STRIDER;
				yield SpawnPick.WATCH_WATCHER;
			}
			case FOREST -> {
				if (r < 0.22) yield fireScarred ? SpawnPick.DEATHMOTH_GROUP : SpawnPick.SMILER;
				if (r < 0.37) yield SpawnPick.DULLER;
				if (r < 0.50) yield SpawnPick.DEATHMOTH_GROUP;
				if (r < 0.61) yield SpawnPick.CLUMP_NEST;
				if (r < 0.70) yield SpawnPick.PARTYGOER_BANDAGED;
				if (r < 0.76) yield SpawnPick.FACELING_HOSTILE;
				if (r < 0.80) yield SpawnPick.FACELING_PROPERTY;
				if (r < 0.84) yield SpawnPick.SKINSTEALER;
				if (r < 0.90) yield SpawnPick.NIGHTWOOD_CRITTER;
				if (r < 0.93) yield SpawnPick.JACK_O_LANTERN;
				if (r < 0.95) yield SpawnPick.FRANKEN_SPIDER;
				if (r < 0.97) yield SpawnPick.LUMEN_OF_DARKNESS;
				if (r < 0.985) yield SpawnPick.THE_BYSTANDER;
				yield SpawnPick.WRETCH_TERRITORIAL;
			}
		};
	}

	/** Called once a second from {@link Level9Events}. */
	static void second(ServerPlayer player, ServerLevel level) {
		if (player.isCreative() || player.isSpectator()) return;
		long now = level.getGameTime();
		Long last = LAST_SPAWN.get(player.getUUID());
		if (last != null && now - last < INTERVAL_TICKS) return;
		LAST_SPAWN.put(player.getUUID(), now);

		BlockPos playerPos = player.blockPosition();
		Place nearCamp = Level9Camp.place(level, playerPos);
		if (nearCamp != null && Level9Camp.safe(nearCamp.kind()) && nearCamp.inside(playerPos.getX(), playerPos.getZ())) {
			return;
		}

		int cap = FloorDifficulty.scaledCap(player, BASE_CAP);
		RandomSource random = level.getRandom();
		spawnWarningKitesIfThreatened(player, playerPos, level, random);
		int nearby = level.getEntitiesOfClass(Mob.class, new AABB(playerPos).inflate(CAP_RADIUS),
				m -> m.isAlive() && m.entityTags().contains(TAG)).size();
		if (nearby >= cap) return;
		long seed = Level9Events.seed(level);
		Level9Layout.Spot nearCave = Level9Layout.cave(seed, playerPos.getX(), playerPos.getZ());
		Place nearDawn = Level9Places.nearest(seed, playerPos.getX(), playerPos.getZ(), Level9Places.Kind.DAWN);
		int[] dawnCenter = nearDawn == null ? null : nearDawn.world(Level9Places.W / 2, Level9Places.D / 2);
		for (int attempt = 0; attempt < 6; attempt++) {
			double angle = random.nextDouble() * Math.PI * 2.0;
			double dist = 18.0 + random.nextDouble() * 22.0;
			int sx = (int) Math.floor(player.getX() + Math.cos(angle) * dist);
			int sz = (int) Math.floor(player.getZ() + Math.sin(angle) * dist);
			if (isNearSafeCamp(seed, sx, sz)) continue;

			Column col = Level9ChunkGenerator.column(seed, sx, sz, false);
			if (col.water() > Level9Layout.NO_LAKE) {
				BlockPos lakePos = new BlockPos(sx, col.water() + 1, sz);
				if (level.isLoaded(lakePos) && random.nextDouble() < 0.35
						&& spawnSimple(level, Monsters.WATCH_SWIMMER.create(level, EntitySpawnReason.NATURAL), lakePos)) {
					return;
				}
				continue;
			}
			BlockPos probe = new BlockPos(sx, col.ground() + 1, sz);
			if (!level.isLoaded(probe)) continue;

			BlockPos ground = findFloor(level, sx, col.ground() + 1, sz);
			if (ground == null) continue;

			// Decision 1A: Level 8 cave mouth spillover (Troglosidae, Cave Arachnid Swarm, Franken-Spider)
			if (nearCave != null && Math.hypot(sx - nearCave.x(), sz - nearCave.z()) <= 44.0 && random.nextDouble() < 0.55) {
				double sr = random.nextDouble();
				SpawnPick arachnid = sr < 0.40 ? SpawnPick.TROGLOSIDAE_WANDERER
						: (sr < 0.70 ? SpawnPick.CAVE_ARACHNID_SWARM : SpawnPick.FRANKEN_SPIDER);
				if (spawnChoice(level, seed, ground, arachnid, random)) return;
			}

			// Demon's Dawn outer perimeter (outside safe grounds): Jovials & Jack-O-Lanterns
			if (nearDawn != null && dawnCenter != null && !nearDawn.grounds(sx, sz)
					&& Jovial.isDawnPerimeter(Math.hypot(sx - dawnCenter[0], sz - dawnCenter[1]))
					&& random.nextDouble() < 0.60) {
				SpawnPick dawnPick = random.nextDouble() < 0.65 ? SpawnPick.JOVIAL : SpawnPick.JACK_O_LANTERN;
				if (spawnChoice(level, seed, ground, dawnPick, random)) return;
			}

			boolean fireScarred = Smiler.isFireScarred(level, ground.getX() + 0.5, ground.getZ() + 0.5);
			Level9Sites.Kind siteKind = col.site() == null ? null : col.site().kind();
			double roll = random.nextDouble();
			// Holding active electronics nudges outskirts toward Neighborhood Watch patrols
			if ((col.band() == Band.ROAD || col.band() == Band.BACK)
					&& NeighborhoodWatch.hasActiveElectronics(player) && roll > 0.88) {
				roll = 0.96;
			}
			SpawnPick choice = pick(col.band(), siteKind, fireScarred, roll);
			if (choice == null) continue;
			// Hounds prefer brighter main streets; Deathmoths avoid bright lamps
			int blockLight = level.getBrightness(LightLayer.BLOCK, ground);
			if (choice == SpawnPick.DEATHMOTH_GROUP && blockLight >= 11) continue;
			if (choice == SpawnPick.SMILER && blockLight >= 8) continue;
			if (choice == SpawnPick.LUMEN_OF_DARKNESS && blockLight >= 8) continue;
			if (choice == SpawnPick.THE_BYSTANDER && (blockLight > 7
					|| !level.getEntitiesOfClass(TheBystander.class, new AABB(playerPos).inflate(48.0)).isEmpty())) continue;

			if (spawnChoice(level, seed, ground, choice, random)) return;
		}
	}

	private static boolean isNearSafeCamp(long seed, int x, int z) {
		for (int dx = -BUFFER_AROUND_CAMP; dx <= BUFFER_AROUND_CAMP; dx += BUFFER_AROUND_CAMP) {
			for (int dz = -BUFFER_AROUND_CAMP; dz <= BUFFER_AROUND_CAMP; dz += BUFFER_AROUND_CAMP) {
				Place p = Level9Places.at(seed, x + dx, z + dz);
				if (p != null && Level9Camp.safe(p.kind())) return true;
			}
		}
		return false;
	}

	private static @Nullable BlockPos findFloor(ServerLevel level, int x, int approxY, int z) {
		for (int dy = -2; dy <= 4; dy++) {
			BlockPos pos = new BlockPos(x, approxY + dy, z);
			if (!level.isLoaded(pos)) return null;
			BlockState below = level.getBlockState(pos.below());
			if (!below.getCollisionShape(level, pos.below()).isEmpty()
					&& level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
					&& level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
				return pos;
			}
		}
		return null;
	}

	private static boolean spawnChoice(ServerLevel level, long seed, BlockPos pos, SpawnPick pick, RandomSource random) {
		return switch (pick) {
			case HOUND -> spawnSimple(level, Monsters.HOUND.create(level, EntitySpawnReason.NATURAL), pos);
			case WRETCH_TERRITORIAL -> {
				Wretch w = Monsters.WRETCH.create(level, EntitySpawnReason.NATURAL);
				if (w != null) w.setTerritory(pos, 18);
				yield spawnSimple(level, w, pos);
			}
			case DEATHMOTH_GROUP -> {
				int count = 1 + random.nextInt(3);
				boolean any = false;
				for (int i = 0; i < count; i++) {
					BlockPos off = pos.offset(random.nextInt(5) - 2, 1, random.nextInt(5) - 2);
					if (level.isLoaded(off) && level.getBlockState(off).isAir()) {
						any |= spawnSimple(level, Monsters.DEATHMOTH.create(level, EntitySpawnReason.NATURAL), off);
					}
				}
				yield any;
			}
			case SMILER -> spawnSimple(level, Monsters.SMILER.create(level, EntitySpawnReason.NATURAL), pos);
			case DULLER -> spawnSimple(level, Monsters.DULLER.create(level, EntitySpawnReason.NATURAL), pos);
			case FACELING_CALM -> spawnSimple(level, Monsters.FACELING.create(level, EntitySpawnReason.NATURAL), pos);
			case FACELING_HOSTILE -> {
				Faceling f = Monsters.FACELING.create(level, EntitySpawnReason.NATURAL);
				if (f != null) f.setVariant(Faceling.VARIANT_HOSTILE_ARMED);
				yield spawnSimple(level, f, pos);
			}
			case FACELING_PROPERTY -> {
				Faceling f = Monsters.FACELING.create(level, EntitySpawnReason.NATURAL);
				if (f != null) f.setPropertyHome(pos);
				yield spawnSimple(level, f, pos);
			}
			case PARTYGOER_BANDAGED -> {
				Partygoer p = Monsters.PARTYGOER.create(level, EntitySpawnReason.NATURAL);
				if (p != null) p.setBandaged(true);
				yield spawnSimple(level, p, pos);
			}
			case WINDOW_LURE -> spawnWarmWindow(level, seed, pos);
			case CLUMP_NEST -> {
				Clump c = Monsters.CLUMP.create(level, EntitySpawnReason.NATURAL);
				if (c != null) c.setNest(pos, 14);
				yield spawnSimple(level, c, pos);
			}
			case SKINSTEALER -> spawnSimple(level, Monsters.SKIN_STEALER.create(level, EntitySpawnReason.NATURAL), pos);
			case DEATH_RAT -> spawnSimple(level, Monsters.DEATH_RAT.create(level, EntitySpawnReason.NATURAL), pos);
			case JERRY -> spawnSimple(level, Monsters.JERRY.create(level, EntitySpawnReason.NATURAL), pos);
			case WATCH_WATCHER -> spawnSimple(level, Monsters.WATCH_WATCHER.create(level, EntitySpawnReason.NATURAL), pos.above(3));
			case WATCH_STRIDER -> spawnSimple(level, Monsters.WATCH_STRIDER.create(level, EntitySpawnReason.NATURAL), pos);
			case WATCH_SWIMMER -> spawnSimple(level, Monsters.WATCH_SWIMMER.create(level, EntitySpawnReason.NATURAL), pos);
			case LUMEN_OF_DARKNESS -> spawnSimple(level, Monsters.LUMEN_OF_DARKNESS.create(level, EntitySpawnReason.NATURAL), pos);
			case THE_BYSTANDER -> spawnSimple(level, Monsters.THE_BYSTANDER.create(level, EntitySpawnReason.NATURAL), pos);
			case TRANSPORTER -> spawnSimple(level, Monsters.TRANSPORTER.create(level, EntitySpawnReason.NATURAL), pos.above(1));
			case PREDATORY_DOOR -> spawnPredatoryDoor(level, seed, pos, random);
			case NIGHTWOOD_CRITTER -> spawnSimple(level, Monsters.NIGHTWOOD_CRITTER.create(level, EntitySpawnReason.NATURAL), pos);
			case FRANKEN_SPIDER -> spawnSimple(level, Monsters.FRANKEN_SPIDER.create(level, EntitySpawnReason.NATURAL), pos);
			case TROGLOSIDAE_WANDERER -> spawnSimple(level, Monsters.TROGLOSIDAE.create(level, EntitySpawnReason.NATURAL), pos);
			case CAVE_ARACHNID_SWARM -> spawnSimple(level, Monsters.CAVE_ARACHNID_SWARM.create(level, EntitySpawnReason.NATURAL), pos);
			case JACK_O_LANTERN -> spawnSimple(level, Monsters.JACK_O_LANTERN.create(level, EntitySpawnReason.NATURAL), pos);
			case JOVIAL -> spawnSimple(level, Monsters.JOVIAL.create(level, EntitySpawnReason.NATURAL), pos);
		};
	}

	private static boolean spawnPredatoryDoor(ServerLevel level, long seed, BlockPos center, RandomSource random) {
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-10, -1, -10), center.offset(10, 4, 10))) {
			if (!level.isLoaded(p) || !Level9Blocks.isSiding(level.getBlockState(p))) continue;
			if (!Level9Blocks.isSiding(level.getBlockState(p.above()))) continue;
			if (isNearSafeCamp(seed, p.getX(), p.getZ())) continue;
			Column col = Level9ChunkGenerator.column(seed, p.getX(), p.getZ(), false);
			if (col.site() != null && col.site().kind() == Level9Sites.Kind.PLAYGROUND) continue;
			for (Direction dir : Direction.Plane.HORIZONTAL) {
				BlockPos front = p.relative(dir);
				if (!level.isLoaded(front) || !level.getBlockState(front).isAir() || !level.getBlockState(front.above()).isAir()) continue;
				if (level.getBlockState(front.below()).getCollisionShape(level, front.below()).isEmpty()) continue;
				boolean nearRealDoor = false;
				for (BlockPos chk : BlockPos.betweenClosed(front.offset(-2, -1, -2), front.offset(2, 1, 2))) {
					if (level.isLoaded(chk) && level.getBlockState(chk).is(Level9Blocks.FRONT_DOOR)) {
						nearRealDoor = true;
						break;
					}
				}
				if (nearRealDoor) continue;
				PredatoryDoor door = Monsters.PREDATORY_DOOR.create(level, EntitySpawnReason.NATURAL);
				if (door == null) return false;
				float yaw = dir.toYRot();
				door.snapTo(front.getX() + 0.5, front.getY(), front.getZ() + 0.5, yaw, 0.0F);
				door.setLockedYaw(yaw);
				level.addFreshEntity(door);
				door.addTag(TAG);
				return true;
			}
		}
		PredatoryDoor door = Monsters.PREDATORY_DOOR.create(level, EntitySpawnReason.NATURAL);
		if (door == null) return false;
		float yaw = random.nextInt(4) * 90.0F;
		door.snapTo(center.getX() + 0.5, center.getY(), center.getZ() + 0.5, yaw, 0.0F);
		door.setLockedYaw(yaw);
		level.addFreshEntity(door);
		door.addTag(TAG);
		return true;
	}

	private static void spawnWarningKitesIfThreatened(ServerPlayer player, BlockPos playerPos, ServerLevel level, RandomSource random) {
		if (!level.canSeeSky(playerPos) || random.nextDouble() >= 0.25) return;
		int threats = level.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class, new AABB(playerPos).inflate(32.0),
				m -> m.isAlive() && !(m instanceof PredatoryDoor pd && pd.state() == PredatoryDoor.STATE_DORMANT)).size();
		if (threats <= 0) return;
		int existingKites = level.getEntitiesOfClass(WarningKite.class, new AABB(playerPos).inflate(48.0), WarningKite::isAlive).size();
		if (existingKites >= 3) return;
		int toSpawn = Math.min(3 - existingKites, Math.min(3, threats));
		for (int i = 0; i < toSpawn; i++) {
			double ang = random.nextDouble() * Math.PI * 2.0;
			double dist = 6.0 + random.nextDouble() * 8.0;
			BlockPos kp = BlockPos.containing(player.getX() + Math.cos(ang) * dist, player.getY() + 6.5 + random.nextDouble() * 1.5,
					player.getZ() + Math.sin(ang) * dist);
			if (!level.isLoaded(kp) || !level.getBlockState(kp).isAir()) continue;
			WarningKite kite = Monsters.WARNING_KITE.create(level, EntitySpawnReason.NATURAL);
			if (kite == null) continue;
			kite.snapTo(kp.getX() + 0.5, kp.getY(), kp.getZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
			level.addFreshEntity(kite);
			kite.addTag(TAG);
		}
	}

	private static boolean spawnWarmWindow(ServerLevel level, long seed, BlockPos center) {
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-10, 0, -10), center.offset(10, 5, 10))) {
			if (!level.isLoaded(p) || !level.getBlockState(p).is(Level9Blocks.WINDOW)) continue;
			Column col = Level9ChunkGenerator.column(seed, p.getX(), p.getZ(), false);
			if (col.site() != null && col.site().kind() == Level9Sites.Kind.PLAYGROUND) continue;
			for (Direction dir : Direction.Plane.HORIZONTAL) {
				BlockPos out = p.relative(dir);
				BlockPos in = p.relative(dir.getOpposite());
				if (level.isLoaded(out) && level.isLoaded(in)
						&& level.getBlockState(in).isAir()
						&& level.getBlockState(out).isAir()) {
					WindowEntity w = Monsters.WINDOW_ENTITY.create(level, EntitySpawnReason.NATURAL);
					if (w == null) return false;
					w.snapTo(out.getX() + 0.5 + dir.getStepX() * 0.6, p.getY() - 1.15,
							out.getZ() + 0.5 + dir.getStepZ() * 0.6, dir.getOpposite().toYRot(), 0.0F);
					w.bindToWindow(p, dir.getOpposite());
					w.setWarmLure(true);
					level.addFreshEntity(w);
					w.addTag(TAG);
					return true;
				}
			}
		}
		// Fallback standalone warm-lure shadow if no intact window block is found in range
		WindowEntity w = Monsters.WINDOW_ENTITY.create(level, EntitySpawnReason.NATURAL);
		if (w != null) w.setWarmLure(true);
		return spawnSimple(level, w, center);
	}

	private static boolean spawnSimple(ServerLevel level, @Nullable Mob mob, BlockPos pos) {
		if (mob == null) return false;
		mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360.0F, 0.0F);
		level.addFreshEntity(mob);
		mob.addTag(TAG);
		return true;
	}
}
