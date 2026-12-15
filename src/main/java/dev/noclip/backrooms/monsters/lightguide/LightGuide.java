package dev.noclip.backrooms.monsters.lightguide;

import dev.noclip.backrooms.monsters.Monsters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Entity 35 - Light Guide (微光嚮導):
 * A benign, nigh-omniscient 5–15 cm singularity of pure light that floats freely, phases through walls when needed,
 * cannot be killed, communicates through rhythmic dancing and color shifts, cooperates with other Light Guides,
 * warns wanderers away from hostile entities, and guides them toward supplies, Almond Water, or exits.
 */
public class LightGuide extends PathfinderMob {
	public static final int MODE_HOVER = 0;
	public static final int MODE_DANCE = 1;
	public static final int MODE_SUPPLY = 2;
	public static final int MODE_WARN = 3;
	public static final int MODE_DISTURBED = 4;

	private static final EntityDataAccessor<Integer> DATA_MODE =
			SynchedEntityData.defineId(LightGuide.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_PHASED =
			SynchedEntityData.defineId(LightGuide.class, EntityDataSerializers.BOOLEAN);

	private static final byte EVENT_DISTURBED = 4;
	private static final byte EVENT_CHIME = 5;

	private static final int COLOR_CYAN = 0x3FE0C8;
	private static final int COLOR_GOLD = 0xFFE27A;
	private static final int COLOR_WARN = 0xFF5E3A;
	private static final int COLOR_DISTURBED = 0xD8D4FF;

	public static final int DEFAULT_MARBLE_LIFETIME_TICKS = 150 * 20;

	public final AnimationState disturbedAnimation = new AnimationState();

	private @Nullable UUID ownerUuid;
	private @Nullable UUID guidedPlayerUuid;
	private @Nullable Vec3 guidedWaypoint;
	private boolean pathAnchored;
	private boolean pathEngaged;
	private int lifetimeTicks = -1;
	private int aloneTicks;
	private int disturbedTicks;
	private int hitCount;
	private int hitResetTicks;
	private int warnSoundCooldown;
	private int supplyScanCooldown;
	private @Nullable Vec3 cachedSupplyPos;
	private int phaseBlinkTicks;
	private int nextPhaseBlinkIn = 340;
	private Vec3 recoilAway = Vec3.ZERO;

	public LightGuide(EntityType<? extends LightGuide> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.MOVEMENT_SPEED, 0.30)
				.add(Attributes.FLYING_SPEED, 0.42)
				.add(Attributes.FOLLOW_RANGE, 32.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_MODE, MODE_HOVER);
		builder.define(DATA_PHASED, false);
	}

	public int mode() {
		return entityData.get(DATA_MODE);
	}

	private void setMode(int mode) {
		entityData.set(DATA_MODE, mode);
	}

	public boolean isPhased() {
		return entityData.get(DATA_PHASED);
	}

	private void setPhased(boolean phased) {
		entityData.set(DATA_PHASED, phased);
	}

	public void setOwnerUuid(@Nullable UUID ownerUuid) {
		this.ownerUuid = ownerUuid;
	}

	public void setLifetimeTicks(int ticks) {
		this.lifetimeTicks = ticks;
	}

	public void setPathAnchored(boolean anchored) {
		this.pathAnchored = anchored;
	}

	public boolean isPathAnchored() {
		return pathAnchored;
	}

	public void setGuidedWaypoint(@Nullable Vec3 waypoint, @Nullable UUID playerUuid) {
		this.guidedWaypoint = waypoint;
		this.guidedPlayerUuid = playerUuid;
	}

	@Override
	public boolean isNoGravity() {
		return true;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
		// Pure light orb hovers freely and never takes fall damage.
	}

	@Override
	protected void registerGoals() {
		// Driven directly by 3D steering in customServerAiStep so it hovers, dances, and phases cleanly.
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide() && !isPhased() && tickCount % 3 == 0) {
			int col = switch (mode()) {
				case MODE_SUPPLY -> COLOR_GOLD;
				case MODE_WARN -> COLOR_WARN;
				case MODE_DISTURBED -> COLOR_DISTURBED;
				default -> COLOR_CYAN;
			};
			level().addParticle(new DustParticleOptions(col, 0.65F),
					getX() + (random.nextDouble() - 0.5) * 0.28,
					getY() + 0.16 + (random.nextDouble() - 0.5) * 0.22,
					getZ() + (random.nextDouble() - 0.5) * 0.28,
					0.0, 0.015, 0.0);
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);

		if (warnSoundCooldown > 0) warnSoundCooldown--;
		if (supplyScanCooldown > 0) supplyScanCooldown--;
		if (hitResetTicks > 0 && --hitResetTicks == 0) hitCount = 0;

		if (lifetimeTicks > 0 && --lifetimeTicks == 0) {
			fadeAway(level);
			return;
		}

		ServerPlayer focus = findFocusPlayer(level, 40.0);
		if (focus == null) {
			if (++aloneTicks > 600) {
				fadeAway(level);
			} else {
				setDeltaMovement(Vec3.ZERO);
				LightGuideLights.updateGuide(level, this, false);
			}
			return;
		}
		aloneTicks = 0;

		if (disturbedTicks > 0) {
			disturbedTicks--;
			setMode(MODE_DISTURBED);
			setPhased(disturbedTicks <= 10);
			this.noPhysics = true;
			Vec3 target = position().add(recoilAway.scale(0.35));
			steerToward(level, target, 0.24, true);
			LightGuideLights.updateGuide(level, this, !isPhased());
			if (disturbedTicks == 0 && !pathAnchored && hitCount >= 2) {
				fadeAway(level);
			}
			return;
		}

		if (!pathAnchored) {
			if (phaseBlinkTicks > 0) {
				phaseBlinkTicks--;
				setPhased(true);
				if (phaseBlinkTicks == 0) {
					Vec3 reappear = focus.getEyePosition().add(focus.getLookAngle().scale(2.4));
					setPos(reappear.x, reappear.y, reappear.z);
					setPhased(false);
					playSound(Monsters.LIGHT_GUIDE_CHIME, 0.45F, 1.35F);
				}
				setDeltaMovement(Vec3.ZERO);
				LightGuideLights.updateGuide(level, this, false);
				return;
			}
			if (--nextPhaseBlinkIn <= 0) {
				nextPhaseBlinkIn = 360 + random.nextInt(260);
				if (mode() == MODE_HOVER) {
					phaseBlinkTicks = 24;
					return;
				}
			}
		}
		setPhased(false);

		LivingEntity threat = findNearestThreat(level, focus, 16.0);
		if (threat != null) {
			handleThreatGuidance(level, focus, threat);
			LightGuideLights.updateGuide(level, this, true);
			return;
		}

		if (pathAnchored && guidedWaypoint != null) {
			handlePathGuidance(level, focus, guidedWaypoint);
			LightGuideLights.updateGuide(level, this, true);
			return;
		}

		handleFreeGuidance(level, focus);
		LightGuideLights.updateGuide(level, this, true);
	}

	private void handleThreatGuidance(ServerLevel level, ServerPlayer focus, LivingEntity threat) {
		setMode(MODE_WARN);
		if (warnSoundCooldown == 0) {
			warnSoundCooldown = 120;
			playSound(Monsters.LIGHT_GUIDE_WARN, 0.7F, 1.1F);
		}
		Vec3 away = focus.position().subtract(threat.position());
		Vec3 flatAway = new Vec3(away.x, 0.0, away.z);
		if (flatAway.lengthSqr() < 1.0E-4) flatAway = new Vec3(1.0, 0.0, 0.0);
		else flatAway = flatAway.normalize();

		Vec3 safeSpot = focus.getEyePosition().add(flatAway.scale(3.6)).add(0.0, 0.25, 0.0);
		Vec3 coop = cooperationOffset(level);
		steerToward(level, safeSpot.add(coop), 0.28, false);
	}

	private void handlePathGuidance(ServerLevel level, ServerPlayer focus, Vec3 waypoint) {
		Vec3 eyeTarget = new Vec3(waypoint.x, waypoint.y + 1.25, waypoint.z);
		double distPlayerToMe = focus.getEyePosition().distanceTo(position());
		if (!pathEngaged) {
			// Level 8 Wiki scene: descend to eye level ~2 blocks in front, waiting patiently & curiously.
			if (distPlayerToMe <= 2.4) {
				pathEngaged = true;
				playSound(Monsters.LIGHT_GUIDE_DANCE, 0.65F, 1.15F);
			} else {
				setMode(MODE_HOVER);
				Vec3 front = focus.getEyePosition().add(focus.getLookAngle().multiply(1, 0, 1).normalize().scale(2.1));
				steerToward(level, front.add(cooperationOffset(level)), 0.16, false);
				return;
			}
		}

		setMode(MODE_DANCE);
		// Wait eagerly at the next cavern opening if the wanderer falls behind.
		double distMeToGoal = position().distanceTo(eyeTarget);
		Vec3 desired = distMeToGoal < 0.7 && distPlayerToMe > 3.2
				? eyeTarget.add(0.0, 0.15 * Math.sin(tickCount * 0.2), 0.0)
				: eyeTarget;
		if (distPlayerToMe > 11.0) {
			// Drift partway back so the wanderer doesn't lose the guide in dark twists.
			desired = focus.getEyePosition().lerp(eyeTarget, 0.45);
		}
		steerToward(level, desired.add(cooperationOffset(level)), 0.26, false);
	}

	private void handleFreeGuidance(ServerLevel level, ServerPlayer focus) {
		if (supplyScanCooldown <= 0) {
			supplyScanCooldown = 20;
			cachedSupplyPos = scanSupplyOrAlly(level, focus);
		}
		if (cachedSupplyPos != null) {
			setMode(MODE_SUPPLY);
			Vec3 target = cachedSupplyPos.add(0.0, 1.35, 0.0);
			double distPlayer = focus.getEyePosition().distanceTo(position());
			Vec3 desired = distPlayer > 8.5 ? focus.getEyePosition().lerp(target, 0.45) : target;
			steerToward(level, desired.add(cooperationOffset(level)), 0.22, false);
			return;
		}

		boolean dancing = (tickCount / 80) % 2 == 1;
		setMode(dancing ? MODE_DANCE : MODE_HOVER);
		double orbitAngle = (tickCount * 0.04) + (getUUID().hashCode() & 0xFF) * 0.05;
		Vec3 companionSpot = focus.getEyePosition()
				.add(Math.cos(orbitAngle) * 2.1, 0.25 + 0.2 * Math.sin(tickCount * 0.08), Math.sin(orbitAngle) * 2.1);
		steerToward(level, companionSpot.add(cooperationOffset(level)), 0.18, false);
	}

	private @Nullable Vec3 scanSupplyOrAlly(ServerLevel level, ServerPlayer focus) {
		Vec3 bestPos = null;
		double bestDist = Double.MAX_VALUE;
		Vec3 from = focus.position();

		// 1. Dropped Almond Water or Xenon Marbles
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(24.0))) {
			String path = item.getItem().getItem().builtInRegistryHolder().key().identifier().getPath();
			if (path.contains("almond") || path.contains("xenon_marble")) {
				double d = item.position().distanceToSqr(from);
				if (d < bestDist) {
					bestDist = d;
					bestPos = item.position();
				}
			}
		}
		if (bestPos != null) return bestPos;

		// 2. Non-empty supply containers within 22 blocks
		BlockPos center = focus.blockPosition();
		for (int dx = -20; dx <= 20; dx += 2) {
			for (int dy = -6; dy <= 6; dy += 2) {
				for (int dz = -20; dz <= 20; dz += 2) {
					BlockPos p = center.offset(dx, dy, dz);
					if (!level.hasChunkAt(p)) continue;
					BlockEntity be = level.getBlockEntity(p);
					if (be instanceof Container c && !c.isEmpty()) {
						double d = p.distToCenterSqr(from);
						if (d < bestDist) {
							bestDist = d;
							bestPos = Vec3.atCenterOf(p);
						}
					}
				}
			}
		}
		if (bestPos != null) return bestPos;

		// 3. Distant fellow survivors (multiplayer)
		for (ServerPlayer other : level.players()) {
			if (other == focus || !other.isAlive() || other.isSpectator()) continue;
			double d = other.distanceToSqr(focus);
			if (d > 10.0 * 10.0 && d < 32.0 * 32.0 && d < bestDist) {
				bestDist = d;
				bestPos = other.position();
			}
		}
		return bestPos;
	}

	private Vec3 cooperationOffset(ServerLevel level) {
		List<LightGuide> siblings = level.getEntitiesOfClass(LightGuide.class, getBoundingBox().inflate(16.0));
		if (siblings.size() <= 1) return Vec3.ZERO;
		List<UUID> sorted = sortedTeamIds(siblings);
		int rank = sorted.indexOf(getUUID());
		return cooperationOffset(rank, sorted.size(), tickCount / 20.0F);
	}

	/** Pure deterministic formation offset so multiple Light Guides cooperate around a goal instead of stacking. */
	public static Vec3 cooperationOffset(int rank, int total, float timeSec) {
		if (rank <= 0 || total <= 1) return Vec3.ZERO;
		int wing = rank - 1;
		int count = Math.max(1, total - 1);
		double angle = wing * (Math.PI * 2.0 / count) + timeSec * 1.4;
		return new Vec3(Math.cos(angle) * 1.35, 0.28 * Math.sin(timeSec * 2.4 + rank), Math.sin(angle) * 1.35);
	}

	public static List<UUID> sortedTeamIds(List<? extends LightGuide> guides) {
		List<UUID> ids = new ArrayList<>(guides.size());
		for (LightGuide g : guides) ids.add(g.getUUID());
		ids.sort(Comparator.naturalOrder());
		return ids;
	}

	private void steerToward(ServerLevel level, Vec3 target, double maxSpeed, boolean forcePhase) {
		Vec3 diff = target.subtract(position());
		double dist = diff.length();
		if (dist < 0.08) {
			setDeltaMovement(getDeltaMovement().scale(0.4));
			this.noPhysics = forcePhase;
			return;
		}
		boolean blocked = forcePhase;
		if (!blocked) {
			HitResult hit = level.clip(new ClipContext(position().add(0, 0.19, 0), target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
			blocked = hit.getType() == HitResult.Type.BLOCK;
		}
		this.noPhysics = blocked;

		double speed = Math.min(maxSpeed, Math.max(0.06, dist * 0.22));
		Vec3 desiredVel = diff.scale(speed / dist);
		setDeltaMovement(getDeltaMovement().lerp(desiredVel, 0.32));

		float targetYaw = (float) (Mth.atan2(-desiredVel.x, desiredVel.z) * Mth.RAD_TO_DEG);
		setYRot(Mth.rotLerp(0.2F, getYRot(), targetYaw));
		yBodyRot = getYRot();
		yHeadRot = getYRot();
	}

	private @Nullable ServerPlayer findFocusPlayer(ServerLevel level, double maxRange) {
		if (guidedPlayerUuid != null && level.getPlayerByUUID(guidedPlayerUuid) instanceof ServerPlayer sp
				&& sp.isAlive() && !sp.isSpectator() && sp.distanceToSqr(this) <= maxRange * maxRange) {
			return sp;
		}
		if (ownerUuid != null && level.getPlayerByUUID(ownerUuid) instanceof ServerPlayer sp
				&& sp.isAlive() && !sp.isSpectator() && sp.distanceToSqr(this) <= maxRange * maxRange) {
			return sp;
		}
		ServerPlayer best = null;
		double bestSqr = maxRange * maxRange;
		for (ServerPlayer sp : level.players()) {
			if (!sp.isAlive() || sp.isSpectator()) continue;
			double d2 = distanceToSqr(sp);
			if (d2 < bestSqr) {
				bestSqr = d2;
				best = sp;
			}
		}
		return best;
	}

	private @Nullable LivingEntity findNearestThreat(ServerLevel level, ServerPlayer focus, double radius) {
		LivingEntity best = null;
		double bestSqr = radius * radius;
		for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, focus.getBoundingBox().inflate(radius),
				e -> e instanceof Enemy && e.isAlive())) {
			double d2 = mob.distanceToSqr(focus);
			if (d2 < bestSqr) {
				bestSqr = d2;
				best = mob;
			}
		}
		return best;
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		if (!(level() instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;

		sl.broadcastEntityEvent(this, EVENT_CHIME);
		playSound(Monsters.LIGHT_GUIDE_CHIME, 0.85F, 1.2F + random.nextFloat() * 0.15F);
		sl.sendParticles(new DustParticleOptions(COLOR_CYAN, 1.0F), getX(), getY() + 0.2, getZ(), 10, 0.25, 0.25, 0.25, 0.02);

		if (pathAnchored) {
			pathEngaged = true;
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.light_guide.follow"));
		} else if (mode() == MODE_WARN) {
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.light_guide.warn"));
		} else if (mode() == MODE_SUPPLY) {
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.light_guide.supply"));
		} else {
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.light_guide.calm"));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		// Wiki Entity 35: impossible to kill; phases away & looks bothered without retaliating.
		disturbedTicks = 35;
		hitCount++;
		hitResetTicks = 200;
		setMode(MODE_DISTURBED);
		level.broadcastEntityEvent(this, EVENT_DISTURBED);
		playSound(Monsters.LIGHT_GUIDE_DISTURBED, 0.85F, 0.9F + random.nextFloat() * 0.1F);
		level.sendParticles(new DustParticleOptions(COLOR_DISTURBED, 1.1F), getX(), getY() + 0.2, getZ(), 14, 0.3, 0.3, 0.3, 0.03);
		if (source.getEntity() != null) {
			Vec3 away = position().subtract(source.getEntity().position());
			Vec3 flat = new Vec3(away.x, 0.2, away.z);
			recoilAway = flat.lengthSqr() > 1.0E-4 ? flat.normalize() : new Vec3(0, 0.2, 1);
		}
		if (source.getEntity() instanceof ServerPlayer sp) {
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.light_guide.disturbed"));
		}
		return false;
	}

	private void fadeAway(ServerLevel level) {
		LightGuideLights.clearEntity(level.getServer(), getUUID());
		level.sendParticles(new DustParticleOptions(COLOR_CYAN, 0.9F), getX(), getY() + 0.2, getZ(), 12, 0.25, 0.25, 0.25, 0.02);
		playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.45F, 1.6F);
		discard();
	}

	@Override
	public void remove(RemovalReason reason) {
		if (!level().isClientSide() && level() instanceof ServerLevel sl) {
			LightGuideLights.clearEntity(sl.getServer(), getUUID());
		}
		super.remove(reason);
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_DISTURBED) {
			disturbedAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return !pathAnchored && lifetimeTicks < 0;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("LifetimeTicks", lifetimeTicks);
		output.putBoolean("PathAnchored", pathAnchored);
		output.putBoolean("PathEngaged", pathEngaged);
		if (ownerUuid != null) output.putString("OwnerUuid", ownerUuid.toString());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		lifetimeTicks = input.getIntOr("LifetimeTicks", -1);
		pathAnchored = input.getBooleanOr("PathAnchored", false);
		pathEngaged = input.getBooleanOr("PathEngaged", false);
		String owner = input.getStringOr("OwnerUuid", "");
		if (!owner.isEmpty()) {
			try {
				ownerUuid = UUID.fromString(owner);
			} catch (IllegalArgumentException ignored) {
				ownerUuid = null;
			}
		}
	}
}
