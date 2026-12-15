package dev.noclip.backrooms.monsters.predatorydoor;

import dev.noclip.backrooms.monsters.Monsters;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Predatory Door (捕食性門):
 * A weathered suburban doorway ambush predator resembling decaying Level 9 doors.
 * Disguised dormant until approached closely or interacted with, emitting subtle wood-creak tells (3..7.5 blocks)
 * before swinging ajar (12-tick telegraph) and lunging with jaws/tendrils.
 */
public class PredatoryDoor extends Monster {
	public static final int STATE_DORMANT = 0;
	public static final int STATE_CREAK_TELL = 1;
	public static final int STATE_AMBUSH = 2;

	public static final double CREAK_RANGE = 7.5;
	public static final double AMBUSH_RANGE = 2.6;
	public static final int AMBUSH_TELEGRAPH_TICKS = 12;

	private static final byte EVENT_AMBUSH = 4;
	private static final byte EVENT_BITE = 5;

	private static final EntityDataAccessor<Integer> DATA_STATE =
			SynchedEntityData.defineId(PredatoryDoor.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_REVEALED =
			SynchedEntityData.defineId(PredatoryDoor.class, EntityDataSerializers.BOOLEAN);

	public final AnimationState ambushAnimation = new AnimationState();
	public final AnimationState biteAnimation = new AnimationState();

	private float lockedYaw;
	private boolean hasLockedYaw;
	private int ambushTicks;
	private int biteCooldown;
	private int staggerTicks;
	private int creakTellCooldown;
	private int revealTicks;

	public PredatoryDoor(EntityType<? extends PredatoryDoor> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 36.0)
				.add(Attributes.ATTACK_DAMAGE, 7.0)
				.add(Attributes.MOVEMENT_SPEED, 0.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_DORMANT);
		builder.define(DATA_REVEALED, false);
	}

	public int state() {
		return entityData.get(DATA_STATE);
	}

	public boolean isDisguised() {
		return !entityData.get(DATA_REVEALED);
	}

	private void setState(int state) {
		entityData.set(DATA_STATE, state);
	}

	/** Pure cardinal yaw snapper so every door trap sits square on the block grid (0 / 90 / 180 / 270). */
	public static float snapCardinalYaw(float rawYaw) {
		return Direction.fromYRot(rawYaw).toYRot();
	}

	public void setLockedYaw(float yaw) {
		float snapped = snapCardinalYaw(yaw);
		this.lockedYaw = snapped;
		this.hasLockedYaw = true;
		setPos(Math.floor(getX()) + 0.5, getY(), Math.floor(getZ()) + 0.5);
		setYRot(snapped);
		yBodyRot = snapped;
		setYHeadRot(snapped);
	}

	/** Pure creak tell distance check (2.6 < d <= 7.5). */
	public static boolean isCreakTellRange(double distance) {
		return distance > AMBUSH_RANGE && distance <= CREAK_RANGE;
	}

	/** Pure trigger check: in front/threshold of the door frame within 2.6 blocks horizontally. */
	public static boolean isInAmbushZone(Vec3 doorPos, Vec3 facingHoriz, Vec3 playerPos) {
		Vec3 diff = playerPos.subtract(doorPos);
		double hDist = Math.hypot(diff.x, diff.z);
		if (hDist > AMBUSH_RANGE || Math.abs(diff.y) > 2.2) return false;
		if (hDist < 1.1) return true;
		Vec3 fwd = new Vec3(facingHoriz.x, 0, facingHoriz.z);
		if (fwd.lengthSqr() < 1e-6) return true;
		Vec3 toPlayer = new Vec3(diff.x, 0, diff.z).normalize();
		return fwd.normalize().dot(toPlayer) > 0.35;
	}

	/** Exposed by FieldKit.BioScanner: glows visibly and reveals its true door-predator form. */
	public void revealByScanner() {
		addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0));
		addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0));
		entityData.set(DATA_REVEALED, true);
		revealTicks = Math.max(revealTicks, 200);
		playSound(Monsters.PREDATORY_DOOR_CREAK, 1.1F, 0.7F);
		if (state() == STATE_DORMANT) {
			setState(STATE_CREAK_TELL);
		}
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (!level().isClientSide() && !player.isSpectator() && state() != STATE_AMBUSH && biteCooldown == 0) {
			beginAmbush((ServerLevel) level());
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean isSurprise = isDisguised() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
		float dmg = isSurprise ? amount * 1.5F : amount;
		boolean hurt = super.hurtServer(level, source, dmg);
		if (hurt) {
			entityData.set(DATA_REVEALED, true);
			revealTicks = 160;
			if (isSurprise) {
				staggerTicks = 20;
				setState(STATE_CREAK_TELL);
			}
		}
		return hurt;
	}

	private void beginAmbush(ServerLevel level) {
		ambushTicks = 0;
		entityData.set(DATA_REVEALED, true);
		revealTicks = 160;
		setState(STATE_AMBUSH);
		level.broadcastEntityEvent(this, EVENT_AMBUSH);
		playSound(Monsters.PREDATORY_DOOR_CREAK, 1.15F, 0.65F);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (!hasLockedYaw) setLockedYaw(getYRot());
		setYRot(lockedYaw);
		yBodyRot = lockedYaw;
		setYHeadRot(lockedYaw);
		setDeltaMovement(0.0, getDeltaMovement().y, 0.0);

		if (biteCooldown > 0) biteCooldown--;
		if (staggerTicks > 0) staggerTicks--;
		if (creakTellCooldown > 0) creakTellCooldown--;
		if (revealTicks > 0 && state() != STATE_AMBUSH) {
			revealTicks--;
			if (revealTicks == 0) {
				entityData.set(DATA_REVEALED, false);
			}
		}

		if (state() == STATE_AMBUSH) {
			ambushTicks++;
			if (ambushTicks < AMBUSH_TELEGRAPH_TICKS) return;

			// Snap jaws & tentacles!
			ambushTicks = 0;
			biteCooldown = 35;
			setState(STATE_CREAK_TELL);
			level.broadcastEntityEvent(this, EVENT_BITE);
			playSound(Monsters.PREDATORY_DOOR_SNAP, 1.25F, 0.8F);
			Vec3 facing = Vec3.directionFromRotation(0.0F, lockedYaw);
			level.sendParticles(ParticleTypes.SMOKE, getX() + facing.x * 0.7, getY() + 1.0, getZ() + facing.z * 0.7, 14, 0.35, 0.5, 0.35, 0.02);

			for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(3.2),
					p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
				if (isInAmbushZone(position(), facing, sp.position()) && sp.hurtServer(level, level.damageSources().mobAttack(this), 7.0F)) {
					sp.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 2));
					Vec3 pull = position().subtract(sp.position()).multiply(1, 0, 1);
					if (pull.lengthSqr() > 1e-4) {
						Vec3 v = pull.normalize().scale(0.42);
						sp.push(v.x, 0.12, v.z);
						sp.hurtMarked = true;
					}
				}
			}
			return;
		}

		ServerPlayer near = findNearestSurvival(level, CREAK_RANGE + 2.0);
		if (near == null) {
			setState(STATE_DORMANT);
			return;
		}

		double dist = Math.hypot(near.getX() - getX(), near.getZ() - getZ());
		Vec3 facing = Vec3.directionFromRotation(0.0F, lockedYaw);
		if (staggerTicks == 0 && biteCooldown == 0 && isInAmbushZone(position(), facing, near.position())) {
			beginAmbush(level);
			return;
		}

		if (isCreakTellRange(dist)) {
			setState(STATE_CREAK_TELL);
			if (creakTellCooldown == 0) {
				creakTellCooldown = 70;
				playSound(Monsters.PREDATORY_DOOR_CREAK, 0.65F, 0.75F);
			}
		} else {
			setState(STATE_DORMANT);
		}
	}

	private @Nullable ServerPlayer findNearestSurvival(ServerLevel level, double radius) {
		ServerPlayer best = null;
		double bestDist = radius * radius;
		for (ServerPlayer sp : level.players()) {
			if (!sp.isAlive() || sp.isCreative() || sp.isSpectator()) continue;
			double d = distanceToSqr(sp);
			if (d < bestDist) {
				bestDist = d;
				best = sp;
			}
		}
		return best;
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_AMBUSH) {
			ambushAnimation.start(tickCount);
		} else if (id == EVENT_BITE) {
			biteAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.PREDATORY_DOOR_CREAK;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.PREDATORY_DOOR_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.PREDATORY_DOOR_HURT;
	}
}
