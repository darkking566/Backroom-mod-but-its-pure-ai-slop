package dev.noclip.backrooms.monsters.mothbrood;

import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.Tuning;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Death moth larva: harmless until bothered, then a ball of paralysing bristles. Only when the queen or a
 * praetor's pheromone calls it does it come after anyone.
 */
public class MothLarva extends BroodMoth {
	private static final int POSE_SLEEP = 1, POSE_CURL = 2;
	private static final int CURL_TICKS = 100, SLEEP_TICKS = 160;

	private int curlTicks, sleepTicks, frenzyTicks, pricked;

	public MothLarva(EntityType<? extends MothLarva> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, Tuning.hp(6))
				.add(Attributes.ATTACK_DAMAGE, 2)
				.add(Attributes.MOVEMENT_SPEED, 0.12)
				.add(Attributes.FOLLOW_RANGE, 24);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8) {
			@Override
			public boolean canUse() {
				return curlTicks <= 0 && sleepTicks <= 0 && super.canUse();
			}
		});
	}

	@Override
	protected String[] actionClips() {
		return new String[] {"bite"};
	}

	@Override
	protected String[] poseClips() {
		return new String[] {"sleep", "curl"};
	}

	/** Called by the queen or a praetor: chase the nearest player for a while. */
	public void frenzy(int ticks) {
		frenzyTicks = Math.max(frenzyTicks, ticks);
		curlTicks = sleepTicks = 0;
		setPose(0);
	}

	public boolean isCurled() {
		return pose() == POSE_CURL;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (frenzyTicks > 0) {
			frenzyTicks--;
			if (getTarget() == null && tickCount % 10 == 0) {
				Player near = level.getNearestPlayer(this, 24);
				if (near != null && !near.isCreative() && !near.isSpectator()) setTarget(near);
			}
			if (frenzyTicks == 0) setTarget(null);
		} else {
			Player near = level.getNearestPlayer(this, 2.0);
			if (near != null && !near.isCreative() && !near.isSpectator() && !near.isShiftKeyDown() && curlTicks <= 0) {
				curl();
			}
			if (curlTicks <= 0 && sleepTicks <= 0 && random.nextInt(600) == 0) sleepTicks = SLEEP_TICKS;
		}
		if (curlTicks > 0) {
			curlTicks--;
			getNavigation().stop();
			prick(level);
		} else if (sleepTicks > 0) {
			sleepTicks--;
			getNavigation().stop();
		}
		setPose(curlTicks > 0 ? POSE_CURL : sleepTicks > 0 ? POSE_SLEEP : 0);
	}

	private void curl() {
		curlTicks = CURL_TICKS;
		sleepTicks = 0;
		setPose(POSE_CURL);
		playSound(Monsters.MOTH_LARVA_CURL, 0.9F, getVoicePitch());
	}

	/** Anyone touching the curled ball gets the bristles, at most once a second. */
	private void prick(ServerLevel level) {
		if (tickCount < pricked) return;
		for (Player player : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(0.2))) {
			if (player.isCreative() || player.isSpectator()) continue;
			if (player.hurtServer(level, damageSources().mobAttack(this), 2.0F)) {
				player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2));
				pricked = tickCount + 20;
			}
		}
	}

	@Override
	protected void fight(ServerLevel level, LivingEntity target) {
		if (curlTicks > 0) return;
		if (distanceToSqr(target) <= 2.0) {
			startAction(0, 6, 11, Monsters.MOTH_LARVA_BITE, () -> {
				if (distanceToSqr(target) <= 3.0 && doHurtTarget(level, target)) {
					target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0));
				}
			});
		} else {
			getNavigation().moveTo(target, 1.9);
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, isCurled() ? amount * 0.5F : amount);
		if (hurt && frenzyTicks <= 0 && isAlive()) curl();
		return hurt;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.MOTH_LARVA_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.MOTH_LARVA_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.MOTH_LARVA_DEATH;
	}
}
