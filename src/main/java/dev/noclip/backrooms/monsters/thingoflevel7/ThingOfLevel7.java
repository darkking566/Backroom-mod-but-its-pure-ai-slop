package dev.noclip.backrooms.monsters.thingoflevel7;

import dev.noclip.backrooms.level0.FlashlightItem;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Thing of Level 7 (Entity 20; Level 7 doc §四.3): a black serpent 40 blocks long that has killed everything else in
 * the sea. Only the head is a body to collide with (3 wide, so a crevice or hatch 2 wide keeps it out, Fandom); the rest
 * is drawn trailing behind. It cannot be hurt or killed and is never saved: Level 7 spawns it near divers and takes it
 * back when nobody is about.
 *
 * <p>It hunts what moves (old:entity-20): a moving diver with a light is seen from 48 blocks, without one from 16, a
 * still one only at 4 (a still light draws it to circle and look); sheltered in a narrow place, half that. Seen, it
 * circles like a shark first, then lets out a long low call (the last warning: the view shakes and you slow), then
 * charges in a straight line that turns badly. It stays under the pact line ({@link #PACT_Y}): a diver who climbs into
 * the twilight is let go. A burning flare is moving light, and it turns to bite that instead ({@link #lure}).
 */
public class ThingOfLevel7 extends Monster {
	/** The pact with Tiny: it never comes up into the twilight band. */
	public static final int PACT_Y = -72; // = Level7Layout.TWILIGHT_MIN_Y
	static final double SEE_LIT = 48, SEE_DARK = 16, SEE_STILL = 4;
	static final int CIRCLE_TICKS = 100, ROAR_TICKS = 30, CHARGE_TICKS = 70, LURE_MIN = 240, LURE_MAX = 360;
	static final double CRUISE = 0.22, CIRCLE_SPEED = 0.35, CHARGE_SPEED = 0.85;
	/** Most it can turn each tick while charging (it turns badly), and otherwise. */
	static final float CHARGE_TURN = 0.035F, TURN = 0.12F;
	static final int ALONE_TICKS = 1200;
	private static final byte EVENT_BITE = 4;

	public enum Mode { PATROL, CIRCLE, ROAR, CHARGE, LURED }

	private static final EntityDataAccessor<Byte> DATA_MODE = SynchedEntityData.defineId(ThingOfLevel7.class, EntityDataSerializers.BYTE);

	public final AnimationState biteAnimation = new AnimationState();

	private final Map<UUID, Vec3> lastSeenAt = new HashMap<>();
	private @Nullable UUID target;
	private @Nullable Vec3 goal, lure;
	private int modeTicks, alone, biteCooldown;
	private double circleAngle;

	public ThingOfLevel7(EntityType<? extends ThingOfLevel7> type, Level level) {
		super(type, level);
		setNoGravity(true);
		setInvulnerable(true);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 400)
				.add(Attributes.ATTACK_DAMAGE, 8)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.FOLLOW_RANGE, 64)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	/** How far it notices a diver: moving with a light, moving in the dark, keeping still; halved in a narrow place. */
	public static double seeRange(boolean moving, boolean lit, boolean sheltered) {
		double range = !moving ? SEE_STILL : lit ? SEE_LIT : SEE_DARK;
		return sheltered ? range / 2 : range;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_MODE, (byte) Mode.PATROL.ordinal());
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

	/** A flare burning at {@code at}: if it is in reach it turns to bite the light for 12 to 18 seconds. */
	public boolean lure(Vec3 at) {
		if (at.distanceTo(position()) > 64) return false;
		lure = new Vec3(at.x, Math.min(at.y, PACT_Y - 4.0), at.z);
		target = null;
		setMode(Mode.LURED);
		modeTicks = -(LURE_MIN + random.nextInt(LURE_MAX - LURE_MIN + 1));
		return true;
	}

	/** A loud noise at {@code at} (a hatch wrenched open): if it is hunting nothing it comes over to look. */
	public boolean hear(Vec3 at) {
		if (mode() != Mode.PATROL) return false;
		goal = new Vec3(at.x, Math.min(at.y, PACT_Y - 4.0), at.z);
		modeTicks = 0;
		return true;
	}

	// Never hurt, never saved, never pushed about

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.getEntity() instanceof ServerPlayer player && mode() == Mode.PATROL) target = player.getUUID();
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

	// Hunting

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		modeTicks++;
		if (biteCooldown > 0) biteCooldown--;
		alone = level.getNearestPlayer(this, 96) == null ? alone + 1 : 0;
		if (alone > ALONE_TICKS) {
			discard();
			return;
		}
		if (tickCount % 10 == 0 && mode() != Mode.LURED) look(level);
		ServerPlayer prey = target == null ? null : level.getServer().getPlayerList().getPlayer(target);
		if (prey != null && (!prey.isAlive() || prey.level() != level || prey.isSpectator() || prey.isCreative()
				|| prey.getY() >= PACT_Y)) prey = null; // up past the line they are let go
		if (prey == null && mode() != Mode.PATROL && mode() != Mode.LURED) {
			target = null;
			setMode(Mode.PATROL);
		}
		switch (mode()) {
			case PATROL -> patrol();
			case CIRCLE -> {
				circle(prey);
				if (modeTicks > CIRCLE_TICKS) roar(level);
			}
			case ROAR -> {
				steer(prey.position(), 0.05, TURN);
				if (modeTicks > ROAR_TICKS) setMode(Mode.CHARGE);
			}
			case CHARGE -> {
				steer(prey.getEyePosition(), CHARGE_SPEED, CHARGE_TURN);
				if (biteCooldown == 0 && getBoundingBox().inflate(1.2).intersects(prey.getBoundingBox())) bite(level, prey);
				if (modeTicks > CHARGE_TICKS) setMode(Mode.CIRCLE);
			}
			case LURED -> {
				steer(lure, CHARGE_SPEED * 0.8, TURN);
				if (lure != null && position().distanceTo(lure) < 4 && biteCooldown == 0) {
					biteCooldown = 40;
					level.broadcastEntityEvent(this, EVENT_BITE);
					playSound(SoundEvents.EVOKER_FANGS_ATTACK, 3.0F, 0.3F);
				}
				if (modeTicks >= 0) {
					lure = null;
					setMode(Mode.PATROL);
				}
			}
		}
		keepUnderThePact();
		wake(level);
	}

	/** Every half second: who moved, and how far it would see them. */
	private void look(ServerLevel level) {
		ServerPlayer best = null;
		double bestDistance = Double.MAX_VALUE;
		boolean stillLight = false;
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator() || player.isCreative() || !player.isAlive()) continue;
			Vec3 was = lastSeenAt.put(player.getUUID(), player.position());
			double distance = player.distanceTo(this);
			if (distance > SEE_LIT || player.getY() >= PACT_Y) continue;
			boolean moving = was != null && moved(was, player.position());
			boolean lit = holdsLight(player);
			double range = seeRange(moving, lit, sheltered(level, player.blockPosition()));
			if (distance <= range && distance < bestDistance) {
				best = player;
				bestDistance = distance;
			} else if (!moving && lit && distance <= SEE_DARK) {
				stillLight = true; // a still light: it comes to circle and look, but has not seen anyone
				if (mode() == Mode.PATROL) goal = player.position();
			}
		}
		if (best != null && (target == null || mode() == Mode.PATROL)) {
			target = best.getUUID();
			setMode(Mode.CIRCLE);
		}
		if (best == null && target != null && mode() == Mode.CIRCLE && !stillLight && modeTicks > CIRCLE_TICKS / 2) {
			target = null; // lost: they kept still, or went up past the line
			setMode(Mode.PATROL);
		}
	}

	/** Moved enough in half a second to count: across, or diving; floating up on its own does not. */
	static boolean moved(Vec3 was, Vec3 now) {
		double dx = now.x - was.x, dz = now.z - was.z, dy = now.y - was.y;
		return dx * dx + dz * dz > 0.25 || dy < -0.5;
	}

	private static boolean holdsLight(Player player) {
		return FlashlightItem.isLit(player.getMainHandItem()) || FlashlightItem.isLit(player.getOffhandItem());
	}

	/** In a narrow place: rock or hull close on both sides along either axis, or over the head. */
	static boolean sheltered(ServerLevel level, BlockPos at) {
		BlockPos head = at.above();
		boolean x = solid(level, head.west()) && solid(level, head.east());
		boolean z = solid(level, head.north()) && solid(level, head.south());
		return x || z;
	}

	private static boolean solid(ServerLevel level, BlockPos pos) {
		return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
	}

	private void patrol() {
		if (goal == null || position().distanceTo(goal) < 4 || modeTicks % 400 == 399) {
			double a = random.nextDouble() * Math.PI * 2;
			goal = position().add(Math.cos(a) * 32, (random.nextDouble() - 0.5) * 12, Math.sin(a) * 32);
		}
		steer(goal, CRUISE, TURN);
		if (horizontalCollision) goal = null;
	}

	private void circle(ServerPlayer prey) {
		circleAngle += 0.035;
		double r = 14;
		Vec3 at = prey.position().add(Math.cos(circleAngle) * r, 0, Math.sin(circleAngle) * r);
		steer(at, CIRCLE_SPEED, TURN);
	}

	private void roar(ServerLevel level) {
		setMode(Mode.ROAR);
		playSound(SoundEvents.WARDEN_ROAR, 6.0F, 0.35F);
		for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(40))) {
			player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0, false, false, false));
			player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1, false, false, false));
		}
	}

	private void bite(ServerLevel level, ServerPlayer prey) {
		biteCooldown = 40;
		level.broadcastEntityEvent(this, EVENT_BITE);
		playSound(SoundEvents.EVOKER_FANGS_ATTACK, 3.0F, 0.3F);
		prey.hurtServer(level, damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
		setMode(Mode.CIRCLE); // it overshoots and comes round again
	}

	/** Swims toward {@code to} at {@code speed}, turning at most {@code turn} radians a tick. */
	private void steer(@Nullable Vec3 to, double speed, float turn) {
		if (to == null) return;
		Vec3 want = to.subtract(position());
		if (want.lengthSqr() < 1.0E-4) return;
		want = want.normalize();
		Vec3 now = getDeltaMovement().lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(getXRot(), getYRot()) : getDeltaMovement().normalize();
		double dot = Mth.clamp(now.dot(want), -1.0, 1.0);
		double angle = Math.acos(dot);
		Vec3 dir = angle <= turn ? want : now.scale(Math.sin(angle - turn)).add(want.scale(Math.sin(turn))).scale(1 / Math.sin(angle));
		if (!Double.isFinite(dir.x)) dir = want;
		Vec3 v = dir.normalize().scale(speed);
		setDeltaMovement(v);
		float yaw = (float) (Mth.atan2(v.z, v.x) * Mth.RAD_TO_DEG) - 90.0F;
		setYRot(yaw);
		yBodyRot = yaw;
		yHeadRot = yaw;
		setXRot((float) (-Mth.atan2(v.y, v.horizontalDistance()) * Mth.RAD_TO_DEG));
	}

	private void keepUnderThePact() {
		double top = PACT_Y - 1 - getBbHeight();
		Vec3 v = getDeltaMovement();
		if (getY() > top && v.y > 0) setDeltaMovement(v.x, -0.05, v.z);
		if (getY() < 2 && v.y < 0) setDeltaMovement(v.x, 0.05, v.z);
	}

	/** Tar threads off its skin as it goes; moving fast, it heaves the flat sea far above (the only swell there is). */
	private void wake(ServerLevel level) {
		double speed = getDeltaMovement().length();
		Vec3 back = Vec3.directionFromRotation(getXRot(), getYRot()).scale(-1);
		if (tickCount % 4 == 0) {
			Vec3 at = position().add(back.scale(6 + random.nextInt(30))).add(0, 1.5, 0);
			level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 3, 0.8, 0.8, 0.8, 0.01);
		}
		if (speed > 0.3 && tickCount % 10 == 0) {
			// the water's top: the motion-blocking heightmap stops on water
			double sy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ()) + 0.1;
			for (int i = 0; i < 6; i++) {
				Vec3 at = position().add(back.scale(i * 5));
				level.sendParticles(ParticleTypes.SPLASH, at.x, sy, at.z, 18, 2.5, 0.1, 2.5, 0.2);
				level.sendParticles(ParticleTypes.BUBBLE, at.x, sy - 1, at.z, 6, 2.0, 0.4, 2.0, 0.05);
			}
			if (tickCount % 40 == 0) level.playSound(null, getX(), sy, getZ(), SoundEvents.AMBIENT_UNDERWATER_LOOP_ADDITIONS_RARE, SoundSource.HOSTILE, 4.0F, 0.5F);
		}
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_BITE) {
			biteAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}
}
