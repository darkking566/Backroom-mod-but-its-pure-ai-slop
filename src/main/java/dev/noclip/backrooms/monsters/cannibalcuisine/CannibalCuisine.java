package dev.noclip.backrooms.monsters.cannibalcuisine;

import dev.noclip.backrooms.items.BackroomsItems;
import dev.noclip.backrooms.level1.Level1Items;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.Tuning;
import dev.noclip.backrooms.weapons.BackroomsFirearmItem;
import dev.noclip.backrooms.weapons.BackroomsMagicItem;
import dev.noclip.backrooms.weapons.BackroomsMeleeItem;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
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
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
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
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Entity 36 - "人製品售貨機" / "Cannibal Cuisine":
 * Appears as an ordinary free-dispensing vending machine (4ft x 6ft x 2.5ft) carrying the
 * "Eric Family" brass plaque on its back. Selecting an item makes a severed bleached skeletal
 * hand push organ snacks or blood-soda bottles through the chute, inducing severe dopamine addiction.
 *
 * Combat & triggers:
 * - High ballistic/melee armor; vulnerable to electricity (lightning, Taser, Arc Lightning, Static Pulse),
 *   which overloads and stuns it.
 * - Unfolds twin 54-inch metallic-coated skeletal arms and legs from top & bottom hatches when:
 *   1. Attacked directly
 *   2. A nearby addicted victim is harmed or attacked
 *   3. Someone brandishes a crowbar / weapon close to it
 *   4. Someone exposes/discusses its corpses, screams, or true nature in nearby chat (Hyper-Rage!)
 */
public class CannibalCuisine extends PathfinderMob {
	public static final int STATE_DORMANT = 0;
	public static final int STATE_DISPENSING = 1;
	public static final int STATE_WHISPER = 2;
	public static final int STATE_AWAKENING = 3;
	public static final int STATE_STALK_CHASE = 4;
	public static final int STATE_HYPER_RAGE = 5;
	public static final int STATE_STUNNED = 6;

	private static final byte EVENT_DISPENSE = 4;
	private static final byte EVENT_AWAKEN = 5;
	private static final byte EVENT_SLASH = 6;

	private static final int MAX_STOCK = 6;
	private static final int RESTOCK_TICKS = 20 * 300;
	private static final List<String> EXPOSE_KEYWORDS = List.of(
			"售貨機", "售货机", "人製品", "人制品", "屍體", "尸体", "尖叫", "艾里克",
			"entity 36", "entity-36", "cannibal", "eric", "corpse", "vending"
	);

	private static final EntityDataAccessor<Integer> DATA_STATE =
			SynchedEntityData.defineId(CannibalCuisine.class, EntityDataSerializers.INT);

	public final AnimationState dispenseAnimation = new AnimationState();
	public final AnimationState awakenAnimation = new AnimationState();
	public final AnimationState slashAnimation = new AnimationState();

	private BlockPos homePos;
	private float restingYaw;
	private boolean homeInit;
	private int stock = MAX_STOCK;
	private int restockTimer = RESTOCK_TICKS;

	private int dispenseTicks;
	private boolean dispenseDropped;
	private int whisperTicks;
	private int awakenTicks;
	private int stunTicks;
	private int rageTicks;
	private boolean hyperRage;

	private int chatProvokeTicks;
	private ServerPlayer chatProvokeTarget;
	private int weaponWatchTicks;
	private int humCooldown = 30;
	private int stepSoundCooldown;

	public CannibalCuisine(EntityType<? extends CannibalCuisine> type, Level level) {
		super(type, level);
	}

	public static void registerEvents() {
		ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
			String text = message.signedContent().toLowerCase(Locale.ROOT);
			boolean exposed = false;
			for (String kw : EXPOSE_KEYWORDS) {
				if (text.contains(kw)) {
					exposed = true;
					break;
				}
			}
			if (!exposed) return;
			ServerLevel sl = sender.level();
			if (sl.getDifficulty() == Difficulty.PEACEFUL || sender.isCreative() || sender.isSpectator()) return;
			for (CannibalCuisine machine : sl.getEntitiesOfClass(
					CannibalCuisine.class,
					new AABB(sender.blockPosition()).inflate(24.0),
					CannibalCuisine::isAlive)) {
				machine.onChatExposed(sender);
			}
		});
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, Tuning.hp(48))
				.add(Attributes.ATTACK_DAMAGE, 9.0)
				.add(Attributes.MOVEMENT_SPEED, 0.26)
				.add(Attributes.FOLLOW_RANGE, 32.0)
				.add(Attributes.ARMOR, 10.0)
				.add(Attributes.ARMOR_TOUGHNESS, 4.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_DORMANT);
	}

	public int aiState() {
		return entityData.get(DATA_STATE);
	}

	void setAiState(int state) {
		entityData.set(DATA_STATE, state);
	}

	public boolean isDormantVisual() {
		int s = aiState();
		return s == STATE_DORMANT || s == STATE_DISPENSING || s == STATE_WHISPER;
	}

	public void snapToCardinalYaw(float yaw) {
		float snapped = Math.round(yaw / 90.0F) * 90.0F;
		this.restingYaw = Mth.wrapDegrees(snapped);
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
		out.putBoolean("HomeInit", homeInit);
		if (homePos != null) {
			out.putInt("HomeX", homePos.getX());
			out.putInt("HomeY", homePos.getY());
			out.putInt("HomeZ", homePos.getZ());
		}
		out.putFloat("RestingYaw", restingYaw);
		out.putInt("Stock", stock);
		out.putInt("RestockTimer", restockTimer);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		homeInit = in.getBooleanOr("HomeInit", false);
		if (homeInit) {
			homePos = new BlockPos(
					in.getIntOr("HomeX", getBlockX()),
					in.getIntOr("HomeY", getBlockY()),
					in.getIntOr("HomeZ", getBlockZ()));
		}
		restingYaw = in.getFloatOr("RestingYaw", getYRot());
		stock = in.getIntOr("Stock", MAX_STOCK);
		restockTimer = in.getIntOr("RestockTimer", RESTOCK_TICKS);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new ChaseAndCleaveGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return false;
	}

	@Override
	public void travel(Vec3 movementInput) {
		if (isDormantVisual() || aiState() == STATE_AWAKENING || aiState() == STATE_STUNNED) {
			setDeltaMovement(0.0, Math.min(0.0, getDeltaMovement().y), 0.0);
			super.travel(Vec3.ZERO);
			return;
		}
		super.travel(movementInput);
	}

	@Override
	public boolean isPushable() {
		return !isDormantVisual() && super.isPushable();
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		if (!isDormantVisual()) return InteractionResult.PASS;
		if (!level().isClientSide() && level() instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
			// Check whether the player is inspecting the back plaque ("艾里克家族出品")
			Vec3 forward = Vec3.directionFromRotation(0.0F, restingYaw).normalize();
			Vec3 toPlayer = player.position().subtract(position()).multiply(1.0, 0.0, 1.0);
			if (toPlayer.lengthSqr() > 1.0E-4 && forward.dot(toPlayer.normalize()) < -0.28) {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.cannibal_cuisine.back_plaque")
						.withStyle(ChatFormatting.GOLD));
				playSound(Monsters.CANNIBAL_CUISINE_WHISPER, 0.45F, 0.85F);
				return InteractionResult.SUCCESS;
			}

			if (aiState() == STATE_DISPENSING) {
				return InteractionResult.SUCCESS;
			}
			if (stock <= 0) {
				setAiState(STATE_WHISPER);
				whisperTicks = 44;
				playSound(Monsters.CANNIBAL_CUISINE_WHISPER, 0.85F, 0.9F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.cannibal_cuisine.empty")
						.withStyle(ChatFormatting.GRAY));
				return InteractionResult.SUCCESS;
			}

			stock--;
			dispenseTicks = 36;
			dispenseDropped = false;
			setAiState(STATE_DISPENSING);
			sl.broadcastEntityEvent(this, EVENT_DISPENSE);
			playSound(Monsters.CANNIBAL_CUISINE_BUTTON, 0.9F, 1.0F);
		}
		return InteractionResult.SUCCESS;
	}

	void onChatExposed(ServerPlayer speaker) {
		if (aiState() == STATE_STUNNED) return;
		if (isDormantVisual() && chatProvokeTicks <= 0) {
			chatProvokeTicks = 65;
			chatProvokeTarget = speaker;
			setAiState(STATE_WHISPER);
			whisperTicks = 65;
			playSound(Monsters.CANNIBAL_CUISINE_WHISPER, 1.0F, 0.78F);
			speaker.sendOverlayMessage(Component.translatable("message.noclip_backrooms.cannibal_cuisine.chat_warning")
					.withStyle(ChatFormatting.DARK_RED));
		} else if (!isDormantVisual()) {
			awaken(speaker, true);
		}
	}

	private void awaken(LivingEntity target, boolean hyper) {
		if (level().getDifficulty() == Difficulty.PEACEFUL) return;
		if (aiState() == STATE_STUNNED) return;
		this.hyperRage = this.hyperRage || hyper;
		this.rageTicks = Math.max(this.rageTicks, hyper ? 20 * 35 : 20 * 24);
		if (target != null && (!(target instanceof Player p) || (!p.isCreative() && !p.isSpectator()))) {
			setTarget(target);
		}
		if (isDormantVisual()) {
			awakenTicks = 24;
			setAiState(STATE_AWAKENING);
			if (level() instanceof ServerLevel sl) {
				sl.broadcastEntityEvent(this, EVENT_AWAKEN);
				sl.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1.8, getZ(), 10, 0.35, 0.25, 0.35, 0.02);
			}
			playSound(Monsters.CANNIBAL_CUISINE_HATCH_OPEN, 1.15F, hyper ? 0.86F : 1.0F);
		} else if (aiState() != STATE_AWAKENING) {
			setAiState(hyperRage ? STATE_HYPER_RAGE : STATE_STALK_CHASE);
		}
	}

	private static boolean isElectricalAttack(DamageSource source) {
		if (source.is(DamageTypes.LIGHTNING_BOLT) || source.is(DamageTypeTags.IS_LIGHTNING)) return true;
		if (source.getEntity() instanceof LivingEntity attacker) {
			ItemStack main = attacker.getMainHandItem();
			if (main.is(BackroomsItems.GUN_TASER) || main.is(BackroomsItems.MAGIC_ARC_LIGHTNING_STAFF)) {
				return true;
			}
			if (main.getItem() instanceof BackroomsFirearmItem gun
					&& (gun.fireMode() == BackroomsFirearmItem.FireMode.TASER_STUN
							|| gun.fireMode() == BackroomsFirearmItem.FireMode.RAILGUN_ARC)) {
				return true;
			}
			if (source.is(DamageTypes.MAGIC) && main.getItem() instanceof BackroomsMagicItem magic) {
				return magic.spell() == BackroomsMagicItem.Spell.STATIC_PULSE
						|| magic.spell() == BackroomsMagicItem.Spell.ARC_LIGHTNING;
			}
		}
		return false;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (isInvulnerableTo(level, source)) return false;

		boolean electric = isElectricalAttack(source);
		float effective = electric ? amount * 2.6F : amount * 0.30F;
		boolean hurt = super.hurtServer(level, source, effective);
		if (!hurt) return false;

		if (electric) {
			stunTicks = 100;
			setAiState(STATE_STUNNED);
			getNavigation().stop();
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.0, getZ(), 26, 0.55, 0.75, 0.55, 0.14);
			level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1.3, getZ(), 12, 0.4, 0.4, 0.4, 0.03);
			playSound(Monsters.CANNIBAL_CUISINE_SHOCK, 1.15F, 1.0F);
			if (source.getEntity() instanceof ServerPlayer sp) {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.cannibal_cuisine.shocked")
						.withStyle(ChatFormatting.AQUA));
			}
		} else {
			level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.0, getZ(), 8, 0.35, 0.45, 0.35, 0.08);
			if (source.getEntity() instanceof LivingEntity attacker) {
				awaken(attacker, false);
			}
		}
		return true;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);

		if (!homeInit) {
			homePos = blockPosition();
			snapToCardinalYaw(getYRot());
			homeInit = true;
		}

		// Instant restock every 5 minutes (12-hour backrooms cycle analogue)
		if (stock < MAX_STOCK) {
			restockTimer--;
			if (restockTimer <= 0) {
				stock = MAX_STOCK;
				restockTimer = RESTOCK_TICKS;
				playSound(Monsters.CANNIBAL_CUISINE_WHISPER, 0.7F, 1.05F);
			}
		}

		if (chatProvokeTicks > 0) {
			chatProvokeTicks--;
			if (chatProvokeTicks == 0 && chatProvokeTarget != null && chatProvokeTarget.isAlive()) {
				awaken(chatProvokeTarget, true);
				chatProvokeTarget = null;
				return;
			}
		}

		if (stunTicks > 0) {
			stunTicks--;
			setAiState(STATE_STUNNED);
			getNavigation().stop();
			if (tickCount % 12 == 0) {
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.0, getZ(), 4, 0.4, 0.5, 0.4, 0.05);
			}
			if (stunTicks == 0) {
				if (getTarget() != null && getTarget().isAlive()) {
					setAiState(hyperRage ? STATE_HYPER_RAGE : STATE_STALK_CHASE);
				} else {
					setAiState(STATE_DORMANT);
				}
			}
			return;
		}

		if (awakenTicks > 0) {
			awakenTicks--;
			setAiState(STATE_AWAKENING);
			getNavigation().stop();
			if (awakenTicks == 0) {
				setAiState(hyperRage ? STATE_HYPER_RAGE : STATE_STALK_CHASE);
			}
			return;
		}

		if (dispenseTicks > 0) {
			dispenseTicks--;
			setAiState(STATE_DISPENSING);
			lockCardinalOrientation();
			if (dispenseTicks <= 18 && !dispenseDropped) {
				dispenseDropped = true;
				dispenseProduct(level);
			}
			if (dispenseTicks == 0) {
				setAiState(STATE_DORMANT);
			}
			return;
		}

		// Check if any addicted victim nearby was attacked -> immediate Hyper-Rage!
		if (level.getDifficulty() != Difficulty.PEACEFUL && tickCount % 10 == 0) {
			for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(16.0))) {
				if (CannibalAddiction.isAddicted(p) && p.getLastHurtByMob() instanceof Player aggressor
						&& !aggressor.isCreative() && !aggressor.isSpectator()
						&& tickCount - p.getLastHurtByMobTimestamp() < 60) {
					awaken(aggressor, true);
					aggressor.sendOverlayMessage(Component.translatable("message.noclip_backrooms.cannibal_cuisine.protect_victim")
							.withStyle(ChatFormatting.DARK_RED));
					break;
				}
			}
		}

		LivingEntity target = getTarget();
		if (target != null && target.isAlive() && level.getDifficulty() != Difficulty.PEACEFUL) {
			if (target instanceof Player p && (p.isCreative() || p.isSpectator())) {
				setTarget(null);
			} else if (homePos != null && target.blockPosition().distSqr(homePos) > (hyperRage ? 44 * 44 : 36 * 36)) {
				// Territorial machine gives up once intruder is far enough away
				setTarget(null);
			} else {
				rageTicks = Math.max(0, rageTicks - 1);
				if (rageTicks == 0) {
					setTarget(null);
				} else {
					setAiState(hyperRage ? STATE_HYPER_RAGE : STATE_STALK_CHASE);
					if (stepSoundCooldown > 0) {
						stepSoundCooldown--;
					} else if (getDeltaMovement().horizontalDistanceSqr() > 0.002) {
						stepSoundCooldown = hyperRage ? 9 : 13;
						playSound(Monsters.CANNIBAL_CUISINE_STEP, 0.85F, hyperRage ? 1.08F : 0.94F);
					}
					return;
				}
			}
		}

		// No active target: if away from home, walk back on skeletal legs, then fold shut
		if (homePos != null && position().distanceToSqr(Vec3.atBottomCenterOf(homePos)) > 3.2) {
			hyperRage = false;
			setAiState(STATE_STALK_CHASE);
			if (tickCount % 15 == 0 || getNavigation().isDone()) {
				getNavigation().moveTo(homePos.getX() + 0.5, homePos.getY(), homePos.getZ() + 0.5, 0.95);
			}
			return;
		}

		// Returned home or already at rest
		hyperRage = false;
		getNavigation().stop();
		lockCardinalOrientation();

		if (whisperTicks > 0) {
			whisperTicks--;
			setAiState(STATE_WHISPER);
		} else {
			setAiState(STATE_DORMANT);
		}

		// Ambient compressor hum + ominous weapon-brandish detection (Incident Report 1)
		if (humCooldown > 0) {
			humCooldown--;
		} else {
			Player near = level.getNearestPlayer(this, 14.0);
			if (near != null) {
				humCooldown = 95 + random.nextInt(45);
				playSound(Monsters.CANNIBAL_CUISINE_HUM, 0.45F, 0.96F + random.nextFloat() * 0.08F);
			} else {
				humCooldown = 60;
			}
		}

		if (level.getDifficulty() != Difficulty.PEACEFUL) {
			ServerPlayer brandisher = findNearbyWeaponBrandisher(level);
			if (brandisher != null) {
				weaponWatchTicks++;
				if (weaponWatchTicks == 35) {
					setAiState(STATE_WHISPER);
					whisperTicks = 30;
					playSound(Monsters.CANNIBAL_CUISINE_WHISPER, 0.9F, 0.85F);
					brandisher.sendOverlayMessage(Component.translatable("message.noclip_backrooms.cannibal_cuisine.weapon_warning")
							.withStyle(ChatFormatting.RED));
				} else if (weaponWatchTicks >= 75) {
					weaponWatchTicks = 0;
					awaken(brandisher, false);
				}
			} else if (weaponWatchTicks > 0) {
				weaponWatchTicks = Math.max(0, weaponWatchTicks - 2);
			}
		}
	}

	private ServerPlayer findNearbyWeaponBrandisher(ServerLevel level) {
		for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(4.5))) {
			if (p.isCreative() || p.isSpectator() || CannibalAddiction.isAddicted(p)) continue;
			if (isThreatWeapon(p.getMainHandItem()) || isThreatWeapon(p.getOffhandItem())) {
				return p;
			}
		}
		return null;
	}

	private static boolean isThreatWeapon(ItemStack stack) {
		if (stack.isEmpty()) return false;
		return stack.is(Level1Items.CROWBAR)
				|| stack.getItem() instanceof BackroomsMeleeItem
				|| stack.is(ItemTags.SWORDS)
				|| stack.is(ItemTags.AXES);
	}

	private void lockCardinalOrientation() {
		setYRot(restingYaw);
		setYHeadRot(restingYaw);
		yBodyRot = restingYaw;
	}

	private void dispenseProduct(ServerLevel level) {
		playSound(Monsters.CANNIBAL_CUISINE_DISPENSE, 1.0F, 1.0F);
		Vec3 forward = Vec3.directionFromRotation(0.0F, restingYaw).normalize();
		Vec3 dropPos = position().add(forward.scale(0.88)).add(0.0, 0.45, 0.0);
		ItemStack item = new ItemStack(random.nextBoolean()
				? Monsters.CANNIBAL_CUISINE_SNACK
				: Monsters.CANNIBAL_CUISINE_DRINK);
		ItemEntity dropped = new ItemEntity(level, dropPos.x, dropPos.y, dropPos.z, item);
		dropped.setDeltaMovement(forward.x * 0.14, 0.10, forward.z * 0.14);
		level.addFreshEntity(dropped);
		level.sendParticles(ParticleTypes.ASH, dropPos.x, dropPos.y, dropPos.z, 6, 0.12, 0.1, 0.12, 0.01);
		for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(7.0))) {
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.cannibal_cuisine.dispensed")
					.withStyle(ChatFormatting.GRAY));
		}
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_DISPENSE) {
			dispenseAnimation.start(tickCount);
		} else if (id == EVENT_AWAKEN) {
			awakenAnimation.start(tickCount);
		} else if (id == EVENT_SLASH) {
			slashAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return isDormantVisual() ? Monsters.CANNIBAL_CUISINE_HUM : Monsters.CANNIBAL_CUISINE_WHISPER;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return isElectricalAttack(source) ? Monsters.CANNIBAL_CUISINE_SHOCK : Monsters.CANNIBAL_CUISINE_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.CANNIBAL_CUISINE_DEATH;
	}

	private static final class ChaseAndCleaveGoal extends Goal {
		private final CannibalCuisine mob;
		private int repath;
		private int slashCooldown;

		ChaseAndCleaveGoal(CannibalCuisine mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (mob.isDormantVisual() || mob.aiState() == STATE_AWAKENING || mob.aiState() == STATE_STUNNED) {
				return false;
			}
			LivingEntity target = mob.getTarget();
			return target != null && target.isAlive();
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
			slashCooldown = 8;
		}

		@Override
		public void stop() {
			mob.getNavigation().stop();
		}

		@Override
		public void tick() {
			LivingEntity target = mob.getTarget();
			if (target == null) return;
			mob.getLookControl().setLookAt(target, 35.0F, 35.0F);
			double speed = mob.hyperRage ? 1.32 : 1.06;
			if (--repath <= 0) {
				repath = 6;
				mob.getNavigation().moveTo(target, speed);
			}
			if (slashCooldown > 0) slashCooldown--;
			double distSqr = mob.distanceToSqr(target);
			if (distSqr <= 3.9 * 3.9 && slashCooldown <= 0 && mob.hasLineOfSight(target)) {
				slashCooldown = mob.hyperRage ? 18 : 26;
				if (mob.level() instanceof ServerLevel sl) {
					sl.broadcastEntityEvent(mob, EVENT_SLASH);
					mob.playSound(Monsters.CANNIBAL_CUISINE_SLASH, 1.05F, mob.hyperRage ? 1.12F : 0.96F);
					float dmg = (float) mob.getAttributeValue(Attributes.ATTACK_DAMAGE) * (mob.hyperRage ? 1.25F : 1.0F);
					if (target.hurtServer(sl, sl.damageSources().mobAttack(mob), dmg)) {
						// Skeletal grab/slash slows the victim and yanks slightly inward
						target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 35, 1));
						Vec3 pull = mob.position().subtract(target.position()).multiply(1.0, 0.0, 1.0);
						if (pull.lengthSqr() > 1.0E-4) {
							Vec3 p = pull.normalize().scale(0.28);
							target.push(p.x, 0.06, p.z);
							target.hurtMarked = true;
						}
					}
				}
			}
		}
	}
}
