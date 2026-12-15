package dev.noclip.backrooms.monsters.faceling;

import dev.noclip.backrooms.core.BackroomsDimensions;
import dev.noclip.backrooms.monsters.Tuning;
import dev.noclip.backrooms.level1.Level1Items;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Entity 9 - Adult Faceling (無面靈):
 * Docile and uncannily polite wanderers in stained office attire unless provoked.
 * Inspects nearby players curiously, trades alloy for bandages/supplies, and fights back fiercely if attacked.
 */
public class Faceling extends PathfinderMob {
	public static final int STATE_CALM = 0;
	public static final int STATE_INSPECT = 1;
	public static final int STATE_AGGRO = 2;

	public static final int VARIANT_CALM = 0;
	public static final int VARIANT_HOSTILE_ARMED = 1;
	public static final int VARIANT_PROPERTY_OWNER = 2;

	private static final EntityDataAccessor<Integer> DATA_STATE =
			SynchedEntityData.defineId(Faceling.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_VARIANT =
			SynchedEntityData.defineId(Faceling.class, EntityDataSerializers.INT);

	private int inspectTicks;
	private int angerTicks;
	private boolean hostile;
	private @Nullable BlockPos homePos;
	private int warnTicks;
	private int warnStage;

	public Faceling(EntityType<? extends Faceling> type, Level level) {
		super(type, level);
	}

	public int variant() {
		return entityData.get(DATA_VARIANT);
	}

	public void setVariant(int variant) {
		entityData.set(DATA_VARIANT, variant);
		if (variant == VARIANT_HOSTILE_ARMED) {
			setHostile(true);
			var dmg = getAttribute(Attributes.ATTACK_DAMAGE);
			if (dmg != null) dmg.setBaseValue(7.5);
			if (getMainHandItem().isEmpty()) {
				setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(random.nextBoolean() ? Items.IRON_AXE : Items.IRON_SHOVEL));
			}
		}
	}

	public void setPropertyHome(BlockPos pos) {
		this.homePos = pos.immutable();
		setVariant(VARIANT_PROPERTY_OWNER);
	}

	public boolean isHostile() {
		return hostile;
	}

	public void setHostile(boolean hostile) {
		this.hostile = hostile;
		if (hostile) setAiState(STATE_AGGRO);
	}

	/** Provokes this Faceling against a single target for {@code ticks} ticks without turning it permanently hostile. */
	public void provoke(LivingEntity target, int ticks) {
		setTarget(target);
		angerTicks = Math.max(angerTicks, ticks);
		setAiState(STATE_AGGRO);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, Tuning.hp(26))
				.add(Attributes.ATTACK_DAMAGE, 5)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.FOLLOW_RANGE, 24);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_CALM);
		builder.define(DATA_VARIANT, VARIANT_CALM);
	}

	public int aiState() {
		return entityData.get(DATA_STATE);
	}

	private void setAiState(int state) {
		entityData.set(DATA_STATE, state);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.32, true));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.72));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this) {
			@Override
			protected void alertOthers() {
				if (!BackroomsDimensions.is(mob.level(), "11")) super.alertOthers();
			}
		}.setAlertOthers());
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true, (entity, level) -> hostile));
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hostile || aiState() == STATE_AGGRO) return super.mobInteract(player, hand);
		ItemStack stack = player.getItemInHand(hand);
		if (stack.is(Level1Items.ALLOY)) {
			if (!level().isClientSide()) {
				if (!player.getAbilities().instabuild) stack.shrink(1);
				ItemStack gift = new ItemStack(random.nextBoolean() ? Level1Items.BANDAGE : Level1Items.ALMOND_WATER);
				if (!player.getInventory().add(gift)) player.drop(gift, false);
				inspectTicks = 70;
				setAiState(STATE_INSPECT);
				playSound(SoundEvents.VILLAGER_TRADE, 0.7F, 0.75F);
			}
			return InteractionResult.SUCCESS;
		}
		if (!level().isClientSide()) {
			inspectTicks = 45;
			setAiState(STATE_INSPECT);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (variant() == VARIANT_PROPERTY_OWNER && homePos != null) {
			Player trespasser = level.getNearestPlayer(homePos.getX() + 0.5, homePos.getY(), homePos.getZ() + 0.5, 18.0,
					e -> e instanceof Player p && !p.isCreative() && !p.isSpectator());
			if (trespasser != null && trespasser.distanceToSqr(homePos.getX() + 0.5, homePos.getY(), homePos.getZ() + 0.5) <= 81.0) {
				warnTicks++;
				if (warnStage == 0) {
					warnStage = 1;
					if (trespasser instanceof ServerPlayer sp) {
						sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.l9.faceling.property.0").withStyle(ChatFormatting.GRAY));
					}
				} else if (warnStage == 1 && warnTicks >= 60) {
					warnStage = 2;
					if (trespasser instanceof ServerPlayer sp) {
						sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.l9.faceling.property.1").withStyle(ChatFormatting.YELLOW));
					}
				} else if (warnTicks >= 100) {
					setTarget(trespasser);
					angerTicks = Math.max(angerTicks, 40);
					setAiState(STATE_AGGRO);
				}
			} else {
				warnTicks = 0;
				warnStage = 0;
				if (!hostile && blockPosition().distSqr(homePos) > 100.0 && getTarget() == null) {
					getNavigation().moveTo(homePos.getX() + 0.5, homePos.getY(), homePos.getZ() + 0.5, 0.9);
				}
			}
		}
		LivingEntity target = getTarget();
		if (target != null && target.isAlive() && (hostile || angerTicks > 0)) {
			if (angerTicks > 0) angerTicks--;
			setAiState(STATE_AGGRO);
			return;
		}
		if (!hostile && angerTicks <= 0 && target != null) {
			setTarget(null);
		}
		if (hostile) {
			setAiState(STATE_AGGRO);
			return;
		}
		if (inspectTicks > 0) {
			inspectTicks--;
			setAiState(STATE_INSPECT);
			return;
		}
		Player near = level.getNearestPlayer(this, 4.5);
		if (near != null && !near.isSpectator() && random.nextInt(40) == 0) {
			inspectTicks = 35;
			setAiState(STATE_INSPECT);
		} else {
			setAiState(STATE_CALM);
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && source.getEntity() instanceof LivingEntity attacker) {
			if (!(attacker instanceof Player p) || (!p.isCreative() && !p.isSpectator())) {
				setTarget(attacker);
				angerTicks = 400;
				setAiState(STATE_AGGRO);
			}
		}
		return hurt;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PLAYER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PLAYER_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.68F;
	}
}
