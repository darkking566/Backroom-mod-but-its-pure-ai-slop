package dev.noclip.backrooms.monsters.dunkling;

import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.Tuning;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Entity 12 - Woodland Dunkling Subspecies (灌籃崽亞種):
 * Chubby mouthless elephant-like entity with intertwined sharp twisted horns and a human-arm-like trunk
 * adapted to dimly lit crimson-moss caves (Wikidot Entity 12).
 * <ul>
 *   <li>Shy in the wild: bolts/hides its trunk if approached loudly or sprinted at; tamed instantaneously by gently
 *       tapping its trunk tip with an empty hand.</li>
 *   <li>Loyal guardian &amp; elder taboo: defends/follows its handler, sits on command, pulls prey inward with its
 *       hand-trunk and gores with twisted horns — yet ALWAYS refuses to harm elders or elderly figures.</li>
 *   <li>Clonal grooming (choice 3B): trimming overgrown horns with shears produces a smaller adapted clone.</li>
 * </ul>
 */
public class Dunkling extends PathfinderMob {
	public static final int STATE_WILD = 0;
	public static final int STATE_SHY = 1;
	public static final int STATE_TAMED = 2;
	public static final int STATE_SITTING = 3;
	public static final int STATE_ATTACKING = 4;

	public static final int MAX_LOCAL_CLONES = 6;
	public static final int CLONE_COOLDOWN_TICKS = 20 * 300;
	private static final byte EVENT_RAM_GRAB = 4;
	private static final int RAM_TICKS = 16;
	private static final int PULL_AT = 5;
	private static final int HIT_AT = 11;

	private static final EntityDataAccessor<Integer> DATA_STATE =
			SynchedEntityData.defineId(Dunkling.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_TAMED =
			SynchedEntityData.defineId(Dunkling.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_SITTING =
			SynchedEntityData.defineId(Dunkling.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_BABY_CLONE =
			SynchedEntityData.defineId(Dunkling.class, EntityDataSerializers.BOOLEAN);

	public final AnimationState ramGrabAnimation = new AnimationState();

	private @Nullable UUID ownerUuid;
	private int shyTicks;
	private int cloneCooldown;
	private int ramTimer = -1;
	private int ramCooldown;
	private @Nullable LivingEntity ramTarget;
	private @Nullable Vec3 fleeOrigin;
	private int elderWarnTick = -200;

	public Dunkling(EntityType<? extends Dunkling> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, Tuning.hp(32))
				.add(Attributes.ATTACK_DAMAGE, 5.5)
				.add(Attributes.MOVEMENT_SPEED, 0.21)
				.add(Attributes.FOLLOW_RANGE, 20.0)
				.add(Attributes.ARMOR, 5.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.75)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_WILD);
		builder.define(DATA_TAMED, false);
		builder.define(DATA_SITTING, false);
		builder.define(DATA_BABY_CLONE, false);
	}

	public int aiState() {
		return entityData.get(DATA_STATE);
	}

	private void setAiState(int state) {
		entityData.set(DATA_STATE, state);
	}

	public boolean isTamed() {
		return entityData.get(DATA_TAMED);
	}

	public void setTamed(boolean tamed) {
		entityData.set(DATA_TAMED, tamed);
	}

	public boolean isSitting() {
		return entityData.get(DATA_SITTING);
	}

	public void setSitting(boolean sitting) {
		entityData.set(DATA_SITTING, sitting);
	}

	public boolean isBabyClone() {
		return entityData.get(DATA_BABY_CLONE);
	}

	public void setBabyClone(boolean baby) {
		entityData.set(DATA_BABY_CLONE, baby);
	}

	public int cloneCooldown() {
		return cloneCooldown;
	}

	public @Nullable UUID ownerUuid() {
		return ownerUuid;
	}

	public boolean isOwnedBy(Player player) {
		return isTamed() && ownerUuid != null && ownerUuid.equals(player.getUUID());
	}

	public void tame(Player owner) {
		ownerUuid = owner.getUUID();
		setTamed(true);
		setSitting(false);
		shyTicks = 0;
		fleeOrigin = null;
		setAiState(STATE_TAMED);
		setPersistenceRequired();
	}

	/** Pure helper tested directly: tags marking an elderly or old-man figure. */
	public static boolean hasElderTag(Set<String> tags) {
		for (String tag : tags) {
			if (tag.contains("old_man") || tag.endsWith(".elder") || "elder".equals(tag)) {
				return true;
			}
		}
		return false;
	}

	/** Wikidot rule: Dunklings unconditionally refuse any command to attack elders or elderly wanderers. */
	public static boolean isElderTarget(@Nullable LivingEntity entity) {
		if (entity == null) return false;
		EntityType<?> type = entity.getType();
		if (type == People.type("elder") || type == People.type("granny")) return true;
		return hasElderTag(entity.entityTags());
	}

	/** Pure helper tested directly: clonal shearing cooldown &amp; local population cap. */
	public static boolean canClone(int nearbyCount, int cooldown) {
		return cooldown <= 0 && nearbyCount < MAX_LOCAL_CLONES;
	}

	/** Spawns an adapted younger clone beside this Dunkling and starts cooldown. */
	public @Nullable Dunkling spawnClone(ServerLevel level) {
		Dunkling clone = Monsters.DUNKLING.create(level, EntitySpawnReason.BREEDING);
		if (clone == null) return null;
		double angle = random.nextDouble() * Math.PI * 2.0;
		clone.snapTo(getX() + Math.cos(angle) * 1.1, getY(), getZ() + Math.sin(angle) * 1.1, getYRot(), 0.0F);
		clone.setBabyClone(true);
		if (ownerUuid != null && isTamed()) {
			clone.ownerUuid = ownerUuid;
			clone.setTamed(true);
			clone.setAiState(STATE_TAMED);
			clone.setPersistenceRequired();
		}
		level.addFreshEntity(clone);
		cloneCooldown = CLONE_COOLDOWN_TICKS;
		return clone;
	}

	@Override
	public void setTarget(@Nullable LivingEntity target) {
		if (isElderTarget(target)) {
			super.setTarget(null);
			notifyElderRefusal();
			return;
		}
		super.setTarget(target);
	}

	private void notifyElderRefusal() {
		if (!(level() instanceof ServerLevel server) || ownerUuid == null || tickCount - elderWarnTick < 100) return;
		if (server.getPlayerByUUID(ownerUuid) instanceof ServerPlayer sp && distanceToSqr(sp) < 400.0) {
			elderWarnTick = tickCount;
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.dunkling.refuse_elder"));
		}
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new DunklingShyFleeGoal(this));
		goalSelector.addGoal(2, new DunklingCombatGoal(this));
		goalSelector.addGoal(3, new DunklingFollowOwnerGoal(this));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.85) {
			@Override
			public boolean canUse() {
				return !isSitting() && super.canUse();
			}
		});
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));

		targetSelector.addGoal(1, new HurtByTargetGoal(this) {
			@Override
			protected boolean canAttack(@Nullable LivingEntity target, net.minecraft.world.entity.ai.targeting.TargetingConditions conditions) {
				if (isElderTarget(target)) return false;
				if (target instanceof Player p && isOwnedBy(p)) return false;
				return super.canAttack(target, conditions);
			}
		});
		targetSelector.addGoal(2, new DunklingDefendOwnerGoal(this));
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		ItemStack stack = player.getItemInHand(hand);

		// Choice 3B: Trim overgrown twisted horns with Shears -> sheds tissue to grow an adapted clone!
		if (stack.is(Items.SHEARS)) {
			if (level() instanceof ServerLevel server) {
				int nearby = server.getEntitiesOfClass(Dunkling.class, getBoundingBox().inflate(24.0)).size();
				if (cloneCooldown > 0) {
					player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.dunkling.clone_cooldown"));
				} else if (!canClone(nearby, cloneCooldown)) {
					player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.dunkling.clone_full"));
				} else {
					if (!player.getAbilities().instabuild) {
						stack.hurtAndBreak(1, player, hand);
					}
					playSound(SoundEvents.SHEEP_SHEAR, 0.9F, 0.95F);
					server.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 0.65, getZ(), 10, 0.35, 0.3, 0.35, 0.02);
					spawnClone(server);
					player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.dunkling.cloned"));
				}
			}
			return InteractionResult.SUCCESS;
		}

		// Empty hand interaction: tame by tapping trunk tip (or sit/follow if already owned)
		if (stack.isEmpty()) {
			if (level() instanceof ServerLevel server) {
				if (!isTamed()) {
					if (player.isCrouching() || (aiState() != STATE_SHY && !player.isSprinting())) {
						tame(player);
						playSound(Monsters.DUNKLING_TAME, 1.0F, 1.05F);
						server.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.7, getZ(), 8, 0.3, 0.25, 0.3, 0.02);
						player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.dunkling.tamed"));
					} else {
						shyTicks = 70;
						fleeOrigin = player.position();
						setAiState(STATE_SHY);
						playSound(Monsters.DUNKLING_SHY, 0.85F, 1.1F);
						player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.dunkling.shy"));
					}
				} else if (isOwnedBy(player)) {
					setSitting(!isSitting());
					getNavigation().stop();
					setTarget(null);
					playSound(Monsters.DUNKLING_AMBIENT, 0.85F, isSitting() ? 0.85F : 1.05F);
					player.sendOverlayMessage(Component.translatable(isSitting()
							? "message.noclip_backrooms.dunkling.sit"
							: "message.noclip_backrooms.dunkling.follow"));
				}
			}
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (cloneCooldown > 0) cloneCooldown--;
		if (shyTicks > 0) shyTicks--;

		// Wild shyness check: sprinting or rushing right at an untamed Dunkling startles it into tucking its trunk
		if (!isTamed() && tickCount % 8 == 0) {
			Player nearest = level.getNearestPlayer(this, 6.5);
			if (nearest != null && !nearest.isSpectator() && !nearest.isCreative()
					&& !nearest.isCrouching()
					&& (nearest.isSprinting() || nearest.getDeltaMovement().horizontalDistanceSqr() > 0.015)) {
				shyTicks = 65;
				fleeOrigin = nearest.position();
			}
		}

		// Guard against elder target lingering
		LivingEntity target = getTarget();
		if (isElderTarget(target)) {
			super.setTarget(null);
			target = null;
		}

		if (ramTimer >= 0) {
			ramTimer++;
			if (ramTarget != null && ramTarget.isAlive() && !isElderTarget(ramTarget)) {
				getLookControl().setLookAt(ramTarget, 45.0F, 45.0F);
				if (ramTimer == PULL_AT && distanceToSqr(ramTarget) <= 22.0) {
					Vec3 pull = position().subtract(ramTarget.position());
					Vec3 h = new Vec3(pull.x, 0.0, pull.z);
					if (h.lengthSqr() > 1.0E-4) {
						h = h.normalize();
						ramTarget.push(h.x * 0.55, 0.12, h.z * 0.55);
						ramTarget.hurtMarked = true;
					}
				}
				if (ramTimer == HIT_AT && distanceToSqr(ramTarget) <= 7.2) {
					if (doHurtTarget(level, ramTarget)) {
						ramTarget.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1));
					}
				}
			}
			if (ramTimer >= RAM_TICKS) {
				ramTimer = -1;
				ramTarget = null;
				ramCooldown = tickCount + 22;
			}
		}

		// Update visible client state
		if (ramTimer >= 0 || (target != null && target.isAlive())) {
			setAiState(STATE_ATTACKING);
		} else if (isSitting()) {
			setAiState(STATE_SITTING);
		} else if (isTamed()) {
			setAiState(STATE_TAMED);
		} else if (shyTicks > 0) {
			setAiState(STATE_SHY);
		} else {
			setAiState(STATE_WILD);
		}
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity entity) {
		if (entity instanceof LivingEntity living && isElderTarget(living)) {
			super.setTarget(null);
			notifyElderRefusal();
			return false;
		}
		return super.doHurtTarget(level, entity);
	}

	void startRamGrab(LivingEntity target) {
		if (isElderTarget(target)) return;
		ramTarget = target;
		ramTimer = 0;
		level().broadcastEntityEvent(this, EVENT_RAM_GRAB);
		playSound(Monsters.DUNKLING_RAM, 1.0F, 0.9F + random.nextFloat() * 0.15F);
	}

	boolean canRam() {
		return ramTimer < 0 && tickCount >= ramCooldown;
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_RAM_GRAB) {
			ramGrabAnimation.start(tickCount);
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
		output.putString("Owner", ownerUuid == null ? "" : ownerUuid.toString());
		output.putBoolean("Sitting", isSitting());
		output.putBoolean("BabyClone", isBabyClone());
		output.putInt("CloneCooldown", cloneCooldown);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		String raw = input.getStringOr("Owner", "");
		if (!raw.isEmpty()) {
			try {
				ownerUuid = UUID.fromString(raw);
				setTamed(true);
			} catch (IllegalArgumentException ignored) {
				ownerUuid = null;
				setTamed(false);
			}
		} else {
			ownerUuid = null;
			setTamed(false);
		}
		setSitting(input.getBooleanOr("Sitting", false));
		setBabyClone(input.getBooleanOr("BabyClone", false));
		cloneCooldown = Math.max(0, input.getIntOr("CloneCooldown", 0));
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.DUNKLING_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.DUNKLING_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.DUNKLING_DEATH;
	}

	private static final class DunklingShyFleeGoal extends Goal {
		private final Dunkling dunkling;
		private int repath;

		DunklingShyFleeGoal(Dunkling dunkling) {
			this.dunkling = dunkling;
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			return !dunkling.isTamed() && dunkling.shyTicks > 0 && dunkling.fleeOrigin != null;
		}

		@Override
		public void tick() {
			if (dunkling.fleeOrigin == null || --repath > 0) return;
			repath = 8;
			Vec3 away = dunkling.position().subtract(dunkling.fleeOrigin);
			Vec3 horiz = new Vec3(away.x, 0.0, away.z);
			if (horiz.lengthSqr() < 0.01) horiz = new Vec3(1.0, 0.0, 0.0);
			Vec3 dest = dunkling.position().add(horiz.normalize().scale(5.0));
			dunkling.getNavigation().moveTo(dest.x, dunkling.getY(), dest.z, 1.15);
		}
	}

	private static final class DunklingFollowOwnerGoal extends Goal {
		private final Dunkling dunkling;
		private int repath;

		DunklingFollowOwnerGoal(Dunkling dunkling) {
			this.dunkling = dunkling;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (!dunkling.isTamed() || dunkling.isSitting() || dunkling.getTarget() != null) return false;
			if (!(dunkling.level() instanceof ServerLevel server) || dunkling.ownerUuid == null) return false;
			Player owner = server.getPlayerByUUID(dunkling.ownerUuid);
			return owner != null && !owner.isSpectator() && dunkling.distanceToSqr(owner) > 12.0;
		}

		@Override
		public void tick() {
			if (!(dunkling.level() instanceof ServerLevel server) || dunkling.ownerUuid == null) return;
			Player owner = server.getPlayerByUUID(dunkling.ownerUuid);
			if (owner == null || owner.isSpectator()) return;
			dunkling.getLookControl().setLookAt(owner, 25.0F, 25.0F);
			double d2 = dunkling.distanceToSqr(owner);
			if (d2 > 22.0 * 22.0 && owner.onGround()) {
				dunkling.teleportTo(owner.getX(), owner.getY(), owner.getZ());
				return;
			}
			if (d2 <= 6.25) {
				dunkling.getNavigation().stop();
			} else if (--repath <= 0) {
				repath = 10;
				dunkling.getNavigation().moveTo(owner, 1.15);
			}
		}
	}

	private static final class DunklingCombatGoal extends Goal {
		private final Dunkling dunkling;
		private int repath;

		DunklingCombatGoal(Dunkling dunkling) {
			this.dunkling = dunkling;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			LivingEntity target = dunkling.getTarget();
			return target != null && target.isAlive() && !dunkling.isSitting() && !isElderTarget(target);
		}

		@Override
		public void tick() {
			LivingEntity target = dunkling.getTarget();
			if (target == null || !target.isAlive() || isElderTarget(target)) return;
			dunkling.getLookControl().setLookAt(target, 35.0F, 35.0F);
			double d2 = dunkling.distanceToSqr(target);
			if (d2 <= 14.0 && dunkling.canRam()) {
				dunkling.startRamGrab(target);
			}
			if (d2 <= 4.0) {
				dunkling.getNavigation().stop();
			} else if (--repath <= 0) {
				repath = 6;
				dunkling.getNavigation().moveTo(target, 1.18);
			}
		}
	}

	private static final class DunklingDefendOwnerGoal extends Goal {
		private final Dunkling dunkling;

		DunklingDefendOwnerGoal(Dunkling dunkling) {
			this.dunkling = dunkling;
		}

		@Override
		public boolean canUse() {
			if (!dunkling.isTamed() || dunkling.isSitting() || dunkling.getTarget() != null) return false;
			if (!(dunkling.level() instanceof ServerLevel server) || dunkling.ownerUuid == null) return false;
			Player owner = server.getPlayerByUUID(dunkling.ownerUuid);
			if (owner == null) return false;
			LivingEntity attacker = owner.getLastHurtByMob();
			LivingEntity struck = owner.getLastHurtMob();
			LivingEntity candidate = (attacker != null && attacker.isAlive() && (owner.tickCount - owner.getLastHurtByMobTimestamp()) < 100)
					? attacker
					: (struck != null && struck.isAlive() && (owner.tickCount - owner.getLastHurtMobTimestamp()) < 100 ? struck : null);
			if (candidate == null || candidate == dunkling) return false;
			if (candidate instanceof Dunkling other && dunkling.ownerUuid.equals(other.ownerUuid)) return false;
			if (candidate instanceof Player p && p.isCreative()) return false;
			if (isElderTarget(candidate)) {
				dunkling.notifyElderRefusal();
				return false;
			}
			return dunkling.distanceToSqr(candidate) <= 256.0;
		}

		@Override
		public void start() {
			if (!(dunkling.level() instanceof ServerLevel server) || dunkling.ownerUuid == null) return;
			Player owner = server.getPlayerByUUID(dunkling.ownerUuid);
			if (owner == null) return;
			LivingEntity attacker = owner.getLastHurtByMob();
			LivingEntity candidate = (attacker != null && attacker.isAlive() && (owner.tickCount - owner.getLastHurtByMobTimestamp()) < 100)
					? attacker
					: owner.getLastHurtMob();
			dunkling.setTarget(candidate);
		}
	}
}
