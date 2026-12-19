package dev.noclip.backrooms.level13_fd;

import dev.noclip.backrooms.BackroomsMod;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Ephemeral visual-only entity carrying one of Level 13_fd's Plan C megalophobia mirage vistas:
 * 0 = Colossal Flower Sea, 1 = Mother Greenhouse Dome, 2 = Parted-Fog Ocean/Desert Abyss.
 * Rendered exclusively for its target owner client (or spectator during tests).
 */
public final class Level13FdMirageEntity extends Entity {
	public static final EntityType<Level13FdMirageEntity> TYPE = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			BackroomsMod.id("l13f_mirage"),
			EntityType.Builder.<Level13FdMirageEntity>of(Level13FdMirageEntity::new, MobCategory.MISC)
					.sized(1.0F, 1.0F)
					.noSave()
					.fireImmune()
					.clientTrackingRange(24)
					.updateInterval(2)
					.build(ResourceKey.create(Registries.ENTITY_TYPE, BackroomsMod.id("l13f_mirage"))));

	private static final EntityDataAccessor<Optional<EntityReference<LivingEntity>>> OWNER =
			SynchedEntityData.defineId(Level13FdMirageEntity.class, EntityDataSerializers.OPTIONAL_LIVING_ENTITY_REFERENCE);
	private static final EntityDataAccessor<Integer> VISTA =
			SynchedEntityData.defineId(Level13FdMirageEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> INTENSITY =
			SynchedEntityData.defineId(Level13FdMirageEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> FACING_YAW =
			SynchedEntityData.defineId(Level13FdMirageEntity.class, EntityDataSerializers.FLOAT);

	public Level13FdMirageEntity(EntityType<? extends Level13FdMirageEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	public static void register() {
		// Triggers static EntityType registration
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(OWNER, Optional.empty());
		builder.define(VISTA, Level13FdState.VISTA_BLOOMS);
		builder.define(INTENSITY, 0.0F);
		builder.define(FACING_YAW, 0.0F);
	}

	public void configure(@Nullable UUID ownerUuid, int vista, float facingYaw) {
		if (ownerUuid != null && level() instanceof ServerLevel sl) {
			Entity owner = sl.getEntity(ownerUuid);
			if (owner instanceof LivingEntity living) {
				entityData.set(OWNER, Optional.of(EntityReference.of(living)));
			}
		}
		entityData.set(VISTA, vista);
		entityData.set(FACING_YAW, facingYaw);
		entityData.set(INTENSITY, 0.0F);
	}

	public @Nullable UUID ownerUuid() {
		return entityData.get(OWNER).map(EntityReference::getUUID).orElse(null);
	}

	public int vista() {
		return entityData.get(VISTA);
	}

	public float intensity() {
		return entityData.get(INTENSITY);
	}

	public void setIntensity(float value) {
		entityData.set(INTENSITY, Math.max(0.0F, Math.min(1.0F, value)));
	}

	public float facingYaw() {
		return entityData.get(FACING_YAW);
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean isNoGravity() {
		return true;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 256.0 * 256.0;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
