package dev.noclip.backrooms.monsters.tarhands;

import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.Tuning;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Hands of Tar (焦油之手, Wikidot Level 8):
 * Unkillable humanoid arms coated in 95°C boiling pitch that surge out of tar pools when wanderers come within
 * 3 blocks of the rim, hauling victims inward toward unconsciousness and Level 41 / 91.
 * Striking the hands drives them beneath the surface for {@value #RECOIL_TICKS} ticks (Option 2B).
 */
public class HandsOfTar extends Monster {
	public static final int STATE_SUBMERGED = 0, STATE_EMERGED = 1, STATE_GRABBING = 2;
	public static final double REACH_MARGIN = 3.0;
	public static final int RECOIL_TICKS = 80;
	private static final byte EVENT_RECOIL = 4;
	private static final DustParticleOptions TAR_DROP_DUST = new DustParticleOptions(0x121116, 1.15F);

	private static final EntityDataAccessor<Integer> DATA_STATE =
			SynchedEntityData.defineId(HandsOfTar.class, EntityDataSerializers.INT);

	public final AnimationState recoilAnimation = new AnimationState();

	private double poolRadius = 2.5;
	private boolean anchoredPool;
	private int recoilTicks;

	public HandsOfTar(EntityType<? extends HandsOfTar> type, Level level) {
		super(type, level);
		xpReward = 0;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, Tuning.hp(50))
				.add(Attributes.ATTACK_DAMAGE, 2.0)
				.add(Attributes.MOVEMENT_SPEED, 0.0)
				.add(Attributes.FOLLOW_RANGE, 10.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	/** Pure test helper: determines pose state from target distance and recoil timer. */
	public static int computeState(double nearestDist, double poolRadius, int recoilTicks) {
		if (recoilTicks > 0 || nearestDist > poolRadius + REACH_MARGIN) return STATE_SUBMERGED;
		return nearestDist <= poolRadius + 0.85 ? STATE_GRABBING : STATE_EMERGED;
	}

	/** Pure test helper: hands pull any non-creative player within {@value #REACH_MARGIN} blocks of the rim. */
	public static boolean shouldPull(double dist, double poolRadius, int recoilTicks) {
		return recoilTicks <= 0 && dist <= poolRadius + REACH_MARGIN;
	}

	/** Pure test helper (Option 2B): recoiling hands halt pool sinking until they resurface. */
	public static boolean blocksSinkWhileRecoiling(int recoilTicks) {
		return recoilTicks > 0;
	}

	public void configurePool(double radius) {
		this.poolRadius = Math.max(1.5, radius);
		this.anchoredPool = true;
	}

	public int tarState() {
		return entityData.get(DATA_STATE);
	}

	private void setTarState(int state) {
		entityData.set(DATA_STATE, state);
	}

	public boolean isRecoiling() {
		return recoilTicks > 0;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_SUBMERGED);
	}

	@Override
	protected void registerGoals() {
		// Stationary pool anomaly driven directly in customServerAiStep.
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return !anchoredPool && super.removeWhenFarAway(distanceToClosestPlayer);
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity other) {
		// Anchored to the tar pool surface.
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		// Option 2B: cannot be killed, but striking it drives the hands below the surface for 4 seconds.
		recoilTicks = RECOIL_TICKS;
		setTarState(STATE_SUBMERGED);
		level.broadcastEntityEvent(this, EVENT_RECOIL);
		playSound(Monsters.HANDS_OF_TAR_RECOIL, 1.0F, 0.9F + random.nextFloat() * 0.15F);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.6, getZ(), 8, 0.45, 0.25, 0.45, 0.02);
		level.sendParticles(TAR_DROP_DUST, getX(), getY() + 0.6, getZ(), 12, 0.5, 0.35, 0.5, 0.03);
		if (source.getEntity() instanceof ServerPlayer sp) {
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.hands_of_tar.recoil"));
		}
		return false;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		setDeltaMovement(Vec3.ZERO);

		if (tickCount % 12 == 0) {
			level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
					getX() + (random.nextDouble() - 0.5) * poolRadius * 0.9,
					getY() + 0.15,
					getZ() + (random.nextDouble() - 0.5) * poolRadius * 0.9,
					1, 0.1, 0.05, 0.1, 0.008);
		}

		if (recoilTicks > 0) {
			recoilTicks--;
			setTarState(STATE_SUBMERGED);
			return;
		}

		double maxRange = poolRadius + REACH_MARGIN;
		@Nullable ServerPlayer nearest = null;
		double nearestDist = Double.MAX_VALUE;
		for (ServerPlayer player : level.players()) {
			if (!player.isAlive() || player.isCreative() || player.isSpectator()) continue;
			if (Math.abs(player.getY() - getY()) > 4.5) continue;
			double dist = Math.hypot(player.getX() - getX(), player.getZ() - getZ());
			if (dist < nearestDist) {
				nearestDist = dist;
				nearest = player;
			}
			if (shouldPull(dist, poolRadius, recoilTicks)) {
				pullVictim(level, player, dist);
			}
		}

		int prev = tarState();
		int next = computeState(nearestDist, poolRadius, recoilTicks);
		setTarState(next);
		if (prev == STATE_SUBMERGED && next != STATE_SUBMERGED) {
			level.playSound(null, blockPosition(), Monsters.HANDS_OF_TAR_EMERGE, SoundSource.HOSTILE, 0.95F, 0.95F);
		}

		if (nearest != null && next != STATE_SUBMERGED) {
			double dx = nearest.getX() - getX();
			double dz = nearest.getZ() - getZ();
			if (dx * dx + dz * dz > 0.04) {
				float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
				setYRot(yaw);
				yBodyRot = yaw;
				yHeadRot = yaw;
			}
		}
	}

	private void pullVictim(ServerLevel level, ServerPlayer victim, double dist) {
		Vec3 delta = new Vec3(getX() - victim.getX(), 0.0, getZ() - victim.getZ());
		double len = delta.length();
		if (len > 0.25) {
			Vec3 dir = delta.scale(1.0 / len);
			double strength = dist <= poolRadius ? 0.095 : 0.07;
			victim.push(dir.x * strength, -0.015, dir.z * strength);
			victim.hurtMarked = true;
		}
		if (dist > poolRadius) {
			victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 25, 1, true, false, true));
		}
		if (tickCount % 6 == 0) {
			level.sendParticles(TAR_DROP_DUST, victim.getX(), victim.getY() + 0.35, victim.getZ(), 2, 0.25, 0.15, 0.25, 0.01);
		}
		if (dist <= poolRadius + 0.5 && tickCount % 20 == 0) {
			victim.hurtServer(level, damageSources().hotFloor(), 1.5F);
			level.playSound(null, blockPosition(), Monsters.HANDS_OF_TAR_GRAB, SoundSource.HOSTILE, 0.85F, 0.95F + random.nextFloat() * 0.15F);
		}
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_RECOIL) {
			recoilAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.HANDS_OF_TAR_AMBIENT;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putDouble("PoolRadius", poolRadius);
		output.putBoolean("AnchoredPool", anchoredPool);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		poolRadius = Math.max(1.5, input.getDoubleOr("PoolRadius", 2.5));
		anchoredPool = input.getBooleanOr("AnchoredPool", false);
	}
}
