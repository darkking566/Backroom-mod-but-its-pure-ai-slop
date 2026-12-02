package dev.noclip.backrooms.level6;

import dev.noclip.backrooms.core.rpg.PlayerRpg;
import java.util.List;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Batch B13 (3A Psychological Threat): The Imitators (模仿者).
 * <p>
 * Up to 4 lurkers per 160x160 region hiding in dark Middle-tier Tar &amp; Anechoic corridor junctions.
 * Instead of mindless charging, they emit convincing mimicked human distress calls / radio lures at 14..24 blocks,
 * ambush only when a lured player steps within 3.5 blocks (or when the Quietest Room switch is flipped),
 * and retreat laughing into the dark when struck by a Polaroid camera flash.
 */
public class Imitator extends Monster {
	public static final int STATE_LURK = 0;
	public static final int STATE_LURE = 1;
	public static final int STATE_AMBUSH = 2;
	public static final int STATE_FLEE = 3;

	public static final double LURE_MIN_DIST = 14.0;
	public static final double LURE_MAX_DIST = 24.0;
	public static final double AMBUSH_TRIGGER_DIST = 3.5;
	public static final double AMBUSH_BREAK_DIST = 14.0;
	public static final double FLASH_REPEL_RANGE = 16.0;
	public static final int MAX_PER_REGION = 4;

	/** Pure MC-bootstrap-free AI rules for unit testing and server tick delegation. */
	public static final class Logic {
		private Logic() {
		}

		public static boolean canSpawnInRegion(int existingCount) {
			return existingCount < MAX_PER_REGION;
		}

		public static int nextState(int current, double distToPlayer, boolean hasLineOfSight, int fleeTicks, boolean alerted) {
			if (fleeTicks > 0) return STATE_FLEE;
			if (alerted) return STATE_AMBUSH;
			if (current == STATE_AMBUSH) {
				return distToPlayer > AMBUSH_BREAK_DIST ? STATE_LURK : STATE_AMBUSH;
			}
			if (distToPlayer <= AMBUSH_TRIGGER_DIST) return STATE_AMBUSH;
			if (distToPlayer >= LURE_MIN_DIST && distToPlayer <= LURE_MAX_DIST && !hasLineOfSight) {
				return STATE_LURE;
			}
			return STATE_LURK;
		}

		public static boolean isInFlashCone(double dx, double dy, double dz, double lookX, double lookY, double lookZ) {
			double distSq = dx * dx + dy * dy + dz * dz;
			if (distSq > FLASH_REPEL_RANGE * FLASH_REPEL_RANGE || distSq < 0.01) return false;
			double dist = Math.sqrt(distSq);
			double dot = (dx * lookX + dy * lookY + dz * lookZ) / dist;
			return dot >= 0.55;
		}

		public static String formatMultiplayerLure(String teammateName, int variant) {
			return switch (Math.floorMod(variant, 3)) {
				case 0 -> "<" + teammateName + "> Over here—I found the stairwell! Hurry, my flashlight is dying!";
				case 1 -> "<" + teammateName + "> Wait, don't go that way—I'm right around this corner!";
				default -> "<" + teammateName + "> Hey! Can you hear me? Follow my voice!";
			};
		}
	}

	/** Pure region-cap check (at most 4 Imitators per 160x160 region). */
	public static boolean canSpawnInRegion(int existingCount) {
		return Logic.canSpawnInRegion(existingCount);
	}

	private static final EntityDataAccessor<Integer> DATA_AI_STATE =
			SynchedEntityData.defineId(Imitator.class, EntityDataSerializers.INT);

	private int lureCooldownTicks = 60;
	private int fleeTicks;
	private int alertTicks;
	private @Nullable BlockPos alertPos;
	private @Nullable Vec3 fleeOrigin;

	public Imitator(EntityType<? extends Imitator> type, Level level) {
		super(type, level);
		this.xpReward = 8;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 28.0)
				.add(Attributes.MOVEMENT_SPEED, 0.29)
				.add(Attributes.ATTACK_DAMAGE, 5.5)
				.add(Attributes.FOLLOW_RANGE, 28.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.25);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_AI_STATE, STATE_LURK);
	}

	public int aiState() {
		return entityData.get(DATA_AI_STATE);
	}

	public void setAiState(int state) {
		entityData.set(DATA_AI_STATE, state);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.22, false) {
			@Override
			public boolean canUse() {
				return aiState() == STATE_AMBUSH && super.canUse();
			}

			@Override
			public boolean canContinueToUse() {
				return aiState() == STATE_AMBUSH && super.canContinueToUse();
			}
		});
		goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 10.0F));
	}

	/** Pure deterministic state transition for unit testing &amp; AI tick. */
	public static int nextState(int current, double distToPlayer, boolean hasLineOfSight, int fleeTicks, boolean alerted) {
		if (fleeTicks > 0) return STATE_FLEE;
		if (alerted) return STATE_AMBUSH;
		if (current == STATE_AMBUSH) {
			return distToPlayer > AMBUSH_BREAK_DIST ? STATE_LURK : STATE_AMBUSH;
		}
		if (distToPlayer <= AMBUSH_TRIGGER_DIST) return STATE_AMBUSH;
		if (distToPlayer >= LURE_MIN_DIST && distToPlayer <= LURE_MAX_DIST && !hasLineOfSight) {
			return STATE_LURE;
		}
		return STATE_LURK;
	}

	/** Pure check for whether an Imitator at offset (dx,dy,dz) from a player is inside a Polaroid camera flash cone. */
	public static boolean isInFlashCone(double dx, double dy, double dz, double lookX, double lookY, double lookZ) {
		double distSq = dx * dx + dy * dy + dz * dz;
		if (distSq > FLASH_REPEL_RANGE * FLASH_REPEL_RANGE || distSq < 0.01) return false;
		double dist = Math.sqrt(distSq);
		double dot = (dx * lookX + dy * lookY + dz * lookZ) / dist;
		return dot >= 0.55;
	}

	/** Formats a convincing multiplayer voice/chat lure using another player's real name. */
	public static String formatMultiplayerLure(String teammateName, int variant) {
		return switch (Math.floorMod(variant, 3)) {
			case 0 -> "<" + teammateName + "> Over here—I found the stairwell! Hurry, my flashlight is dying!";
			case 1 -> "<" + teammateName + "> Wait, don't go that way—I'm right around this corner!";
			default -> "<" + teammateName + "> Hey! Can you hear me? Follow my voice!";
		};
	}

	/** Called when the Polaroid camera flashes directly at this Imitator. */
	public void onFlashedBy(ServerPlayer player) {
		if (aiState() == STATE_FLEE) return;
		this.fleeTicks = 200; // 10 seconds retreat
		this.alertTicks = 0;
		this.alertPos = null;
		this.fleeOrigin = player.position();
		setTarget(null);
		setAiState(STATE_FLEE);
		if (level() instanceof ServerLevel sl) {
			sl.playSound(null, getX(), getY(), getZ(), SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 0.9F, 0.62F);
		}
		player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level6.imitator_repelled")
				.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
	}

	/** Summoned by #10 QUIETEST_ROOM forbidden light switch! */
	public void alertTo(BlockPos pos, @Nullable ServerPlayer trigger) {
		this.alertPos = pos.immutable();
		this.alertTicks = 400; // 20 seconds convergence
		this.fleeTicks = 0;
		setAiState(STATE_AMBUSH);
		if (trigger != null && !trigger.isCreative() && !trigger.isSpectator()) {
			setTarget(trigger);
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (fleeTicks > 0) fleeTicks--;
		if (alertTicks > 0) {
			alertTicks--;
			if (alertTicks == 0) alertPos = null;
		}
		if (lureCooldownTicks > 0) lureCooldownTicks--;

		ServerPlayer nearest = findNearestTargetPlayer(level);
		double dist = nearest != null ? distanceTo(nearest) : 999.0;
		boolean los = nearest != null && hasLineOfSight(nearest);

		int next = nextState(aiState(), dist, los, fleeTicks, alertTicks > 0);
		if (next != aiState()) {
			if (next == STATE_AMBUSH && nearest != null) {
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDERMAN_SCREAM, SoundSource.HOSTILE, 0.75F, 0.52F);
				setTarget(nearest);
			} else if (next != STATE_AMBUSH) {
				setTarget(null);
			}
			setAiState(next);
		}

		switch (aiState()) {
			case STATE_FLEE -> tickFlee();
			case STATE_AMBUSH -> {
				if (nearest != null && dist <= 26.0) {
					setTarget(nearest);
				} else if (alertPos != null && (tickCount % 20) == 0) {
					navigation.moveTo(alertPos.getX() + 0.5, alertPos.getY(), alertPos.getZ() + 0.5, 1.18);
				}
			}
			case STATE_LURE -> {
				navigation.stop();
				if (nearest != null && lureCooldownTicks <= 0) {
					emitVoiceLure(level, nearest);
					lureCooldownTicks = 280 + random.nextInt(160);
				}
			}
			default -> {
				// LURK: wait motionless in the dark; subtle breathing if player passes nearby
				navigation.stop();
				if (nearest != null && dist <= 7.0 && (tickCount % 70) == 0) {
					level.playSound(null, getX(), getY(), getZ(), SoundEvents.PHANTOM_AMBIENT, SoundSource.HOSTILE, 0.22F, 0.45F);
				}
			}
		}
	}

	private void tickFlee() {
		if (fleeOrigin == null || (tickCount % 15) != 0) return;
		Vec3 away = position().subtract(fleeOrigin);
		if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
		Vec3 dest = position().add(away.normalize().scale(12.0));
		navigation.moveTo(dest.x, dest.y, dest.z, 1.32);
	}

	private void emitVoiceLure(ServerLevel level, ServerPlayer target) {
		// Directional radio/voice garble + subtle footstep cue from the Imitator's dark corner
		level.playSound(null, getX(), getY(), getZ(), Level6Sounds.RADIO_GARBLE, SoundSource.HOSTILE, 0.55F, 0.85F + random.nextFloat() * 0.3F);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.STONE_STEP, SoundSource.HOSTILE, 0.7F, 0.75F + random.nextFloat() * 0.25F);

		List<ServerPlayer> others = level.getServer().getPlayerList().getPlayers().stream()
				.filter(p -> p != target)
				.toList();
		if (!others.isEmpty()) {
			ServerPlayer mimicked = others.get(random.nextInt(others.size()));
			String line = formatMultiplayerLure(mimicked.getName().getString(), random.nextInt(3));
			target.sendSystemMessage(Component.literal(line).withStyle(ChatFormatting.GRAY));
		} else {
			int idx = random.nextInt(3);
			target.sendSystemMessage(Component.translatable("message.noclip_backrooms.level6.imitator_lure." + idx)
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		}
	}

	private @Nullable ServerPlayer findNearestTargetPlayer(ServerLevel level) {
		ServerPlayer best = null;
		double bestSq = 28.0 * 28.0;
		for (ServerPlayer sp : level.players()) {
			if (sp.isCreative() || sp.isSpectator() || !sp.isAlive()) continue;
			double dSq = distanceToSqr(sp);
			if (dSq < bestSq) {
				bestSq = dSq;
				best = sp;
			}
		}
		return best;
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity entity) {
		boolean hit = super.doHurtTarget(level, entity);
		if (hit && entity instanceof ServerPlayer sp) {
			PlayerRpg.drainSanity(sp, 8.0F);
		}
		return hit;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENDERMAN_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ENDERMAN_DEATH;
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return distanceToClosestPlayer > 96.0 * 96.0;
	}
}
