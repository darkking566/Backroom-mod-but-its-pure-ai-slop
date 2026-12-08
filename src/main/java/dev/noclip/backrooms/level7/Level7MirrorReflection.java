package dev.noclip.backrooms.level7;

import dev.noclip.backrooms.core.rpg.PlayerRpg;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * B11 / B21 #11: The inverted 3D reflection beneath Level 7's Mirror Sea. Using the observing player's own skin, it
 * starts by mimicking their footsteps upside down against the sky-sea surface, then desynchronizes into one of four
 * unnatural glowing expressions, descends down tension-threads toward the player, and either shatters the sky-water
 * surface or recoils when pinned by a lit flashlight.
 */
public final class Level7MirrorReflection extends Entity {
	public static final int STAGE_MIMIC = 0;
	public static final int STAGE_DESYNC = 1;
	public static final int STAGE_REACH = 2;
	public static final int STAGE_SHATTER = 3;
	public static final int EXPRESSION_COUNT = 4;

	private static final ResourceKey<EntityType<?>> KEY =
			ResourceKey.create(Registries.ENTITY_TYPE, Level7.id("l7_mirror_reflection"));
	public static final EntityType<Level7MirrorReflection> TYPE = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			KEY,
			EntityType.Builder.of(Level7MirrorReflection::new, MobCategory.MISC)
					.noLootTable()
					.noSummon()
					.noSave()
					.sized(0.8F, 2.0F)
					.clientTrackingRange(12)
					.updateInterval(2)
					.build(KEY));

	private static final EntityDataAccessor<String> DATA_OWNER_UUID =
			SynchedEntityData.defineId(Level7MirrorReflection.class, EntityDataSerializers.STRING);
	private static final EntityDataAccessor<Integer> DATA_STAGE =
			SynchedEntityData.defineId(Level7MirrorReflection.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_EXPRESSION =
			SynchedEntityData.defineId(Level7MirrorReflection.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_STAGE_TICKS =
			SynchedEntityData.defineId(Level7MirrorReflection.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> DATA_ANCHOR_Y =
			SynchedEntityData.defineId(Level7MirrorReflection.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_MIMIC_YAW =
			SynchedEntityData.defineId(Level7MirrorReflection.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_MIMIC_WALK =
			SynchedEntityData.defineId(Level7MirrorReflection.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_FLASHLIGHT_FLINCH =
			SynchedEntityData.defineId(Level7MirrorReflection.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> DATA_LOOK_AWAY_JUMPS =
			SynchedEntityData.defineId(Level7MirrorReflection.class, EntityDataSerializers.INT);

	private static final int DELAY_SLOTS = 8;
	private final double[] histX = new double[DELAY_SLOTS];
	private final double[] histZ = new double[DELAY_SLOTS];
	private final float[] histYaw = new float[DELAY_SLOTS];
	private final float[] histWalk = new float[DELAY_SLOTS];
	private int histIdx;
	private boolean histPrimed;

	private @Nullable UUID cachedOwnerUuid;
	private double offsetX;
	private double offsetZ;
	private double lungeOriginX;
	private double lungeOriginY;
	private double lungeOriginZ;
	private double lungeTargetX;
	private double lungeTargetY;
	private double lungeTargetZ;
	private boolean banishedByLight;
	private boolean shatterFxPlayed;
	private int lookAwayTicks;
	private int flashlightTicks;
	private int testHoldTicks;

	public Level7MirrorReflection(EntityType<?> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	public static void register() {
		// Triggers static TYPE registration before registries freeze.
	}

	/** Apparent scale compensates for the 48-block Mirror Sea height so the reflection stays readable from the water. */
	public static float lensScale(double distance) {
		return Level7Visuals.mirrorLensScale(distance);
	}

	/** How low Stage 2 (REACH) drops down from the Mirror Sea toward the observer without clipping into eye level. */
	public static double reachTargetY(double anchorY, double playerEyeY) {
		return Level7Visuals.mirrorReachTargetY(anchorY, playerEyeY);
	}

	public static Level7MirrorReflection spawnFor(ServerLevel level, ServerPlayer player) {
		Level7MirrorReflection entity = TYPE.create(level, EntitySpawnReason.EVENT);
		if (entity == null) {
			entity = new Level7MirrorReflection(TYPE, level);
		}
		long seed = Level7ChunkGenerator.planSeed(level.getChunkSource().randomState());
		int rx = Level7Layout.regionCoord(player.getBlockX());
		int rz = Level7Layout.regionCoord(player.getBlockZ());
		var g = Level7Layout.gravityZone(seed, rx, rz);
		double anchorY = g != null ? Level7Layout.MIRROR_Y : Math.min(Level7Layout.MIRROR_Y, player.getY() + 18.0);

		Vec3 look = player.getLookAngle();
		double hx = look.x;
		double hz = look.z;
		double len = Math.hypot(hx, hz);
		if (len < 1.0E-3) {
			hx = 0.0;
			hz = 1.0;
		} else {
			hx /= len;
			hz /= len;
		}
		double leadDist = 9.5;
		double sx = player.getX() + hx * leadDist;
		double sz = player.getZ() + hz * leadDist;
		if (g != null) {
			double centerX = rx * Level7Layout.REGION_SIZE + g.wallX() + 0.5;
			double centerZ = rz * Level7Layout.REGION_SIZE + g.wallZ() + 0.5;
			double maxR = g.mirrorSpan() * 0.42;
			double dx = sx - centerX;
			double dz = sz - centerZ;
			double d = Math.hypot(dx, dz);
			if (d > maxR && d > 1.0E-3) {
				sx = centerX + dx / d * maxR;
				sz = centerZ + dz / d * maxR;
			}
		}

		entity.offsetX = sx - player.getX();
		entity.offsetZ = sz - player.getZ();
		entity.primeHistory(player);
		entity.entityData.set(DATA_OWNER_UUID, player.getUUID().toString());
		entity.entityData.set(DATA_STAGE, STAGE_MIMIC);
		entity.entityData.set(DATA_EXPRESSION, level.getRandom().nextInt(EXPRESSION_COUNT));
		entity.entityData.set(DATA_STAGE_TICKS, 0);
		entity.entityData.set(DATA_ANCHOR_Y, (float) anchorY);
		entity.entityData.set(DATA_MIMIC_YAW, player.getYRot());
		entity.entityData.set(DATA_MIMIC_WALK, 0.0F);
		entity.entityData.set(DATA_FLASHLIGHT_FLINCH, 0.0F);
		entity.entityData.set(DATA_LOOK_AWAY_JUMPS, 0);
		entity.snapTo(sx, anchorY - 0.05, sz, player.getYRot(), 0.0F);
		level.addFreshEntity(entity);
		return entity;
	}

	private void primeHistory(ServerPlayer player) {
		for (int i = 0; i < DELAY_SLOTS; i++) {
			histX[i] = player.getX() + offsetX;
			histZ[i] = player.getZ() + offsetZ;
			histYaw[i] = player.getYRot();
			histWalk[i] = 0.0F;
		}
		histIdx = 0;
		histPrimed = true;
	}

	/** Test helper: jumps cleanly to a visual stage so headless/client gametest can capture a deterministic pose. */
	public void advanceToStageForTest(int stage, int expression) {
		this.entityData.set(DATA_STAGE, Mth.clamp(stage, STAGE_MIMIC, STAGE_SHATTER));
		this.entityData.set(DATA_EXPRESSION, Math.floorMod(expression, EXPRESSION_COUNT));
		this.entityData.set(DATA_STAGE_TICKS, 24);
		this.testHoldTicks = 40;
		if (level() instanceof ServerLevel sl) {
			ServerPlayer owner = resolveOwner(sl);
			if (owner != null) {
				if (stage >= STAGE_DESYNC) {
					this.entityData.set(DATA_MIMIC_YAW, faceYaw(owner));
				}
				if (stage == STAGE_REACH) {
					double targetY = reachTargetY(anchorY(), owner.getEyeY());
					setPos(getX(), targetY, getZ());
				}
			}
		}
	}

	private float faceYaw(ServerPlayer owner) {
		return (float) Math.toDegrees(Math.atan2(owner.getZ() - getZ(), owner.getX() - getX())) - 90.0F;
	}

	public @Nullable UUID ownerUuid() {
		if (cachedOwnerUuid != null) return cachedOwnerUuid;
		String raw = entityData.get(DATA_OWNER_UUID);
		if (raw.isEmpty()) return null;
		try {
			cachedOwnerUuid = UUID.fromString(raw);
			return cachedOwnerUuid;
		} catch (IllegalArgumentException ignored) {
			return null;
		}
	}

	public int stage() {
		return entityData.get(DATA_STAGE);
	}

	public int expression() {
		return entityData.get(DATA_EXPRESSION);
	}

	public int stageTicks() {
		return entityData.get(DATA_STAGE_TICKS);
	}

	public float anchorY() {
		return entityData.get(DATA_ANCHOR_Y);
	}

	public float mimicYaw() {
		return entityData.get(DATA_MIMIC_YAW);
	}

	public float mimicWalk() {
		return entityData.get(DATA_MIMIC_WALK);
	}

	public float flashlightFlinch() {
		return entityData.get(DATA_FLASHLIGHT_FLINCH);
	}

	public int lookAwayJumps() {
		return entityData.get(DATA_LOOK_AWAY_JUMPS);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_OWNER_UUID, "");
		builder.define(DATA_STAGE, STAGE_MIMIC);
		builder.define(DATA_EXPRESSION, 0);
		builder.define(DATA_STAGE_TICKS, 0);
		builder.define(DATA_ANCHOR_Y, (float) Level7Layout.MIRROR_Y);
		builder.define(DATA_MIMIC_YAW, 0.0F);
		builder.define(DATA_MIMIC_WALK, 0.0F);
		builder.define(DATA_FLASHLIGHT_FLINCH, 0.0F);
		builder.define(DATA_LOOK_AWAY_JUMPS, 0);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel sl)) return;

		ServerPlayer owner = resolveOwner(sl);
		if (owner == null || !owner.isAlive() || owner.isSpectator() || owner.level() != sl) {
			discard();
			return;
		}
		if (Math.hypot(owner.getX() - getX(), owner.getZ() - getZ()) > 96.0) {
			discard();
			return;
		}

		if (testHoldTicks > 0) {
			testHoldTicks--;
			return;
		}

		if (!histPrimed) primeHistory(owner);
		int readIdx = (histIdx + 1) % DELAY_SLOTS;
		double delayedX = histX[readIdx];
		double delayedZ = histZ[readIdx];
		float delayedYaw = histYaw[readIdx];
		float delayedWalk = histWalk[readIdx];

		float walkSpeed = Mth.clamp((float) owner.getDeltaMovement().horizontalDistance() * 5.0F, 0.0F, 1.0F);
		histX[histIdx] = owner.getX() + offsetX;
		histZ[histIdx] = owner.getZ() + offsetZ;
		histYaw[histIdx] = owner.getYRot();
		histWalk[histIdx] = walkSpeed;
		histIdx = readIdx;

		Vec3 toEntity = new Vec3(getX() - owner.getX(), (getY() + 0.8) - owner.getEyeY(), getZ() - owner.getZ());
		double dist = Math.max(0.1, toEntity.length());
		double lookDot = owner.getLookAngle().normalize().dot(toEntity.scale(1.0 / dist));
		boolean lookingAt = lookDot > 0.72;
		boolean lookingAway = lookDot < 0.35;
		boolean holdingLitLight = isLitFlashlight(owner.getMainHandItem()) || isLitFlashlight(owner.getOffhandItem());
		boolean flashlightHit = holdingLitLight && lookDot > 0.92;

		int curStage = stage();
		int ticks = stageTicks() + 1;
		entityData.set(DATA_STAGE_TICKS, ticks);

		// Stage-independent flashlight flinch counterplay in Stages 1-2
		if (curStage == STAGE_DESYNC || curStage == STAGE_REACH) {
			if (flashlightHit) {
				flashlightTicks++;
				entityData.set(DATA_FLASHLIGHT_FLINCH, Mth.clamp(flashlightTicks / 24.0F, 0.0F, 1.0F));
				if (flashlightTicks == 1) {
					sl.playSound(null, blockPosition(), Level7Sounds.MIRROR_EERIE, SoundSource.AMBIENT, 1.1F, 1.32F);
				}
				if (flashlightTicks >= 24) {
					enterShatter(sl, owner, true);
					return;
				}
			} else if (flashlightTicks > 0) {
				flashlightTicks = Math.max(0, flashlightTicks - 2);
				entityData.set(DATA_FLASHLIGHT_FLINCH, Mth.clamp(flashlightTicks / 24.0F, 0.0F, 1.0F));
			}

			// Look-away Weeping-Angel creep
			if (lookingAway) {
				lookAwayTicks++;
				if (lookAwayTicks == 18 && lookAwayJumps() < 2) {
					entityData.set(DATA_LOOK_AWAY_JUMPS, lookAwayJumps() + 1);
					double nextY = Math.max(owner.getEyeY() + 4.5, getY() - 4.0);
					setPos(getX(), nextY, getZ());
					sl.playSound(null, blockPosition(), Level7Sounds.MIRROR_EERIE, SoundSource.AMBIENT, 0.9F, 0.78F);
				} else if (lookAwayTicks == 38 && lookAwayJumps() < 2) {
					entityData.set(DATA_LOOK_AWAY_JUMPS, lookAwayJumps() + 1);
					double nextY = Math.max(owner.getEyeY() + 4.5, getY() - 4.0);
					setPos(getX(), nextY, getZ());
					sl.playSound(null, blockPosition(), Level7Sounds.MIRROR_EERIE, SoundSource.AMBIENT, 0.95F, 0.72F);
				} else if (lookAwayTicks >= 75) {
					owner.sendSystemMessage(Component.translatable("message.noclip_backrooms.l7_mirror.fled")
							.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
					discard();
					return;
				}
			} else {
				lookAwayTicks = 0;
			}
		}

		switch (curStage) {
			case STAGE_MIMIC -> {
				setPos(delayedX, anchorY() - 0.05, delayedZ);
				entityData.set(DATA_MIMIC_YAW, delayedYaw);
				entityData.set(DATA_MIMIC_WALK, delayedWalk);
				if ((ticks % 6) == 0) {
					sl.sendParticles(owner, ParticleTypes.END_ROD, true, false,
							getX(), anchorY() - 0.15, getZ(), 2, 0.45, 0.05, 0.45, 0.01);
					sl.sendParticles(owner, ParticleTypes.DRIPPING_WATER, true, false,
							getX(), anchorY() - 0.1, getZ(), 2, 0.35, 0.02, 0.35, 0.0);
				}
				if (ticks >= 60 || (lookingAt && ticks >= 45)) {
					enterDesync(sl, owner);
				}
			}
			case STAGE_DESYNC -> {
				float faceYaw = (float) Math.toDegrees(Math.atan2(owner.getZ() - getZ(), owner.getX() - getX())) - 90.0F;
				float nextYaw = Mth.rotLerp(0.12F, mimicYaw(), faceYaw);
				entityData.set(DATA_MIMIC_YAW, nextYaw);
				entityData.set(DATA_MIMIC_WALK, 0.0F);
				if ((ticks % 8) == 0) {
					sl.sendParticles(owner, ParticleTypes.END_ROD, true, false,
							getX(), anchorY() - 0.15, getZ(), 2, 0.4, 0.05, 0.4, 0.01);
				}
				if (ticks >= 85 || (lookingAt && ticks >= 50)) {
					enterReach(sl, owner);
				}
			}
			case STAGE_REACH -> {
				float faceYaw = (float) Math.toDegrees(Math.atan2(owner.getZ() - getZ(), owner.getX() - getX())) - 90.0F;
				entityData.set(DATA_MIMIC_YAW, Mth.rotLerp(0.18F, mimicYaw(), faceYaw));
				double targetY = reachTargetY(anchorY(), owner.getEyeY());
				double newY = Mth.lerp(0.08, getY(), targetY);
				setPos(getX(), newY, getZ());

				if ((ticks % 4) == 0) {
					// Surface-tension water tether droplets stretching down from the mirror sea
					for (int k = 0; k < 3; k++) {
						double frac = (k + 0.5) / 3.0;
						double py = Mth.lerp(frac, getY() + 0.2, anchorY() - 0.1);
						sl.sendParticles(owner, ParticleTypes.FALLING_WATER, true, false,
								getX(), py, getZ(), 1, 0.15, 0.2, 0.15, 0.0);
					}
					sl.sendParticles(owner, ParticleTypes.END_ROD, true, false,
							getX(), getY() - 0.4, getZ(), 1, 0.2, 0.2, 0.2, 0.01);
				}
				if (ticks >= 95 || dist <= 6.5) {
					enterShatter(sl, owner, false);
				}
			}
			case STAGE_SHATTER -> {
				if (ticks == 1 && !shatterFxPlayed) {
					shatterFxPlayed = true;
					float pitch = banishedByLight ? 1.25F : 0.92F;
					sl.playSound(null, blockPosition(), Level7Sounds.MIRROR_SHATTER, SoundSource.AMBIENT, 1.4F, pitch);
					sl.sendParticles(owner, ParticleTypes.SPLASH, true, false, getX(), getY(), getZ(), 36, 1.4, 1.4, 1.4, 0.25);
					sl.sendParticles(owner, ParticleTypes.END_ROD, true, false, getX(), getY(), getZ(), 20, 1.2, 1.2, 1.2, 0.12);
					sl.sendParticles(owner, ParticleTypes.ELECTRIC_SPARK, true, false, getX(), getY(), getZ(), 18, 1.0, 1.0, 1.0, 0.15);
					if (banishedByLight) {
						if (!owner.isCreative()) PlayerRpg.drainSanity(owner, 1.0F);
						owner.sendSystemMessage(Component.translatable("message.noclip_backrooms.l7_mirror.banished")
								.withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
					} else {
						if (!owner.isCreative()) {
							owner.push(0.0, 0.30, 0.0);
							owner.hurtMarked = true;
							owner.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 45, 0, true, false, true));
							owner.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 60, 0, true, false, true));
							PlayerRpg.drainSanity(owner, 2.5F);
						}
						owner.sendSystemMessage(Component.translatable("message.noclip_backrooms.l7_mirror.shatter")
								.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
					}
				}
				if (!banishedByLight && ticks <= 7) {
					double p = ticks / 7.0;
					setPos(Mth.lerp(p, lungeOriginX, lungeTargetX),
							Mth.lerp(p, lungeOriginY, lungeTargetY),
							Mth.lerp(p, lungeOriginZ, lungeTargetZ));
				}
				if (ticks >= 14) {
					discard();
				}
			}
			default -> discard();
		}
	}

	private void enterDesync(ServerLevel sl, ServerPlayer owner) {
		entityData.set(DATA_STAGE, STAGE_DESYNC);
		entityData.set(DATA_STAGE_TICKS, 0);
		lookAwayTicks = 0;
		sl.playSound(null, blockPosition(), Level7Sounds.MIRROR_EERIE, SoundSource.AMBIENT, 1.35F, 0.96F);
		if (!owner.isCreative()) PlayerRpg.drainSanity(owner, 1.5F);
		owner.sendSystemMessage(Component.translatable("message.noclip_backrooms.l7_mirror.desync." + expression())
				.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
	}

	private void enterReach(ServerLevel sl, ServerPlayer owner) {
		entityData.set(DATA_STAGE, STAGE_REACH);
		entityData.set(DATA_STAGE_TICKS, 0);
		lookAwayTicks = 0;
		sl.playSound(null, blockPosition(), Level7Sounds.MIRROR_EERIE, SoundSource.AMBIENT, 1.45F, 0.82F);
		if (!owner.isCreative()) PlayerRpg.drainSanity(owner, 2.0F);
		int variant = sl.getRandom().nextInt(3);
		owner.sendSystemMessage(Component.translatable("message.noclip_backrooms.l7_mirror.reach." + variant)
				.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
	}

	private void enterShatter(ServerLevel sl, ServerPlayer owner, boolean banished) {
		this.banishedByLight = banished;
		this.shatterFxPlayed = false;
		this.lungeOriginX = getX();
		this.lungeOriginY = getY();
		this.lungeOriginZ = getZ();
		Vec3 toward = new Vec3(owner.getX() - getX(), owner.getEyeY() + 2.0 - getY(), owner.getZ() - getZ());
		double len = Math.max(1.0, toward.length());
		double lunge = Math.min(4.0, len * 0.45);
		this.lungeTargetX = getX() + toward.x / len * lunge;
		this.lungeTargetY = getY() + toward.y / len * lunge;
		this.lungeTargetZ = getZ() + toward.z / len * lunge;
		entityData.set(DATA_STAGE, STAGE_SHATTER);
		entityData.set(DATA_STAGE_TICKS, 0);
	}

	private @Nullable ServerPlayer resolveOwner(ServerLevel sl) {
		UUID id = ownerUuid();
		if (id == null) return null;
		return sl.getPlayerByUUID(id) instanceof ServerPlayer sp ? sp : null;
	}

	private static boolean isLitFlashlight(ItemStack stack) {
		if (stack.isEmpty()) return false;
		if (!BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().contains("flashlight")) return false;
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data != null && data.copyTag().getBooleanOr("lit", false);
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean isAttackable() {
		return false;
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
