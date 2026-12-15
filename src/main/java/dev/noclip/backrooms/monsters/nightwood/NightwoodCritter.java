package dev.noclip.backrooms.monsters.nightwood;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Nightwood Forest Silent Small Fauna (夜林默獸):
 * Unnaturally noiseless nocturnal hares/martens inhabiting Level 9's Nightwood Forest.
 * They freeze motionless watching wanderers from afar and bolt silently into undergrowth when approached,
 * preserving the eerie oppressive silence beyond the streetlights.
 */
public class NightwoodCritter extends PathfinderMob {
	public static final int STATE_IDLE = 0;
	public static final int STATE_FREEZE = 1;
	public static final int STATE_FLEE = 2;

	public static final double FREEZE_MAX_DIST = 16.0;
	public static final double FLEE_DIST = 6.5;

	private static final EntityDataAccessor<Integer> DATA_STATE =
			SynchedEntityData.defineId(NightwoodCritter.class, EntityDataSerializers.INT);

	private int hurtFleeTicks;

	public NightwoodCritter(EntityType<? extends NightwoodCritter> type, Level level) {
		super(type, level);
		setSilent(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 8.0)
				.add(Attributes.MOVEMENT_SPEED, 0.30)
				.add(Attributes.FOLLOW_RANGE, 20.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_IDLE);
	}

	public int posture() {
		return entityData.get(DATA_STATE);
	}

	private void setPosture(int posture) {
		entityData.set(DATA_STATE, posture);
	}

	/** Pure distance posture rule: bolts closely, freezes mid-range, idles otherwise. */
	public static int postureForDistance(double dist) {
		if (dist <= FLEE_DIST) return STATE_FLEE;
		if (dist <= FREEZE_MAX_DIST) return STATE_FREEZE;
		return STATE_IDLE;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Player.class, (float) FLEE_DIST, 1.35, 1.6));
		goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.85) {
			@Override
			public boolean canUse() {
				return posture() == STATE_IDLE && super.canUse();
			}
		});
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, (float) FREEZE_MAX_DIST));
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt) hurtFleeTicks = 60;
		return hurt;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (hurtFleeTicks > 0) hurtFleeTicks--;

		ServerPlayer near = findNearest(level, 20.0);
		if (near == null) {
			setPosture(hurtFleeTicks > 0 ? STATE_FLEE : STATE_IDLE);
			return;
		}
		int p = hurtFleeTicks > 0 ? STATE_FLEE : postureForDistance(distanceTo(near));
		setPosture(p);
		if (p == STATE_FREEZE) {
			getNavigation().stop();
			getLookControl().setLookAt(near, 24.0F, 24.0F);
		} else if (p == STATE_FLEE && getNavigation().isDone()) {
			Vec3 away = position().subtract(near.position()).multiply(1, 0, 1);
			if (away.lengthSqr() > 1e-4) {
				Vec3 dest = position().add(away.normalize().scale(10.0));
				getNavigation().moveTo(dest.x, dest.y, dest.z, 1.5);
			}
		}
	}

	private @Nullable ServerPlayer findNearest(ServerLevel level, double radius) {
		ServerPlayer best = null;
		double bestDist = radius * radius;
		for (ServerPlayer sp : level.players()) {
			if (!sp.isAlive() || sp.isSpectator()) continue;
			double d = distanceToSqr(sp);
			if (d < bestDist) {
				bestDist = d;
				best = sp;
			}
		}
		return best;
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return null;
	}

	@Override
	protected @Nullable SoundEvent getHurtSound(DamageSource source) {
		return null;
	}

	@Override
	protected @Nullable SoundEvent getDeathSound() {
		return null;
	}
}
