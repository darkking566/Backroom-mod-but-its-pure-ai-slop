package dev.noclip.backrooms.monsters.neighborhoodwatch;

import dev.noclip.backrooms.monsters.Monsters;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Neighborhood Watch - Watcher (鄰里守望・守望者, Entity 96 / 196):
 * A silent, car-sized floating giant eyeball that is impervious to physical weapons.
 * Spots prey (especially electronic users from far away), telegraphs a 1.5s ash-beam charge (Decision 2A),
 * and fires a focused ash lance that strips color/health without harming structures.
 */
public class WatchWatcher extends Monster {
	public static final int BEAM_IDLE = 0, BEAM_CHARGING = 1, BEAM_FIRING = 2;
	public static final int CHARGE_TICKS = 30;
	public static final float BEAM_DAMAGE = 7.5F;

	private static final EntityDataAccessor<Integer> DATA_BEAM_STATE =
			SynchedEntityData.defineId(WatchWatcher.class, EntityDataSerializers.INT);
	private static final byte EVENT_CHARGE = 4;

	public final AnimationState chargeAnimation = new AnimationState();

	private int beamTicks;
	private int beamCooldown;
	private int idleDespawnTicks;
	private double patrolAngle;

	public WatchWatcher(EntityType<? extends WatchWatcher> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 200.0)
				.add(Attributes.ATTACK_DAMAGE, BEAM_DAMAGE)
				.add(Attributes.MOVEMENT_SPEED, 0.22)
				.add(Attributes.FOLLOW_RANGE, 48.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_BEAM_STATE, BEAM_IDLE);
	}

	public int beamState() {
		return entityData.get(DATA_BEAM_STATE);
	}

	private void setBeamState(int state) {
		entityData.set(DATA_BEAM_STATE, state);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new WatcherBeamGoal(this));
		goalSelector.addGoal(4, new WatcherGlideGoal(this));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 32.0F));
		targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true, (entity, lvl) -> {
			if (!(entity instanceof Player p)) return false;
			double range = NeighborhoodWatch.hasActiveElectronics(p) ? 48.0 : 30.0;
			return distanceTo(p) <= range;
		}));
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
		// Floating entity never takes fall damage.
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		// Canon Watcher: elastic non-biological shell impervious to conventional weapons
		if (tickCount % 6 == 0) {
			playSound(SoundEvents.SLIME_BLOCK_HIT, 0.9F, 0.55F);
			level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1.2, getZ(), 6, 0.6, 0.6, 0.6, 0.02);
		}
		return false;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (beamCooldown > 0) beamCooldown--;
		if (tickCount % 15 == 0) {
			NeighborhoodWatch.emitPresence(level, this, 42.0, 32.0);
		}

		// Smoothly hover 2.6..4.0 blocks above ground
		BlockPos ground = findGround(level, blockPosition());
		double desiredY = ground.getY() + 3.0 + Math.sin(tickCount * 0.05) * 0.4;
		double dy = desiredY - getY();
		Vec3 vel = getDeltaMovement();
		setDeltaMovement(vel.x * 0.88, Math.max(-0.18, Math.min(0.18, dy * 0.14)), vel.z * 0.88);

		Player near = level.getNearestPlayer(this, 80.0);
		if (near == null) {
			if (++idleDespawnTicks >= 1200) discard();
		} else {
			idleDespawnTicks = 0;
		}
	}

	private static BlockPos findGround(ServerLevel level, BlockPos pos) {
		for (int i = 0; i < 16; i++) {
			BlockPos check = pos.below(i);
			if (check.getY() <= level.getMinY()) return check;
			if (!level.getBlockState(check).getCollisionShape(level, check).isEmpty()) {
				return check.above();
			}
		}
		return pos.below(3);
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_CHARGE) {
			chargeAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.WATCH_WATCHER_AMBIENT;
	}

	private static final class WatcherBeamGoal extends Goal {
		private final WatchWatcher watcher;

		WatcherBeamGoal(WatchWatcher watcher) {
			this.watcher = watcher;
			setFlags(EnumSet.of(Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			LivingEntity tgt = watcher.getTarget();
			return tgt != null && tgt.isAlive() && watcher.distanceToSqr(tgt) <= 44.0 * 44.0;
		}

		@Override
		public void stop() {
			watcher.beamTicks = 0;
			watcher.setBeamState(BEAM_IDLE);
		}

		@Override
		public void tick() {
			LivingEntity target = watcher.getTarget();
			if (target == null || !(watcher.level() instanceof ServerLevel level)) return;
			watcher.getLookControl().setLookAt(target, 30, 30);

			if (!watcher.hasLineOfSight(target)) {
				watcher.beamTicks = Math.max(0, watcher.beamTicks - 2);
				if (watcher.beamTicks == 0) watcher.setBeamState(BEAM_IDLE);
				return;
			}

			if (watcher.beamCooldown > 0) {
				watcher.setBeamState(BEAM_IDLE);
				return;
			}

			if (watcher.beamTicks == 0) {
				level.broadcastEntityEvent(watcher, EVENT_CHARGE);
				watcher.playSound(Monsters.WATCH_WATCHER_CHARGE, 1.2F, 0.85F);
			}
			watcher.beamTicks++;

			if (watcher.beamTicks <= CHARGE_TICKS) {
				watcher.setBeamState(BEAM_CHARGING);
				// Visible aiming telegraph along line of sight so players can duck behind houses
				if (watcher.beamTicks % 3 == 0) {
					Vec3 from = watcher.getEyePosition();
					Vec3 to = target.getEyePosition();
					Vec3 step = to.subtract(from).scale(0.125);
					for (int i = 1; i <= 7; i++) {
						Vec3 p = from.add(step.scale(i));
						level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.04, 0.04, 0.04, 0.0);
					}
				}
				return;
			}

			// Fire ash-beam!
			watcher.setBeamState(BEAM_FIRING);
			watcher.playSound(Monsters.WATCH_WATCHER_BEAM, 1.3F, 1.1F);
			Vec3 from = watcher.getEyePosition();
			Vec3 to = target.getEyePosition();
			Vec3 dir = to.subtract(from);
			int steps = Math.max(8, Math.min(32, (int) Math.ceil(dir.length() * 1.5)));
			Vec3 inc = dir.scale(1.0 / steps);
			for (int i = 1; i <= steps; i++) {
				Vec3 p = from.add(inc.scale(i));
				level.sendParticles(ParticleTypes.ASH, p.x, p.y, p.z, 4, 0.12, 0.12, 0.12, 0.01);
				level.sendParticles(ParticleTypes.GLOW, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
			}
			if (target.hurtServer(level, level.damageSources().magic(), BEAM_DAMAGE)) {
				target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
			}
			watcher.beamTicks = 0;
			watcher.beamCooldown = 70;
		}
	}

	private static final class WatcherGlideGoal extends Goal {
		private final WatchWatcher watcher;

		WatcherGlideGoal(WatchWatcher watcher) {
			this.watcher = watcher;
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			return watcher.beamState() != BEAM_FIRING;
		}

		@Override
		public void tick() {
			LivingEntity target = watcher.getTarget();
			if (target != null && target.isAlive()) {
				double dist = watcher.distanceTo(target);
				Vec3 to = target.position().subtract(watcher.position()).multiply(1, 0, 1);
				if (to.lengthSqr() > 1.0E-4) {
					to = to.normalize();
					double speed = dist > 16.0 ? 0.13 : dist < 9.0 ? -0.08 : 0.03;
					Vec3 cur = watcher.getDeltaMovement();
					watcher.setDeltaMovement(cur.x + to.x * speed * 0.2, cur.y, cur.z + to.z * speed * 0.2);
				}
			} else if (watcher.tickCount % 20 == 0) {
				watcher.patrolAngle += 0.35;
				Vec3 cur = watcher.getDeltaMovement();
				watcher.setDeltaMovement(cur.x + Math.cos(watcher.patrolAngle) * 0.04, cur.y, cur.z + Math.sin(watcher.patrolAngle) * 0.04);
			}
		}
	}
}
