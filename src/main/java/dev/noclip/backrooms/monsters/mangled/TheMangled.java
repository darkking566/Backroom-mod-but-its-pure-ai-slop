package dev.noclip.backrooms.monsters.mangled;

import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.monsters.Monsters;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Mangled (殘缺者, Entity 63 / Entity 163):
 * A towering, gnarled black tree-like limb horror shrouded in abnormal black fog.
 * Conventional weapons bounce harmlessly off its iron-hard bark; fire or explosives disrupt
 * its telegraphed tendril snatch (Decision 2A), forcing a recoil cooldown.
 */
public class TheMangled extends Monster {
	public static final int STATE_IDLE = 0;
	public static final int STATE_TELEGRAPH = 1;
	public static final int STATE_SNATCH = 2;
	public static final int STATE_STOMP = 3;

	public static final int SNATCH_TELEGRAPH_TICKS = 35;
	public static final double SNATCH_RADIUS = 4.5;
	public static final float SNATCH_DAMAGE = 8.0F;
	public static final float STOMP_DAMAGE = 6.0F;

	private static final byte EVENT_TELEGRAPH = 4;
	private static final byte EVENT_SNATCH = 5;
	private static final byte EVENT_STOMP = 6;

	private static final EntityDataAccessor<Integer> DATA_STATE =
			SynchedEntityData.defineId(TheMangled.class, EntityDataSerializers.INT);

	public final AnimationState telegraphAnimation = new AnimationState();
	public final AnimationState snatchAnimation = new AnimationState();
	public final AnimationState stompAnimation = new AnimationState();

	private boolean fogBound;
	private @Nullable Vec3 fogTarget;
	private @Nullable Vec3 snatchLockPos;
	private int snatchTicks;
	private int snatchCooldown;
	private int stompCooldown;
	private int stateResetTicks;

	public TheMangled(EntityType<? extends TheMangled> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 220.0)
				.add(Attributes.ATTACK_DAMAGE, SNATCH_DAMAGE)
				.add(Attributes.MOVEMENT_SPEED, 0.21)
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_IDLE);
	}

	public int state() {
		return entityData.get(DATA_STATE);
	}

	private void setState(int state) {
		entityData.set(DATA_STATE, state);
	}

	public boolean isFogBound() {
		return fogBound;
	}

	public void setFogBound(boolean fogBound) {
		this.fogBound = fogBound;
	}

	public void setFogTarget(@Nullable Vec3 target) {
		this.fogTarget = target;
	}

	/** Pure check: whether the player's horizontal XZ position remains inside the telegraphed snatch zone. */
	public static boolean isCaughtInSnatch(Vec3 lockPos, Vec3 playerPos) {
		double dx = playerPos.x - lockPos.x;
		double dz = playerPos.z - lockPos.z;
		return Math.hypot(dx, dz) <= SNATCH_RADIUS;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.75) {
			@Override
			public boolean canUse() {
				return !fogBound && state() == STATE_IDLE && super.canUse();
			}
		});
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 28.0F));
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return !fogBound && distanceToClosestPlayer > 96.0 * 96.0;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION)) {
			// Fire/explosives disrupt active snatch telegraph and force cooldown
			if (state() == STATE_TELEGRAPH) {
				snatchTicks = 0;
				snatchLockPos = null;
				snatchCooldown = 100;
				setState(STATE_IDLE);
				playSound(Monsters.THE_MANGLED_GROAN, 1.3F, 0.75F);
				level.sendParticles(ParticleTypes.FLAME, getX(), getY() + 2.5, getZ(), 18, 0.8, 1.2, 0.8, 0.04);
			}
			return false;
		}
		// Iron-hard charred bark deflects conventional weapons
		if (tickCount % 6 == 0) {
			playSound(SoundEvents.WOOD_HIT, 1.0F, 0.45F);
			level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 2.2, getZ(), 8, 0.7, 1.2, 0.7, 0.02);
		}
		return false;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (snatchCooldown > 0) snatchCooldown--;
		if (stompCooldown > 0) stompCooldown--;
		if (stateResetTicks > 0 && --stateResetTicks == 0 && (state() == STATE_SNATCH || state() == STATE_STOMP)) {
			setState(STATE_IDLE);
		}

		// Fog-bound titan emits dense black mist & stalks along the moving fog front
		if (fogBound) {
			if (tickCount % 3 == 0) {
				level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 2.4, getZ(), 8, 1.4, 1.8, 1.4, 0.02);
				level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.8, getZ(), 4, 1.8, 0.5, 1.8, 0.01);
			}
			if (fogTarget != null) {
				Vec3 diff = fogTarget.subtract(position());
				double hDist = diff.horizontalDistance();
				if (hDist > 1.2) {
					Vec3 step = new Vec3(diff.x, 0, diff.z).normalize().scale(0.32);
					setDeltaMovement(step.x, getDeltaMovement().y, step.z);
				}
			}
		}

		ServerPlayer target = findNearestPrey(level, 18.0);
		if (state() == STATE_TELEGRAPH) {
			handleTelegraph(level);
			return;
		}

		if (target == null) return;
		getLookControl().setLookAt(target, 20.0F, 20.0F);
		double dist = distanceTo(target);

		if (snatchCooldown == 0 && dist <= 14.0 && (state() == STATE_IDLE)) {
			snatchLockPos = target.position();
			snatchTicks = 0;
			setState(STATE_TELEGRAPH);
			level.broadcastEntityEvent(this, EVENT_TELEGRAPH);
			playSound(Monsters.THE_MANGLED_GROAN, 1.4F, 0.65F);
			target.sendOverlayMessage(Component.translatable("message.noclip_backrooms.mangled.tendril_warn").withStyle(ChatFormatting.RED));
			return;
		}

		if (stompCooldown == 0 && dist <= 4.0 && state() == STATE_IDLE) {
			stompCooldown = 65;
			stateResetTicks = 20;
			setState(STATE_STOMP);
			level.broadcastEntityEvent(this, EVENT_STOMP);
			playSound(Monsters.THE_MANGLED_STOMP, 1.3F, 0.6F);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.3, getZ(), 20, 1.5, 0.2, 1.5, 0.05);
			for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(4.0), p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
				if (sp.hurtServer(level, level.damageSources().mobAttack(this), STOMP_DAMAGE)) {
					Vec3 push = sp.position().subtract(position()).multiply(1, 0, 1);
					if (push.lengthSqr() > 1e-4) {
						sp.push(push.normalize().x * 0.65, 0.32, push.normalize().z * 0.65);
					}
					sp.hurtMarked = true;
				}
			}
		}
	}

	private void handleTelegraph(ServerLevel level) {
		Vec3 lock = snatchLockPos;
		if (lock == null) {
			setState(STATE_IDLE);
			return;
		}
		snatchTicks++;
		if (snatchTicks % 4 == 0) {
			// Clear circular warning ring on the ground so the player has time to dodge
			for (int i = 0; i < 12; i++) {
				double ang = (Math.PI * 2.0 * i) / 12.0;
				double rx = lock.x + Math.cos(ang) * SNATCH_RADIUS;
				double rz = lock.z + Math.sin(ang) * SNATCH_RADIUS;
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, rx, lock.y + 0.25, rz, 1, 0.04, 0.06, 0.04, 0.0);
			}
			level.sendParticles(ParticleTypes.LARGE_SMOKE, lock.x, lock.y + 0.5, lock.z, 4, 1.0, 0.3, 1.0, 0.01);
		}
		if (snatchTicks < SNATCH_TELEGRAPH_TICKS) return;

		// Execute snatch!
		snatchTicks = 0;
		snatchLockPos = null;
		snatchCooldown = 90;
		stateResetTicks = 18;
		setState(STATE_SNATCH);
		level.broadcastEntityEvent(this, EVENT_SNATCH);
		playSound(Monsters.THE_MANGLED_SNATCH, 1.4F, 0.7F);
		level.sendParticles(ParticleTypes.ASH, lock.x, lock.y + 1.2, lock.z, 24, 1.2, 1.2, 1.2, 0.03);

		for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(22.0), p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
			if (isCaughtInSnatch(lock, sp.position()) && hasLineOfSight(sp)) {
				if (sp.hurtServer(level, level.damageSources().mobAttack(this), SNATCH_DAMAGE)) {
					sp.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 18, 1));
					sp.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 35, 0));
					sp.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1));
					PlayerRpg.drainSanity(sp, 8.0F);
				}
			}
		}
	}

	private @Nullable ServerPlayer findNearestPrey(ServerLevel level, double radius) {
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
		if (id == EVENT_TELEGRAPH) {
			telegraphAnimation.start(tickCount);
		} else if (id == EVENT_SNATCH) {
			snatchAnimation.start(tickCount);
		} else if (id == EVENT_STOMP) {
			stompAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.THE_MANGLED_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.THE_MANGLED_GROAN;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.THE_MANGLED_STOMP;
	}
}
