package dev.noclip.backrooms.monsters.shadowsecretary;

import dev.noclip.backrooms.core.ServerState;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Shadow Secretary (影祕書):
 * A towering 3-block-tall void-black barefoot woman in a crisp white button-up shirt and black tie.
 * Extremely powerful yet completely non-hostile: she wanders quietly, ducks smoothly under 2-block-high
 * doorways, triggers multiple curious observation animations (including gently lifting nearby players
 * up into her arms to inspect them face-to-face), and dissolves into dark mist rather than fighting if struck.
 * Affection: she trails the player she last touched, soothes them while cradled (patting their back, sometimes
 * carrying them a few steps), crouches down when they crouch, pats their head, touches their cheek, hugs them
 * from behind when they stand still, crouches to hand over a small gift, walks over to comfort the hurt or
 * frightened, and waves goodbye when left behind. Clips: tools/shadow_secretary_affection.py.
 */
public class ShadowSecretary extends PathfinderMob {
	public static final int INTERACT_NONE = 0;
	public static final int INTERACT_LEAN = 1;
	public static final int INTERACT_WAVE = 2;
	public static final int INTERACT_CROUCH = 3;
	public static final int INTERACT_HOLD = 4;
	public static final int INTERACT_PAT = 5;
	public static final int INTERACT_CHEEK = 6;
	public static final int INTERACT_HUG = 7;
	public static final int INTERACT_GIFT = 8;

	// Player distances the affection clips were posed for (tools/shadow_secretary_affection.py PAT_D, CHEEK_D, HUG_D)
	public static final double PAT_DISTANCE = 0.9;
	public static final double CHEEK_DISTANCE = 0.95;
	public static final double HUG_DISTANCE = 0.45;
	private static final int PAT_TICKS = 96;     // head_pat 4.79s
	private static final int CHEEK_TICKS = 106;  // cheek_touch 5.29s
	private static final int GIFT_READY_TICKS = 50;   // gift_offer reaches her cupped hands at 2.46s
	private static final int GIFT_WAIT_TICKS = 20 * 12;
	private static final int GIFT_COOLDOWN_TICKS = 20 * 60 * 8; // a supply source: at most one gift per player per 8 minutes
	// per player, not per secretary, so spawning or reloading her cannot farm gifts
	private static final Map<UUID, Integer> LAST_GIFT = ServerState.track(new HashMap<>());
	private static final int HUG_IDLE_TICKS = 20 * 6;
	private static final int HUG_COOLDOWN_TICKS = 20 * 60;
	private static final int CARRY_START_TICKS = 24;
	private static final int CARRY_MAX_TICKS = 20 * 12;
	private static final String[] GIFTS = {"noclip_backrooms:almond_water", "noclip_backrooms:bandage", "minecraft:bread"};

	public static final float STANDING_WIDTH = 0.65F;
	public static final float STANDING_HEIGHT = 2.95F;
	public static final float DUCKING_HEIGHT = 1.85F;

	private static final int HOLD_DURATION_TICKS = 20 * 5 + 10; // 5.5s gentle cradle before setting player down
	private static final int PICKUP_COOLDOWN_TICKS = 20 * 14;   // 14s cooldown before she may lift a player again
	private static final double PICKUP_RANGE_SQR = 3.5 * 3.5;
	private static final int FOLLOW_TICKS = 20 * 60;            // after any contact she trails that player for a minute
	private static final int COMFORT_COOLDOWN_TICKS = 20 * 90;  // at most one comforting visit per 90s

	private static final EntityDimensions DUCKING_DIMENSIONS =
			EntityDimensions.scalable(STANDING_WIDTH, DUCKING_HEIGHT).withEyeHeight(1.62F);

	private static final EntityDataAccessor<Boolean> DATA_DUCKING =
			SynchedEntityData.defineId(ShadowSecretary.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> DATA_INTERACTION =
			SynchedEntityData.defineId(ShadowSecretary.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_HOLD_TICKS =
			SynchedEntityData.defineId(ShadowSecretary.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<ItemStack> DATA_GIFT =
			SynchedEntityData.defineId(ShadowSecretary.class, EntityDataSerializers.ITEM_STACK);

	private static final byte EVENT_LEAN = 4;
	private static final byte EVENT_WAVE = 5;
	private static final byte EVENT_CROUCH = 6;
	private static final byte EVENT_PICKUP_LIFT = 7;

	public final AnimationState leanAnimation = new AnimationState();
	public final AnimationState waveAnimation = new AnimationState();
	public final AnimationState crouchAnimation = new AnimationState();
	public final AnimationState duckEnterAnimation = new AnimationState();
	public final AnimationState pickupLiftAnimation = new AnimationState();
	public final AnimationState patAnimation = new AnimationState();
	public final AnimationState cheekAnimation = new AnimationState();
	public final AnimationState hugAnimation = new AnimationState();
	public final AnimationState hugReleaseAnimation = new AnimationState();
	public final AnimationState giftAnimation = new AnimationState();
	public final AnimationState giftReleaseAnimation = new AnimationState();

	private int duckHoldTicks;
	private int interactionTicks;
	private int interactionCooldown = 30;
	private int pickupCooldown = 40;
	private int lastInteractionKind = INTERACT_CROUCH;
	private boolean wasDuckingClient;
	private UUID favorite;          // the player she last touched; transient, she is a rare passer-by
	private int favoriteTicks;
	private int comfortCooldown = 20 * 20;
	private boolean favoriteWasSneaking;
	private Player interactionTarget;
	private int interactionElapsed;
	private int hugCooldown = 20 * 30;
	private UUID idleWatch;
	private Vec3 idlePos = Vec3.ZERO;
	private float idleYaw;
	private int idleTicks;
	private Vec3 hugAnchor = Vec3.ZERO;
	private int backoffTicks;
	private boolean carrying;
	private int lastStateClient;

	public ShadowSecretary(EntityType<? extends ShadowSecretary> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 120.0)
				.add(Attributes.MOVEMENT_SPEED, 0.21)
				.add(Attributes.FOLLOW_RANGE, 24.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		GroundPathNavigation nav = new GroundPathNavigation(this, level) {
			@Override
			protected PathFinder createPathFinder(int maxVisitedNodes) {
				this.nodeEvaluator = new WalkNodeEvaluator() {
					@Override
					public void prepare(PathNavigationRegion region, Mob mob) {
						super.prepare(region, mob);
						// Allow routing through 2-block-high doorways since she ducks down to 1.85m
						this.entityHeight = 2;
					}
				};
				this.nodeEvaluator.setCanPassDoors(true);
				this.nodeEvaluator.setCanOpenDoors(true);
				return new PathFinder(this.nodeEvaluator, maxVisitedNodes);
			}
		};
		nav.setCanOpenDoors(true);
		return nav;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_DUCKING, false);
		builder.define(DATA_INTERACTION, INTERACT_NONE);
		builder.define(DATA_HOLD_TICKS, 0);
		builder.define(DATA_GIFT, ItemStack.EMPTY);
	}

	public boolean isDucking() {
		return entityData.get(DATA_DUCKING);
	}

	private void setDucking(boolean ducking) {
		if (isDucking() != ducking) {
			entityData.set(DATA_DUCKING, ducking);
			refreshDimensions();
		}
	}

	public int interactionState() {
		return entityData.get(DATA_INTERACTION);
	}

	private void setInteractionState(int kind) {
		entityData.set(DATA_INTERACTION, kind);
		if (kind != INTERACT_GIFT) {
			entityData.set(DATA_GIFT, ItemStack.EMPTY);
		}
	}

	public ItemStack giftItem() {
		return entityData.get(DATA_GIFT);
	}

	public boolean isHugging() {
		return interactionState() == INTERACT_HUG;
	}

	public boolean isHoldingPlayer() {
		return isVehicle() && interactionState() == INTERACT_HOLD;
	}

	public int holdTicksElapsed() {
		return entityData.get(DATA_HOLD_TICKS);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (DATA_DUCKING.equals(key)) {
			refreshDimensions();
		}
	}

	@Override
	public EntityDimensions getDefaultDimensions(Pose pose) {
		if (isDucking()) {
			return DUCKING_DIMENSIONS.scale(getAgeScale());
		}
		return super.getDefaultDimensions(pose);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new ComfortGoal(this));
		goalSelector.addGoal(2, new HugGoal(this));
		goalSelector.addGoal(3, new CuriousObserveGoal(this));
		goalSelector.addGoal(4, new FollowFavoriteGoal(this));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.85));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 14.0F));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			boolean duck = isDucking();
			if (duck && !wasDuckingClient) {
				duckEnterAnimation.start(tickCount);
			} else if (!duck && wasDuckingClient) {
				duckEnterAnimation.stop();
			}
			wasDuckingClient = duck;
			if (!isVehicle()) {
				pickupLiftAnimation.stop();
			}
			int st = interactionState();
			if (st != lastStateClient) {
				switch (lastStateClient) {
					case INTERACT_PAT -> patAnimation.stop();
					case INTERACT_CHEEK -> cheekAnimation.stop();
					case INTERACT_HUG -> { hugAnimation.stop(); hugReleaseAnimation.start(tickCount); }
					case INTERACT_GIFT -> { giftAnimation.stop(); giftReleaseAnimation.start(tickCount); }
					default -> { }
				}
				AnimationState next = switch (st) {
					case INTERACT_PAT -> patAnimation;
					case INTERACT_CHEEK -> cheekAnimation;
					case INTERACT_HUG -> hugAnimation;
					case INTERACT_GIFT -> giftAnimation;
					default -> null;
				};
				if (next != null) {
					leanAnimation.stop();
					waveAnimation.stop();
					crouchAnimation.stop();
					next.start(tickCount);
				}
				lastStateClient = st;
			}
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);

		if (pickupCooldown > 0) {
			pickupCooldown--;
		}
		if (comfortCooldown > 0) {
			comfortCooldown--;
		}
		if (hugCooldown > 0) {
			hugCooldown--;
		}
		watchIdlePlayer();
		if (favoriteTicks > 0 && --favoriteTicks == 0) {
			favorite = null;
		}

		// Manage currently cradled player
		if (isVehicle()) {
			Entity passenger = getFirstPassenger();
			int elapsed = holdTicksElapsed() + 1;
			entityData.set(DATA_HOLD_TICKS, elapsed);
			if (passenger != null) {
				passenger.fallDistance = 0.0F;
				cradle(level, passenger, elapsed);
			}
			tickCarry(level, passenger, elapsed);
			boolean done = carrying ? elapsed >= CARRY_MAX_TICKS : elapsed >= HOLD_DURATION_TICKS;
			if (done || isDucking() || passenger == null || !passenger.isAlive()) {
				releasePassengerGently();
			}
			return;
		} else if (interactionState() == INTERACT_HOLD) {
			// Player slipped down early with Shift
			entityData.set(DATA_HOLD_TICKS, 0);
			setInteractionState(INTERACT_NONE);
			interactionTicks = 0;
			interactionCooldown = 70;
			pickupCooldown = Math.max(pickupCooldown, PICKUP_COOLDOWN_TICKS);
		}

		updateDoorwayDucking(level);
		mirrorFavoriteCrouch(level);
		if (backoffTicks > 0) {
			backoffTicks--;
			float yawRad = getYRot() * Mth.DEG_TO_RAD;
			move(MoverType.SELF, new Vec3(Mth.sin(yawRad) * 0.06, 0.0, -Mth.cos(yawRad) * 0.06));
		}
		if (interactionTicks > 0) {
			interactionElapsed++;
			tickAffection(level);
		}

		if (interactionTicks > 0) {
			interactionTicks--;
			if (interactionTicks == 0) {
				setInteractionState(INTERACT_NONE);
				interactionTarget = null;
			}
		} else if (interactionCooldown > 0) {
			interactionCooldown--;
		}
	}

	private boolean canPickUpPlayer(ServerLevel level, Player player) {
		if (isDucking() || isVehicle() || pickupCooldown > 0) return false;
		if (player == null || !player.isAlive() || player.isSpectator()) return false;
		if (player.isPassenger() || player.isShiftKeyDown()) return false;
		if (distanceToSqr(player) > PICKUP_RANGE_SQR) return false;
		// Verify ceiling clearance so we never lift a player's head into a low ceiling
		AABB liftedBox = player.getBoundingBox().move(
				getX() - player.getX(),
				(getY() + 1.02) - player.getY(),
				getZ() - player.getZ());
		return level.noCollision(player, liftedBox);
	}

	public boolean tryPickUpPlayer(ServerLevel level, Player player) {
		if (!canPickUpPlayer(level, player)) return false;

		getNavigation().stop();
		double dx = player.getX() - getX();
		double dz = player.getZ() - getZ();
		float desiredYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
		setYRot(desiredYaw);
		yBodyRot = desiredYaw;
		yHeadRot = desiredYaw;

		if (!player.startRiding(this, true, true)) {
			return false;
		}
		befriend(player);
		lastInteractionKind = INTERACT_HOLD;
		setInteractionState(INTERACT_HOLD);
		entityData.set(DATA_HOLD_TICKS, 0);
		interactionTicks = HOLD_DURATION_TICKS;
		pickupCooldown = PICKUP_COOLDOWN_TICKS;
		carrying = level.getRandom().nextInt(100) < 45;
		level.broadcastEntityEvent(this, EVENT_PICKUP_LIFT);
		level.playSound(null, getX(), getY() + 1.9, getZ(),
				SoundEvents.AMETHYST_BLOCK_CHIME, getSoundSource(), 0.35F, 0.72F);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.shadow_secretary.pickup"));
		return true;
	}

	private void befriend(Player player) {
		if (player == null) return;
		favorite = player.getUUID();
		favoriteTicks = FOLLOW_TICKS;
	}

	Player favoritePlayer() {
		return favorite == null ? null : level().getPlayerByUUID(favorite);
	}

	/** While cradled: a heartbeat-slow hum, a faint heart and a little sanity back each second. */
	private void cradle(ServerLevel level, Entity passenger, int elapsed) {
		if (elapsed % 20 != 0) return;
		if (passenger instanceof ServerPlayer player) {
			PlayerRpg.restoreSanity(player, 1.5F);
		}
		level.sendParticles(ParticleTypes.HEART,
				passenger.getX(), passenger.getEyeY() + 0.35, passenger.getZ(), 1, 0.15, 0.1, 0.15, 0.0);
		if (elapsed % 40 == 0) {
			level.playSound(null, getX(), getY() + 1.9, getZ(),
					SoundEvents.AMETHYST_BLOCK_RESONATE, getSoundSource(), 0.25F, 0.5F);
		}
	}

	/** The player she knows crouches in front of her: she crouches down to their level too. */
	private void mirrorFavoriteCrouch(ServerLevel level) {
		Player fav = favoritePlayer();
		boolean sneaking = fav != null && fav.isShiftKeyDown();
		if (sneaking && !favoriteWasSneaking && interactionTicks <= 0 && !isDucking()
				&& distanceToSqr(fav) <= 4.5 * 4.5 && hasLineOfSight(fav)) {
			getNavigation().stop();
			getLookControl().setLookAt(fav, 35.0F, 35.0F);
			startInteraction(level, INTERACT_CROUCH);
		}
		favoriteWasSneaking = sneaking;
	}

	/** Seen by the comfort goal: hurt or shaken players draw her over. */
	static boolean needsComfort(Player player) {
		if (player.isCreative() || player.isSpectator() || !player.isAlive()) return false;
		return player.getHealth() <= player.getMaxHealth() * 0.4F || PlayerRpg.get(player).sanityRatio() <= 0.35F;
	}

	private void comfort(ServerLevel level, Player player) {
		befriend(player);
		comfortCooldown = COMFORT_COOLDOWN_TICKS;
		if (!startTouch(level, player, INTERACT_CHEEK)) {
			startInteraction(level, INTERACT_CROUCH);
		}
		if (player instanceof ServerPlayer sp) {
			PlayerRpg.restoreSanity(sp, 8.0F);
		}
		level.sendParticles(ParticleTypes.HEART, player.getX(), player.getEyeY() + 0.4, player.getZ(), 3, 0.3, 0.15, 0.3, 0.0);
		level.playSound(null, getX(), getY() + 1.2, getZ(),
				SoundEvents.AMETHYST_BLOCK_CHIME, getSoundSource(), 0.3F, 0.6F);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.shadow_secretary.comfort"));
	}

	private void sayGoodbye(ServerLevel level, Player player) {
		favorite = null;
		favoriteTicks = 0;
		if (interactionTicks <= 0 && !isDucking() && !isVehicle()) {
			getLookControl().setLookAt(player, 35.0F, 35.0F);
			startInteraction(level, INTERACT_WAVE);
		}
	}

	// ---------------------------------------------------------------- affection: touch, hug, gift, carry

	private static Vec3 flat(Vec3 v) {
		return new Vec3(v.x, 0.0, v.z);
	}

	/** Spot on the line from the player to her, `dist` blocks from the player. */
	private Vec3 frontSpot(Player player, double dist) {
		Vec3 dir = flat(position().subtract(player.position()));
		dir = dir.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, player.getYRot()) : dir.normalize();
		return player.position().add(dir.scale(dist));
	}

	/** Spot right behind the player, facing the way they face. */
	private static Vec3 behindSpot(Player player) {
		float yawRad = player.getYRot() * Mth.DEG_TO_RAD;
		return player.position().add(Mth.sin(yawRad) * HUG_DISTANCE, 0.0, -Mth.cos(yawRad) * HUG_DISTANCE);
	}

	private boolean canStandAt(ServerLevel level, Vec3 spot) {
		AABB box = super.getDefaultDimensions(getPose()).makeBoundingBox(spot).deflate(0.02);
		return level.noCollision(this, box) && !hasLowCeilingAt(level, BlockPos.containing(spot));
	}

	private void faceYaw(float yaw) {
		setYRot(yaw);
		yBodyRot = yaw;
		yHeadRot = yaw;
	}

	private void faceTowards(Player player) {
		faceYaw((float) (Mth.atan2(player.getZ() - getZ(), player.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0F);
		getLookControl().setLookAt(player, 30.0F, 30.0F);
	}

	/** Slides (with collisions) up to 0.07 blocks a tick towards a spot; the clips were posed for that distance. */
	private void slideTowards(Vec3 spot) {
		Vec3 d = flat(spot.subtract(position()));
		double len = d.length();
		if (len > 0.02) {
			move(MoverType.SELF, d.scale(Math.min(0.07, len) / len));
		}
	}

	private boolean startTouch(ServerLevel level, Player player, int kind) {
		if (isDucking() || isVehicle() || player.isPassenger() || !player.isAlive()) return false;
		double dist = kind == INTERACT_PAT ? PAT_DISTANCE : CHEEK_DISTANCE;
		if (distanceToSqr(player) > 2.0 * 2.0 || !canStandAt(level, frontSpot(player, dist))) return false;
		getNavigation().stop();
		interactionTarget = player;
		startInteraction(level, kind);
		return true;
	}

	private boolean startGift(ServerLevel level, Player player) {
		if (isDucking() || isVehicle() || !player.isAlive()) return false;
		int now = level.getServer().getTickCount();
		Integer last = LAST_GIFT.get(player.getUUID());
		if (last != null && now - last < GIFT_COOLDOWN_TICKS) return false;
		Item item = BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(
				GIFTS[level.getRandom().nextInt(GIFTS.length)]));
		if (item == Items.AIR) return false;
		getNavigation().stop();
		interactionTarget = player;
		startInteraction(level, INTERACT_GIFT);
		entityData.set(DATA_GIFT, new ItemStack(item));
		LAST_GIFT.put(player.getUUID(), now);
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.shadow_secretary.gift_offer"));
		return true;
	}

	private void startHug(ServerLevel level, Player player) {
		getNavigation().stop();
		interactionTarget = player;
		hugAnchor = player.position();
		startInteraction(level, INTERACT_HUG);
		hugCooldown = HUG_COOLDOWN_TICKS;
		befriend(player);
	}

	private void tickAffection(ServerLevel level) {
		Player p = interactionTarget;
		int kind = interactionState();
		if (kind < INTERACT_PAT || p == null) return;
		if (!p.isAlive() || p.isSpectator() || p.level() != level) {
			interactionTarget = null;
			if (kind == INTERACT_HUG) releaseHug(level, false);
			return;
		}
		int t = interactionElapsed;
		switch (kind) {
			case INTERACT_PAT -> {
				faceTowards(p);
				if (t <= 24) slideTowards(frontSpot(p, PAT_DISTANCE));
				if (t == 30) {
					p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0));
					if (p instanceof ServerPlayer sp) PlayerRpg.restoreSanity(sp, 4.0F);
					p.sendOverlayMessage(Component.translatable("message.noclip_backrooms.shadow_secretary.pat"));
				}
				if (t >= 30 && t <= 64 && t % 7 == 2) {
					level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + p.getBbHeight() + 0.15, p.getZ(),
							2, 0.12, 0.04, 0.12, 0.004);
				}
			}
			case INTERACT_CHEEK -> {
				faceTowards(p);
				if (t <= 26) slideTowards(frontSpot(p, CHEEK_DISTANCE));
				if (t == 52) {
					if (p instanceof ServerPlayer sp) PlayerRpg.restoreSanity(sp, 3.0F);
					level.sendParticles(ParticleTypes.WHITE_ASH, p.getX(), p.getEyeY() - 0.1, p.getZ(), 8, 0.2, 0.15, 0.2, 0.01);
					level.playSound(null, p.getX(), p.getEyeY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_STEP, getSoundSource(), 0.4F, 0.6F);
					p.sendOverlayMessage(Component.translatable("message.noclip_backrooms.shadow_secretary.cheek"));
				}
			}
			case INTERACT_HUG -> {
				if (t <= 25) slideTowards(behindSpot(p));
				faceYaw(p.getYRot());
				if (t == 20) {
					p.sendOverlayMessage(Component.translatable("message.noclip_backrooms.shadow_secretary.hug"));
				}
				if (t > 20 && t % 40 == 0 && p instanceof ServerPlayer sp) {
					PlayerRpg.restoreSanity(sp, 1.0F);
				}
				Vec3 toHer = flat(position().subtract(p.position()));
				boolean looked = toHer.lengthSqr() > 1.0E-4 && flat(p.getLookAngle()).normalize().dot(toHer.normalize()) > 0.25;
				boolean moved = flat(p.position().subtract(hugAnchor)).lengthSqr() > 0.15 * 0.15;
				// only once she has settled in behind them; while sliding in she may still be at their side
				if (t > 28 && (looked || moved || p.isShiftKeyDown() || p.isPassenger() || interactionTicks <= 1)) {
					releaseHug(level, looked || moved);
				}
			}
			case INTERACT_GIFT -> {
				getNavigation().stop();
				faceTowards(p);
				if (t >= GIFT_READY_TICKS && distanceToSqr(p) <= 2.0 * 2.0 && !giftItem().isEmpty()) {
					ItemStack gift = giftItem().copy();
					if (!p.getInventory().add(gift)) {
						p.drop(gift, false);
					}
					level.playSound(null, p.getX(), p.getY() + 1.0, p.getZ(), SoundEvents.ITEM_PICKUP, getSoundSource(), 0.4F, 0.8F);
					p.sendOverlayMessage(Component.translatable("message.noclip_backrooms.shadow_secretary.gift_given",
							giftItem().getHoverName()));
					setInteractionState(INTERACT_NONE);
					interactionTicks = 0;
					interactionTarget = null;
				}
			}
			default -> { }
		}
	}

	/** Lets go: if the player stirred or turned to her, she steps back half a step and tilts her head at them. */
	private void releaseHug(ServerLevel level, boolean stepBack) {
		Player p = interactionTarget;
		interactionTarget = null;
		setInteractionState(INTERACT_NONE);
		interactionTicks = 0;
		if (stepBack && p != null) {
			backoffTicks = 8;
			getLookControl().setLookAt(p, 30.0F, 30.0F);
			startInteraction(level, INTERACT_LEAN);
		}
	}

	/** While held, she sometimes carries the player a few slow steps; any squeeze sets them down. */
	private void tickCarry(ServerLevel level, Entity passenger, int elapsed) {
		if (!carrying || passenger == null) {
			getNavigation().stop();
			return;
		}
		if (elapsed == CARRY_START_TICKS) {
			Vec3 to = DefaultRandomPos.getPos(this, 6, 1);
			if (to == null || !getNavigation().moveTo(to.x, to.y, to.z, 0.5)) {
				carrying = false;
			}
		} else if (elapsed > CARRY_START_TICKS) {
			updateDoorwayDucking(level); // a low ceiling ahead makes her duck, which sets the player down
			if (getNavigation().isDone() || !level.noCollision(passenger, passenger.getBoundingBox())) {
				getNavigation().stop();
				carrying = false;
			}
		} else {
			getNavigation().stop();
		}
	}

	/** Tracks how long the nearest player has stood still (for the hug from behind). */
	private void watchIdlePlayer() {
		Player p = level().getNearestPlayer(this, 12.0);
		if (p == null || p.isSpectator()) {
			idleWatch = null;
			idleTicks = 0;
			return;
		}
		boolean still = p.getUUID().equals(idleWatch)
				&& flat(p.position().subtract(idlePos)).lengthSqr() < 0.05 * 0.05
				&& Math.abs(Mth.wrapDegrees(p.getYRot() - idleYaw)) < 25.0F;
		if (still) {
			idleTicks++;
		} else {
			idleWatch = p.getUUID();
			idlePos = p.position();
			idleYaw = p.getYRot();
			idleTicks = 0;
		}
	}

	@Override
	public boolean isPushable() {
		return !isHugging() && super.isPushable();
	}

	@Override
	public void push(Entity entity) {
		if (!isHugging()) super.push(entity);
	}

	@Override
	protected void pushEntities() {
		if (!isHugging()) super.pushEntities();
	}

	private void releasePassengerGently() {
		Entity passenger = getFirstPassenger();
		carrying = false;
		getNavigation().stop();
		ejectPassengers();
		if (passenger != null) {
			passenger.fallDistance = 0.0F;
		}
		entityData.set(DATA_HOLD_TICKS, 0);
		setInteractionState(INTERACT_NONE);
		interactionTicks = 0;
		interactionCooldown = 80;
		pickupCooldown = PICKUP_COOLDOWN_TICKS;
	}

	@Override
	protected void positionRider(Entity passenger, MoveFunction callback) {
		if (!hasPassenger(passenger)) return;
		float bodyYawRad = yBodyRot * Mth.DEG_TO_RAD;
		double fwdX = -Mth.sin(bodyYawRad);
		double fwdZ = Mth.cos(bodyYawRad);
		// Smoothly lift player from ground (+0.05) up into her arms (+0.96) over the first 16 ticks (0.8s)
		float liftFrac = Mth.clamp(holdTicksElapsed() / 16.0F, 0.0F, 1.0F);
		float smoothLift = liftFrac * liftFrac * (3.0F - 2.0F * liftFrac);
		double dist = Mth.lerp(smoothLift, 0.90, 0.72);
		double yOff = Mth.lerp(smoothLift, 0.05, 0.96);
		callback.accept(passenger, getX() + fwdX * dist, getY() + yOff, getZ() + fwdZ * dist);
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		float bodyYawRad = yBodyRot * Mth.DEG_TO_RAD;
		double fwdX = -Mth.sin(bodyYawRad);
		double fwdZ = Mth.cos(bodyYawRad);
		Vec3 frontSpot = new Vec3(getX() + fwdX * 1.05, getY() + 0.05, getZ() + fwdZ * 1.05);
		if (level().noCollision(passenger, passenger.getBoundingBox().move(
				frontSpot.x - passenger.getX(), frontSpot.y - passenger.getY(), frontSpot.z - passenger.getZ()))) {
			return frontSpot;
		}
		return new Vec3(getX(), getY() + 0.05, getZ());
	}

	private void updateDoorwayDucking(ServerLevel level) {
		boolean lowOverhead = hasLowCeilingAt(level, blockPosition());
		if (!lowOverhead) {
			Vec3 vel = getDeltaMovement();
			double dx = vel.x;
			double dz = vel.z;
			if (dx * dx + dz * dz < 1.0E-4) {
				float yawRad = getYRot() * Mth.DEG_TO_RAD;
				dx = -Mth.sin(yawRad);
				dz = Mth.cos(yawRad);
			} else {
				double len = Math.hypot(dx, dz);
				dx /= len;
				dz /= len;
			}
			if (getNavigation().isInProgress() || getDeltaMovement().horizontalDistanceSqr() > 4.0E-4) {
				BlockPos aheadNear = BlockPos.containing(getX() + dx * 0.65, getY(), getZ() + dz * 0.65);
				BlockPos aheadFar = BlockPos.containing(getX() + dx * 1.15, getY(), getZ() + dz * 1.15);
				lowOverhead = hasLowCeilingAt(level, aheadNear) || hasLowCeilingAt(level, aheadFar);
			}
		}

		if (lowOverhead) {
			duckHoldTicks = 14;
			if (!isDucking()) {
				if (interactionTicks > 0) {
					interactionTicks = 0;
					setInteractionState(INTERACT_NONE);
					interactionTarget = null;
				}
				setDucking(true);
			}
		} else if (isDucking()) {
			if (duckHoldTicks > 0) {
				duckHoldTicks--;
			} else {
				AABB fullBox = super.getDefaultDimensions(getPose()).makeBoundingBox(position()).deflate(0.02);
				if (level.noCollision(this, fullBox)) {
					setDucking(false);
				}
			}
		}
	}

	private static boolean hasLowCeilingAt(ServerLevel level, BlockPos base) {
		BlockPos head3 = base.above(2);
		if (level.getBlockState(head3).getCollisionShape(level, head3).isEmpty()) {
			return false;
		}
		BlockPos mid = base.above(1);
		return level.getBlockState(base).getCollisionShape(level, base).isEmpty()
				&& level.getBlockState(mid).getCollisionShape(level, mid).isEmpty();
	}

	public void triggerNextInteraction(ServerLevel level, Player nearPlayer) {
		befriend(nearPlayer);
		// 40% chance to gently pick up the player when they walk close enough!
		if (canPickUpPlayer(level, nearPlayer) && level.getRandom().nextInt(100) < 40) {
			if (tryPickUpPlayer(level, nearPlayer)) {
				return;
			}
		}
		if (nearPlayer != null && level.getRandom().nextInt(100) < 20 && startGift(level, nearPlayer)) {
			return;
		}
		if (nearPlayer != null && distanceToSqr(nearPlayer) <= 1.9 * 1.9 && level.getRandom().nextInt(100) < 45) {
			int kind = level.getRandom().nextBoolean() ? INTERACT_PAT : INTERACT_CHEEK;
			if (startTouch(level, nearPlayer, kind)) {
				return;
			}
		}
		int next = switch (lastInteractionKind) {
			case INTERACT_LEAN -> level.getRandom().nextBoolean() ? INTERACT_WAVE : INTERACT_CROUCH;
			case INTERACT_WAVE -> level.getRandom().nextBoolean() ? INTERACT_CROUCH : INTERACT_LEAN;
			default -> level.getRandom().nextBoolean() ? INTERACT_LEAN : INTERACT_WAVE;
		};
		startInteraction(level, next);
	}

	private void startInteraction(ServerLevel level, int kind) {
		interactionElapsed = 0;
		if (kind <= INTERACT_CROUCH) lastInteractionKind = kind;
		setInteractionState(kind);
		switch (kind) {
			case INTERACT_LEAN -> {
				interactionTicks = 70;
				interactionCooldown = 95 + level.getRandom().nextInt(45);
				level.broadcastEntityEvent(this, EVENT_LEAN);
			}
			case INTERACT_WAVE -> {
				interactionTicks = 60;
				interactionCooldown = 85 + level.getRandom().nextInt(45);
				level.broadcastEntityEvent(this, EVENT_WAVE);
			}
			case INTERACT_CROUCH -> {
				interactionTicks = 70;
				interactionCooldown = 95 + level.getRandom().nextInt(45);
				level.broadcastEntityEvent(this, EVENT_CROUCH);
			}
			// the clients start these clips from the synced state, so late joiners see them too
			case INTERACT_PAT -> {
				interactionTicks = PAT_TICKS;
				interactionCooldown = 110 + level.getRandom().nextInt(45);
			}
			case INTERACT_CHEEK -> {
				interactionTicks = CHEEK_TICKS;
				interactionCooldown = 110 + level.getRandom().nextInt(45);
			}
			case INTERACT_GIFT -> {
				interactionTicks = GIFT_WAIT_TICKS;
				interactionCooldown = 100;
			}
			case INTERACT_HUG -> {
				interactionTicks = 20 * 30;
				interactionCooldown = 60;
			}
			default -> interactionTicks = 0;
		}
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_LEAN) {
			waveAnimation.stop();
			crouchAnimation.stop();
			pickupLiftAnimation.stop();
			leanAnimation.start(tickCount);
		} else if (id == EVENT_WAVE) {
			leanAnimation.stop();
			crouchAnimation.stop();
			pickupLiftAnimation.stop();
			waveAnimation.start(tickCount);
		} else if (id == EVENT_CROUCH) {
			leanAnimation.stop();
			waveAnimation.stop();
			pickupLiftAnimation.stop();
			crouchAnimation.start(tickCount);
		} else if (id == EVENT_PICKUP_LIFT) {
			leanAnimation.stop();
			waveAnimation.stop();
			crouchAnimation.stop();
			pickupLiftAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		if (!level().isClientSide() && level() instanceof ServerLevel serverLevel && !isDucking() && !isVehicle()) {
			if (interactionTicks <= 0) {
				getNavigation().stop();
				getLookControl().setLookAt(player, 35.0F, 35.0F);
				if (canPickUpPlayer(serverLevel, player) && serverLevel.getRandom().nextInt(100) < 55) {
					if (tryPickUpPlayer(serverLevel, player)) {
						return InteractionResult.SUCCESS;
					}
				}
				triggerNextInteraction(serverLevel, player);
				return InteractionResult.SUCCESS;
			}
		}
		return isDucking() ? InteractionResult.PASS : InteractionResult.SUCCESS;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (isVehicle()) {
			releasePassengerGently();
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		level.sendParticles(ParticleTypes.LARGE_SMOKE,
				getX(), getY() + 1.4, getZ(), 36, 0.28, 0.95, 0.28, 0.02);
		level.sendParticles(ParticleTypes.SQUID_INK,
				getX(), getY() + 1.5, getZ(), 28, 0.25, 0.85, 0.25, 0.03);
		level.playSound(null, getX(), getY() + 1.5, getZ(),
				SoundEvents.ENDERMAN_TELEPORT, getSoundSource(), 0.55F, 0.55F);
		discard();
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return !isVehicle() && distanceToClosestPlayer > 96.0 * 96.0;
	}

	/** Walks over to a hurt or frightened player and crouches beside them for a moment. */
	private static final class ComfortGoal extends Goal {
		private final ShadowSecretary mob;
		private Player target;
		private int giveUpTicks;

		ComfortGoal(ShadowSecretary mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (mob.comfortCooldown > 0 || mob.isDucking() || mob.isVehicle() || mob.interactionTicks > 0) return false;
			Player nearest = mob.level().getNearestPlayer(mob, 12.0);
			if (nearest == null || !needsComfort(nearest) || !mob.hasLineOfSight(nearest)) return false;
			target = nearest;
			return true;
		}

		@Override
		public boolean canContinueToUse() {
			return target != null && target.isAlive() && giveUpTicks > 0 && mob.comfortCooldown <= 0
					&& !mob.isVehicle() && mob.distanceToSqr(target) <= 16.0 * 16.0;
		}

		@Override
		public void start() {
			giveUpTicks = 20 * 10;
		}

		@Override
		public void tick() {
			giveUpTicks--;
			mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
			if (mob.distanceToSqr(target) > 1.6 * 1.6) {
				if (mob.tickCount % 10 == 0) mob.getNavigation().moveTo(target, 0.95);
			} else if (mob.level() instanceof ServerLevel level && !mob.isDucking()) {
				mob.getNavigation().stop();
				mob.comfort(level, target);
			}
		}

		@Override
		public void stop() {
			target = null;
			mob.getNavigation().stop();
		}
	}

	/** A player who stands still for a while: she walks round behind them and wraps her arms over their shoulders. */
	private static final class HugGoal extends Goal {
		private final ShadowSecretary mob;
		private Player target;
		private int giveUpTicks;

		HugGoal(ShadowSecretary mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		private boolean ready(Player p) {
			return p != null && p.getUUID().equals(mob.idleWatch) && mob.idleTicks >= HUG_IDLE_TICKS
					&& p.isAlive() && !p.isSpectator() && !p.isPassenger() && !p.isShiftKeyDown() && p.onGround()
					&& mob.level() instanceof ServerLevel level && mob.canStandAt(level, behindSpot(p));
		}

		@Override
		public boolean canUse() {
			if (mob.hugCooldown > 0 || mob.isDucking() || mob.isVehicle() || mob.interactionTicks > 0) return false;
			Player p = mob.level().getNearestPlayer(mob, 12.0);
			if (!ready(p) || !mob.hasLineOfSight(p)) return false;
			target = p;
			return true;
		}

		@Override
		public boolean canContinueToUse() {
			return giveUpTicks > 0 && mob.interactionTicks <= 0 && !mob.isVehicle() && ready(target);
		}

		@Override
		public void start() {
			giveUpTicks = 20 * 10;
		}

		@Override
		public void tick() {
			giveUpTicks--;
			Vec3 spot = behindSpot(target);
			Vec3 fwd = Vec3.directionFromRotation(0.0F, target.getYRot());
			Vec3 toHer = flat(mob.position().subtract(target.position()));
			boolean behind = toHer.lengthSqr() > 1.0E-4 && toHer.normalize().dot(fwd) < -0.3;
			if (behind && flat(spot.subtract(mob.position())).lengthSqr() < 1.1 * 1.1) {
				if (mob.level() instanceof ServerLevel level) mob.startHug(level, target);
			} else {
				// from the front the straight path runs into the player: go round their side first
				Vec3 right = new Vec3(-fwd.z, 0.0, fwd.x);
				Vec3 to = behind ? spot
						: target.position().add(right.scale(toHer.dot(right) >= 0.0 ? 1.4 : -1.4)).add(fwd.scale(-0.6));
				if (toHer.lengthSqr() < 2.5 * 2.5) {
					// close by, block paths are too coarse: steer straight to the exact point
					mob.getNavigation().stop();
					mob.getMoveControl().setWantedPosition(to.x, to.y, to.z, 1.6);
				} else if (mob.tickCount % 10 == 0) {
					mob.getNavigation().moveTo(to.x, to.y, to.z, 1.0);
				}
			}
		}

		@Override
		public void stop() {
			target = null;
			mob.getNavigation().stop();
		}
	}

	/** Trails the player she last touched at a few steps' distance; waves when they leave her behind. */
	private static final class FollowFavoriteGoal extends Goal {
		private static final double NEAR = 2.8;
		private static final double FAR = 4.5;
		private static final double LOST = 20.0;
		private final ShadowSecretary mob;
		private Player target;

		FollowFavoriteGoal(ShadowSecretary mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (mob.isDucking() || mob.isVehicle() || mob.interactionTicks > 0) return false;
			Player fav = mob.favoritePlayer();
			if (fav == null || fav.isSpectator()) return false;
			double d = mob.distanceToSqr(fav);
			if (d > LOST * LOST) {
				if (mob.level() instanceof ServerLevel level && d < 32.0 * 32.0) mob.sayGoodbye(level, fav);
				else mob.favorite = null;
				return false;
			}
			if (d < FAR * FAR) return false;
			target = fav;
			return true;
		}

		@Override
		public boolean canContinueToUse() {
			// Ducking is fine here: she follows through low doors, the path finder already routes them.
			return target != null && target.isAlive() && !mob.isVehicle() && mob.favorite != null
					&& mob.distanceToSqr(target) > NEAR * NEAR && mob.distanceToSqr(target) <= LOST * LOST;
		}

		@Override
		public void tick() {
			mob.getLookControl().setLookAt(target, 20.0F, 20.0F);
			if (mob.tickCount % 10 == 0) mob.getNavigation().moveTo(target, 0.9);
		}

		@Override
		public void stop() {
			target = null;
			mob.getNavigation().stop();
		}
	}

	private static final class CuriousObserveGoal extends Goal {
		private final ShadowSecretary mob;
		private Player targetPlayer;

		CuriousObserveGoal(ShadowSecretary mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (mob.isDucking() || mob.isVehicle()) return false;
			Player nearest = mob.level().getNearestPlayer(mob, 6.8);
			if (nearest == null || nearest.isSpectator() || !mob.hasLineOfSight(nearest)) {
				return false;
			}
			if (mob.interactionTicks > 0 || mob.interactionCooldown <= 0) {
				targetPlayer = nearest;
				return true;
			}
			return false;
		}

		@Override
		public boolean canContinueToUse() {
			if (mob.isDucking() || mob.isVehicle() || targetPlayer == null || !targetPlayer.isAlive() || targetPlayer.isSpectator()) {
				return false;
			}
			return mob.interactionTicks > 0 && mob.distanceToSqr(targetPlayer) <= 10.0 * 10.0;
		}

		@Override
		public void start() {
			mob.getNavigation().stop();
			if (mob.interactionTicks <= 0 && mob.level() instanceof ServerLevel serverLevel) {
				mob.triggerNextInteraction(serverLevel, targetPlayer);
			}
		}

		@Override
		public void tick() {
			mob.getNavigation().stop();
			if (targetPlayer != null) {
				mob.getLookControl().setLookAt(targetPlayer, 26.0F, 26.0F);
				double dx = targetPlayer.getX() - mob.getX();
				double dz = targetPlayer.getZ() - mob.getZ();
				float desiredYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
				mob.setYRot(Mth.rotLerp(0.18F, mob.getYRot(), desiredYaw));
				mob.yBodyRot = mob.getYRot();
			}
		}

		@Override
		public void stop() {
			targetPlayer = null;
		}
	}
}
