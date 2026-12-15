package dev.noclip.backrooms.monsters.jackolantern;

import dev.noclip.backrooms.monsters.Monsters;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Jack-O-Lantern (傑克燈籠):
 * A gaunt cloaked Halloween anomaly with an ember-lit carved pumpkin head.
 * Telegraphs a 24-tick fiery ember burst at close-mid range (4..10 blocks) and suffers heavy damage
 * when soaked in puddles or rain.
 */
public class JackOLantern extends Monster {
	public static final int STATE_IDLE = 0;
	public static final int STATE_CHARGE = 1;
	public static final int STATE_BURST = 2;

	public static final int CHARGE_TICKS = 24;
	public static final double BURST_RADIUS = 4.2;

	private static final byte EVENT_BURST = 4;
	private static final byte EVENT_SWIPE = 5;

	private static final EntityDataAccessor<Integer> DATA_STATE =
			SynchedEntityData.defineId(JackOLantern.class, EntityDataSerializers.INT);

	public final AnimationState burstAnimation = new AnimationState();
	public final AnimationState swipeAnimation = new AnimationState();

	private int chargeTicks;
	private int burstCooldown;

	public JackOLantern(EntityType<? extends JackOLantern> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 34.0)
				.add(Attributes.ATTACK_DAMAGE, 5.5)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.FOLLOW_RANGE, 24.0);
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

	/** Pure moisture vulnerability rule: water/rain magnifies incoming damage by 1.6x. */
	public static float waterDamageMultiplier(boolean wet) {
		return wet ? 1.6F : 1.0F;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, false) {
			@Override
			public boolean canUse() {
				return state() != STATE_CHARGE && super.canUse();
			}
		});
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.85));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 18.0F));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		if (source.is(DamageTypeTags.IS_FIRE)) return false;
		return super.hurtServer(level, source, amount * waterDamageMultiplier(isInWaterOrRain()));
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		boolean hit = super.doHurtTarget(level, target);
		if (hit) {
			level.broadcastEntityEvent(this, EVENT_SWIPE);
			target.igniteForSeconds(2.0F);
		}
		return hit;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (burstCooldown > 0) burstCooldown--;

		if (isInWater() && tickCount % 20 == 0) {
			hurtServer(level, level.damageSources().drown(), 1.0F);
			level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1.5, getZ(), 6, 0.25, 0.4, 0.25, 0.02);
		}

		if (state() == STATE_CHARGE) {
			chargeTicks++;
			getNavigation().stop();
			if (chargeTicks % 3 == 0) {
				for (int i = 0; i < 8; i++) {
					double ang = (Math.PI * 2.0 * i) / 8.0 + chargeTicks * 0.2;
					level.sendParticles(ParticleTypes.FLAME, getX() + Math.cos(ang) * 1.4, getY() + 1.4,
							getZ() + Math.sin(ang) * 1.4, 1, 0.05, 0.05, 0.05, 0.0);
				}
			}
			if (chargeTicks >= CHARGE_TICKS) {
				chargeTicks = 0;
				burstCooldown = 110;
				setState(STATE_IDLE);
				level.broadcastEntityEvent(this, EVENT_BURST);
				playSound(Monsters.JACK_O_LANTERN_BURST, 1.15F, 0.9F);
				level.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.3, getZ(), 28, 1.5, 0.6, 1.5, 0.08);
				for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(BURST_RADIUS),
						p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
					if (distanceTo(sp) <= BURST_RADIUS && sp.hurtServer(level, level.damageSources().mobAttack(this), 5.5F)) {
						sp.igniteForSeconds(3.0F);
					}
				}
			}
			return;
		}

		if (getTarget() instanceof Player p && p.isAlive() && !p.isCreative() && !p.isSpectator()) {
			double d = distanceTo(p);
			if (burstCooldown == 0 && d >= 3.2 && d <= 8.5 && hasLineOfSight(p)) {
				chargeTicks = 0;
				setState(STATE_CHARGE);
				playSound(Monsters.JACK_O_LANTERN_CHARGE, 1.0F, 0.85F);
			}
		} else {
			setState(STATE_IDLE);
		}
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_BURST) {
			burstAnimation.start(tickCount);
		} else if (id == EVENT_SWIPE) {
			swipeAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.JACK_O_LANTERN_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.JACK_O_LANTERN_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.JACK_O_LANTERN_HURT;
	}
}
