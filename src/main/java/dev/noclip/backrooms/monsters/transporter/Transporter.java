package dev.noclip.backrooms.monsters.transporter;

import dev.noclip.backrooms.core.LevelExits;
import dev.noclip.backrooms.core.floors.Floors;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.monsters.Monsters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Entity 13 ("Transporter" / 傳送者):
 * A legless levitating void-black figure wearing a wide-brimmed telescoping hat and worn coat tails.
 * Ignores quiet crouching wanderers from behind; locks onto sprinting or light-bearing targets with accelerating speed,
 * initiating a 45-tick telegraphed wall-clip grab (Decision 2A) that can be broken by 8.0F+ stagger damage.
 */
public class Transporter extends Monster {
	public static final int STATE_DRIFT = 0;
	public static final int STATE_CHASE = 1;
	public static final int STATE_GRABBING = 2;
	public static final int STATE_STAGGER = 3;

	public static final int GRAB_DURATION_TICKS = 45;
	public static final float GRAB_BREAK_DAMAGE = 8.0F;

	private static final byte EVENT_GRAB = 4;
	private static final byte EVENT_STAGGER = 5;

	private static final EntityDataAccessor<Integer> DATA_STATE =
			SynchedEntityData.defineId(Transporter.class, EntityDataSerializers.INT);

	public final AnimationState grabAnimation = new AnimationState();
	public final AnimationState staggerAnimation = new AnimationState();

	private @Nullable UUID grabTargetId;
	private int chaseTicks;
	private int grabTicks;
	private float grabDamageTaken;
	private int staggerTicks;
	private int grabCooldown;
	private int idleDespawnTicks;
	private double driftAngle;

	public Transporter(EntityType<? extends Transporter> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 46.0)
				.add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.MOVEMENT_SPEED, 0.24)
				.add(Attributes.FOLLOW_RANGE, 28.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.45);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_DRIFT);
	}

	public int state() {
		return entityData.get(DATA_STATE);
	}

	private void setState(int state) {
		entityData.set(DATA_STATE, state);
	}

	/** Pure detection rule: lights & sprinting carry far; quiet crouching behind avoids notice. */
	public static boolean canDetectPlayer(double dist, boolean playerCrouching, boolean playerSprinting, boolean hasLight, boolean inFrontCone) {
		if (dist > 22.0) return false;
		if (dist <= 3.0) return true;
		if (hasLight) return true;
		if (playerSprinting && dist <= 18.0) return true;
		if (inFrontCone && dist <= 10.0) return true;
		return !playerCrouching && dist <= 8.0;
	}

	/** Pure acceleration curve: starts slow (0.16) and ramps up to 0.34 over 3 seconds of pursuit. */
	public static double chaseSpeedForTicks(int chaseTicks) {
		double t = Math.min(1.0, Math.max(0, chaseTicks) / 60.0);
		return 0.16 + t * 0.18;
	}

	/** Deterministic helper picking another open Backrooms level when wall-clipping succeeds. */
	public static @Nullable String pickDestination(Set<String> openLevels, @Nullable String currentLevel, int seedIndex) {
		if (openLevels.isEmpty()) return null;
		List<String> candidates = new ArrayList<>();
		for (String lvl : openLevels) {
			if (!lvl.equals(currentLevel)) candidates.add(lvl);
		}
		if (candidates.isEmpty()) return null;
		Collections.sort(candidates);
		return candidates.get(Math.floorMod(seedIndex, candidates.size()));
	}

	private static boolean hasBrightLightHeld(Player player) {
		for (InteractionHand hand : InteractionHand.values()) {
			ItemStack stack = player.getItemInHand(hand);
			if (stack.isEmpty()) continue;
			String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
			if (path.contains("flashlight")) {
				CustomData data = stack.get(DataComponents.CUSTOM_DATA);
				if (data != null && data.copyTag().getBooleanOr("lit", false)) return true;
			}
			if (path.contains("torch") || path.contains("lantern") || path.contains("glow_stick") || path.contains("emergency_lamp")) {
				return true;
			}
		}
		return false;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 22.0F));
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
		// Levitating entity never suffers fall damage.
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && state() == STATE_GRABBING && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			grabDamageTaken += amount;
			if (grabDamageTaken >= GRAB_BREAK_DAMAGE) {
				breakGrab(level);
			}
		}
		return hurt;
	}

	private void breakGrab(ServerLevel level) {
		if (grabTargetId != null && level.getEntity(grabTargetId) instanceof ServerPlayer sp) {
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.transporter.grab_break").withStyle(ChatFormatting.GREEN));
		}
		grabTargetId = null;
		grabTicks = 0;
		grabDamageTaken = 0.0F;
		chaseTicks = 0;
		grabCooldown = 70;
		staggerTicks = 60;
		setState(STATE_STAGGER);
		level.broadcastEntityEvent(this, EVENT_STAGGER);
		playSound(Monsters.TRANSPORTER_HURT, 1.1F, 0.7F);
		level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1.1, getZ(), 18, 0.4, 0.7, 0.4, 0.03);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (grabCooldown > 0) grabCooldown--;

		// Maintain eerie 1.4-block hover above nearest solid floor
		BlockPos ground = findFloor(level, blockPosition());
		double desiredY = ground.getY() + 1.4 + Math.sin(tickCount * 0.07) * 0.16;
		double dy = desiredY - getY();

		if (staggerTicks > 0) {
			staggerTicks--;
			setState(STATE_STAGGER);
			setDeltaMovement(getDeltaMovement().x * 0.8, Math.max(-0.14, Math.min(0.14, dy * 0.12)), getDeltaMovement().z * 0.8);
			if (staggerTicks == 0) setState(STATE_DRIFT);
			return;
		}

		if (state() == STATE_GRABBING) {
			handleGrabbing(level, dy);
			return;
		}

		ServerPlayer prey = findDetectedPrey(level);
		if (prey == null) {
			chaseTicks = Math.max(0, chaseTicks - 2);
			setState(STATE_DRIFT);
			driftAngle += 0.025;
			Vec3 drift = new Vec3(Math.cos(driftAngle) * 0.045, Math.max(-0.12, Math.min(0.12, dy * 0.12)), Math.sin(driftAngle) * 0.045);
			setDeltaMovement(drift);

			Player nearAny = level.getNearestPlayer(this, 64.0);
			if (nearAny == null) {
				if (++idleDespawnTicks >= 1200) discard();
			} else {
				idleDespawnTicks = 0;
			}
			return;
		}

		idleDespawnTicks = 0;
		if (chaseTicks == 0) {
			playSound(Monsters.TRANSPORTER_LOCK, 1.0F, 0.8F);
		}
		chaseTicks++;
		setState(STATE_CHASE);
		getLookControl().setLookAt(prey, 30.0F, 30.0F);

		Vec3 toPrey = prey.position().subtract(position()).multiply(1, 0, 1);
		double dist = distanceTo(prey);
		if (grabCooldown == 0 && dist <= 2.4 && hasLineOfSight(prey)) {
			grabTargetId = prey.getUUID();
			grabTicks = 0;
			grabDamageTaken = 0.0F;
			setState(STATE_GRABBING);
			level.broadcastEntityEvent(this, EVENT_GRAB);
			playSound(Monsters.TRANSPORTER_CLIP, 1.15F, 0.7F);
			prey.sendOverlayMessage(Component.translatable("message.noclip_backrooms.transporter.grab_warn").withStyle(ChatFormatting.RED));
			return;
		}

		if (toPrey.lengthSqr() > 1e-4) {
			double spd = chaseSpeedForTicks(chaseTicks);
			Vec3 move = toPrey.normalize().scale(spd);
			setDeltaMovement(move.x, Math.max(-0.18, Math.min(0.18, dy * 0.16)), move.z);
		}
	}

	private void handleGrabbing(ServerLevel level, double dy) {
		if (grabTargetId == null || !(level.getEntity(grabTargetId) instanceof ServerPlayer sp)
				|| !sp.isAlive() || sp.isCreative() || sp.isSpectator() || distanceTo(sp) > 6.0) {
			grabTargetId = null;
			grabTicks = 0;
			grabDamageTaken = 0.0F;
			setState(STATE_DRIFT);
			return;
		}
		getLookControl().setLookAt(sp, 40.0F, 40.0F);
		setDeltaMovement(0.0, Math.max(-0.08, Math.min(0.08, dy * 0.1)), 0.0);

		grabTicks++;
		if (grabTicks % 4 == 0) {
			level.sendParticles(ParticleTypes.PORTAL, sp.getX(), sp.getY() + 1.0, sp.getZ(), 10, 0.35, 0.5, 0.35, 0.04);
			level.sendParticles(ParticleTypes.ASH, sp.getX(), sp.getY() + 1.0, sp.getZ(), 4, 0.25, 0.4, 0.25, 0.01);
		}
		sp.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 10, 2, true, false));
		Vec3 pull = position().subtract(sp.position()).multiply(1, 0, 1);
		if (pull.lengthSqr() > 0.25) {
			Vec3 p = pull.normalize().scale(0.14);
			sp.push(p.x, 0.0, p.z);
			sp.hurtMarked = true;
		}

		if (grabTicks < GRAB_DURATION_TICKS) return;

		// Execute wall-clip!
		grabTargetId = null;
		grabTicks = 0;
		grabDamageTaken = 0.0F;
		grabCooldown = 140;
		chaseTicks = 0;
		setState(STATE_DRIFT);
		playSound(Monsters.TRANSPORTER_CLIP, 1.3F, 0.55F);

		sp.hurtServer(level, level.damageSources().magic(), 6.0F);
		sp.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0));
		sp.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
		PlayerRpg.drainSanity(sp, 12.0F);

		String current = Floors.key(level);
		String dest = random.nextFloat() < 0.75 ? pickDestination(LevelExits.openLevels(), current, random.nextInt(10_000)) : null;
		if (dest != null && LevelExits.fallInto(sp, dest)) {
			sp.sendSystemMessage(Component.translatable("message.noclip_backrooms.transporter.noclipped", dest).withStyle(ChatFormatting.DARK_PURPLE));
		} else {
			sp.teleportTo(level, sp.getX(), sp.getY() + 14.0, sp.getZ(), java.util.Set.of(), sp.getYRot(), sp.getXRot(), true);
			sp.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 30, 0));
			sp.hurtServer(level, level.damageSources().fellOutOfWorld(), 4.0F);
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.transporter.void_drop").withStyle(ChatFormatting.DARK_RED));
		}
	}

	private @Nullable ServerPlayer findDetectedPrey(ServerLevel level) {
		ServerPlayer best = null;
		double bestDist = 23.0 * 23.0;
		Vec3 fwd = Vec3.directionFromRotation(0.0F, getYRot());
		for (ServerPlayer sp : level.players()) {
			if (!sp.isAlive() || sp.isCreative() || sp.isSpectator()) continue;
			double d2 = distanceToSqr(sp);
			if (d2 >= bestDist) continue;
			double dist = Math.sqrt(d2);
			Vec3 toPlayer = sp.position().subtract(position()).multiply(1, 0, 1);
			boolean inFront = toPlayer.lengthSqr() < 1e-4 || fwd.dot(toPlayer.normalize()) > 0.35;
			if (canDetectPlayer(dist, sp.isCrouching(), sp.isSprinting(), hasBrightLightHeld(sp), inFront) && hasLineOfSight(sp)) {
				bestDist = d2;
				best = sp;
			}
		}
		return best;
	}

	private static BlockPos findFloor(ServerLevel level, BlockPos pos) {
		for (int i = 0; i < 12; i++) {
			BlockPos check = pos.below(i);
			if (check.getY() <= level.getMinY()) return check;
			if (!level.getBlockState(check).getCollisionShape(level, check).isEmpty()) {
				return check.above();
			}
		}
		return pos.below(2);
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_GRAB) {
			grabAnimation.start(tickCount);
		} else if (id == EVENT_STAGGER) {
			staggerAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.TRANSPORTER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.TRANSPORTER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.TRANSPORTER_HURT;
	}
}
