package dev.noclip.backrooms.monsters.neighborhoodwatch;

import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.Retreat;
import dev.noclip.backrooms.monsters.Tuning;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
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
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Neighborhood Watch - Swimmer (鄰里守望・水泳者, Entity 96 / 196):
 * Dog-sized amphibious eyeball with 8 octopus tentacles hiding in puddles, lakes, and drains.
 * Tough when wet; vulnerable when lured onto dry land. Drags prey toward water to drown them.
 */
public class WatchSwimmer extends Monster {
	private static final byte EVENT_DRAG = 4;

	public final AnimationState dragAnimation = new AnimationState();
	private int dragCooldown;

	public WatchSwimmer(EntityType<? extends WatchSwimmer> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, Tuning.hp(24))
				.add(Attributes.ATTACK_DAMAGE, 5.5)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.FOLLOW_RANGE, 28.0)
				.add(Attributes.ARMOR, 2.0);
	}

	/** Canon moisture-dependent armor: tough in water/rain, brittle when lured onto dry ground. */
	public static float moistureDamageScale(boolean wet) {
		return wet ? 0.45F : 1.15F;
	}

	@Override
	protected void registerGoals() {
		Retreat.add(this, goalSelector, targetSelector);
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new SwimmerHuntGoal(this));
		goalSelector.addGoal(5, new RandomStrollGoal(this, 0.72));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 14.0F));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (dragCooldown > 0) dragCooldown--;
		if (tickCount % 20 == 0) {
			NeighborhoodWatch.emitPresence(level, this, 18.0, 16.0);
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		float scaled = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
				? amount : amount * moistureDamageScale(isInWaterOrRain());
		return super.hurtServer(level, source, scaled);
	}

	private static @Nullable BlockPos findNearestWater(ServerLevel level, BlockPos center) {
		BlockPos best = null;
		double bestD = Double.MAX_VALUE;
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-8, -2, -8), center.offset(8, 2, 8))) {
			if (level.getFluidState(p).is(Fluids.WATER)) {
				double d = p.distSqr(center);
				if (d < bestD) {
					bestD = d;
					best = p.immutable();
				}
			}
		}
		return best;
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_DRAG) {
			dragAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.WATCH_SWIMMER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.WATCH_SWIMMER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.WATCH_SWIMMER_DEATH;
	}

	private static final class SwimmerHuntGoal extends Goal {
		private final WatchSwimmer swimmer;

		SwimmerHuntGoal(WatchSwimmer swimmer) {
			this.swimmer = swimmer;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			LivingEntity target = swimmer.getTarget();
			return target != null && target.isAlive();
		}

		@Override
		public void stop() {
			swimmer.getNavigation().stop();
		}

		@Override
		public void tick() {
			LivingEntity target = swimmer.getTarget();
			if (target == null || !(swimmer.level() instanceof ServerLevel level)) return;
			swimmer.getLookControl().setLookAt(target, 40, 40);
			double distSqr = swimmer.distanceToSqr(target);

			if (distSqr <= 4.8 && swimmer.dragCooldown <= 0) {
				swimmer.dragCooldown = 26;
				swimmer.getNavigation().stop();
				level.broadcastEntityEvent(swimmer, EVENT_DRAG);
				swimmer.playSound(Monsters.WATCH_SWIMMER_DRAG, 1.0F, 0.85F);
				if (swimmer.doHurtTarget(level, target)) {
					target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 70, 1));
					target.setAirSupply(Math.max(0, target.getAirSupply() - 70));
					BlockPos water = findNearestWater(level, target.blockPosition());
					if (water != null) {
						Vec3 toWater = Vec3.atCenterOf(water).subtract(target.position()).normalize();
						target.push(toWater.x * 0.65, -0.18, toWater.z * 0.65);
						target.hurtMarked = true;
					} else if (target.isInWater()) {
						target.push(0.0, -0.35, 0.0);
						target.hurtMarked = true;
					}
				}
			} else {
				swimmer.getNavigation().moveTo(target, swimmer.isInWater() ? 1.35 : 1.05);
			}
		}
	}
}
