package dev.noclip.backrooms.monsters.tiny;

import dev.noclip.backrooms.core.rpg.PlayerRpg;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Tiny (Entity 720; Level 7 doc §四.4): a 244 cm man-shape coated in tar that keeps the daylight and twilight bands. It
 * hears the surface from far off: someone swimming, rowing or splashing up there is heard from 96 blocks, a quiet
 * swimmer under it from 24, a still one from 8, and the darker it is where it swims the further it sees. It hunts in
 * three stages: a tarred shape with two lit eyes drifts close; near, it sheds tar on you (blind, slowed) and thrusts its
 * bone spear; last, its face shell opens on a mouth of teeth for the worst blow. Nothing hurts it (being hit only
 * jumps it to the mouth). It cannot leave the water: on land, even a step up on to rock, you are safe (a raft is not
 * land: it tips you off). A loud horn ({@link #scare}) drives it 20 blocks off for 15 seconds. It keeps above the pact
 * line ({@link #PACT_Y}) and never follows anyone below it. From land you can talk to it when it has surfaced.
 */
public class Tiny extends Monster {
	public static final int PACT_Y = -72; // = Level7Layout.TWILIGHT_MIN_Y
	/** The top water block of Level 7's sea. */
	public static final int SEA_TOP = 127;
	static final double HEAR_SURFACE = 96, HEAR_UNDER = 24, HEAR_STILL = 8;
	static final double CLOSE = 6, REACH = 3.5, BITE_REACH = 2.6;
	static final int THRUSTS_BEFORE_MAW = 3, SCARED_TICKS = 300, TALK_LINES = 7, TALK_LINES_LOW = 3;
	static final int ALONE_TICKS = 1200;
	private static final byte EVENT_THRUST = 4, EVENT_TAR = 5;

	public enum Mode { IDLE, STALK, STRIKE, MAW, FLEE }

	private static final EntityDataAccessor<Byte> DATA_MODE = SynchedEntityData.defineId(Tiny.class, EntityDataSerializers.BYTE);

	public final AnimationState thrustAnimation = new AnimationState();
	public final AnimationState tarAnimation = new AnimationState();

	private final Map<UUID, Vec3> lastSeenAt = new HashMap<>();
	private @Nullable UUID target;
	private @Nullable Vec3 goal, scaredFrom;
	private int modeTicks, alone, attackCooldown, tarCooldown, thrusts, talked;

	public Tiny(EntityType<? extends Tiny> type, Level level) {
		super(type, level);
		setNoGravity(true);
		setInvulnerable(true);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 200)
				.add(Attributes.ATTACK_DAMAGE, 4)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.FOLLOW_RANGE, 96)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	/** How far it hears a swimmer: splashing at the surface (or rowing), swimming quietly, keeping still; darker, further. */
	public static double hearRange(boolean moving, boolean atSurface, double darkness) {
		double range = !moving ? HEAR_STILL : atSurface ? HEAR_SURFACE : HEAR_UNDER;
		return range * (1.0 + 0.5 * Mth.clamp(darkness, 0.0, 1.0));
	}

	/** 0 at the surface, 1 at the pact line: how dark it is where it swims. */
	public double darkness() {
		return (SEA_TOP - getY()) / (SEA_TOP - PACT_Y);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_MODE, (byte) Mode.IDLE.ordinal());
	}

	public Mode mode() {
		return Mode.values()[entityData.get(DATA_MODE)];
	}

	private void setMode(Mode mode) {
		entityData.set(DATA_MODE, (byte) mode.ordinal());
		modeTicks = 0;
	}

	public @Nullable UUID target() {
		return target;
	}

	/** A loud horn sounded at {@code from}: it backs off 20 blocks and keeps away for 15 seconds. */
	public void scare(Vec3 from) {
		scaredFrom = from;
		target = null;
		thrusts = 0;
		setMode(Mode.FLEE);
	}

	/** Safe from it: out of the water and not on a boat (on land, or a step up on to rock). */
	static boolean onLand(Player player) {
		return !player.isInWater() && player.getVehicle() == null;
	}

	// Never hurt, never saved, never pushed

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.getEntity() instanceof ServerPlayer player && mode() != Mode.FLEE) {
			target = player.getUUID(); // touch it and it turns at once (trimmed:entity-720)
			setMode(Mode.MAW);
		}
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return false;
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	public void travel(Vec3 input) {
		move(MoverType.SELF, getDeltaMovement());
	}

	@Override
	protected void registerGoals() {
	}

	// Talking (telepathy: grey italic, never in the water)

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
		if (!onLand(sp) || mode() == Mode.MAW || mode() == Mode.STRIKE) return InteractionResult.PASS;
		boolean low = PlayerRpg.get(sp).sanity() < 30;
		String key = low ? "message.noclip_backrooms.l7_tiny.low." + (talked % TALK_LINES_LOW)
				: "message.noclip_backrooms.l7_tiny." + (talked % TALK_LINES);
		talked++;
		sp.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		return InteractionResult.SUCCESS;
	}

	// Hunting

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		modeTicks++;
		if (attackCooldown > 0) attackCooldown--;
		if (tarCooldown > 0) tarCooldown--;
		alone = level.getNearestPlayer(this, 128) == null ? alone + 1 : 0;
		if (alone > ALONE_TICKS) {
			discard();
			return;
		}
		if (tickCount % 10 == 0 && mode() != Mode.FLEE) listen(level);
		ServerPlayer prey = target == null ? null : level.getServer().getPlayerList().getPlayer(target);
		if (prey != null && (!prey.isAlive() || prey.level() != level || prey.isSpectator() || prey.isCreative()
				|| onLand(prey) || prey.getY() < PACT_Y)) prey = null; // on land, or down past the line: let go
		if (prey == null && mode() != Mode.IDLE && mode() != Mode.FLEE) {
			target = null;
			thrusts = 0;
			setMode(Mode.IDLE);
		}
		switch (mode()) {
			case IDLE -> drift();
			case STALK -> {
				steer(prey.position().add(0, -1, 0), 0.32);
				if (distanceTo(prey) < CLOSE) setMode(Mode.STRIKE);
			}
			case STRIKE -> strike(level, prey);
			case MAW -> {
				steer(prey.position(), 0.42);
				if (modeTicks > 20 && attackCooldown == 0 && distanceTo(prey) < BITE_REACH + 1) {
					prey.hurtServer(level, damageSources().mobAttack(this), 9.0F);
					playSound(SoundEvents.EVOKER_FANGS_ATTACK, 1.5F, 0.6F);
					scare(position()); // done with you for now: it sinks away
				}
			}
			case FLEE -> {
				Vec3 away = position().subtract(scaredFrom == null ? position() : scaredFrom);
				away = new Vec3(away.x, 0, away.z);
				if (away.lengthSqr() < 1.0E-4) away = new Vec3(1, 0, 0);
				if (scaredFrom == null || position().distanceTo(scaredFrom) < 20) steer(position().add(away.normalize().scale(4)), 0.45);
				else setDeltaMovement(Vec3.ZERO);
				if (modeTicks > SCARED_TICKS) {
					scaredFrom = null;
					setMode(Mode.IDLE);
				}
			}
		}
		stayInItsWater(level);
	}

	/** Every half second: what it hears. */
	private void listen(ServerLevel level) {
		ServerPlayer best = null;
		double bestDistance = Double.MAX_VALUE;
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator() || player.isCreative() || !player.isAlive()) continue;
			Vec3 was = lastSeenAt.put(player.getUUID(), player.position());
			if (onLand(player) || player.getY() < PACT_Y) continue;
			double distance = player.distanceTo(this);
			boolean moving = was != null && (player.getVehicle() != null
					? player.getVehicle().position().distanceToSqr(was) > 0.04 : was.distanceToSqr(player.position()) > 0.25);
			boolean surface = player.getVehicle() != null || player.getEyeY() > SEA_TOP + 0.5;
			if (distance <= hearRange(moving, surface, darkness()) && distance < bestDistance) {
				best = player;
				bestDistance = distance;
			}
		}
		if (best != null && mode() == Mode.IDLE) {
			target = best.getUUID();
			setMode(Mode.STALK);
		}
	}

	private void strike(ServerLevel level, ServerPlayer prey) {
		double distance = distanceTo(prey);
		steer(prey.position(), distance > REACH - 0.5 ? 0.3 : 0.0);
		if (tarCooldown == 0) { // sheds tar: blinds and slows (trimmed:entity-720)
			tarCooldown = 200;
			level.broadcastEntityEvent(this, EVENT_TAR);
			level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 1.4, getZ(), 40, 1.5, 1.0, 1.5, 0.05);
			if (distance < CLOSE + 2) {
				prey.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
				prey.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 1));
			}
		}
		if (prey.getVehicle() != null && distance < REACH) { // a raft is not land: it tips you off
			var boat = prey.getVehicle();
			prey.stopRiding();
			boat.push(0, 0.6, 0);
			prey.push(0, -0.3, 0);
			prey.hurtMarked = true;
			playSound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.2F, 0.8F);
		}
		if (attackCooldown == 0 && distance < REACH) {
			attackCooldown = 25;
			level.broadcastEntityEvent(this, EVENT_THRUST);
			prey.hurtServer(level, damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
			if (++thrusts >= THRUSTS_BEFORE_MAW) setMode(Mode.MAW);
		}
		if (distance > HEAR_UNDER * 1.5) setMode(Mode.STALK);
	}

	private void drift() {
		if (goal == null || position().distanceTo(goal) < 2 || modeTicks % 300 == 299) {
			double a = random.nextDouble() * Math.PI * 2;
			double y = Mth.clamp(getY() + (random.nextDouble() - 0.5) * 10, PACT_Y + 2, SEA_TOP - 3);
			goal = new Vec3(getX() + Math.cos(a) * 16, y, getZ() + Math.sin(a) * 16);
		}
		steer(goal, 0.12);
		if (horizontalCollision) goal = null;
	}

	private void steer(@Nullable Vec3 to, double speed) {
		if (to == null) return;
		Vec3 want = to.subtract(position());
		if (want.lengthSqr() < 0.04 || speed <= 0) {
			setDeltaMovement(getDeltaMovement().scale(0.5));
		} else {
			setDeltaMovement(getDeltaMovement().scale(0.6).add(want.normalize().scale(speed * 0.4)));
		}
		Vec3 v = getDeltaMovement();
		Vec3 face = want.lengthSqr() > 1.0E-4 ? want : v;
		if (face.horizontalDistanceSqr() > 1.0E-4) {
			float yaw = (float) (Mth.atan2(face.z, face.x) * Mth.RAD_TO_DEG) - 90.0F;
			setYRot(yaw);
			yBodyRot = yaw;
			yHeadRot = yaw;
		}
	}

	/** Above the pact line, under the surface (head out at most), never out on to land. */
	private void stayInItsWater(ServerLevel level) {
		Vec3 v = getDeltaMovement();
		if (getY() < PACT_Y + 0.5 && v.y < 0.05) setDeltaMovement(v.x, 0.08, v.z);
		double top = SEA_TOP + 1 - getBbHeight() + 0.6;
		if (getY() > top && v.y > -0.05) setDeltaMovement(v.x, -0.08, v.z);
		Vec3 next = position().add(getDeltaMovement().x * 4, 0.5, getDeltaMovement().z * 4);
		if (!level.getFluidState(net.minecraft.core.BlockPos.containing(next)).isSource() && !isInWater()) {
			setDeltaMovement(getDeltaMovement().multiply(-0.5, 1, -0.5));
		}
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_THRUST) {
			thrustAnimation.start(tickCount);
		} else if (id == EVENT_TAR) {
			tarAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}
}
