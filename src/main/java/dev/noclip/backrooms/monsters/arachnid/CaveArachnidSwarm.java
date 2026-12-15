package dev.noclip.backrooms.monsters.arachnid;

import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.Tuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 8 General Arachnid Swarm (Wikidot Level 8 "Arachnids"):
 * A scurrying ground cluster of small cave spiders, engorged blood-ticks, and pale mites.
 * Replaces the invisible narrow-passage leg-climbing event via {@link #attachFromHappening} and also populates
 * Level 8 spider nest caverns.
 * <p>Detach options (2A): run &gt;4 blocks away, step into water, or crouch &amp; brush off with an empty hand.
 */
public class CaveArachnidSwarm extends Monster {
	public static final String HAPPENING_TAG = "noclip_backrooms.l8_happening_swarm";
	public static final double RUN_OFF_DIST = 4.0;
	public static final int BRUSH_TICKS = 20;
	private static final double ATTACH_REACH = 1.6, CHASE_REACH = 10.0;
	private static final int HAPPENING_BITE_AT = 55;
	private static final int FIRST_BITE = 45, BITE_EVERY = 50;

	private static final EntityDataAccessor<Integer> DATA_HOST =
			SynchedEntityData.defineId(CaveArachnidSwarm.class, EntityDataSerializers.INT);

	private @Nullable Vec3 clingOrigin;
	private @Nullable AABB nestHome;
	private boolean nativeNest, fromHappening, happeningResolved;
	private int clingTicks, brushTicks, calmTicks, provokedTicks, idleDiscardTicks;
	private long clingStartGameTime;

	public CaveArachnidSwarm(EntityType<? extends CaveArachnidSwarm> type, Level level) {
		super(type, level);
		xpReward = 2;
		setPathfindingMalus(PathType.WATER, -1.0F);
		setPathfindingMalus(PathType.WATER_BORDER, 8.0F);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, Tuning.hp(8))
				.add(Attributes.ATTACK_DAMAGE, 1.5)
				.add(Attributes.MOVEMENT_SPEED, 0.28)
				.add(Attributes.FOLLOW_RANGE, 16.0)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	/** Spawns a swarm on a player's calves when a narrow-passage leg event triggers. */
	public static @Nullable CaveArachnidSwarm attachFromHappening(ServerPlayer player) {
		ServerLevel level = player.level();
		CaveArachnidSwarm swarm = Monsters.CAVE_ARACHNID_SWARM.create(level, EntitySpawnReason.EVENT);
		if (swarm == null) return null;
		swarm.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0.0F);
		swarm.fromHappening = true;
		level.addFreshEntity(swarm);
		swarm.addTag(HAPPENING_TAG);
		swarm.latchOnto(player, "message.noclip_backrooms.l8_legs");
		return swarm;
	}

	/** Pure test helper for option 2A: running &gt;4 blocks, entering water, or brushing off removes the swarm. */
	public static boolean shouldDetach(double movedDistance, boolean inWater, int brushTicks) {
		return inWater || movedDistance > RUN_OFF_DIST || brushTicks >= BRUSH_TICKS;
	}

	static boolean isEntityInWater(@Nullable LivingEntity entity) {
		if (entity == null) return false;
		if (entity.isInWater() || entity.isUnderWater()) return true;
		BlockPos mid = BlockPos.containing(entity.getBoundingBox().getCenter());
		BlockPos feet = entity.blockPosition();
		return isWaterBlock(entity.level().getBlockState(mid)) || isWaterBlock(entity.level().getBlockState(feet));
	}

	private static boolean isWaterBlock(BlockState state) {
		if (state.is(Blocks.WATER)) return true;
		return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("still_water");
	}

	public void setNestHome(AABB bounds) {
		this.nestHome = bounds;
		this.nativeNest = true;
	}

	public boolean isClinging() {
		return entityData.get(DATA_HOST) != 0;
	}

	public @Nullable Player host() {
		int id = entityData.get(DATA_HOST);
		return id != 0 && level().getEntity(id) instanceof Player player ? player : null;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_HOST, 0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.85));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
	}

	@Override
	public void makeStuckInBlock(BlockState state, Vec3 motionMultiplier) {
		if (state.is(Blocks.COBWEB)) return;
		super.makeStuckInBlock(state, motionMultiplier);
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return !nativeNest && super.removeWhenFarAway(distanceToClosestPlayer);
	}

	@Override
	public void tick() {
		super.tick();
		Player host = host();
		noPhysics = host != null;
		if (host == null) return;
		setPos(host.getX(), host.getY(), host.getZ());
		setDeltaMovement(Vec3.ZERO);
		setYRot(host.yBodyRot);
		yBodyRot = host.yBodyRot;
		yHeadRot = host.yBodyRot;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (calmTicks > 0) calmTicks--;
		if (provokedTicks > 0) provokedTicks--;

		if (isClinging()) {
			tickClinging(level);
			return;
		}

		if (fromHappening) {
			idleDiscardTicks++;
			if (idleDiscardTicks >= 200) discard();
			return;
		}

		if (isEntityInWater(this)) {
			calmTicks = Math.max(calmTicks, 60);
			return;
		}

		if (nativeNest && nestHome != null && tickCount % 20 == 0 && !nestHome.inflate(2.0).contains(position())) {
			Vec3 center = nestHome.getCenter();
			getNavigation().moveTo(center.x, blockPosition().getY(), center.z, 1.15);
		}

		if (calmTicks > 0) return;

		double scan = provokedTicks > 0 ? CHASE_REACH : 7.0;
		Player near = level.getNearestPlayer(this, scan);
		if (near == null || near.isCreative() || near.isSpectator() || !near.isAlive() || isEntityInWater(near)) return;

		if (distanceToSqr(near) <= ATTACH_REACH * ATTACH_REACH && !alreadyClimbed(level, near)) {
			latchOnto(near, "message.noclip_backrooms.cave_arachnid_swarm.clinging");
		} else if (tickCount % 6 == 0) {
			getNavigation().moveTo(near, provokedTicks > 0 ? 1.25 : 1.05);
		}
	}

	private boolean alreadyClimbed(ServerLevel level, Player player) {
		return !level.getEntitiesOfClass(CaveArachnidSwarm.class, player.getBoundingBox().inflate(1.5),
				other -> other.entityData.get(DATA_HOST) == player.getId()).isEmpty();
	}

	private void latchOnto(Player player, String messageKey) {
		getNavigation().stop();
		entityData.set(DATA_HOST, player.getId());
		clingOrigin = player.position();
		clingStartGameTime = level().getGameTime();
		happeningResolved = false;
		clingTicks = 0;
		brushTicks = 0;
		idleDiscardTicks = 0;
		level().playSound(null, player.blockPosition(), Monsters.CAVE_ARACHNID_SWARM_SCUTTLE, SoundSource.HOSTILE, 0.75F, 1.35F);
		if (player instanceof ServerPlayer sp) {
			sp.sendOverlayMessage(Component.translatable(messageKey));
		}
	}

	/** Lag-proof backup resolution called either from entity AI step or Level8Happenings' PlayerTicks deadline. */
	public void resolveHappeningTimeout(ServerPlayer host) {
		if (happeningResolved || !fromHappening || !isClinging() || !(level() instanceof ServerLevel level)) return;
		happeningResolved = true;
		boolean inWater = isEntityInWater(host);
		double moved = clingOrigin != null ? host.position().distanceTo(clingOrigin) : 0.0;
		if (shouldDetach(moved, inWater, brushTicks)) {
			detachAndNotify(host, inWater);
			return;
		}
		if (host.hurtServer(level, damageSources().mobAttack(this), 1.0F)) {
			host.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0));
			playSound(Monsters.CAVE_ARACHNID_SWARM_BITE, 0.85F, 1.15F);
			host.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l8_legs.bite"));
		}
		release(host, 200);
	}

	private void detachAndNotify(Player host, boolean inWater) {
		String key = inWater
				? "message.noclip_backrooms.cave_arachnid_swarm.water_off"
				: brushTicks >= BRUSH_TICKS
						? "message.noclip_backrooms.cave_arachnid_swarm.brushed"
						: "message.noclip_backrooms.l8_legs.off";
		release(host, inWater ? 240 : 180);
		if (host instanceof ServerPlayer sp) {
			sp.sendOverlayMessage(Component.translatable(key));
		}
	}

	private void tickClinging(ServerLevel level) {
		Player host = host();
		if (host == null || !host.isAlive() || host.isCreative() || host.isSpectator()) {
			happeningResolved = true;
			release(null, 140);
			return;
		}

		boolean inWater = isEntityInWater(host);
		double moved = clingOrigin != null ? host.position().distanceTo(clingOrigin) : 0.0;
		if (host.isShiftKeyDown() && host.getMainHandItem().isEmpty()) {
			brushTicks += host.swinging ? 5 : 1;
		} else {
			brushTicks = Math.max(0, brushTicks - 1);
		}

		if (shouldDetach(moved, inWater, brushTicks)) {
			happeningResolved = true;
			detachAndNotify(host, inWater);
			return;
		}

		clingTicks++;
		if (fromHappening) {
			if (!happeningResolved
					&& (clingTicks >= HAPPENING_BITE_AT || level.getGameTime() - clingStartGameTime >= HAPPENING_BITE_AT)
					&& host instanceof ServerPlayer sp) {
				resolveHappeningTimeout(sp);
			}
			return;
		}

		if (clingTicks >= FIRST_BITE && (clingTicks - FIRST_BITE) % BITE_EVERY == 0) {
			if (host.hurtServer(level, damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE))) {
				host.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0));
				host.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
				playSound(Monsters.CAVE_ARACHNID_SWARM_BITE, 0.8F, 1.1F);
			}
		}
	}

	private void release(@Nullable Player host, int calm) {
		entityData.set(DATA_HOST, 0);
		noPhysics = false;
		clingOrigin = null;
		clingTicks = 0;
		brushTicks = 0;
		calmTicks = calm;
		if (host != null && level() instanceof ServerLevel sl) {
			sl.playSound(null, host.blockPosition(), Monsters.CAVE_ARACHNID_SWARM_SCUTTLE, SoundSource.HOSTILE, 0.65F, 1.5F);
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && source.getEntity() instanceof Player) provokedTicks = 120;
		return hurt;
	}

	@Override
	public boolean isPickable() {
		return !isClinging() && super.isPickable();
	}

	@Override
	public boolean isPushable() {
		return !isClinging() && super.isPushable();
	}

	@Override
	protected void pushEntities() {
		if (!isClinging()) super.pushEntities();
	}

	@Override
	protected void doPush(Entity other) {
		if (!isClinging()) super.doPush(other);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.CAVE_ARACHNID_SWARM_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.CAVE_ARACHNID_SWARM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.CAVE_ARACHNID_SWARM_DEATH;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("NativeNest", nativeNest);
		output.putBoolean("FromHappening", fromHappening);
		if (nestHome != null) {
			output.putDouble("NestMinX", nestHome.minX);
			output.putDouble("NestMinY", nestHome.minY);
			output.putDouble("NestMinZ", nestHome.minZ);
			output.putDouble("NestMaxX", nestHome.maxX);
			output.putDouble("NestMaxY", nestHome.maxY);
			output.putDouble("NestMaxZ", nestHome.maxZ);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		nativeNest = input.getBooleanOr("NativeNest", false);
		fromHappening = input.getBooleanOr("FromHappening", false);
		if (input.getDoubleOr("NestMaxX", Double.NaN) > -1.0E8) {
			double minX = input.getDoubleOr("NestMinX", 0);
			double minY = input.getDoubleOr("NestMinY", 0);
			double minZ = input.getDoubleOr("NestMinZ", 0);
			double maxX = input.getDoubleOr("NestMaxX", 0);
			double maxY = input.getDoubleOr("NestMaxY", 0);
			double maxZ = input.getDoubleOr("NestMaxZ", 0);
			if (maxX > minX && maxZ > minZ) {
				nestHome = new AABB(minX, minY, minZ, maxX, maxY, maxZ);
			}
		}
	}
}
