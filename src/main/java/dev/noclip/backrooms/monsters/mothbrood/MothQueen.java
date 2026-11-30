package dev.noclip.backrooms.monsters.mothbrood;

import dev.noclip.backrooms.level5.Level5Blocks;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.Tuning;
import dev.noclip.backrooms.monsters.deathmoth.Deathmoth;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * B05, the Scorching Moth Queen of the Level 5 boiler room. Bites, sprays acid, rears up and dives, and calls
 * larvae while a nest pillar still stands near her. Below half health her wings throw out scorching heat.
 */
public class MothQueen extends BroodMoth {
	private static final int BITE = 0, SPRAY = 1, CHARGE = 2, SUMMON = 3, HEATWAVE = 4;
	private static final int MAX_LARVAE = 6, NEST_REACH = 8, DASH_TICKS = 12;
	private static final double SIGHT = 24;

	private final ServerBossEvent bossEvent;
	private int sprayReady, chargeReady = 80, summonReady = 60, heatReady;
	private int dashTicks;
	private Vec3 dash = Vec3.ZERO;

	public MothQueen(EntityType<? extends MothQueen> type, Level level) {
		super(type, level);
		bossEvent = new ServerBossEvent(getUUID(), Component.translatable("entity.noclip_backrooms.moth_queen"),
				BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);
		xpReward = 50;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, Tuning.bossHp(180))
				.add(Attributes.ATTACK_DAMAGE, 10)
				.add(Attributes.MOVEMENT_SPEED, 0.20)
				.add(Attributes.FOLLOW_RANGE, 40)
				.add(Attributes.ARMOR, 6)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
				(entity, level) -> notices(entity, SIGHT)));
	}

	@Override
	protected String[] actionClips() {
		return new String[] {"bite", "spray", "charge", "summon", "heatwave"};
	}

	public boolean isScorching() {
		return getHealth() < getMaxHealth() * 0.5F;
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return false;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		bossEvent.setProgress(getHealth() / getMaxHealth());
		if (isScorching() && tickCount % 4 == 0) {
			level.sendParticles(ParticleTypes.SMALL_FLAME, getX(), getY() + 0.9, getZ(), 2, 0.7, 0.3, 0.7, 0.01);
		}
		if (dashTicks > 0) {
			dashTicks--;
			setDeltaMovement(dash.x, getDeltaMovement().y, dash.z);
			LivingEntity target = getTarget();
			if (target != null && getBoundingBox().inflate(0.4).intersects(target.getBoundingBox())) {
				dashTicks = 0;
				if (doHurtTarget(level, target)) {
					target.push(dash.x * 1.2, 0.35, dash.z * 1.2);
					target.hurtMarked = true;
				}
			}
		}
	}

	@Override
	protected void fight(ServerLevel level, LivingEntity target) {
		if (dashTicks > 0) return;
		double distance = distanceToSqr(target);
		if (isScorching() && distance <= 25 && tickCount >= heatReady) {
			heatReady = tickCount + 180;
			startAction(HEATWAVE, 16, 30, Monsters.MOTH_QUEEN_HEATWAVE, () -> heatwave(level));
		} else if (tickCount >= summonReady && larvaeNear(level) <= MAX_LARVAE - 2 && nestStanding(level)) {
			summonReady = tickCount + (isScorching() ? 200 : 300);
			startAction(SUMMON, 16, 34, Monsters.MOTH_QUEEN_SUMMON, () -> summon(level, 2));
		} else if (distance <= 10.2) {
			startAction(BITE, 8, 14, Monsters.MOTH_QUEEN_WINGS, () -> {
				if (distanceToSqr(target) <= 13.0) doHurtTarget(level, target);
			});
		} else if (distance >= 36 && distance <= 256 && tickCount >= chargeReady && hasLineOfSight(target)) {
			chargeReady = tickCount + 240;
			startAction(CHARGE, 21, 40, Monsters.MOTH_QUEEN_CHARGE, () -> {
				dash = target.position().subtract(position()).multiply(1, 0, 1).normalize();
				dashTicks = DASH_TICKS;
				setDeltaMovement(dash.x, 0.4, dash.z);
				playSound(Monsters.MOTH_QUEEN_WINGS, 1.3F, 1.0F);
			});
		} else if (distance >= 16 && distance <= 144 && tickCount >= sprayReady && hasLineOfSight(target)) {
			sprayReady = tickCount + 100;
			startAction(SPRAY, 13, 22, Monsters.MOTH_QUEEN_SPRAY, () -> Deathmoth.sprayAcid(level, this, target, 7.0F));
		} else {
			getNavigation().moveTo(target, 1.0);
		}
	}

	private void heatwave(ServerLevel level) {
		level.sendParticles(ParticleTypes.FLAME, getX(), getY() + 0.8, getZ(), 120, 2.5, 0.4, 2.5, 0.08);
		for (Player player : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(4.5, 2.0, 4.5))) {
			if (player.isCreative() || player.isSpectator()) continue;
			player.igniteForSeconds(3);
			Vec3 away = player.position().subtract(position()).multiply(1, 0, 1).normalize();
			player.push(away.x * 1.2, 0.35, away.z * 1.2);
			player.hurtMarked = true;
		}
	}

	/** A boiler moth nest block within reach: break them all and no more larvae come. */
	public boolean nestStanding(ServerLevel level) {
		for (BlockPos pos : BlockPos.betweenClosed(blockPosition().offset(-NEST_REACH, -2, -NEST_REACH),
				blockPosition().offset(NEST_REACH, 4, NEST_REACH))) {
			if (level.getBlockState(pos).is(Level5Blocks.BOILER_MOTH_NEST)) return true;
		}
		return false;
	}

	private int larvaeNear(ServerLevel level) {
		return level.getEntitiesOfClass(MothLarva.class, getBoundingBox().inflate(24), LivingEntity::isAlive).size();
	}

	public void summon(ServerLevel level, int count) {
		for (int i = 0; i < count; i++) {
			MothLarva larva = Monsters.MOTH_LARVA.create(level, EntitySpawnReason.MOB_SUMMONED);
			if (larva == null) continue;
			larva.snapTo(getX() + (random.nextDouble() - 0.5) * 2.0, getY(), getZ() + (random.nextDouble() - 0.5) * 2.0,
					random.nextFloat() * 360, 0);
			if (!level.noCollision(larva)) larva.snapTo(getX(), getY(), getZ(), getYRot(), 0);
			larva.frenzy(1200);
			level.addFreshEntity(larva);
		}
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		bossEvent.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bossEvent.removePlayer(player);
	}

	@Override
	public void setCustomName(@Nullable Component name) {
		super.setCustomName(name);
		bossEvent.setName(getDisplayName());
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.MOTH_QUEEN_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.MOTH_QUEEN_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.MOTH_QUEEN_DEATH;
	}
}
