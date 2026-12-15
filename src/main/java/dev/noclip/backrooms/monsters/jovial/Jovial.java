package dev.noclip.backrooms.monsters.jovial;

import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.monsters.Monsters;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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
 * Jovial (歡愉者, Phenomenon 35-A / Entity 67-A):
 * Euphoric Sanguine Festivus victims patrolling the outer perimeter around Demon's Dawn in Level 9.
 * Skip relentlessly with eerie giggles, confetti sparks, and manic disorienting blows.
 */
public class Jovial extends Monster {
	public static final double DAWN_PERIMETER_MIN = 22.0;
	public static final double DAWN_PERIMETER_MAX = 52.0;

	private static final byte EVENT_RUSH = 4;
	private static final byte EVENT_STUN = 5;

	private static final EntityDataAccessor<Boolean> DATA_ENRAGED =
			SynchedEntityData.defineId(Jovial.class, EntityDataSerializers.BOOLEAN);

	public final AnimationState rushAnimation = new AnimationState();
	public final AnimationState stunAnimation = new AnimationState();

	private int quipCooldown;

	public Jovial(EntityType<? extends Jovial> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 32.0)
				.add(Attributes.ATTACK_DAMAGE, 5.5)
				.add(Attributes.MOVEMENT_SPEED, 0.28)
				.add(Attributes.FOLLOW_RANGE, 24.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ENRAGED, false);
	}

	public boolean isEnraged() {
		return entityData.get(DATA_ENRAGED);
	}

	/** Pure Demon's Dawn outer patrol ring rule (22..52 blocks from hub center). */
	public static boolean isDawnPerimeter(double distFromDawn) {
		return distFromDawn >= DAWN_PERIMETER_MIN && distFromDawn <= DAWN_PERIMETER_MAX;
	}

	/** Pure movement mania multiplier while pursuing prey. */
	public static float maniaSpeedScale(boolean enraged) {
		return enraged ? 1.32F : 1.0F;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25, false));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.95));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 18.0F));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		boolean hit = super.doHurtTarget(level, target);
		if (hit) {
			level.broadcastEntityEvent(this, EVENT_RUSH);
			playSound(Monsters.JOVIAL_STRIKE, 1.0F, 1.15F);
			if (target instanceof LivingEntity living) {
				living.addEffect(new MobEffectInstance(MobEffects.SPEED, 40, 0));
				living.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0));
				if (living instanceof ServerPlayer sp) {
					PlayerRpg.drainSanity(sp, 6.0F);
				}
			}
		}
		return hit;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && random.nextFloat() < 0.35F) {
			level.broadcastEntityEvent(this, EVENT_STUN);
		}
		return hurt;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (quipCooldown > 0) quipCooldown--;

		boolean chasing = getTarget() != null && getTarget().isAlive();
		entityData.set(DATA_ENRAGED, chasing);

		if (tickCount % 12 == 0) {
			level.sendParticles(chasing ? ParticleTypes.END_ROD : ParticleTypes.NOTE,
					getX(), getY() + 1.6, getZ(), 2, 0.35, 0.3, 0.35, 0.02);
		}

		if (chasing && getTarget() instanceof ServerPlayer sp && quipCooldown == 0 && distanceTo(sp) <= 22.0) {
			quipCooldown = 120;
			playSound(Monsters.JOVIAL_GIGGLE, 0.9F, 1.1F);
			String key = "message.noclip_backrooms.jovial.quip_" + random.nextInt(3);
			sp.sendOverlayMessage(Component.translatable(key).withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC));
		}
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_RUSH) {
			rushAnimation.start(tickCount);
		} else if (id == EVENT_STUN) {
			stunAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.JOVIAL_SKIP;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.JOVIAL_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.JOVIAL_HURT;
	}
}
