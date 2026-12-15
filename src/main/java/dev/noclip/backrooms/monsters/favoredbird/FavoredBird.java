package dev.noclip.backrooms.monsters.favoredbird;

import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.Tuning;
import dev.noclip.backrooms.monsters.deathmoth.Deathmoth;
import dev.noclip.backrooms.monsters.mothbrood.MothLarva;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Entity 37 - Favored Bird (受眷鳥, Curabis natans):
 * Large hovering brown bird-like entity buoyed aloft by a glowing lime-green gel dorsal float sac
 * (Wikidot Entity 37 / Neo Moville ecosystem).
 * <ul>
 *   <li>Buoyant hover: gravity-free suspension 2–3.5 blocks above cavern rock or pools, propelled gently by
 *       short featherless paddle forelimbs.</li>
 *   <li>Deathmoth specialist (choice 2B): extends and sways its bioluminescent lime-green tongue to draw both
 *       Moth Larvae and Female Deathmoths close, then lunges forward with razor-sharp hooked talons.</li>
 *   <li>Gentle temperament &amp; peaceful gel harvest (choice 3A): avoids close humans unless attacked; holding an
 *       empty Glass Bottle and right-clicking collects bottled {@link CurabiturGel} without angering it.</li>
 * </ul>
 */
public class FavoredBird extends PathfinderMob {
	public static final int STATE_HOVER = 0;
	public static final int STATE_LURE = 1;
	public static final int STATE_STRIKE = 2;
	public static final int STATE_AVOID = 3;

	public static final int HARVEST_COOLDOWN_TICKS = 20 * 300;
	private static final double AVOID_RADIUS = 4.5;
	private static final double HUNT_RANGE = 18.0;
	private static final double LURE_PULL_RANGE = 12.0;

	private static final byte EVENT_STRIKE = 4;
	private static final int STRIKE_TICKS = 14;
	private static final int STRIKE_HIT_AT = 6;

	private static final EntityDataAccessor<Integer> DATA_STATE =
			SynchedEntityData.defineId(FavoredBird.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_FEMALE =
			SynchedEntityData.defineId(FavoredBird.class, EntityDataSerializers.BOOLEAN);

	public final AnimationState strikeAnimation = new AnimationState();

	private int harvestCooldown;
	private int strikeTimer = -1;
	private int strikeCooldown;
	private int avoidTicks;
	private @Nullable LivingEntity strikeTarget;

	public FavoredBird(EntityType<? extends FavoredBird> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, Tuning.hp(24))
				.add(Attributes.ATTACK_DAMAGE, 7.0)
				.add(Attributes.MOVEMENT_SPEED, 0.24)
				.add(Attributes.FOLLOW_RANGE, 22.0)
				.add(Attributes.ARMOR, 2.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_HOVER);
		builder.define(DATA_FEMALE, true);
	}

	public int aiState() {
		return entityData.get(DATA_STATE);
	}

	private void setAiState(int state) {
		entityData.set(DATA_STATE, state);
	}

	public boolean isFemale() {
		return entityData.get(DATA_FEMALE);
	}

	public void setFemale(boolean female) {
		entityData.set(DATA_FEMALE, female);
	}

	public int harvestCooldown() {
		return harvestCooldown;
	}

	/** Pure helper tested directly: returns true when dorsal float-sac gel is replenished for bottling. */
	public static boolean canHarvestGel(int cooldownTicks) {
		return cooldownTicks <= 0;
	}

	/** Pure helper tested directly: calm Favored Birds politely keep distance from close wanderers. */
	public static boolean shouldAvoidPlayer(double distSqr, boolean provoked) {
		return !provoked && distSqr <= AVOID_RADIUS * AVOID_RADIUS;
	}

	/** Choice 2B: actively lures and impales both MothLarva and Deathmoth prey. */
	public static boolean isPreyTarget(@Nullable LivingEntity entity) {
		return entity != null && entity.isAlive() && (entity instanceof Deathmoth || entity instanceof MothLarva);
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
		// Lighter-than-air float sac suspends the bird without falling.
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new FavoredBirdFloatGoal(this));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
	}

	/** Peaceful right-click collection of glowing Curabitur Gel into an empty Glass Bottle (choice 3A). */
	public boolean harvestGel(ServerLevel server, Player player, InteractionHand hand) {
		if (!canHarvestGel(harvestCooldown)) {
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.favored_bird.harvest_cooldown"));
			return false;
		}
		ItemStack stack = player.getItemInHand(hand);
		if (!player.getAbilities().instabuild && stack.is(Items.GLASS_BOTTLE)) {
			stack.shrink(1);
		}
		ItemStack gel = new ItemStack(Monsters.CURABITUR_GEL);
		if (!player.getInventory().add(gel)) {
			player.drop(gel, false);
		}
		harvestCooldown = HARVEST_COOLDOWN_TICKS;
		avoidTicks = 60;
		playSound(SoundEvents.BOTTLE_FILL, 0.9F, 1.15F);
		server.sendParticles(CurabiturGel.LIME_DUST, getX(), getY() + 0.65, getZ(), 12, 0.3, 0.25, 0.3, 0.02);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.favored_bird.harvested"));
		return true;
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		ItemStack stack = player.getItemInHand(hand);
		if (stack.is(Items.GLASS_BOTTLE)) {
			if (level() instanceof ServerLevel server) {
				harvestGel(server, player, hand);
			}
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (harvestCooldown > 0) harvestCooldown--;
		if (avoidTicks > 0) avoidTicks--;

		// Maintain buoyant hover height smoothly above solid ground and well clear of ceilings
		maintainHoverAltitude(level);

		// Keep current target valid, or scan for Deathmoth / MothLarva prey nearby
		LivingEntity target = getTarget();
		if (target != null && !target.isAlive()) {
			setTarget(null);
			target = null;
		}
		if (target instanceof Player p && (p.isCreative() || p.isSpectator())) {
			setTarget(null);
			target = null;
		}
		if (target == null && tickCount % 8 == 0) {
			LivingEntity prey = findNearestMothPrey(level);
			if (prey != null) {
				setTarget(prey);
				target = prey;
			}
		}

		// Lure glow particles + gentle attraction draw when luring moth prey
		if (target != null && isPreyTarget(target) && strikeTimer < 0) {
			double d2 = distanceToSqr(target);
			if (tickCount % 6 == 0) {
				Vec3 look = getLookAngle();
				level.sendParticles(CurabiturGel.LIME_DUST,
						getX() + look.x * 0.55, getEyeY() - 0.05, getZ() + look.z * 0.55,
						3, 0.12, 0.08, 0.12, 0.01);
			}
			if (d2 <= LURE_PULL_RANGE * LURE_PULL_RANGE && d2 > 5.0 && tickCount % 5 == 0) {
				Vec3 pull = position().subtract(target.position());
				Vec3 dir = pull.lengthSqr() > 1.0E-4 ? pull.normalize() : Vec3.ZERO;
				target.push(dir.x * 0.06, dir.y * 0.03, dir.z * 0.06);
			}
		}

		// Active hooked-talon strike timer
		if (strikeTimer >= 0) {
			strikeTimer++;
			if (strikeTarget != null && strikeTarget.isAlive()) {
				getLookControl().setLookAt(strikeTarget, 45.0F, 45.0F);
				if (strikeTimer == STRIKE_HIT_AT && distanceToSqr(strikeTarget) <= 13.5) {
					float bonus = isPreyTarget(strikeTarget) ? 6.0F : 0.0F;
					strikeTarget.hurtServer(level, level.damageSources().mobAttack(this), 7.0F + bonus);
				}
			}
			if (strikeTimer >= STRIKE_TICKS) {
				strikeTimer = -1;
				strikeTarget = null;
				strikeCooldown = tickCount + 16;
			}
		}

		// Sync visible client state
		if (strikeTimer >= 0) {
			setAiState(STATE_STRIKE);
		} else if (target != null && isPreyTarget(target)) {
			setAiState(STATE_LURE);
		} else if (avoidTicks > 0 || (target == null && isPlayerTooClose(level))) {
			setAiState(STATE_AVOID);
		} else {
			setAiState(STATE_HOVER);
		}
	}

	private boolean isPlayerTooClose(ServerLevel level) {
		Player near = level.getNearestPlayer(this, AVOID_RADIUS);
		return near != null && !near.isSpectator() && shouldAvoidPlayer(distanceToSqr(near), false);
	}

	private @Nullable LivingEntity findNearestMothPrey(ServerLevel level) {
		List<LivingEntity> list = level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(HUNT_RANGE),
				FavoredBird::isPreyTarget);
		LivingEntity best = null;
		double bestD2 = HUNT_RANGE * HUNT_RANGE;
		for (LivingEntity e : list) {
			double d2 = distanceToSqr(e);
			if (d2 < bestD2 && hasLineOfSight(e)) {
				bestD2 = d2;
				best = e;
			}
		}
		return best;
	}

	private void maintainHoverAltitude(ServerLevel level) {
		BlockPos pos = blockPosition();
		int groundY = pos.getY() - 8;
		for (int dy = 0; dy <= 8; dy++) {
			BlockPos check = pos.below(dy);
			if (!level.getBlockState(check).getCollisionShape(level, check).isEmpty()
					|| !level.getFluidState(check).isEmpty()) {
				groundY = check.getY() + 1;
				break;
			}
		}
		int ceilingY = pos.getY() + 8;
		for (int dy = 1; dy <= 8; dy++) {
			BlockPos check = pos.above(dy);
			if (!level.getBlockState(check).getCollisionShape(level, check).isEmpty()) {
				ceilingY = check.getY();
				break;
			}
		}
		double desiredY = Math.min(ceilingY - 1.6, groundY + 2.4 + 0.35 * Math.sin(tickCount * 0.05 + getId()));
		double vy = (desiredY - getY()) * 0.10;
		vy = Math.max(-0.14, Math.min(0.14, vy));
		Vec3 vel = getDeltaMovement();
		setDeltaMovement(vel.x * 0.88, vel.y * 0.45 + vy, vel.z * 0.88);
	}

	void startStrike(LivingEntity target) {
		strikeTarget = target;
		strikeTimer = 0;
		level().broadcastEntityEvent(this, EVENT_STRIKE);
		playSound(Monsters.FAVORED_BIRD_STRIKE, 1.0F, 1.0F);
	}

	boolean canStrike() {
		return strikeTimer < 0 && tickCount >= strikeCooldown;
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_STRIKE) {
			strikeAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Female", isFemale());
		output.putInt("HarvestCooldown", harvestCooldown);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		setFemale(input.getBooleanOr("Female", true));
		harvestCooldown = Math.max(0, input.getIntOr("HarvestCooldown", 0));
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return aiState() == STATE_LURE ? Monsters.FAVORED_BIRD_LURE : Monsters.FAVORED_BIRD_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.FAVORED_BIRD_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.FAVORED_BIRD_DEATH;
	}

	/** Gently glides airborne toward moth prey (or provoked attackers) and drifts aside from close wanderers. */
	private static final class FavoredBirdFloatGoal extends Goal {
		private final FavoredBird bird;
		private int wanderTicks;
		private Vec3 wanderDir = Vec3.ZERO;

		FavoredBirdFloatGoal(FavoredBird bird) {
			this.bird = bird;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return true;
		}

		@Override
		public void tick() {
			LivingEntity target = bird.getTarget();
			if (target != null && target.isAlive()) {
				bird.getLookControl().setLookAt(target, 35.0F, 35.0F);
				Vec3 to = target.getEyePosition().subtract(bird.getEyePosition());
				double dist = to.length();
				if (dist <= 3.3 && bird.canStrike()) {
					bird.startStrike(target);
					return;
				}
				if (isPreyTarget(target) && dist <= 9.0) {
					// Hover patiently while swaying its glowing tongue so the moth swims/flies toward the claws
					Vec3 v = bird.getDeltaMovement();
					bird.setDeltaMovement(v.x * 0.75, v.y, v.z * 0.75);
				} else if (dist > 2.2) {
					Vec3 dir = to.normalize();
					double speed = isPreyTarget(target) ? 0.032 : 0.055;
					Vec3 v = bird.getDeltaMovement();
					bird.setDeltaMovement(v.x * 0.75 + dir.x * speed, v.y + dir.y * 0.04, v.z * 0.75 + dir.z * speed);
				}
				return;
			}

			// Calm floating: politely drift away from very close non-provoked players
			if (bird.level() instanceof ServerLevel server) {
				Player near = server.getNearestPlayer(bird, AVOID_RADIUS);
				if (near != null && !near.isSpectator() && !near.isCreative()) {
					Vec3 away = bird.position().subtract(near.position());
					Vec3 horiz = new Vec3(away.x, 0.0, away.z);
					if (horiz.lengthSqr() > 1.0E-4) {
						Vec3 dir = horiz.normalize();
						Vec3 v = bird.getDeltaMovement();
						bird.setDeltaMovement(v.x * 0.75 + dir.x * 0.06, v.y, v.z * 0.75 + dir.z * 0.06);
						bird.setYRot((float) Math.toDegrees(Math.atan2(-dir.x, dir.z)));
						return;
					}
				}
			}

			// Occasional tiny featherless-paddle drift
			if (--wanderTicks <= 0) {
				wanderTicks = 70 + bird.random.nextInt(90);
				if (bird.random.nextFloat() < 0.45F) {
					double ang = bird.random.nextDouble() * Math.PI * 2.0;
					wanderDir = new Vec3(Math.cos(ang), 0.0, Math.sin(ang));
				} else {
					wanderDir = Vec3.ZERO;
				}
			}
			if (wanderDir.lengthSqr() > 0.01) {
				Vec3 v = bird.getDeltaMovement();
				bird.setDeltaMovement(v.x * 0.8 + wanderDir.x * 0.025, v.y, v.z * 0.8 + wanderDir.z * 0.025);
				bird.setYRot((float) Math.toDegrees(Math.atan2(-wanderDir.x, wanderDir.z)));
			}
		}
	}
}
