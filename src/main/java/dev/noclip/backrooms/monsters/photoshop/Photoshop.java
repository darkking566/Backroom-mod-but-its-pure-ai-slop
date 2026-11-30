package dev.noclip.backrooms.monsters.photoshop;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.field.FieldKit;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.level0.FlashlightItem;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.Tuning;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Entity 104 - "Photoshop":
 * A 2.3m (7ft 9in) square block whose 6 sides are covered in raw muscle imagery and whose
 * completely flat face consists of two mismatched human-eye photographs and an open bulldog mouth.
 * Appears near computers (first sighted in Level 2's Office Area EL3A) and interferes with nearby electronics.
 *
 * Wiki-faithful mechanics:
 * - Crop Attack: anyone entering within ~5 ft (3.2 blocks) is enclosed by a shrinking translucent box
 *   with crisp black borders; crossing its walls slices them, and full closure crops their existence.
 * - Camera Flattery & Betrayal: photographing (or filming) Photoshop pacifies it toward that wanderer
 *   for 30 seconds; attacking it while photographed triggers an instant lethal-tier crop retaliation.
 * - Item Offering & Dark-Red Legs: placing/dropping items in front of it causes a thick bloody white arm
 *   to erupt from a nearby computer screen (or side rift) and pull the item in, sparing the giver.
 *   After absorbing 3 items, it renders them dark-red and extrudes them as 4 articulated legs to prowl.
 */
public class Photoshop extends PathfinderMob {
	public static final int STATE_STATUE = 0;
	public static final int STATE_CROPPING = 1;
	public static final int STATE_FLATTERED = 2;
	public static final int STATE_FEEDING = 3;
	public static final int STATE_EXTRUDING = 4;
	public static final int STATE_PROWLING = 5;
	public static final int STATE_BETRAYAL = 6;

	private static final byte EVENT_CROP_DEPLOY = 4;
	private static final byte EVENT_BETRAYAL = 5;
	private static final byte EVENT_ARM_GRAB = 6;
	private static final byte EVENT_EXTRUDE = 7;

	public static final int ITEMS_FOR_LEGS = 3;
	private static final double CROP_TRIGGER_RADIUS = 3.2;
	private static final int CROP_DURATION_TICKS = 45;
	private static final int CROP_COOLDOWN_TICKS = 25;
	private static final int PHOTO_PACIFY_TICKS = 20 * 30;
	private static final int FEED_DURATION_TICKS = 44;
	private static final int EXTRUDE_DURATION_TICKS = 36;

	private static final Set<String> COMPUTER_BLOCKS = Set.of(
			"prop_desktop_computer", "prop_desktop_computer_damaged", "prop_desktop_computer_noclipped",
			"old_computer", "console", "broken_console", "nook_terminal", "nook_terminal_lit",
			"anomaly_research_terminal", "inst_monitor_console", "prop_crt_tv", "noclipped_crt_tv",
			"server_rack", "executive_broadcast_screen", "countdown_screen"
	);

	private static final DustParticleOptions CRIMSON_DUST = new DustParticleOptions(0x9E0E18, 1.25F);
	private static final DustParticleOptions STATIC_DUST = new DustParticleOptions(0x64E6F0, 1.0F);

	private static final EntityDataAccessor<Integer> DATA_STATE =
			SynchedEntityData.defineId(Photoshop.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_HAS_LEGS =
			SynchedEntityData.defineId(Photoshop.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> DATA_FED_COUNT =
			SynchedEntityData.defineId(Photoshop.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> DATA_CROP_PROGRESS =
			SynchedEntityData.defineId(Photoshop.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_CROP_OX =
			SynchedEntityData.defineId(Photoshop.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_CROP_OY =
			SynchedEntityData.defineId(Photoshop.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_CROP_OZ =
			SynchedEntityData.defineId(Photoshop.class, EntityDataSerializers.FLOAT);

	public final AnimationState cropDeployAnimation = new AnimationState();
	public final AnimationState betrayalAnimation = new AnimationState();
	public final AnimationState armGrabAnimation = new AnimationState();
	public final AnimationState extrudeAnimation = new AnimationState();

	private final Map<UUID, Integer> pacifiedUntil = new HashMap<>();
	private final Set<UUID> sparedFeeders = new HashSet<>();
	private final Map<UUID, Integer> sliceCooldowns = new HashMap<>();
	private final Map<UUID, Integer> stillnessTicks = new HashMap<>();
	private final Map<UUID, Integer> lastEmHintTick = new HashMap<>();
	private final Map<UUID, Integer> lastFilmHintTick = new HashMap<>();

	private float restingYaw;
	private boolean yawInit;

	private int cropTicks;
	private int cropCooldown;
	private boolean cropShrinkSoundPlayed;
	private Vec3 cropCenter = Vec3.ZERO;
	private UUID cropTargetId;

	private int flatteredTicks;
	private int feedingTicks;
	private int extrudeTicks;
	private int betrayalTicks;
	private BlockPos activeComputerPos;
	private Vec3 feedingItemPos = Vec3.ZERO;

	private int humCooldown = 40;
	private int stepCooldown;
	private BlockPos patrolAnchor;

	public Photoshop(EntityType<? extends Photoshop> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, Tuning.hp(46))
				.add(Attributes.ATTACK_DAMAGE, 10.0)
				.add(Attributes.MOVEMENT_SPEED, 0.26)
				.add(Attributes.FOLLOW_RANGE, 28.0)
				.add(Attributes.ARMOR, 6.0)
				.add(Attributes.ARMOR_TOUGHNESS, 2.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_STATUE);
		builder.define(DATA_HAS_LEGS, false);
		builder.define(DATA_FED_COUNT, 0);
		builder.define(DATA_CROP_PROGRESS, 0.0F);
		builder.define(DATA_CROP_OX, 0.0F);
		builder.define(DATA_CROP_OY, 0.0F);
		builder.define(DATA_CROP_OZ, 0.0F);
	}

	public int aiState() {
		return entityData.get(DATA_STATE);
	}

	void setAiState(int state) {
		entityData.set(DATA_STATE, state);
	}

	public boolean hasLegs() {
		return entityData.get(DATA_HAS_LEGS);
	}

	public int fedCount() {
		return entityData.get(DATA_FED_COUNT);
	}

	public float cropProgress() {
		return entityData.get(DATA_CROP_PROGRESS);
	}

	public float cropOffsetX() {
		return entityData.get(DATA_CROP_OX);
	}

	public float cropOffsetY() {
		return entityData.get(DATA_CROP_OY);
	}

	public float cropOffsetZ() {
		return entityData.get(DATA_CROP_OZ);
	}

	public void snapToCardinalYaw(float yaw) {
		float snapped = Math.round(yaw / 90.0F) * 90.0F;
		this.restingYaw = Mth.wrapDegrees(snapped);
		this.yawInit = true;
		setYRot(restingYaw);
		setYHeadRot(restingYaw);
		yBodyRot = restingYaw;
		yRotO = restingYaw;
		yBodyRotO = restingYaw;
		yHeadRotO = restingYaw;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putBoolean("HasLegs", hasLegs());
		out.putInt("FedCount", fedCount());
		out.putFloat("RestingYaw", restingYaw);
		out.putBoolean("YawInit", yawInit);
		if (!sparedFeeders.isEmpty()) {
			StringBuilder sb = new StringBuilder();
			for (UUID id : sparedFeeders) {
				if (!sb.isEmpty()) sb.append(',');
				sb.append(id);
			}
			out.putString("SparedFeeders", sb.toString());
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		entityData.set(DATA_HAS_LEGS, in.getBooleanOr("HasLegs", false));
		entityData.set(DATA_FED_COUNT, in.getIntOr("FedCount", 0));
		restingYaw = in.getFloatOr("RestingYaw", getYRot());
		yawInit = in.getBooleanOr("YawInit", false);
		sparedFeeders.clear();
		String raw = in.getStringOr("SparedFeeders", "");
		if (!raw.isEmpty()) {
			for (String part : raw.split(",")) {
				try {
					sparedFeeders.add(UUID.fromString(part.trim()));
				} catch (IllegalArgumentException ignored) {
				}
			}
		}
		if (hasLegs()) {
			setAiState(STATE_PROWLING);
		}
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new ProwlAndCropGoal(this));
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return false;
	}

	@Override
	public void travel(Vec3 movementInput) {
		int s = aiState();
		if (!hasLegs() || s == STATE_STATUE || s == STATE_FLATTERED || s == STATE_FEEDING
				|| s == STATE_EXTRUDING || s == STATE_BETRAYAL || s == STATE_CROPPING) {
			setDeltaMovement(0.0, Math.min(0.0, getDeltaMovement().y), 0.0);
			super.travel(Vec3.ZERO);
			return;
		}
		super.travel(movementInput);
	}

	@Override
	public boolean isPushable() {
		return hasLegs() && aiState() == STATE_PROWLING && super.isPushable();
	}

	private boolean isPacified(Player player) {
		Integer until = pacifiedUntil.get(player.getUUID());
		if (until == null) return false;
		if (tickCount > until) {
			pacifiedUntil.remove(player.getUUID());
			return false;
		}
		return true;
	}

	private boolean isProtected(LivingEntity entity) {
		if (entity == this || !entity.isAlive()) return true;
		if (entity instanceof Player p) {
			if (p.isCreative() || p.isSpectator()) return true;
			return isPacified(p) || sparedFeeders.contains(p.getUUID());
		}
		return entity instanceof Photoshop;
	}

	/** Called when a player snaps a photo of Photoshop with the camera. */
	public void onPhotographedBy(ServerPlayer player) {
		if (!isAlive()) return;
		pacifiedUntil.put(player.getUUID(), tickCount + PHOTO_PACIFY_TICKS);
		stillnessTicks.remove(player.getUUID());

		if (aiState() == STATE_CROPPING && player.getUUID().equals(cropTargetId)) {
			clearCropBox();
		}
		if (aiState() != STATE_FEEDING && aiState() != STATE_EXTRUDING && aiState() != STATE_BETRAYAL) {
			flatteredTicks = 80;
			setAiState(STATE_FLATTERED);
			getNavigation().stop();
		}
		playSound(Monsters.PHOTOSHOP_CAMERA_FLATTER, 1.0F, 0.96F + random.nextFloat() * 0.1F);
		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(STATIC_DUST, getX(), getY() + 1.5, getZ(), 10, 0.45, 0.45, 0.45, 0.04);
		}
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.photoshop.photographed")
				.withStyle(ChatFormatting.AQUA));
	}

	/** Called periodically while a player films Photoshop with the camcorder. */
	public void onFilmedBy(ServerPlayer player) {
		if (!isAlive()) return;
		int existing = pacifiedUntil.getOrDefault(player.getUUID(), 0);
		pacifiedUntil.put(player.getUUID(), Math.max(existing, tickCount + 120));
		stillnessTicks.remove(player.getUUID());
		if (aiState() == STATE_CROPPING && player.getUUID().equals(cropTargetId)) {
			clearCropBox();
		}
		if (aiState() == STATE_STATUE || aiState() == STATE_PROWLING) {
			flatteredTicks = Math.max(flatteredTicks, 28);
			setAiState(STATE_FLATTERED);
		}
		int last = lastFilmHintTick.getOrDefault(player.getUUID(), -9999);
		if (tickCount - last >= 200) {
			lastFilmHintTick.put(player.getUUID(), tickCount);
			playSound(Monsters.PHOTOSHOP_CAMERA_FLATTER, 0.75F, 1.05F);
			player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.photoshop.filmed")
					.withStyle(ChatFormatting.AQUA));
		}
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		ItemStack held = player.getMainHandItem();
		if (held.isEmpty() || held.is(FieldKit.CAMERA) || held.is(FieldKit.CAMCORDER)) {
			return InteractionResult.PASS;
		}
		if (aiState() == STATE_FEEDING || aiState() == STATE_EXTRUDING || aiState() == STATE_BETRAYAL) {
			return InteractionResult.PASS;
		}
		if (!level().isClientSide() && level() instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
			if (!player.getAbilities().instabuild) {
				held.shrink(1);
			}
			beginFeeding(sl, player.position().add(0.0, 0.6, 0.0), sp.getUUID(), sp);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (isInvulnerableTo(level, source)) return false;

		Entity attacker = source.getEntity();
		boolean betrayal = false;
		if (attacker instanceof ServerPlayer sp) {
			betrayal = isPacified(sp) || aiState() == STATE_FLATTERED;
			pacifiedUntil.remove(sp.getUUID());
			sparedFeeders.remove(sp.getUUID());
		}

		boolean hurt = super.hurtServer(level, source, amount);
		if (!hurt) return false;

		level.sendParticles(CRIMSON_DUST, getX(), getY() + 1.1, getZ(), 10, 0.45, 0.45, 0.45, 0.06);

		if (betrayal && attacker instanceof ServerPlayer sp && sp.isAlive()
				&& !sp.isCreative() && !sp.isSpectator()
				&& level.getDifficulty() != Difficulty.PEACEFUL) {
			triggerBetrayalCrop(level, sp);
		} else if (attacker instanceof LivingEntity le && (!(le instanceof Player p) || (!p.isCreative() && !p.isSpectator()))) {
			setTarget(le);
		}
		return true;
	}

	private void triggerBetrayalCrop(ServerLevel level, ServerPlayer attacker) {
		clearCropBox();
		flatteredTicks = 0;
		betrayalTicks = 28;
		setAiState(STATE_BETRAYAL);
		cropCenter = attacker.position();
		syncCropBoxOffsets(1.0F);

		level.broadcastEntityEvent(this, EVENT_BETRAYAL);
		playSound(Monsters.PHOTOSHOP_CROP_SEVER, 1.3F, 0.88F);
		level.sendParticles(CRIMSON_DUST, attacker.getX(), attacker.getY() + 1.0, attacker.getZ(), 28, 0.45, 0.75, 0.45, 0.12);
		level.sendParticles(ParticleTypes.SMOKE, attacker.getX(), attacker.getY() + 1.0, attacker.getZ(), 14, 0.35, 0.55, 0.35, 0.04);

		attacker.hurtServer(level, level.damageSources().magic(), 26.0F);
		PlayerRpg.drainSanity(attacker, 25.0F);
		attacker.sendOverlayMessage(Component.translatable("message.noclip_backrooms.photoshop.betrayal")
				.withStyle(ChatFormatting.DARK_RED));
	}

	private void beginFeeding(ServerLevel level, Vec3 itemPos, UUID giverId, ServerPlayer giver) {
		clearCropBox();
		flatteredTicks = 0;
		feedingTicks = FEED_DURATION_TICKS;
		feedingItemPos = itemPos;
		activeComputerPos = findNearestComputer(level, 10);
		setAiState(STATE_FEEDING);
		getNavigation().stop();

		int nextFed = fedCount() + 1;
		entityData.set(DATA_FED_COUNT, nextFed);
		if (giverId != null) {
			sparedFeeders.add(giverId);
			pacifiedUntil.put(giverId, tickCount + PHOTO_PACIFY_TICKS);
		}

		level.broadcastEntityEvent(this, EVENT_ARM_GRAB);
		playSound(Monsters.PHOTOSHOP_ARM_GRAB, 1.05F, 1.0F);

		if (giver != null) {
			giver.sendOverlayMessage(Component.translatable("message.noclip_backrooms.photoshop.fed",
					Math.min(nextFed, ITEMS_FOR_LEGS), ITEMS_FOR_LEGS).withStyle(ChatFormatting.GOLD));
		}
	}

	private BlockPos findNearestComputer(ServerLevel level, int radius) {
		BlockPos origin = blockPosition();
		BlockPos best = null;
		double bestDist = Double.MAX_VALUE;
		for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-radius, -3, -radius), origin.offset(radius, 4, radius))) {
			if (isComputerBlock(level.getBlockState(pos))) {
				double d = pos.distSqr(origin);
				if (d < bestDist) {
					bestDist = d;
					best = pos.immutable();
				}
			}
		}
		return best;
	}

	private static boolean isComputerBlock(BlockState state) {
		if (state.isAir()) return false;
		var key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
		if (!BackroomsMod.MOD_ID.equals(key.getNamespace())) return false;
		return COMPUTER_BLOCKS.contains(key.getPath());
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);

		if (!yawInit) {
			snapToCardinalYaw(getYRot());
		}
		if (patrolAnchor == null) {
			patrolAnchor = blockPosition();
		}

		// Clean expired cooldowns
		if (tickCount % 40 == 0) {
			pacifiedUntil.entrySet().removeIf(e -> tickCount > e.getValue());
			sliceCooldowns.entrySet().removeIf(e -> tickCount > e.getValue());
		}
		if (cropCooldown > 0) cropCooldown--;

		// Electronic interference + "don't stand still" check
		if (tickCount % 45 == 0) {
			tickElectronicInterference(level);
		}
		if (tickCount % 20 == 0 && level.getDifficulty() != Difficulty.PEACEFUL) {
			tickStillnessPressure(level);
		}

		// Ambient CRT hum
		if (humCooldown > 0) {
			humCooldown--;
		} else {
			Player near = level.getNearestPlayer(this, 16.0);
			if (near != null) {
				humCooldown = 85 + random.nextInt(50);
				playSound(Monsters.PHOTOSHOP_HUM, 0.55F, 0.96F + random.nextFloat() * 0.08F);
			} else {
				humCooldown = 60;
			}
		}

		// 1. Betrayal retaliation state
		if (betrayalTicks > 0) {
			betrayalTicks--;
			setAiState(STATE_BETRAYAL);
			syncCropBoxOffsets(1.0F);
			if (betrayalTicks == 0) {
				clearCropBox();
				setAiState(hasLegs() ? STATE_PROWLING : STATE_STATUE);
			}
			return;
		}

		// 2. Extruding dark-red rendered item legs
		if (extrudeTicks > 0) {
			extrudeTicks--;
			setAiState(STATE_EXTRUDING);
			if (extrudeTicks % 4 == 0) {
				level.sendParticles(CRIMSON_DUST, getX(), getY() + 0.55, getZ(), 10, 0.5, 0.35, 0.5, 0.04);
			}
			if (extrudeTicks == 0) {
				entityData.set(DATA_HAS_LEGS, true);
				setAiState(STATE_PROWLING);
			}
			return;
		}

		// 3. Feeding: bloody white arm erupts from nearby computer screen (or side portal)
		if (feedingTicks > 0) {
			feedingTicks--;
			setAiState(STATE_FEEDING);
			if (feedingTicks % 3 == 0) {
				Vec3 src = activeComputerPos != null
						? Vec3.atCenterOf(activeComputerPos)
						: position().add(0.8, 1.1, 0.0);
				double t = 1.0 - (feedingTicks / (double) FEED_DURATION_TICKS);
				Vec3 mid = src.lerp(feedingItemPos, Math.sin(t * Math.PI));
				level.sendParticles(CRIMSON_DUST, mid.x, mid.y, mid.z, 4, 0.14, 0.14, 0.14, 0.02);
				level.sendParticles(STATIC_DUST, src.x, src.y, src.z, 2, 0.25, 0.25, 0.25, 0.02);
			}
			if (feedingTicks == 0) {
				if (!hasLegs() && fedCount() >= ITEMS_FOR_LEGS) {
					extrudeTicks = EXTRUDE_DURATION_TICKS;
					setAiState(STATE_EXTRUDING);
					level.broadcastEntityEvent(this, EVENT_EXTRUDE);
					playSound(Monsters.PHOTOSHOP_LEGS_EXTRUDE, 1.2F, 0.95F);
					for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(18.0))) {
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.photoshop.legs_extruded")
								.withStyle(ChatFormatting.DARK_RED));
					}
				} else {
					setAiState(hasLegs() ? STATE_PROWLING : STATE_STATUE);
				}
			}
			return;
		}

		// 4. Check for dropped item offerings on the floor
		if (tickCount % 10 == 0) {
			for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(5.0))) {
				if (!item.isAlive() || item.getAge() < 10) continue;
				ItemStack stack = item.getItem();
				if (stack.isEmpty()) continue;
				UUID giverId = null;
				ServerPlayer giverPlayer = null;
				Entity owner = item.getOwner();
				if (owner instanceof ServerPlayer sp) {
					giverId = sp.getUUID();
					giverPlayer = sp;
				} else if (level.getNearestPlayer(item, 8.0) instanceof ServerPlayer nearSp) {
					giverId = nearSp.getUUID();
					giverPlayer = nearSp;
				}
				Vec3 pos = item.position().add(0.0, 0.25, 0.0);
				if (stack.getCount() > 1) {
					stack.shrink(1);
					item.setItem(stack);
				} else {
					item.discard();
				}
				beginFeeding(level, pos, giverId, giverPlayer);
				return;
			}
		}

		// 5. Camera flattery pose
		if (flatteredTicks > 0) {
			flatteredTicks--;
			setAiState(STATE_FLATTERED);
			getNavigation().stop();
			if (flatteredTicks == 0) {
				setAiState(hasLegs() ? STATE_PROWLING : STATE_STATUE);
			}
			return;
		}

		// 6. Active shrinking Crop Box attack
		if (cropTicks > 0) {
			tickActiveCropBox(level);
			return;
		}

		// 7. Scan for unprotected targets within 5ft (3.2 blocks) to deploy Crop Box
		if (cropCooldown <= 0 && level.getDifficulty() != Difficulty.PEACEFUL) {
			LivingEntity victim = findCropVictim(level);
			if (victim != null) {
				startCropBox(level, victim);
				return;
			}
		}

		// 8. State rest: statue (immobile) or prowling on dark-red rendered legs
		if (hasLegs()) {
			setAiState(STATE_PROWLING);
			if (stepCooldown > 0) {
				stepCooldown--;
			} else if (getDeltaMovement().horizontalDistanceSqr() > 0.002) {
				stepCooldown = 11;
				playSound(Monsters.PHOTOSHOP_STEP, 0.85F, 0.92F + random.nextFloat() * 0.16F);
			}
		} else {
			setAiState(STATE_STATUE);
			setYRot(restingYaw);
			setYHeadRot(restingYaw);
			yBodyRot = restingYaw;
		}
	}

	private void tickElectronicInterference(ServerLevel level) {
		for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(12.0))) {
			if (sp.isCreative() || sp.isSpectator()) continue;
			boolean interfered = false;
			for (InteractionHand hand : InteractionHand.values()) {
				ItemStack stack = sp.getItemInHand(hand);
				if (FlashlightItem.isFlashlight(stack) && FlashlightItem.isLit(stack) && !FlashlightItem.isInfinite(stack)) {
					int cur = FlashlightItem.battery(stack);
					FlashlightItem.setBattery(stack, Math.max(0, cur - 3));
					interfered = true;
				}
			}
			if (interfered) {
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, sp.getX(), sp.getY() + 1.0, sp.getZ(), 5, 0.25, 0.3, 0.25, 0.05);
				playSound(Monsters.PHOTOSHOP_EM_GLITCH, 0.65F, 0.95F + random.nextFloat() * 0.12F);
				int last = lastEmHintTick.getOrDefault(sp.getUUID(), -9999);
				if (tickCount - last >= 400) {
					lastEmHintTick.put(sp.getUUID(), tickCount);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.photoshop.em_interference")
							.withStyle(ChatFormatting.GRAY));
				}
			}
		}
	}

	private void tickStillnessPressure(ServerLevel level) {
		for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(9.0))) {
			if (isProtected(sp)) {
				stillnessTicks.remove(sp.getUUID());
				continue;
			}
			if (sp.getDeltaMovement().horizontalDistanceSqr() < 0.0004) {
				int s = stillnessTicks.getOrDefault(sp.getUUID(), 0) + 20;
				stillnessTicks.put(sp.getUUID(), s);
				if (s >= 80) {
					stillnessTicks.put(sp.getUUID(), 40);
					PlayerRpg.drainSanity(sp, 2.0F);
					playSound(Monsters.PHOTOSHOP_EM_GLITCH, 0.5F, 0.85F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.photoshop.dont_stand_still")
							.withStyle(ChatFormatting.RED));
				}
			} else {
				stillnessTicks.remove(sp.getUUID());
			}
		}
	}

	private LivingEntity findCropVictim(ServerLevel level) {
		LivingEntity best = null;
		double bestDist = CROP_TRIGGER_RADIUS * CROP_TRIGGER_RADIUS;
		for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(CROP_TRIGGER_RADIUS))) {
			if (isProtected(sp)) continue;
			double d = sp.distanceToSqr(this);
			if (d <= bestDist) {
				bestDist = d;
				best = sp;
			}
		}
		if (best != null) return best;

		// When prowling on dark-red legs, may also crop nearby hostile entities if no unprotected player is closer
		if (hasLegs()) {
			for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(CROP_TRIGGER_RADIUS))) {
				if (mob instanceof Player || isProtected(mob)) continue;
				double d = mob.distanceToSqr(this);
				if (d <= bestDist) {
					bestDist = d;
					best = mob;
				}
			}
		}
		return best;
	}

	private void startCropBox(ServerLevel level, LivingEntity victim) {
		cropTicks = CROP_DURATION_TICKS;
		cropShrinkSoundPlayed = false;
		cropCenter = victim.position();
		cropTargetId = victim.getUUID();
		setAiState(STATE_CROPPING);
		getNavigation().stop();
		syncCropBoxOffsets(0.05F);

		level.broadcastEntityEvent(this, EVENT_CROP_DEPLOY);
		playSound(Monsters.PHOTOSHOP_CROP_DEPLOY, 1.1F, 1.0F);
		if (victim instanceof ServerPlayer sp) {
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.photoshop.crop_warning")
					.withStyle(ChatFormatting.RED));
		}
	}

	private void tickActiveCropBox(ServerLevel level) {
		setAiState(STATE_CROPPING);
		cropTicks--;
		float progress = Mth.clamp(1.0F - (cropTicks / (float) CROP_DURATION_TICKS), 0.05F, 1.0F);
		syncCropBoxOffsets(progress);

		if (!cropShrinkSoundPlayed && progress >= 0.30F) {
			cropShrinkSoundPlayed = true;
			playSound(Monsters.PHOTOSHOP_CROP_SHRINK, 1.0F, 1.0F);
		}

		float halfW = Mth.lerp(progress, 1.35F, 0.28F);
		float boxH = Mth.lerp(progress, 2.35F, 0.70F);

		// Check entities crossing the shrinking black-bordered crop shell
		for (LivingEntity le : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(6.0))) {
			if (isProtected(le)) continue;
			double dx = Math.abs(le.getX() - cropCenter.x);
			double dz = Math.abs(le.getZ() - cropCenter.z);
			double dy = le.getY() - cropCenter.y;
			if (dy < -0.3 || dy > boxH + 0.3) continue;

			boolean nearXWall = Math.abs(dx - halfW) <= 0.26 && dz <= halfW + 0.26;
			boolean nearZWall = Math.abs(dz - halfW) <= 0.26 && dx <= halfW + 0.26;
			if (nearXWall || nearZWall) {
				int readyAt = sliceCooldowns.getOrDefault(le.getUUID(), 0);
				if (tickCount >= readyAt) {
					sliceCooldowns.put(le.getUUID(), tickCount + 8);
					le.hurtServer(level, level.damageSources().magic(), 4.0F);
					playSound(Monsters.PHOTOSHOP_CROP_SEVER, 0.85F, 1.15F);
					level.sendParticles(CRIMSON_DUST, le.getX(), le.getY() + 0.9, le.getZ(), 10, 0.2, 0.4, 0.2, 0.06);
				}
			}
		}

		// Final closure: crop the existence of anything still trapped inside
		if (cropTicks <= 0) {
			boolean hitAny = false;
			float dmg = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
			for (LivingEntity le : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(6.0))) {
				if (isProtected(le)) continue;
				double dx = Math.abs(le.getX() - cropCenter.x);
				double dz = Math.abs(le.getZ() - cropCenter.z);
				double dy = le.getY() - cropCenter.y;
				if (dx <= halfW + 0.35 && dz <= halfW + 0.35 && dy >= -0.3 && dy <= boxH + 0.4) {
					hitAny = true;
					le.hurtServer(level, level.damageSources().magic(), dmg);
					le.addEffect(new MobEffectInstance(MobEffects.WITHER, 40, 0));
					if (le instanceof ServerPlayer sp) {
						PlayerRpg.drainSanity(sp, 14.0F);
					}
					level.sendParticles(CRIMSON_DUST, le.getX(), le.getY() + 1.0, le.getZ(), 24, 0.35, 0.65, 0.35, 0.1);
					level.sendParticles(ParticleTypes.LARGE_SMOKE, le.getX(), le.getY() + 0.9, le.getZ(), 10, 0.3, 0.5, 0.3, 0.03);
				}
			}
			if (hitAny) {
				playSound(Monsters.PHOTOSHOP_CROP_SEVER, 1.2F, 0.92F);
			}
			clearCropBox();
			cropCooldown = CROP_COOLDOWN_TICKS;
			setAiState(hasLegs() ? STATE_PROWLING : STATE_STATUE);
		}
	}

	private void syncCropBoxOffsets(float progress) {
		entityData.set(DATA_CROP_PROGRESS, progress);
		entityData.set(DATA_CROP_OX, (float) (cropCenter.x - getX()));
		entityData.set(DATA_CROP_OY, (float) (cropCenter.y - getY()));
		entityData.set(DATA_CROP_OZ, (float) (cropCenter.z - getZ()));
	}

	private void clearCropBox() {
		cropTicks = 0;
		cropTargetId = null;
		entityData.set(DATA_CROP_PROGRESS, 0.0F);
		entityData.set(DATA_CROP_OX, 0.0F);
		entityData.set(DATA_CROP_OY, 0.0F);
		entityData.set(DATA_CROP_OZ, 0.0F);
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_CROP_DEPLOY) {
			cropDeployAnimation.start(tickCount);
		} else if (id == EVENT_BETRAYAL) {
			betrayalAnimation.start(tickCount);
		} else if (id == EVENT_ARM_GRAB) {
			armGrabAnimation.start(tickCount);
		} else if (id == EVENT_EXTRUDE) {
			extrudeAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.PHOTOSHOP_HUM;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.PHOTOSHOP_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.PHOTOSHOP_DEATH;
	}

	/** Mobile hunting behavior once Entity 104 extrudes its dark-red rendered item legs. */
	private static final class ProwlAndCropGoal extends Goal {
		private final Photoshop mob;
		private int repath;

		ProwlAndCropGoal(Photoshop mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return mob.hasLegs() && mob.aiState() == STATE_PROWLING;
		}

		@Override
		public boolean canContinueToUse() {
			return canUse();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void start() {
			repath = 0;
		}

		@Override
		public void stop() {
			mob.getNavigation().stop();
		}

		@Override
		public void tick() {
			if (!(mob.level() instanceof ServerLevel sl)) return;
			LivingEntity prey = findPrey(sl);
			if (prey != null) {
				mob.getLookControl().setLookAt(prey, 30.0F, 30.0F);
				if (--repath <= 0) {
					repath = 8;
					mob.getNavigation().moveTo(prey, 1.08);
				}
			} else if (mob.patrolAnchor != null && mob.getNavigation().isDone() && mob.random.nextInt(30) == 0) {
				double ox = mob.patrolAnchor.getX() + (mob.random.nextDouble() - 0.5) * 14.0;
				double oz = mob.patrolAnchor.getZ() + (mob.random.nextDouble() - 0.5) * 14.0;
				mob.getNavigation().moveTo(ox, mob.patrolAnchor.getY(), oz, 0.85);
			}
		}

		private LivingEntity findPrey(ServerLevel sl) {
			if (sl.getDifficulty() == Difficulty.PEACEFUL) return null;
			LivingEntity best = null;
			double bestDist = 26.0 * 26.0;
			for (ServerPlayer sp : sl.getEntitiesOfClass(ServerPlayer.class, mob.getBoundingBox().inflate(26.0))) {
				if (mob.isProtected(sp)) continue;
				double d = sp.distanceToSqr(mob);
				if (d < bestDist) {
					bestDist = d;
					best = sp;
				}
			}
			return best;
		}
	}
}
