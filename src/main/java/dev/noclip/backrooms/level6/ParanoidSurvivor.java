package dev.noclip.backrooms.level6;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Batch B14 (3A Psychological Threat): Paranoid Survivor (黑暗偏執倖存者).
 * <p>
 * Cowering in dark Middle-tier camps (#07 Lost Squad Camp / #08 Shifting Dead End):
 * <ul>
 *   <li>Rushing up or shining a flashlight within 2.5 blocks provokes a frantic defensive slash
 *       (brief blindness + slowness, echoing the Level 6 wiki entry note's injuries).</li>
 *   <li>Turning off light, crouching carefully, and offering Almond Water or a Bandage calms him so he
 *       whispers the true direction toward #04 Eerie Stairwell Up (Tundra) and #18 Bright Ocean Exit (Level 7).</li>
 * </ul>
 */
public class ParanoidSurvivor extends PathfinderMob {
	public static final int STATE_COWER = 0;
	public static final int STATE_PANIC_AGGRO = 1;
	public static final int STATE_CALMED = 2;

	private static final EntityDataAccessor<Integer> DATA_STATE =
			SynchedEntityData.defineId(ParanoidSurvivor.class, EntityDataSerializers.INT);

	private int panicTicks;

	/** Pure MC-bootstrap-free interaction &amp; aggro rules for unit testing. */
	public static final class Logic {
		private Logic() {
		}

		public static boolean isHostileApproach(boolean flashlightOn, double dist, boolean sneaking) {
			return dist <= 2.5 && (flashlightOn || !sneaking);
		}

		public static boolean canAcceptCalmGift(boolean flashlightOn, boolean sneaking, boolean isAlmondOrBandage) {
			return !flashlightOn && sneaking && isAlmondOrBandage;
		}
	}

	public ParanoidSurvivor(EntityType<? extends ParanoidSurvivor> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.ATTACK_DAMAGE, 4.0)
				.add(Attributes.FOLLOW_RANGE, 10.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_COWER);
	}

	public int survivorState() {
		return entityData.get(DATA_STATE);
	}

	public void setSurvivorState(int state) {
		entityData.set(DATA_STATE, state);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, false) {
			@Override
			public boolean canUse() {
				return survivorState() == STATE_PANIC_AGGRO && super.canUse();
			}

			@Override
			public boolean canContinueToUse() {
				return survivorState() == STATE_PANIC_AGGRO && super.canContinueToUse();
			}
		});
		goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 6.0F));
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (panicTicks > 0) {
			panicTicks--;
			if (panicTicks == 0 && survivorState() == STATE_PANIC_AGGRO) {
				setTarget(null);
				setSurvivorState(STATE_COWER);
			}
		}
		if (survivorState() == STATE_COWER && (tickCount % 10) == 0) {
			for (ServerPlayer sp : level.players()) {
				if (sp.isCreative() || sp.isSpectator() || !sp.isAlive()) continue;
				double dist = distanceTo(sp);
				if (Logic.isHostileApproach(isHoldingLight(sp), dist, sp.isShiftKeyDown())) {
					triggerPanicAggro(level, sp);
					break;
				}
			}
		}
	}

	private void triggerPanicAggro(ServerLevel level, ServerPlayer player) {
		setSurvivorState(STATE_PANIC_AGGRO);
		this.panicTicks = 160;
		setTarget(player);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.VILLAGER_HURT, SoundSource.HOSTILE, 0.9F, 0.72F);
		player.sendSystemMessage(Component.translatable("message.noclip_backrooms.level6.survivor_panic")
				.withStyle(ChatFormatting.RED, ChatFormatting.ITALIC));
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (level().isClientSide() || hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.PASS;
		}
		ItemStack stack = player.getItemInHand(hand);
		String itemPath = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
		boolean isGift = itemPath.equals("almond_water") || itemPath.contains("bandage");
		boolean lightOn = isHoldingLight(sp);

		if (Logic.canAcceptCalmGift(lightOn, sp.isShiftKeyDown(), isGift)) {
			if (!sp.isCreative()) stack.shrink(1);
			setSurvivorState(STATE_CALMED);
			setTarget(null);
			this.panicTicks = 0;
			sp.level().playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_DRINK.value(), SoundSource.NEUTRAL, 0.7F, 0.95F);
			sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.level6.survivor_directions")
					.withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
			return InteractionResult.SUCCESS;
		}
		if (survivorState() == STATE_CALMED) {
			sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.level6.survivor_directions")
					.withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
			return InteractionResult.SUCCESS;
		}
		if (lightOn || !sp.isShiftKeyDown()) {
			triggerPanicAggro(sp.level(), sp);
		} else {
			sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.level6.survivor_plea")
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		}
		return InteractionResult.SUCCESS;
	}

	private static boolean isHoldingLight(ServerPlayer sp) {
		return isLightItem(sp.getMainHandItem()) || isLightItem(sp.getOffhandItem());
	}

	private static boolean isLightItem(ItemStack stack) {
		if (stack.isEmpty()) return false;
		var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
		if (!BackroomsMod.MOD_ID.equals(key.getNamespace())) return Level6Events.isOpenFlame(stack);
		String path = key.getPath();
		return path.contains("flashlight") || path.contains("headlamp") || path.contains("glow");
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity entity) {
		boolean hit = super.doHurtTarget(level, entity);
		if (hit && entity instanceof ServerPlayer sp) {
			sp.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 45, 0));
			sp.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 1));
		}
		return hit;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PLAYER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PLAYER_DEATH;
	}
}
