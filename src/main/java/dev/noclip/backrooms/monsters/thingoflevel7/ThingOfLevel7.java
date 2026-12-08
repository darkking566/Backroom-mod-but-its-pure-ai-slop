package dev.noclip.backrooms.monsters.thingoflevel7;

import dev.noclip.backrooms.level0.FlashlightItem;
import dev.noclip.backrooms.level7.Level7Sounds;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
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
 * <p>It feels every stir in its water: it always knows where each diver in the sea under the pact line is, however far
 * or still. Each one slowly raises its interest, and it drifts nearer the most interesting one as that rises (racing to
 * catch up when far); being seen (old:entity-20: a moving diver with a light from 48 blocks, without one from 16, a still
 * one only at 4; sheltered in a narrow place, half that) raises it much faster. Interest full, it hunts: circles like a
 * shark first, then lets out a long low call (the last warning: the view shakes and you slow), then charges in a straight
 * line that turns badly. Only the pact line ({@link #PACT_Y}) lets a diver go at once; out of the water it waits
 * {@link #DRY_TICKS} before giving up, and the interest stays. A burning flare is moving light, and it turns to bite that
 * for a while instead ({@link #lure}).
 */
public class ThingOfLevel7 extends Monster {
	/** The pact with Tiny: it never comes up into the twilight band. */
	public static final int PACT_Y = -72; // = Level7Layout.TWILIGHT_MIN_Y
	static final double SEE_LIT = 48, SEE_DARK = 16, SEE_STILL = 4;
	static final int CIRCLE_TICKS = 70, ROAR_TICKS = 30, CHARGE_TICKS = 70, LURE_MIN = 240, LURE_MAX = 360;
	static final double CRUISE = 0.28, CIRCLE_SPEED = 0.45, CHARGE_SPEED = 1.05;
	/** Most it can turn each tick (radians) while charging, otherwise, and while roaring nearly in place: slow, it is huge. */
	static final float CHARGE_TURN = 0.025F, TURN = 0.045F, ROAR_TURN = 0.02F;
	static final int ALONE_TICKS = 1200;
	/** Interest, raised every half second: by being in its water, much more by being seen; full means the hunt. */
	static final int INTEREST_MAX = 100, INTEREST_DECAY = 1, DRY_TICKS = 200;
	static final double STALK_SPEED = 0.2, CATCH_UP_SPEED = 0.6, STALK_FAR = 40, STALK_NEAR = 16;
	private static final byte EVENT_BITE = 4;

	public enum Mode { PATROL, CIRCLE, ROAR, CHARGE, LURED, STALK }

	private static final EntityDataAccessor<Byte> DATA_MODE = SynchedEntityData.defineId(ThingOfLevel7.class, EntityDataSerializers.BYTE);

	public static final int SPINE_COUNT = 23;
	private static final double FIRST_SEG_DIST = 4.0;
	private static final double SEG_STEP = 9.0;
	private static final double MAX_BEND_RAD = 0.26;
	private static final double COS_MAX_BEND = Math.cos(MAX_BEND_RAD);
	private static final double SIN_MAX_BEND = Math.sin(MAX_BEND_RAD);

	public final AnimationState biteAnimation = new AnimationState();

	// Client-only 3D world-space spine trail (index 0 = head, 1..23 = Seg_0..Seg_22)
	private final double[] trailX = new double[SPINE_COUNT + 1];
	private final double[] trailY = new double[SPINE_COUNT + 1];
	private final double[] trailZ = new double[SPINE_COUNT + 1];
	private final double[] prevTrailX = new double[SPINE_COUNT + 1];
	private final double[] prevTrailY = new double[SPINE_COUNT + 1];
	private final double[] prevTrailZ = new double[SPINE_COUNT + 1];
	private boolean trailInit;

	private final Map<UUID, Vec3> lastSeenAt = new HashMap<>();
	private final Map<UUID, Integer> interest = new HashMap<>();
	private @Nullable UUID target, stalked;
	private @Nullable Vec3 goal, lure;
	private int modeTicks, alone, biteCooldown, dry;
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

	public int interest(UUID player) {
		return interest.getOrDefault(player, 0);
	}

	/** Half a second's interest: a little for sharing its water, much more for being seen. */
	static int interestGain(boolean seen) {
		return seen ? 7 : 1;
	}

	/** A flare burning at {@code at}: if it is in reach it turns to bite the light for 12 to 18 seconds. */
	public boolean lure(Vec3 at) {
		if (at.distanceTo(position()) > 64) return false;
		lure = new Vec3(at.x, Math.min(at.y, PACT_Y - 4.0), at.z);
		target = stalked = null;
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
		if (source.getEntity() instanceof ServerPlayer player) interest.put(player.getUUID(), INTEREST_MAX);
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
		alone = level.getNearestPlayer(this, 96) == null && level.players().stream().noneMatch(this::inItsWater) ? alone + 1 : 0;
		if (alone > ALONE_TICKS) {
			discard();
			return;
		}
		if (tickCount % 10 == 0 && mode() != Mode.LURED) look(level);
		ServerPlayer prey = target == null ? null : level.getServer().getPlayerList().getPlayer(target);
		dry = prey != null && inItsWater(prey) ? 0 : dry + 1;
		if (prey != null && (!prey.isAlive() || prey.level() != level || prey.isSpectator() || prey.isCreative()
				|| prey.getY() >= PACT_Y || dry > DRY_TICKS)) prey = null; // past the line at once; out of the water, it waits a while
		if (prey == null && mode() != Mode.PATROL && mode() != Mode.LURED && mode() != Mode.STALK) {
			target = null;
			setMode(Mode.PATROL);
		}
		switch (mode()) {
			case PATROL -> patrol();
			case STALK -> {
				ServerPlayer stalk = stalked == null ? null : level.getServer().getPlayerList().getPlayer(stalked);
				if (stalk != null && inItsWater(stalk)) stalk(stalk);
				else {
					stalked = null;
					setMode(Mode.PATROL);
				}
			}
			case CIRCLE -> {
				circle(prey);
				if (modeTicks > CIRCLE_TICKS) roar(level);
			}
			case ROAR -> {
				steer(prey.position(), 0.05, ROAR_TURN);
				if (modeTicks > ROAR_TICKS) setMode(Mode.CHARGE);
			}
			case CHARGE -> {
				steer(prey.getEyePosition(), CHARGE_SPEED, CHARGE_TURN);
				if (biteCooldown == 0 && getBoundingBox().inflate(3.5).intersects(prey.getBoundingBox())) bite(level, prey);
				if (modeTicks > CHARGE_TICKS) setMode(Mode.CIRCLE);
			}
			case LURED -> {
				steer(lure, CHARGE_SPEED * 0.8, TURN);
				if (lure != null && position().distanceTo(lure) < 4 && biteCooldown == 0) {
					biteCooldown = 40;
					level.broadcastEntityEvent(this, EVENT_BITE);
					playSound(Level7Sounds.THING_SNAP, 2.5F, 0.9F);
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

	/** Every half second: who shares its water and who it sees; the most interesting is stalked, or hunted once full. */
	private void look(ServerLevel level) {
		ServerPlayer best = null;
		int bestInterest = 0;
		for (ServerPlayer player : level.players()) {
			UUID id = player.getUUID();
			Vec3 was = lastSeenAt.put(id, player.position());
			if (!inItsWater(player)) {
				interest.computeIfPresent(id, (k, v) -> v > INTEREST_DECAY ? v - INTEREST_DECAY : null);
				continue;
			}
			boolean moving = was != null && moved(was, player.position());
			boolean seen = player.distanceTo(this) <= seeRange(moving, holdsLight(player), sheltered(level, player.blockPosition()));
			int now = Math.min(INTEREST_MAX, interest(id) + interestGain(seen));
			interest.put(id, now);
			if (now > bestInterest) {
				best = player;
				bestInterest = now;
			}
		}
		if (target != null) return; // already hunting
		if (best == null) {
			stalked = null;
			if (mode() == Mode.STALK) setMode(Mode.PATROL);
		} else if (bestInterest >= INTEREST_MAX) {
			target = best.getUUID();
			stalked = null;
			setMode(Mode.CIRCLE);
		} else {
			stalked = best.getUUID();
			if (mode() != Mode.STALK) setMode(Mode.STALK);
		}
	}

	/** In its water: in the sea under the pact line, anywhere in the level. shortcut: no flood fill, so a flooded room behind a hatch counts too; fill water if that matters. */
	private boolean inItsWater(ServerPlayer player) {
		return player.isAlive() && !player.isSpectator() && !player.isCreative() && player.level() == level()
				&& player.getY() < PACT_Y && inWater(player);
	}

	/** Water at the feet or the eyes, read from the world: a server player's isInWater only updates when it ticks. */
	private static boolean inWater(Player player) {
		Level level = player.level();
		return level.getFluidState(player.blockPosition()).is(FluidTags.WATER)
				|| level.getFluidState(BlockPos.containing(player.getEyePosition())).is(FluidTags.WATER);
	}

	/** Drifts round the diver, the ring closing from 40 blocks to 16 as interest rises. */
	private void stalk(ServerPlayer prey) {
		double keep = Mth.lerp(interest(prey.getUUID()) / (double) INTEREST_MAX, STALK_FAR, STALK_NEAR);
		Vec3 off = position().subtract(prey.position());
		Vec3 to = off.lengthSqr() < 1.0E-4 ? prey.position() : prey.position().add(off.normalize().yRot(0.5F).scale(keep));
		steer(to, off.length() > STALK_FAR + 16 ? CATCH_UP_SPEED : STALK_SPEED, TURN);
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
		double r = 22;
		Vec3 at = prey.position().add(Math.cos(circleAngle) * r, 0, Math.sin(circleAngle) * r);
		steer(at, CIRCLE_SPEED, TURN);
	}

	private void roar(ServerLevel level) {
		setMode(Mode.ROAR);
		playSound(Level7Sounds.THING_ROAR, 5.0F, 0.95F);
		for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(40))) {
			player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0, false, false, false));
			player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1, false, false, false));
		}
	}

	private void bite(ServerLevel level, ServerPlayer prey) {
		biteCooldown = 40;
		level.broadcastEntityEvent(this, EVENT_BITE);
		playSound(Level7Sounds.THING_SNAP, 2.5F, 0.9F);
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
		double bottom = level().getMinY() + 8;
		Vec3 v = getDeltaMovement();
		if (getY() > top && v.y > 0) setDeltaMovement(v.x, -0.05, v.z);
		if (getY() < bottom && v.y < 0) setDeltaMovement(v.x, 0.05, v.z);
	}

	/** Tar threads off its skin as it goes; moving fast, it heaves the flat sea far above (the only swell there is). */
	private void wake(ServerLevel level) {
		double speed = getDeltaMovement().length();
		Vec3 back = Vec3.directionFromRotation(getXRot(), getYRot()).scale(-1);
		if (tickCount % 4 == 0) {
			Vec3 at = position().add(back.scale(12 + random.nextInt(190))).add(0, 2.5, 0);
			level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 4, 2.0, 2.0, 2.0, 0.01);
		}
		if (speed > 0.3 && tickCount % 10 == 0) {
			// the water's top: the motion-blocking heightmap stops on water
			double sy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ()) + 0.1;
			for (int i = 0; i < 8; i++) {
				Vec3 at = position().add(back.scale(i * 22));
				level.sendParticles(ParticleTypes.SPLASH, at.x, sy, at.z, 18, 2.5, 0.1, 2.5, 0.2);
				level.sendParticles(ParticleTypes.BUBBLE, at.x, sy - 1, at.z, 6, 2.0, 0.4, 2.0, 0.05);
			}
			if (tickCount % 40 == 0) level.playSound(null, getX(), sy, getZ(), Level7Sounds.THING_WAKE, SoundSource.HOSTILE, 4.0F, 0.95F);
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			updateSpineTrail();
		}
	}

	private void resetSpineTrail(double hx, double hy, double hz) {
		Vec3 back = Vec3.directionFromRotation(getXRot(), yBodyRot).scale(-1.0);
		trailX[0] = prevTrailX[0] = hx;
		trailY[0] = prevTrailY[0] = hy;
		trailZ[0] = prevTrailZ[0] = hz;
		double acc = 0.0;
		for (int i = 1; i <= SPINE_COUNT; i++) {
			acc += (i == 1) ? FIRST_SEG_DIST : SEG_STEP;
			trailX[i] = prevTrailX[i] = hx + back.x * acc;
			trailY[i] = prevTrailY[i] = hy + back.y * acc;
			trailZ[i] = prevTrailZ[i] = hz + back.z * acc;
		}
		trailInit = true;
	}

	private void updateSpineTrail() {
		double hx = getX(), hy = getY(), hz = getZ();
		if (!trailInit) {
			resetSpineTrail(hx, hy, hz);
			return;
		}
		double jx = hx - trailX[0], jy = hy - trailY[0], jz = hz - trailZ[0];
		if (jx * jx + jy * jy + jz * jz > 400.0) {
			resetSpineTrail(hx, hy, hz);
			return;
		}
		System.arraycopy(trailX, 0, prevTrailX, 0, SPINE_COUNT + 1);
		System.arraycopy(trailY, 0, prevTrailY, 0, SPINE_COUNT + 1);
		System.arraycopy(trailZ, 0, prevTrailZ, 0, SPINE_COUNT + 1);

		trailX[0] = hx;
		trailY[0] = hy;
		trailZ[0] = hz;

		Vec3 headBack = Vec3.directionFromRotation(getXRot(), yBodyRot).scale(-1.0);
		double prevDirX = headBack.x, prevDirY = headBack.y, prevDirZ = headBack.z;
		double maxStep = Math.sqrt(jx * jx + jy * jy + jz * jz) * 1.2 + 0.08;

		for (int i = 1; i <= SPINE_COUNT; i++) {
			double dist = (i == 1) ? FIRST_SEG_DIST : SEG_STEP;
			double dx = trailX[i] - trailX[i - 1];
			double dy = trailY[i] - trailY[i - 1];
			double dz = trailZ[i] - trailZ[i - 1];
			double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
			double dirX, dirY, dirZ;
			if (len > 1.0E-4) {
				dirX = dx / len;
				dirY = dy / len;
				dirZ = dz / len;
			} else {
				dirX = prevDirX;
				dirY = prevDirY;
				dirZ = prevDirZ;
			}

			// Gentle neck relaxation when hovering/rotating in place
			if (i == 1 && (jx * jx + jy * jy + jz * jz) < 0.002) {
				dirX = dirX * 0.92 + prevDirX * 0.08;
				dirY = dirY * 0.92 + prevDirY * 0.08;
				dirZ = dirZ * 0.92 + prevDirZ * 0.08;
				double rl = Math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);
				if (rl > 1.0E-4) {
					dirX /= rl; dirY /= rl; dirZ /= rl;
				}
			}

			// Limit sharp kinks between adjacent segments so the 116-block body bends smoothly like a real sea serpent
			double dot = dirX * prevDirX + dirY * prevDirY + dirZ * prevDirZ;
			if (dot < COS_MAX_BEND) {
				double px = dirX - dot * prevDirX;
				double py = dirY - dot * prevDirY;
				double pz = dirZ - dot * prevDirZ;
				double plen = Math.sqrt(px * px + py * py + pz * pz);
				if (plen > 1.0E-4) {
					dirX = prevDirX * COS_MAX_BEND + (px / plen) * SIN_MAX_BEND;
					dirY = prevDirY * COS_MAX_BEND + (py / plen) * SIN_MAX_BEND;
					dirZ = prevDirZ * COS_MAX_BEND + (pz / plen) * SIN_MAX_BEND;
				} else {
					dirX = prevDirX; dirY = prevDirY; dirZ = prevDirZ;
				}
			}

			double nx = trailX[i - 1] + dirX * dist;
			double ny = trailY[i - 1] + dirY * dist;
			double nz = trailZ[i - 1] + dirZ * dist;
			// The bend limit drags every later joint sideways when the head turns; no joint may outrun the head this tick
			double mx = nx - trailX[i], my = ny - trailY[i], mz = nz - trailZ[i];
			double move = Math.sqrt(mx * mx + my * my + mz * mz);
			if (move > maxStep) {
				double k = maxStep / move;
				nx = trailX[i] + mx * k;
				ny = trailY[i] + my * k;
				nz = trailZ[i] + mz * k;
			}
			trailX[i] = nx;
			trailY[i] = ny;
			trailZ[i] = nz;
			prevDirX = dirX;
			prevDirY = dirY;
			prevDirZ = dirZ;
		}
	}

	/** Copies the 23 interpolated spine joint positions relative to the interpolated head position. */
	public void sampleSpineRelative(float partialTick, float[] outX, float[] outY, float[] outZ) {
		double hx = Mth.lerp(partialTick, xo, getX());
		double hy = Mth.lerp(partialTick, yo, getY());
		double hz = Mth.lerp(partialTick, zo, getZ());
		if (!trailInit) {
			resetSpineTrail(hx, hy, hz);
		}
		for (int i = 0; i < SPINE_COUNT; i++) {
			double sx = Mth.lerp(partialTick, prevTrailX[i + 1], trailX[i + 1]);
			double sy = Mth.lerp(partialTick, prevTrailY[i + 1], trailY[i + 1]);
			double sz = Mth.lerp(partialTick, prevTrailZ[i + 1], trailZ[i + 1]);
			outX[i] = (float) (sx - hx);
			outY[i] = (float) (sy - hy);
			outZ[i] = (float) (sz - hz);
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
