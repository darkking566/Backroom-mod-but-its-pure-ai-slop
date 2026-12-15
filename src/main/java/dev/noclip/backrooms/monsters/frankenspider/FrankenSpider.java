package dev.noclip.backrooms.monsters.frankenspider;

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
import net.minecraft.tags.DamageTypeTags;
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
 * Franken-Spider (弗蘭肯蜘蛛, Entity 39 / Arachnids of Level 8 variant):
 * Possesses a glowing dorsal thoracic gland granting relentless cellular regeneration unless
 * cauterized with fire (DamageTypeTags.IS_FIRE or burning), which disables healing for 8 seconds.
 */
public class FrankenSpider extends Monster {
	public static final int CAUTERIZE_TICKS = 160;
	public static final float REGEN_AMOUNT = 1.5F;

	private static final byte EVENT_LUNGE = 4;
	private static final byte EVENT_CAUTERIZE = 5;

	private static final EntityDataAccessor<Boolean> DATA_CAUTERIZED =
			SynchedEntityData.defineId(FrankenSpider.class, EntityDataSerializers.BOOLEAN);

	public final AnimationState lungeAnimation = new AnimationState();
	public final AnimationState cauterizedAnimation = new AnimationState();

	private int cauterizeTicks;

	public FrankenSpider(EntityType<? extends FrankenSpider> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 44.0)
				.add(Attributes.ATTACK_DAMAGE, 6.5)
				.add(Attributes.MOVEMENT_SPEED, 0.31)
				.add(Attributes.FOLLOW_RANGE, 24.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.25);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_CAUTERIZED, false);
	}

	public boolean isCauterized() {
		return entityData.get(DATA_CAUTERIZED);
	}

	/** Pure regeneration rule: gland heals 1.5 HP every half-second until cauterized by fire. */
	public static float regenPerHalfSecond(boolean cauterized) {
		return cauterized ? 0.0F : REGEN_AMOUNT;
	}

	/** Pure vulnerability rule: fire hits for 1.5x; cauterized chitin takes 1.35x damage. */
	public static float incomingDamageScale(boolean cauterized, boolean isFire) {
		if (isFire) return 1.5F;
		return cauterized ? 1.35F : 1.0F;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.22, false));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.85));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16.0F));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		boolean fire = source.is(DamageTypeTags.IS_FIRE);
		float scaled = amount * incomingDamageScale(isCauterized(), fire);
		boolean hurt = super.hurtServer(level, source, scaled);
		if (hurt && fire) {
			boolean freshCauterize = cauterizeTicks == 0;
			cauterizeTicks = CAUTERIZE_TICKS;
			entityData.set(DATA_CAUTERIZED, true);
			playSound(Monsters.FRANKEN_SPIDER_SIZZLE, 1.15F, 0.9F);
			level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.8, getZ(), 14, 0.45, 0.35, 0.45, 0.03);
			if (freshCauterize) {
				level.broadcastEntityEvent(this, EVENT_CAUTERIZE);
				if (source.getEntity() instanceof ServerPlayer sp) {
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.franken_spider.cauterized")
							.withStyle(ChatFormatting.GOLD));
				}
			}
		}
		return hurt;
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		boolean hit = super.doHurtTarget(level, target);
		if (hit) {
			level.broadcastEntityEvent(this, EVENT_LUNGE);
			playSound(Monsters.FRANKEN_SPIDER_BITE, 1.0F, 0.85F);
			if (target instanceof LivingEntity living) {
				living.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0));
			}
		}
		return hit;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (isOnFire()) {
			cauterizeTicks = Math.max(cauterizeTicks, 40);
		}
		if (cauterizeTicks > 0) {
			cauterizeTicks--;
			entityData.set(DATA_CAUTERIZED, true);
			if (tickCount % 6 == 0) {
				level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.9, getZ(), 2, 0.2, 0.2, 0.2, 0.01);
			}
		} else {
			entityData.set(DATA_CAUTERIZED, false);
			if (tickCount % 10 == 0 && getHealth() < getMaxHealth()) {
				heal(regenPerHalfSecond(false));
				level.sendParticles(ParticleTypes.WITCH, getX(), getY() + 0.9, getZ(), 4, 0.3, 0.25, 0.3, 0.01);
			}
		}
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_LUNGE) {
			lungeAnimation.start(tickCount);
		} else if (id == EVENT_CAUTERIZE) {
			cauterizedAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.FRANKEN_SPIDER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.FRANKEN_SPIDER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.FRANKEN_SPIDER_HURT;
	}
}
