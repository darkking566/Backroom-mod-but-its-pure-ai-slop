package dev.noclip.backrooms.level6;

import java.util.List;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Registers Level 6 entities (B13 The Imitators) and manages the 4-per-region dark corridor spawner,
 * Polaroid flash repulsion, and Quietest Room switch-trap convergence.
 */
public final class Level6Entities {
	public static final int MAX_IMITATORS_PER_REGION = 4;

	private static final ResourceKey<EntityType<?>> IMITATOR_KEY =
			ResourceKey.create(Registries.ENTITY_TYPE, Level6.id("l6_imitator"));
	private static final ResourceKey<EntityType<?>> SURVIVOR_KEY =
			ResourceKey.create(Registries.ENTITY_TYPE, Level6.id("l6_paranoid_survivor"));

	public static final EntityType<Imitator> IMITATOR = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			IMITATOR_KEY,
			EntityType.Builder.of(Imitator::new, MobCategory.MONSTER)
					.sized(0.6F, 1.95F)
					.eyeHeight(1.72F)
					.clientTrackingRange(10)
					.build(IMITATOR_KEY));

	public static final EntityType<ParanoidSurvivor> PARANOID_SURVIVOR = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			SURVIVOR_KEY,
			EntityType.Builder.of(ParanoidSurvivor::new, MobCategory.MISC)
					.sized(0.6F, 1.85F)
					.eyeHeight(1.62F)
					.clientTrackingRange(10)
					.build(SURVIVOR_KEY));

	private Level6Entities() {
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(IMITATOR, Imitator.createAttributes());
		FabricDefaultAttributeRegistry.register(PARANOID_SURVIVOR, ParanoidSurvivor.createAttributes());
	}

	/** Pure region-cap check (at most 4 Imitators per 160x160 region). */
	public static boolean canSpawnInRegion(int existingCount) {
		return Imitator.canSpawnInRegion(existingCount);
	}

	/** Called periodically on server tick to populate dark Middle-tier junctions with up to 4 Imitators per region. */
	static void tickRegionSpawner(MinecraftServer server) {
		if ((server.getTickCount() % 100) != 0) return;
		ServerLevel l6 = Level6.active(server);
		if (l6 == null) return;

		for (ServerPlayer sp : l6.players()) {
			if (sp.isCreative() || sp.isSpectator()) continue;
			if (Level6Layout.tierAt(sp.getBlockY()) != Level6Layout.Tier.MIDDLE) continue;

			int rx = Level6Layout.regionOrigin(sp.getBlockX());
			int rz = Level6Layout.regionOrigin(sp.getBlockZ());
			AABB regionBox = new AABB(rx, Level6Layout.MID_MIN_Y, rz,
					rx + Level6Layout.REGION_SIZE, Level6Layout.MID_MAX_Y, rz + Level6Layout.REGION_SIZE);
			List<Imitator> existing = l6.getEntitiesOfClass(Imitator.class, regionBox, Imitator::isAlive);
			if (!canSpawnInRegion(existing.size())) continue;

			BlockPos spawnPos = findDarkJunctionSpot(l6, sp, rx, rz);
			if (spawnPos != null) {
				Imitator mob = IMITATOR.create(l6, EntitySpawnReason.NATURAL);
				if (mob != null) {
					mob.setPos(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5);
					l6.addFreshEntity(mob);
				}
			}

			// Ensure 1 Paranoid Survivor cowers in #07 LOST_SQUAD_CAMP (rx+68, y=43, rz+106) per standard region
			long seed = Level6ChunkGenerator.planSeed(l6.getChunkSource().randomState());
			if (!Level6MonolithAbyss.isAbyssRegion(seed, Level6Layout.regionCoord(rx), Level6Layout.regionCoord(rz))) {
				List<ParanoidSurvivor> survivors = l6.getEntitiesOfClass(ParanoidSurvivor.class, regionBox, ParanoidSurvivor::isAlive);
				if (survivors.isEmpty()) {
					BlockPos campPos = new BlockPos(rx + 68, Level6Layout.MID_FLOOR_Y + 1, rz + 106);
					if (l6.hasChunkAt(campPos) && l6.getBlockState(campPos).isAir()) {
						ParanoidSurvivor survivor = PARANOID_SURVIVOR.create(l6, EntitySpawnReason.NATURAL);
						if (survivor != null) {
							survivor.setPos(campPos.getX() + 0.5, campPos.getY(), campPos.getZ() + 0.5);
							l6.addFreshEntity(survivor);
						}
					}
				}
			}
		}
	}

	private static @Nullable BlockPos findDarkJunctionSpot(ServerLevel level, ServerPlayer player, int rx, int rz) {
		var rng = level.getRandom();
		long seed = Level6ChunkGenerator.planSeed(level.getChunkSource().randomState());
		boolean abyssRegion = Level6MonolithAbyss.isAbyssRegion(seed, Level6Layout.regionCoord(rx), Level6Layout.regionCoord(rz));
		int floorY = Level6Layout.MID_FLOOR_Y + 1;
		for (int attempt = 0; attempt < 12; attempt++) {
			double angle = rng.nextDouble() * Math.PI * 2.0;
			double dist = 16.0 + rng.nextDouble() * 8.0;
			int wx = (int) Math.floor(player.getX() + Math.cos(angle) * dist);
			int wz = (int) Math.floor(player.getZ() + Math.sin(angle) * dist);
			int lx = Level6Layout.localCoord(wx);
			int lz = Level6Layout.localCoord(wz);
			// Never spawn inside #01 BOILER_AIRLOCK entry buffer room or inside the open Abyss chasm air volume
			if (Level6Layout.inEntryBuffer(lx, lz)) continue;
			if (abyssRegion && Level6MonolithAbyss.inOpenChasm(lx, lz)) continue;
			if (Level6Layout.regionOrigin(wx) != rx || Level6Layout.regionOrigin(wz) != rz) continue;
			BlockPos pos = new BlockPos(wx, floorY, wz);
			if (!level.hasChunkAt(pos)) continue;
			if (!level.getBlockState(pos.below()).isSolidRender()) continue;
			if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()) continue;
			return pos;
		}
		return null;
	}

	/** Alerts all Imitators in the region to converge on #10 QUIETEST_ROOM when the forbidden switch is pressed. */
	static void alertRegionImitators(ServerLevel level, BlockPos targetPos, @Nullable ServerPlayer trigger) {
		int rx = Level6Layout.regionOrigin(targetPos.getX());
		int rz = Level6Layout.regionOrigin(targetPos.getZ());
		AABB regionBox = new AABB(rx, Level6Layout.MID_MIN_Y, rz,
				rx + Level6Layout.REGION_SIZE, Level6Layout.MID_MAX_Y, rz + Level6Layout.REGION_SIZE);
		for (Imitator mob : level.getEntitiesOfClass(Imitator.class, regionBox, Imitator::isAlive)) {
			mob.alertTo(targetPos, trigger);
		}
	}

	/** Polaroid camera flash hook: repels any Imitator within 16 blocks inside the player's forward camera cone. */
	static void onCameraFlash(ServerLevel level, ServerPlayer player) {
		if (!Level6.is(level)) return;
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		AABB box = player.getBoundingBox().inflate(Imitator.FLASH_REPEL_RANGE);
		for (Imitator mob : level.getEntitiesOfClass(Imitator.class, box, Imitator::isAlive)) {
			Vec3 to = mob.getBoundingBox().getCenter().subtract(eye);
			if (Imitator.isInFlashCone(to.x, to.y, to.z, look.x, look.y, look.z)) {
				mob.onFlashedBy(player);
			}
		}
	}
}
