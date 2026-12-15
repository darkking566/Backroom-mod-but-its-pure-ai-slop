package dev.noclip.backrooms.monsters.mothbrood;

import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.Retreat;
import dev.noclip.backrooms.monsters.Tuning;
import dev.noclip.backrooms.monsters.deathmoth.Deathmoth;
import dev.noclip.backrooms.monsters.favoredbird.CurabiturGel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Praetor death moth: the hive guard. It warns first, strikes with eight paralysing limbs, sprays acid and, when
 * losing, releases the pheromone that sends every moth around into a frenzy (hit it while casting to stop it).
 */
public class PraetorMoth extends BroodMoth {
	private static final int POSE_WARN = 1;
	private static final int STRIKE = 0, SPRAY = 1, PHEROMONE = 2;
	private static final int WARN_TICKS = 30, PHEROMONE_COOLDOWN = 600, FRENZY_TICKS = 200;
	private static final double SIGHT = 20;

	private int warnTicks, sprayReady, pheromoneReady;
	private LivingEntity warned;
	private boolean casting;

	public PraetorMoth(EntityType<? extends PraetorMoth> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, Tuning.hp(60))
				.add(Attributes.ATTACK_DAMAGE, 9)
				.add(Attributes.MOVEMENT_SPEED, 0.27)
				.add(Attributes.FOLLOW_RANGE, SIGHT)
				.add(Attributes.ARMOR, 6);
	}

	@Override
	protected void registerGoals() {
		Retreat.add(this, goalSelector, targetSelector);
		super.registerGoals();
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
				(entity, level) -> notices(entity, SIGHT) && (!(entity instanceof Player p) || !CurabiturGel.isProtected(p))));
	}

	@Override
	protected String[] actionClips() {
		return new String[] {"strike", "spray", "pheromone"};
	}

	@Override
	protected String[] poseClips() {
		return new String[] {"warn"};
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		LivingEntity target = getTarget();
		if (target == null || !target.isAlive()) {
			warned = null;
			warnTicks = 0;
		} else if (target != warned) {
			warned = target;
			// Someone who hit first gets no warning.
			warnTicks = getLastHurtByMob() == target ? 0 : WARN_TICKS;
			if (warnTicks > 0) playSound(Monsters.PRAETOR_MOTH_WARN, 1.2F, getVoicePitch());
		}
		if (warnTicks > 0) {
			warnTicks--;
			getNavigation().stop();
			if (target != null && !notices(target, SIGHT)) {
				setTarget(null);
				warnTicks = 0;
			}
		}
		setPose(warnTicks > 0 ? POSE_WARN : 0);
		if (!acting()) casting = false;
	}

	@Override
	protected void fight(ServerLevel level, LivingEntity target) {
		if (warnTicks > 0 || target != warned) return;
		double distance = distanceToSqr(target);
		if (getHealth() < getMaxHealth() * 0.75F && tickCount >= pheromoneReady) {
			pheromoneReady = tickCount + PHEROMONE_COOLDOWN;
			casting = true;
			startAction(PHEROMONE, 24, 32, Monsters.PRAETOR_MOTH_PHEROMONE, () -> {
				casting = false;
				release(level, target);
			});
		} else if (distance <= 6.8) {
			startAction(STRIKE, 11, 18, Monsters.PRAETOR_MOTH_STRIKE, () -> {
				if (distanceToSqr(target) <= 10.2 && doHurtTarget(level, target)) {
					target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 3));
					target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
				}
			});
		} else if (distance >= 16 && distance <= 121 && tickCount >= sprayReady && hasLineOfSight(target)) {
			sprayReady = tickCount + 140;
			startAction(SPRAY, 11, 20, Monsters.PRAETOR_MOTH_SPRAY, () -> Deathmoth.sprayAcid(level, this, target, 6.0F));
		} else {
			getNavigation().moveTo(target, 1.15);
		}
	}

	/** Every moth nearby drops what it is doing and goes for the same victim. */
	public void release(ServerLevel level, LivingEntity victim) {
		level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, getX(), getY() + 1.0, getZ(), 80, 3.0, 1.0, 3.0, 0.02);
		for (Mob moth : level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(24),
				m -> m instanceof Deathmoth || m instanceof MothLarva)) {
			if (moth instanceof MothLarva larva) larva.frenzy(FRENZY_TICKS);
			moth.setTarget(victim);
			moth.addEffect(new MobEffectInstance(MobEffects.SPEED, FRENZY_TICKS, 0));
			moth.addEffect(new MobEffectInstance(MobEffects.STRENGTH, FRENZY_TICKS, 0));
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && casting) {
			casting = false;
			interrupt();
		}
		if (hurt) warnTicks = 0;
		return hurt;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.PRAETOR_MOTH_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.PRAETOR_MOTH_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.PRAETOR_MOTH_DEATH;
	}
}
