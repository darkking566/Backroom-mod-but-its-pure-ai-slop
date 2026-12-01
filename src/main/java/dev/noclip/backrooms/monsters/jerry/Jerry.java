package dev.noclip.backrooms.monsters.jerry;

import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.items.BackroomsItems;
import dev.noclip.backrooms.level1.Level1Items;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.Tuning;
import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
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
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Entity 7 - Jerry (傑瑞):
 * A seemingly ordinary Hyacinth Macaw whose presence and direct physical contact rewrite
 * a wanderer's mind into fanatic devotion ("All Hail Jerry").
 * Can be briefly pacified/tamed for a single handler using Sunflower or Almond Water;
 * otherwise, touching it, petting it, or staring too long triggers neurological reprogramming,
 * and provoking it unleashes winged swoop-pounces and limited telekinetic impulses.
 */
public class Jerry extends PathfinderMob {
	public static final int STATE_PERCH = 0;
	public static final int STATE_CURIOUS = 1;
	public static final int STATE_INDOCTRINATE = 2;
	public static final int STATE_POUNCE = 3;
	public static final int STATE_TAMED = 4;

	private static final EntityDataAccessor<Integer> DATA_STATE =
			SynchedEntityData.defineId(Jerry.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_AIRBORNE =
			SynchedEntityData.defineId(Jerry.class, EntityDataSerializers.BOOLEAN);

	private static final byte EVENT_INDOCTRINATE = 4;
	private static final byte EVENT_POUNCE = 5;

	public final AnimationState indoctrinateAnimation = new AnimationState();
	public final AnimationState pounceAnimation = new AnimationState();

	private UUID tamedPlayerUuid;
	private int tamedTicks;
	private boolean giftedThisTame;

	private UUID gazePlayerUuid;
	private int gazeTicks;
	private boolean gazeWarned;

	private UUID devotedPlayerUuid;
	private int devotedTicks;

	private int indoctrinateTicks;
	private int indoctrinateCooldown;
	private int angerTicks;
	private int telekinesisCooldown = 80;
	private int flapSoundCooldown;

	public Jerry(EntityType<? extends Jerry> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, Tuning.hp(24))
				.add(Attributes.ATTACK_DAMAGE, 6)
				.add(Attributes.MOVEMENT_SPEED, 0.26)
				.add(Attributes.FOLLOW_RANGE, 28)
				.add(Attributes.ARMOR, 1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_PERCH);
		builder.define(DATA_AIRBORNE, false);
	}

	public int aiState() {
		return entityData.get(DATA_STATE);
	}

	private void setAiState(int state) {
		entityData.set(DATA_STATE, state);
	}

	public boolean isAirborne() {
		return entityData.get(DATA_AIRBORNE);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new PounceGoal(this));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.72));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
		// Winged glide prevents fall damage.
	}

	@Override
	public void aiStep() {
		super.aiStep();
		Vec3 vel = getDeltaMovement();
		boolean gliding = !onGround() && vel.y < -0.10;
		if (gliding) {
			setDeltaMovement(vel.x, vel.y * 0.62, vel.z);
			if (!level().isClientSide() && flapSoundCooldown <= 0) {
				flapSoundCooldown = 14;
				playSound(Monsters.JERRY_FLAP, 0.55F, 0.95F + random.nextFloat() * 0.12F);
			}
		}
		if (!level().isClientSide()) {
			entityData.set(DATA_AIRBORNE, !onGround() && vel.y < -0.04 || vel.y > 0.14);
			if (flapSoundCooldown > 0) flapSoundCooldown--;
		}
	}

	private boolean isTamedTo(Player player) {
		return tamedTicks > 0 && tamedPlayerUuid != null && tamedPlayerUuid.equals(player.getUUID());
	}

	private static boolean isTameOffering(ItemStack stack) {
		return stack.is(Level1Items.ALMOND_WATER)
				|| stack.is(Items.SUNFLOWER)
				|| stack.is(Items.WHEAT_SEEDS)
				|| stack.is(Items.PUMPKIN_SEEDS)
				|| stack.is(Items.MELON_SEEDS);
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (isTameOffering(stack)) {
			if (!level().isClientSide() && level() instanceof ServerLevel serverLevel && player instanceof ServerPlayer sp) {
				boolean almond = stack.is(Level1Items.ALMOND_WATER);
				if (!player.getAbilities().instabuild) {
					stack.shrink(1);
					if (almond) {
						ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
						if (!player.getInventory().add(bottle)) player.drop(bottle, false);
					}
				}
				boolean sameHandler = isTamedTo(player);
				tamedPlayerUuid = player.getUUID();
				tamedTicks = 20 * 90;
				angerTicks = 0;
				setTarget(null);
				gazeTicks = 0;
				gazeWarned = false;
				devotedTicks = 0;
				setAiState(STATE_TAMED);
				playSound(Monsters.JERRY_TAME, 0.9F, 1.0F);
				serverLevel.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.85, getZ(), 6, 0.25, 0.25, 0.25, 0.02);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.jerry.tamed").withStyle(ChatFormatting.AQUA));
				if (!sameHandler || !giftedThisTame) {
					giftedThisTame = true;
					ItemStack gift = new ItemStack(random.nextBoolean() ? BackroomsItems.MEMORY_SLIVER : Level1Items.ALMOND_WATER);
					if (!player.getInventory().add(gift)) player.drop(gift, false);
				}
			}
			return InteractionResult.SUCCESS;
		}

		if (!isTamedTo(player)) {
			if (!level().isClientSide() && level() instanceof ServerLevel serverLevel && player instanceof ServerPlayer sp) {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.jerry.pet_warning").withStyle(ChatFormatting.BLUE));
				if (indoctrinateCooldown <= 0 && serverLevel.getDifficulty() != Difficulty.PEACEFUL) {
					triggerIndoctrination(serverLevel, sp);
				}
			}
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	private void triggerIndoctrination(ServerLevel level, ServerPlayer player) {
		indoctrinateTicks = 32;
		indoctrinateCooldown = 160;
		gazeTicks = 0;
		gazeWarned = false;
		devotedPlayerUuid = player.getUUID();
		devotedTicks = 200;
		setAiState(STATE_INDOCTRINATE);
		getNavigation().stop();
		getLookControl().setLookAt(player, 60, 60);

		level.broadcastEntityEvent(this, EVENT_INDOCTRINATE);
		playSound(Monsters.JERRY_INDOCTRINATE, 1.05F, 1.0F);
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getEyeY(), getZ(), 14, 0.45, 0.35, 0.45, 0.03);
		level.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getEyeY(), player.getZ(), 20, 0.4, 0.4, 0.4, 0.15);

		PlayerRpg.drainSanity(player, 12.0F);
		player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2));
		player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0));
		player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 50, 0));
		player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 0));

		String key = switch (random.nextInt(3)) {
			case 0 -> "message.noclip_backrooms.jerry.indoctrinated_1";
			case 1 -> "message.noclip_backrooms.jerry.indoctrinated_2";
			default -> "message.noclip_backrooms.jerry.indoctrinated_3";
		};
		player.sendOverlayMessage(Component.translatable(key).withStyle(ChatFormatting.BLUE));
	}

	private boolean isLookingAtJerry(ServerPlayer player) {
		Vec3 view = player.getViewVector(1.0F).normalize();
		Vec3 toJerry = getEyePosition().subtract(player.getEyePosition()).normalize();
		return view.dot(toJerry) > 0.78 && hasLineOfSight(player);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);

		if (indoctrinateCooldown > 0) indoctrinateCooldown--;
		if (indoctrinateTicks > 0) indoctrinateTicks--;

		if (tamedTicks > 0) {
			tamedTicks--;
			if (tamedTicks == 0) {
				tamedPlayerUuid = null;
				giftedThisTame = false;
			}
		}

		if (devotedTicks > 0) {
			devotedTicks--;
			if (devotedPlayerUuid != null && level.getPlayerByUUID(devotedPlayerUuid) instanceof ServerPlayer devoted
					&& devoted.isAlive() && !devoted.isCreative() && !devoted.isSpectator()
					&& level.getDifficulty() != Difficulty.PEACEFUL) {
				double d = distanceTo(devoted);
				if (d > 12.0 || isTamedTo(devoted)) {
					devotedTicks = 0;
				} else if (d > 2.6 && tickCount % 4 == 0) {
					Vec3 pull = position().subtract(devoted.position()).normalize().scale(0.085);
					devoted.push(pull.x, 0.0, pull.z);
					devoted.hurtMarked = true;
					if (tickCount % 12 == 0) {
						level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, devoted.getX(), devoted.getEyeY(), devoted.getZ(), 2, 0.25, 0.25, 0.25, 0.01);
					}
				}
			} else {
				devotedTicks = 0;
			}
		}

		// Aggro state overrides peaceful curiosity
		LivingEntity target = getTarget();
		if (level.getDifficulty() != Difficulty.PEACEFUL && target != null && target.isAlive() && angerTicks > 0) {
			angerTicks--;
			setAiState(STATE_POUNCE);
			if (telekinesisCooldown > 0) {
				telekinesisCooldown--;
			} else {
				double distSqr = distanceToSqr(target);
				if (distSqr >= 16.0 && distSqr <= 81.0 && hasLineOfSight(target)) {
					telekinesisCooldown = 120;
					Vec3 pushDir = target.position().subtract(position()).normalize();
					target.push(pushDir.x * 0.45, 0.18, pushDir.z * 0.45);
					target.hurtMarked = true;
					level.sendParticles(ParticleTypes.ENCHANT, target.getX(), target.getEyeY(), target.getZ(), 14, 0.35, 0.35, 0.35, 0.1);
					playSound(Monsters.JERRY_INDOCTRINATE, 0.55F, 1.35F);
				}
			}
			return;
		}
		if (angerTicks <= 0 && target != null) {
			setTarget(null);
		}

		if (indoctrinateTicks > 0) {
			setAiState(STATE_INDOCTRINATE);
			return;
		}

		Player nearest = level.getNearestPlayer(this, 12.0);
		if (nearest instanceof ServerPlayer sp && !sp.isCreative() && !sp.isSpectator()) {
			if (isTamedTo(sp)) {
				setAiState(STATE_TAMED);
				gazeTicks = 0;
				gazeWarned = false;
				return;
			}

			double dist = distanceTo(sp);
			if (level.getDifficulty() != Difficulty.PEACEFUL && indoctrinateCooldown <= 0) {
				// Direct body contact triggers immediate neural reprogramming
				if (dist <= 2.2) {
					triggerIndoctrination(level, sp);
					return;
				}
				// Sustained eye contact within 6.5 blocks builds up indoctrination
				if (dist <= 6.5 && isLookingAtJerry(sp)) {
					if (gazePlayerUuid != null && gazePlayerUuid.equals(sp.getUUID())) {
						gazeTicks++;
					} else {
						gazePlayerUuid = sp.getUUID();
						gazeTicks = 1;
						gazeWarned = false;
					}
					if (gazeTicks == 40 && !gazeWarned) {
						gazeWarned = true;
						sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.jerry.gaze_warn").withStyle(ChatFormatting.AQUA));
					}
					if (gazeTicks >= 70) {
						triggerIndoctrination(level, sp);
						return;
					}
				} else if (gazePlayerUuid != null && gazePlayerUuid.equals(sp.getUUID())) {
					gazeTicks = Math.max(0, gazeTicks - 2);
				}
			}

			if (hasLineOfSight(sp)) {
				getLookControl().setLookAt(sp, 35, 35);
				setAiState(STATE_CURIOUS);
				return;
			}
		} else {
			gazeTicks = 0;
			gazeWarned = false;
		}

		setAiState(tamedTicks > 0 ? STATE_TAMED : STATE_PERCH);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && source.getEntity() instanceof LivingEntity attacker) {
			if (!(attacker instanceof Player p) || (!p.isCreative() && !p.isSpectator())) {
				tamedTicks = 0;
				tamedPlayerUuid = null;
				giftedThisTame = false;
				setTarget(attacker);
				angerTicks = 400;
				playSound(Monsters.JERRY_SCREECH, 1.1F, 1.0F);
			}
		}
		return hurt;
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_INDOCTRINATE) {
			indoctrinateAnimation.start(tickCount);
		} else if (id == EVENT_POUNCE) {
			pounceAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.JERRY_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.JERRY_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.JERRY_DEATH;
	}

	private static final class PounceGoal extends Goal {
		private final Jerry mob;
		private int attackCooldown;

		PounceGoal(Jerry mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			LivingEntity target = mob.getTarget();
			return mob.level().getDifficulty() != Difficulty.PEACEFUL
					&& mob.angerTicks > 0 && target != null && target.isAlive();
		}

		@Override
		public void stop() {
			mob.getNavigation().stop();
		}

		@Override
		public void tick() {
			LivingEntity target = mob.getTarget();
			if (target == null || !(mob.level() instanceof ServerLevel serverLevel)) return;
			if (attackCooldown > 0) attackCooldown--;

			mob.getLookControl().setLookAt(target, 45, 45);
			double distSqr = mob.distanceToSqr(target);

			if (distSqr <= 4.8) {
				mob.getNavigation().stop();
				if (attackCooldown <= 0) {
					attackCooldown = 22;
					serverLevel.broadcastEntityEvent(mob, EVENT_POUNCE);
					mob.playSound(Monsters.JERRY_SCREECH, 1.0F, 1.05F);
					Vec3 hop = target.position().subtract(mob.position()).normalize().scale(0.32);
					mob.setDeltaMovement(hop.x, 0.24, hop.z);
					if (mob.doHurtTarget(serverLevel, target)) {
						target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0));
						if (target instanceof ServerPlayer sp) {
							PlayerRpg.drainSanity(sp, 6.0F);
						}
					}
				}
				return;
			}
			mob.getNavigation().moveTo(target, 1.32);
		}
	}
}
