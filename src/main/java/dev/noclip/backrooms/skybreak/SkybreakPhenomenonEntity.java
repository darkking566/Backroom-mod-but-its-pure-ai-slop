package dev.noclip.backrooms.skybreak;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

/**
 * Invisible scenic anchor entity in Skybreak that renders the 360-degree brooding storm-cloud dome, the tilted backlit
 * cloud opening with its silver-lined cumulus rims and rainbow corona, the horizon azure mist, and the sweeping
 * 3D volumetric blue & iridescent rainbow god rays descending onto the golden sunlit meadow strip.
 */
public final class SkybreakPhenomenonEntity extends Entity {
	private static final ResourceKey<EntityType<?>> KEY =
			ResourceKey.create(Registries.ENTITY_TYPE, Skybreak.id("skybreak_phenomenon"));
	public static final EntityType<SkybreakPhenomenonEntity> TYPE = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			KEY,
			EntityType.Builder.of(SkybreakPhenomenonEntity::new, MobCategory.MISC)
					.noLootTable()
					.noSummon()
					.noSave()
					.sized(0.1F, 0.1F)
					.clientTrackingRange(64)
					.updateInterval(20)
					.build(KEY));

	public SkybreakPhenomenonEntity(EntityType<?> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setInvulnerable(true);
		this.setNoGravity(true);
	}

	public static void register() {
		// Ensure the sky canopy anchor is present whenever any player is inside Skybreak (even via raw /tp).
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
			if ((server.getTickCount() % 20) != 0) return;
			for (ServerLevel level : Skybreak.activeLevels(server)) {
				if (!level.players().isEmpty()) {
					ensurePresent(level);
				}
			}
		});
	}

	/** Ensures exactly one scenic sky-phenomenon anchor exists in the Skybreak dimension, near the active player. */
	public static void ensurePresent(ServerLevel level) {
		if (level.players().isEmpty()) return;
		var firstPlayer = level.players().getFirst();
		AABB wide = new AABB(
				firstPlayer.getX() - 256.0, -64.0, firstPlayer.getZ() - 256.0,
				firstPlayer.getX() + 256.0, 448.0, firstPlayer.getZ() + 256.0);
		var existing = level.getEntitiesOfClass(SkybreakPhenomenonEntity.class, wide);
		if (!existing.isEmpty()) {
			return;
		}
		SkybreakPhenomenonEntity anchor = TYPE.create(level, EntitySpawnReason.STRUCTURE);
		if (anchor == null) return;
		anchor.setPos(firstPlayer.getX(), SkybreakLayout.GROUND_Y + 1.0, firstPlayer.getZ());
		level.addFreshEntity(anchor);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	public void tick() {
		super.tick();
		this.setDeltaMovement(0.0, 0.0, 0.0);
		// Quietly stay within tracking range of the player so the colossal world-locked sky canopy never untracks
		if (this.level() instanceof ServerLevel sl && !sl.players().isEmpty() && (this.tickCount % 10) == 0) {
			var p = sl.players().getFirst();
			if (this.distanceToSqr(p) > 48.0 * 48.0) {
				this.setPos(p.getX(), SkybreakLayout.GROUND_Y + 1.0, p.getZ());
			}
		}
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distanceSq) {
		return true;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
