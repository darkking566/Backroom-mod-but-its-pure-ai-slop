package dev.noclip.backrooms.monsters.neighborhoodwatch;

import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.Retreat;
import dev.noclip.backrooms.monsters.Tuning;
import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Neighborhood Watch - Strider (鄰里守望・挺進者, Entity 96 / 196):
 * Fast, hyper-alert 6-limbed giant eyeball hunter that tracks electronic signals, drags hiding players
 * out through doorways/windows with long choroid tendrils, and suffers temporary paralysis when burst-damaged.
 */
public class WatchStrider extends Monster {
	public static final float STUN_DAMAGE_THRESHOLD = 14.0F;
	public static final int STUN_DURATION_TICKS = 50;

	private static final EntityDataAccessor<Boolean> DATA_STUNNED =
			SynchedEntityData.defineId(WatchStrider.class, EntityDataSerializers.BOOLEAN);
	private static final byte EVENT_GRAB = 4, EVENT_SLAM = 5;

	public final AnimationState grabAnimation = new AnimationState();
	public final AnimationState slamAnimation = new AnimationState();

	private int stunTicks;
	private float damageWindow;
	private int damageWindowReset;
	private int grabCooldown;
	private int slamCooldown;

	public WatchStrider(EntityType<? extends WatchStrider> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, Tuning.hp(46))
				.add(Attributes.ATTACK_DAMAGE, 7.5)
				.add(Attributes.MOVEMENT_SPEED, 0.34)
				.add(Attributes.FOLLOW_RANGE, 44.0)
				.add(Attributes.ARMOR, 4.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STUNNED, false);
	}

	public boolean isStunned() {
		return entityData.get(DATA_STUNNED);
	}

	/** Pure stun-threshold helper for unit tests. */
	public static boolean shouldTriggerStun(float accumulatedDamage) {
		return accumulatedDamage >= STUN_DAMAGE_THRESHOLD;
	}

	@Override
	protected void registerGoals() {
		Retreat.add(this, goalSelector, targetSelector);
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new StriderHuntGoal(this));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.72));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16.0F));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true, (entity, lvl) -> {
			if (!(entity instanceof Player p)) return false;
			return NeighborhoodWatch.hasActiveElectronics(p) || distanceTo(p) <= 28.0;
		}));
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (grabCooldown > 0) grabCooldown--;
		if (slamCooldown > 0) slamCooldown--;
		if (damageWindowReset > 0) {
			damageWindowReset--;
			if (damageWindowReset == 0) damageWindow = 0.0F;
		}
		if (stunTicks > 0) {
			stunTicks--;
			entityData.set(DATA_STUNNED, true);
			getNavigation().stop();
			return;
		}
		entityData.set(DATA_STUNNED, false);
		if (tickCount % 16 == 0) {
			NeighborhoodWatch.emitPresence(level, this, 28.0, 24.0);
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && stunTicks <= 0) {
			damageWindow += amount;
			damageWindowReset = 80;
			if (shouldTriggerStun(damageWindow)) {
				stunTicks = STUN_DURATION_TICKS;
				damageWindow = 0.0F;
				entityData.set(DATA_STUNNED, true);
				playSound(Monsters.WATCH_STRIDER_STUN, 1.1F, 0.8F);
			}
		}
		return hurt;
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_GRAB) {
			grabAnimation.start(tickCount);
		} else if (id == EVENT_SLAM) {
			slamAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.WATCH_STRIDER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.WATCH_STRIDER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.WATCH_STRIDER_DEATH;
	}

	private static final class StriderHuntGoal extends Goal {
		private final WatchStrider strider;

		StriderHuntGoal(WatchStrider strider) {
			this.strider = strider;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			LivingEntity target = strider.getTarget();
			return !strider.isStunned() && target != null && target.isAlive();
		}

		@Override
		public void stop() {
			strider.getNavigation().stop();
		}

		@Override
		public void tick() {
			LivingEntity target = strider.getTarget();
			if (target == null || !(strider.level() instanceof ServerLevel level)) return;
			strider.getLookControl().setLookAt(target, 45, 45);
			double distSqr = strider.distanceToSqr(target);

			// Long-limbed grab: pulls prey out from doorways/windows at 2.8..5.8 blocks
			if (distSqr >= 7.8 && distSqr <= 33.6 && strider.grabCooldown <= 0) {
				strider.grabCooldown = 75;
				level.broadcastEntityEvent(strider, EVENT_GRAB);
				strider.playSound(Monsters.WATCH_STRIDER_GRAB, 1.1F, 0.9F);
				Vec3 pull = strider.position().subtract(target.position()).normalize();
				target.push(pull.x * 0.95, 0.28, pull.z * 0.95);
				target.hurtMarked = true;
				level.sendParticles(ParticleTypes.CRIMSON_SPORE, target.getX(), target.getY() + 1.0, target.getZ(), 10, 0.3, 0.4, 0.3, 0.02);
				return;
			}

			if (distSqr <= 7.5 && strider.slamCooldown <= 0) {
				strider.slamCooldown = 22;
				strider.getNavigation().stop();
				level.broadcastEntityEvent(strider, EVENT_SLAM);
				if (strider.doHurtTarget(level, target)) {
					target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 0));
				}
			} else {
				strider.getNavigation().moveTo(target, 1.24);
			}
		}
	}
}
