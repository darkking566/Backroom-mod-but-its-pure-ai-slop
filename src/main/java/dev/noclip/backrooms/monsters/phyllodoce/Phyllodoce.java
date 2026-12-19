package dev.noclip.backrooms.monsters.phyllodoce;

import dev.noclip.backrooms.BackroomsMod;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Greenhouse Phyllodoce ("溫室葉須蟲", docs/5-樓層/019c-Level13_fd-幻境溫室.md 四.4).
 *
 * <p>Decoupled from {@code level13_fd} so monster packages never import level packages.
 * Features the four-stage reaction ladder:
 * <ol>
 *   <li>Shy &amp; tactile-blind: can be safely bottled with an empty glass bottle.</li>
 *   <li>Forgives accidental minor contact/environmental hurts.</li>
 *   <li>Minor intentional hurt (&lt; 3.0 dmg): swells to 1.6× to intimidate without chasing.</li>
 *   <li>Severe intentional hurt (&gt;= 3.0 dmg): freezes completely still for 3 seconds (warning!),
 *       then swells to 3.8× and hunts relentlessly with scaly suffocation constriction.</li>
 * </ol>
 */
public final class Phyllodoce extends PathfinderMob {
	public static final int WARNING_TICKS = 60; // 3 seconds still warning
	public static final int INTIMIDATE_TICKS = 100; // 5 seconds display
	public static final float SCALE_NORMAL = 1.0F;
	public static final float SCALE_INTIMIDATE = 1.6F;
	public static final float SCALE_HUNT = 3.8F;
	public static final float SEVERE_DAMAGE_THRESHOLD = 3.0F;

	public enum State {
		HIDE_FORAGE(0),
		INTIMIDATE(1),
		STILL_WARNING(2),
		HUNT(3);

		public final int id;

		State(int id) {
			this.id = id;
		}

		public static State byId(int id) {
			for (State s : values()) {
				if (s.id == id) return s;
			}
			return HIDE_FORAGE;
		}
	}

	/** Optional callback injected by Level13Fd to supply the bottled Phyllodoce item. */
	public static @Nullable Supplier<ItemStack> bottledItemSupplier;
	/** Optional custom hiss sound injected by Level13Fd. */
	public static @Nullable Supplier<SoundEvent> hissSoundSupplier;

	public static EntityType<Phyllodoce> type() {
		return Holder.TYPE;
	}

	private static final class Holder {
		static final EntityType<Phyllodoce> TYPE = Registry.register(
				BuiltInRegistries.ENTITY_TYPE,
				BackroomsMod.id("phyllodoce"),
				EntityType.Builder.of(Phyllodoce::new, MobCategory.MONSTER)
						.sized(0.7F, 0.45F)
						.clientTrackingRange(16)
						.build(ResourceKey.create(Registries.ENTITY_TYPE, BackroomsMod.id("phyllodoce"))));
		static final EntityDataAccessor<Integer> STATE =
				SynchedEntityData.defineId(Phyllodoce.class, EntityDataSerializers.INT);
		static final EntityDataAccessor<Float> VISUAL_SCALE =
				SynchedEntityData.defineId(Phyllodoce.class, EntityDataSerializers.FLOAT);
	}

	private int stateTimer;
	private @Nullable Player hunterTarget;
	private int attackCooldown;

	public Phyllodoce(EntityType<? extends Phyllodoce> type, Level level) {
		super(type, level);
		this.xpReward = 0;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 40.0)
				.add(Attributes.MOVEMENT_SPEED, 0.24)
				.add(Attributes.FOLLOW_RANGE, 36.0)
				.add(Attributes.ATTACK_DAMAGE, 4.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.65);
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(type(), createAttributes());
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(Holder.STATE, State.HIDE_FORAGE.id);
		builder.define(Holder.VISUAL_SCALE, SCALE_NORMAL);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.65));
		goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 6.0F));
	}

	public State state() {
		return State.byId(entityData.get(Holder.STATE));
	}

	public float visualScale() {
		return entityData.get(Holder.VISUAL_SCALE);
	}

	public void setState(State next) {
		entityData.set(Holder.STATE, next.id);
		stateTimer = 0;
		switch (next) {
			case HIDE_FORAGE -> entityData.set(Holder.VISUAL_SCALE, SCALE_NORMAL);
			case INTIMIDATE -> {
				entityData.set(Holder.VISUAL_SCALE, SCALE_INTIMIDATE);
				playHiss(0.65F, 1.0F);
			}
			case STILL_WARNING -> {
				entityData.set(Holder.VISUAL_SCALE, SCALE_NORMAL);
				getNavigation().stop();
				setDeltaMovement(Vec3.ZERO);
			}
			case HUNT -> {
				entityData.set(Holder.VISUAL_SCALE, SCALE_HUNT);
				playHiss(1.0F, 0.68F);
			}
		}
	}

	/** Pure reaction decision helper usable in unit tests. */
	public static State nextStateOnDamage(State current, boolean intentionalPlayerHit, float amount) {
		PhyllodoceLogic.State mapped = PhyllodoceLogic.nextStateOnDamage(
				PhyllodoceLogic.State.byId(current.id), intentionalPlayerHit, amount);
		return State.byId(mapped.id);
	}

	public boolean isDynamicPhotogenic() {
		State s = state();
		return s == State.INTIMIDATE || s == State.HUNT || s == State.STILL_WARNING;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (!hurt) return false;
		boolean intentional = source.getEntity() instanceof Player p && !p.isCreative();
		State next = nextStateOnDamage(state(), intentional, amount);
		if (next != state()) {
			if (source.getEntity() instanceof Player p) hunterTarget = p;
			setState(next);
		}
		return true;
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		// Tactile-blind: safe capture into an empty glass bottle while calm
		if (state() == State.HIDE_FORAGE && held.is(Items.GLASS_BOTTLE) && bottledItemSupplier != null) {
			if (!level().isClientSide() && player instanceof ServerPlayer sp) {
				if (!sp.isCreative()) held.shrink(1);
				ItemStack specimen = bottledItemSupplier.get();
				if (!sp.getInventory().add(specimen)) sp.drop(specimen, false);
				playSound(SoundEvents.BOTTLE_FILL, 0.9F, 0.95F);
				discard();
			}
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide()) return;
		stateTimer++;
		if (attackCooldown > 0) attackCooldown--;

		switch (state()) {
			case HIDE_FORAGE -> {
				Player nearest = level().getNearestPlayer(this, 6.0);
				if (nearest != null && !nearest.isCreative() && !nearest.isSpectator()) {
					Vec3 away = position().subtract(nearest.position()).normalize();
					getNavigation().moveTo(getX() + away.x * 5.0, getY(), getZ() + away.z * 5.0, 0.9);
				}
			}
			case INTIMIDATE -> {
				getNavigation().stop();
				if (stateTimer >= INTIMIDATE_TICKS) {
					setState(State.HIDE_FORAGE);
				}
			}
			case STILL_WARNING -> {
				// 3-second completely motionless, silent warning before gigantifying
				getNavigation().stop();
				setDeltaMovement(Vec3.ZERO);
				if (stateTimer >= WARNING_TICKS) {
					setState(State.HUNT);
				}
			}
			case HUNT -> {
				if (hunterTarget == null || !hunterTarget.isAlive() || hunterTarget.isCreative()
						|| hunterTarget.distanceToSqr(this) > 48.0 * 48.0) {
					hunterTarget = null;
					setState(State.HIDE_FORAGE);
					return;
				}
				getNavigation().moveTo(hunterTarget, 1.55);
				if (attackCooldown <= 0 && distanceToSqr(hunterTarget) <= 4.2 && level() instanceof ServerLevel sl) {
					attackCooldown = 28;
					hunterTarget.hurtServer(sl, sl.damageSources().mobAttack(this), 4.0F);
					// Scaly suffocation constriction: heavy slowness + brief suffocation
					hunterTarget.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 45, 2, true, false, false));
					hunterTarget.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 30, 0, true, false, false));
					playHiss(0.95F, 0.58F);
				}
			}
		}
	}

	private void playHiss(float volume, float pitch) {
		SoundEvent ev = hissSoundSupplier != null ? hissSoundSupplier.get() : SoundEvents.SPIDER_AMBIENT;
		playSound(ev, volume, pitch);
	}
}
