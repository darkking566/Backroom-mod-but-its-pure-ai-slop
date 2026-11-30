package dev.noclip.backrooms.monsters.antcolony;

import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.Tuning;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Entity 89: a whole colony of small pitch-black ants as one mob. It sits in its dark corner; anyone who comes
 * within about three feet gets climbed and nibbled until they crouch and brush it off with an empty hand.
 * Behaviour: docs/5-樓層/011-Level5-恐怖旅館（道具與實體）.md.
 */
public class AntColony extends Monster {
	/** Entity id of the player being climbed; 0 while on the ground. */
	private static final EntityDataAccessor<Integer> DATA_HOST =
			SynchedEntityData.defineId(AntColony.class, EntityDataSerializers.INT);
	private static final double REACH = 1.3, PROVOKED_REACH = 4.0;
	private static final int FIRST_BITE = 40, BITE_EVERY = 60, BRUSH_TICKS = 30, CALM_TICKS = 200, PROVOKED_TICKS = 100;
	/** Never bites someone this low: bruises, not a threat. */
	private static final float MERCY_HEALTH = 4.0F;

	private int clingTicks, brushTicks, calmTicks, provokedTicks;

	public AntColony(EntityType<? extends AntColony> type, Level level) {
		super(type, level);
		xpReward = 1;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, Tuning.hp(6))
				.add(Attributes.ATTACK_DAMAGE, 1)
				.add(Attributes.MOVEMENT_SPEED, 0.15);
	}

	/** Where Entity 89 settles on its own: an empty block against two walls, light 7 or less. */
	public static boolean darkCorner(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos).isAir() && level.getMaxLocalRawBrightness(pos) <= 7
				&& (level.getBlockState(pos.east()).isSolidRender() || level.getBlockState(pos.west()).isSolidRender())
				&& (level.getBlockState(pos.north()).isSolidRender() || level.getBlockState(pos.south()).isSolidRender());
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_HOST, 0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
	}

	public boolean isClinging() {
		return entityData.get(DATA_HOST) != 0;
	}

	public Player host() {
		int id = entityData.get(DATA_HOST);
		return id != 0 && level().getEntity(id) instanceof Player player ? player : null;
	}

	@Override
	public void tick() {
		super.tick();
		// Both sides snap to the host, so the client does not trail behind by the network interpolation.
		Player host = host();
		noPhysics = host != null;
		if (host == null) return;
		setPos(host.getX(), host.getY(), host.getZ());
		setDeltaMovement(0, 0, 0);
		setYRot(host.yBodyRot);
		yBodyRot = host.yBodyRot;
		yHeadRot = host.yBodyRot;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (calmTicks > 0) calmTicks--;
		if (isClinging()) {
			cling(level);
			return;
		}
		if (calmTicks > 0) return;
		boolean provoked = provokedTicks > 0;
		if (provoked) provokedTicks--;
		Player near = level.getNearestPlayer(this, provoked ? PROVOKED_REACH : REACH + 1);
		if (near == null || near.isCreative() || near.isSpectator() || !near.isAlive()) return;
		if (near.distanceToSqr(this) <= REACH * REACH && !alreadyClimbed(level, near)) {
			climb(near);
		} else if (provoked) {
			getNavigation().moveTo(near, 1.4);
		}
	}

	private boolean alreadyClimbed(ServerLevel level, Player player) {
		return !level.getEntitiesOfClass(AntColony.class, player.getBoundingBox().inflate(1.0),
				other -> other.entityData.get(DATA_HOST) == player.getId()).isEmpty();
	}

	private void climb(Player player) {
		getNavigation().stop();
		entityData.set(DATA_HOST, player.getId());
		clingTicks = brushTicks = provokedTicks = 0;
		playSound(Monsters.ANT_COLONY_SWARM, 0.8F, getVoicePitch());
		if (player instanceof ServerPlayer server) {
			server.sendOverlayMessage(Component.translatable("message.noclip_backrooms.ant_colony.clinging"));
		}
	}

	private void cling(ServerLevel level) {
		Player host = host();
		if (host == null || !host.isAlive() || host.isCreative() || host.isSpectator()) {
			release();
			return;
		}
		brushTicks = host.isShiftKeyDown() && host.getMainHandItem().isEmpty() ? brushTicks + 1 : 0;
		if (brushTicks >= BRUSH_TICKS) {
			release();
			return;
		}
		clingTicks++;
		if (clingTicks >= FIRST_BITE && (clingTicks - FIRST_BITE) % BITE_EVERY == 0 && host.getHealth() > MERCY_HEALTH
				&& host.hurtServer(level, damageSources().generic(), (float) getAttributeValue(Attributes.ATTACK_DAMAGE))) {
			playSound(Monsters.ANT_COLONY_BITE, 0.7F, getVoicePitch());
		}
	}

	/** Back on the ground, and leaves people alone for a while. */
	private void release() {
		entityData.set(DATA_HOST, 0);
		noPhysics = false;
		calmTicks = CALM_TICKS;
		playSound(Monsters.ANT_COLONY_SWARM, 0.6F, getVoicePitch() * 1.3F);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && source.getEntity() instanceof Player) provokedTicks = PROVOKED_TICKS;
		return hurt;
	}

	// While on someone it is part of their body: not clickable, so it never blocks their crosshair, and shoves nobody.
	@Override
	public boolean isPickable() {
		return !isClinging() && super.isPickable();
	}

	@Override
	public boolean isPushable() {
		return !isClinging() && super.isPushable();
	}

	@Override
	protected void pushEntities() {
		if (!isClinging()) super.pushEntities();
	}

	@Override
	protected void doPush(Entity other) {
		if (!isClinging()) super.doPush(other);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.ANT_COLONY_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.ANT_COLONY_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.ANT_COLONY_DEATH;
	}
}
