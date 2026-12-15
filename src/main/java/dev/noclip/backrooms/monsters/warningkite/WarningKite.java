package dev.noclip.backrooms.monsters.warningkite;

import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.monsters.Monsters;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Entity 22 ("Warning Kite" / 警告風箏):
 * A harmless cartoon nylon kite that appears overhead when hostile entities close in,
 * drifting away from the nearest threat with faint child-like cheers before popping into confetti out of range.
 */
public class WarningKite extends PathfinderMob {
	private static final EntityDataAccessor<Boolean> DATA_URGENT =
			SynchedEntityData.defineId(WarningKite.class, EntityDataSerializers.BOOLEAN);

	private int quietTicks;
	private int cheerCooldown;
	private boolean hintSent;

	public WarningKite(EntityType<? extends WarningKite> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 6.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.FOLLOW_RANGE, 48.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_URGENT, false);
	}

	public boolean isUrgent() {
		return entityData.get(DATA_URGENT);
	}

	/** Pure direction rule: points horizontally away from threat toward safe direction. */
	public static Vec3 safeDriftDirection(Vec3 playerPos, Vec3 threatPos) {
		Vec3 diff = playerPos.subtract(threatPos).multiply(1, 0, 1);
		if (diff.lengthSqr() < 1e-6) return new Vec3(1, 0, 0);
		return diff.normalize();
	}

	/** Pure volume scaling: cheers grow louder as hostile threats draw closer. */
	public static float cheerVolumeForDistance(double threatDistance) {
		return Math.max(0.35F, Math.min(1.35F, (float) (1.35 - threatDistance / 36.0)));
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
		// Flying kite does not take fall damage.
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.getEntity() instanceof ServerPlayer sp && !sp.isCreative()) {
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.warning_kite.yanked").withStyle(ChatFormatting.RED));
			PlayerRpg.drainSanity(sp, 2.0F);
			for (Monster m : level.getEntitiesOfClass(Monster.class, sp.getBoundingBox().inflate(32.0), Monster::isAlive)) {
				m.setTarget(sp);
			}
		}
		burstConfetti(level);
		return false;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (cheerCooldown > 0) cheerCooldown--;

		Player nearestPlayer = level.getNearestPlayer(this, 56.0);
		if (nearestPlayer == null || nearestPlayer.isSpectator()) {
			burstConfetti(level);
			return;
		}

		Monster threat = findNearestThreat(level, nearestPlayer);
		BlockPos ground = findFloor(level, blockPosition());
		double desiredY = ground.getY() + 6.5 + Math.sin(tickCount * 0.08 + getId()) * 0.45;
		double dy = desiredY - getY();

		if (threat == null) {
			entityData.set(DATA_URGENT, false);
			setDeltaMovement(0.0, Math.max(-0.12, Math.min(0.12, dy * 0.12)), 0.0);
			if (++quietTicks >= 160) {
				burstConfetti(level);
			}
			return;
		}

		quietTicks = 0;
		double threatDist = nearestPlayer.distanceTo(threat);
		entityData.set(DATA_URGENT, threatDist <= 18.0);

		Vec3 safeDir = safeDriftDirection(nearestPlayer.position(), threat.position());
		float yaw = (float) (Math.atan2(-safeDir.x, safeDir.z) * (180.0 / Math.PI));
		setYRot(yaw);
		yBodyRot = yaw;
		setYHeadRot(yaw);

		// Hover slightly ahead of player along the safe escape direction
		Vec3 desiredSpot = nearestPlayer.position().add(safeDir.scale(8.5));
		Vec3 toSpot = desiredSpot.subtract(position()).multiply(1, 0, 1);
		Vec3 horiz = toSpot.lengthSqr() > 1.5 ? toSpot.normalize().scale(0.18) : safeDir.scale(0.06);
		setDeltaMovement(horiz.x, Math.max(-0.15, Math.min(0.15, dy * 0.14)), horiz.z);

		if (cheerCooldown == 0) {
			cheerCooldown = threatDist <= 16.0 ? 45 : 75;
			float vol = cheerVolumeForDistance(threatDist);
			playSound(Monsters.WARNING_KITE_CHEER, vol, threatDist <= 16.0 ? 1.2F : 1.0F);
			if (!hintSent && nearestPlayer instanceof ServerPlayer sp) {
				hintSent = true;
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.warning_kite.hint").withStyle(ChatFormatting.AQUA));
			}
		}
	}

	private void burstConfetti(ServerLevel level) {
		level.sendParticles(ParticleTypes.FIREWORK, getX(), getY(), getZ(), 18, 0.5, 0.5, 0.5, 0.08);
		level.sendParticles(ParticleTypes.NOTE, getX(), getY() + 0.2, getZ(), 6, 0.5, 0.4, 0.5, 1.0);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY(), getZ(), 8, 0.5, 0.5, 0.5, 0.04);
		level.playSound(null, getX(), getY(), getZ(), Monsters.WARNING_KITE_POP, getSoundSource(), 0.9F, 1.15F);
		discard();
	}

	private static Monster findNearestThreat(ServerLevel level, Player player) {
		Monster best = null;
		double bestDist = 40.0 * 40.0;
		for (Monster m : level.getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(40.0), Monster::isAlive)) {
			double d = m.distanceToSqr(player);
			if (d < bestDist) {
				bestDist = d;
				best = m;
			}
		}
		return best;
	}

	private static BlockPos findFloor(ServerLevel level, BlockPos pos) {
		for (int i = 0; i < 16; i++) {
			BlockPos check = pos.below(i);
			if (check.getY() <= level.getMinY()) return check;
			if (!level.getBlockState(check).getCollisionShape(level, check).isEmpty()) {
				return check.above();
			}
		}
		return pos.below(5);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.WARNING_KITE_FLUTTER;
	}
}
