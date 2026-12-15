package dev.noclip.backrooms.monsters.arachnid;

import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.Retreat;
import dev.noclip.backrooms.monsters.Tuning;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Glyph Cave Scorpion (象形洞穴蠍, Wikidot Level 8 "Arachnids" + Footnote #3 Veiled Arcane Glyph experiment):
 * Heavy armored scorpion bearing carved glowing Veiled glyph sigils.
 * <ul>
 *   <li>Footnote #3 traits: fire-immune, accelerated regeneration when injured on dry stone, hyper-potent stinger venom.</li>
 *   <li>Alternates twin-pincer crushing blows and overhead venomous tail stings.</li>
 *   <li>Wikidot Arachnids weakness: cannot swim and recoils immediately if prey enters water.</li>
 * </ul>
 */
public class GlyphScorpion extends Monster {
	private static final byte EVENT_PINCER = 4, EVENT_STING = 5, EVENT_WATER_RECOIL = 6;
	private static final int PINCER_HIT_AT = 5, PINCER_TICKS = 13;
	private static final int STING_HIT_AT = 7, STING_TICKS = 15;
	private static final DustParticleOptions GLYPH_REGEN_DUST = new DustParticleOptions(0xA832F0, 0.85F);

	public final AnimationState pincerAnimation = new AnimationState();
	public final AnimationState stingAnimation = new AnimationState();
	public final AnimationState waterRecoilAnimation = new AnimationState();

	private int attackTimer = -1, attackCooldown, regenPauseTicks, waterAbortCooldown;
	private boolean nextIsSting = true;
	private boolean currentIsSting;
	private @Nullable LivingEntity strikeTarget;
	private @Nullable AABB territory;

	public GlyphScorpion(EntityType<? extends GlyphScorpion> type, Level level) {
		super(type, level);
		xpReward = 14;
		setPathfindingMalus(PathType.WATER, -1.0F);
		setPathfindingMalus(PathType.WATER_BORDER, 8.0F);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, Tuning.hp(46))
				.add(Attributes.ATTACK_DAMAGE, 7.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.FOLLOW_RANGE, 22.0)
				.add(Attributes.ARMOR, 8.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	/** Pure test helper (Footnote #3 accelerated regeneration). */
	public static boolean canRegenerate(boolean alive, float hp, float maxHp, boolean inWater, int pauseTicks) {
		return alive && hp > 0.0F && hp < maxHp && !inWater && pauseTicks <= 0;
	}

	/** Pure test helper (Wikidot Level 8 arachnid hydrophobic weakness). */
	public static boolean shouldAbortForWater(boolean targetInWater) {
		return targetInWater;
	}

	static boolean isEntityInWater(@Nullable LivingEntity entity) {
		if (entity == null) return false;
		if (entity.isInWater() || entity.isUnderWater()) return true;
		BlockPos mid = BlockPos.containing(entity.getBoundingBox().getCenter());
		BlockState state = entity.level().getBlockState(mid);
		if (state.is(Blocks.WATER)) return true;
		return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("still_water");
	}

	public void setTerritory(AABB bounds) {
		this.territory = bounds;
	}

	public boolean hasTerritory() {
		return territory != null;
	}

	@Override
	protected void registerGoals() {
		Retreat.add(this, goalSelector, targetSelector);
		goalSelector.addGoal(1, new ScorpionHuntGoal(this));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.72));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
				(entity, level) -> waterAbortCooldown <= 0 && !isEntityInWater(entity)));
	}

	@Override
	public void makeStuckInBlock(BlockState state, Vec3 motionMultiplier) {
		if (state.is(Blocks.COBWEB)) return;
		super.makeStuckInBlock(state, motionMultiplier);
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return !hasTerritory() && super.removeWhenFarAway(distanceToClosestPlayer);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt) regenPauseTicks = 60;
		return hurt;
	}

	boolean canAttack() {
		return attackTimer < 0 && tickCount >= attackCooldown;
	}

	void startAttack(LivingEntity target, boolean useSting) {
		strikeTarget = target;
		currentIsSting = useSting;
		nextIsSting = !useSting;
		attackTimer = 0;
		level().broadcastEntityEvent(this, useSting ? EVENT_STING : EVENT_PINCER);
		playSound(useSting ? Monsters.GLYPH_SCORPION_STING : Monsters.GLYPH_SCORPION_PINCER, 0.95F, 1.0F);
	}

	void triggerWaterRecoil(@Nullable LivingEntity awayFrom) {
		waterAbortCooldown = 50;
		regenPauseTicks = Math.max(regenPauseTicks, 60);
		setTarget(null);
		getNavigation().stop();
		level().broadcastEntityEvent(this, EVENT_WATER_RECOIL);
		playSound(Monsters.GLYPH_SCORPION_WATER_RECOIL, 0.95F, 1.0F);
		Vec3 away = awayFrom != null ? position().subtract(awayFrom.position()) : getLookAngle().scale(-1);
		Vec3 horiz = new Vec3(away.x, 0.0, away.z);
		if (horiz.lengthSqr() > 1.0E-4) {
			horiz = horiz.normalize();
			setDeltaMovement(horiz.x * 0.42, Math.max(getDeltaMovement().y, 0.16), horiz.z * 0.42);
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (waterAbortCooldown > 0) waterAbortCooldown--;
		if (regenPauseTicks > 0) regenPauseTicks--;

		boolean inWater = isInWater() || isEntityInWater(this);
		if (inWater) {
			if (waterAbortCooldown <= 20) triggerWaterRecoil(getTarget());
			return;
		}

		// Footnote #3 accelerated regeneration when damaged on dry ground
		if (tickCount % 40 == 0 && canRegenerate(isAlive(), getHealth(), getMaxHealth(), false, regenPauseTicks)) {
			heal(1.0F);
			level.sendParticles(GLYPH_REGEN_DUST, getX(), getY() + 0.55, getZ(), 6, 0.35, 0.2, 0.35, 0.01);
		}

		if (territory != null && tickCount % 20 == 0 && !territory.inflate(2.0).contains(position())) {
			Vec3 center = territory.getCenter();
			getNavigation().moveTo(center.x, blockPosition().getY(), center.z, 1.15);
		}

		if (attackTimer >= 0) {
			attackTimer++;
			int hitAt = currentIsSting ? STING_HIT_AT : PINCER_HIT_AT;
			int endAt = currentIsSting ? STING_TICKS : PINCER_TICKS;
			double maxHitSqr = currentIsSting ? 11.0 : 8.0;
			if (strikeTarget != null && strikeTarget.isAlive()) {
				getLookControl().setLookAt(strikeTarget, 60.0F, 45.0F);
				if (attackTimer == hitAt && distanceToSqr(strikeTarget) <= maxHitSqr && !isEntityInWater(strikeTarget)) {
					if (doHurtTarget(level, strikeTarget)) {
						if (currentIsSting) {
							strikeTarget.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
							strikeTarget.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
							strikeTarget.addEffect(new MobEffectInstance(MobEffects.WITHER, 40, 0));
							if (strikeTarget instanceof ServerPlayer sp) {
								sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.glyph_scorpion.sting"));
							}
						} else {
							strikeTarget.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0));
						}
					}
				}
			}
			if (attackTimer >= endAt) {
				attackTimer = -1;
				strikeTarget = null;
				attackCooldown = tickCount + 18;
			}
		}
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_PINCER) {
			pincerAnimation.start(tickCount);
		} else if (id == EVENT_STING) {
			stingAnimation.start(tickCount);
		} else if (id == EVENT_WATER_RECOIL) {
			waterRecoilAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.GLYPH_SCORPION_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.GLYPH_SCORPION_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.GLYPH_SCORPION_DEATH;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		if (territory != null) {
			output.putDouble("TerrMinX", territory.minX);
			output.putDouble("TerrMinY", territory.minY);
			output.putDouble("TerrMinZ", territory.minZ);
			output.putDouble("TerrMaxX", territory.maxX);
			output.putDouble("TerrMaxY", territory.maxY);
			output.putDouble("TerrMaxZ", territory.maxZ);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		if (input.getDoubleOr("TerrMaxX", Double.NaN) > -1.0E8) {
			double minX = input.getDoubleOr("TerrMinX", 0);
			double minY = input.getDoubleOr("TerrMinY", 0);
			double minZ = input.getDoubleOr("TerrMinZ", 0);
			double maxX = input.getDoubleOr("TerrMaxX", 0);
			double maxY = input.getDoubleOr("TerrMaxY", 0);
			double maxZ = input.getDoubleOr("TerrMaxZ", 0);
			if (maxX > minX && maxZ > minZ) {
				territory = new AABB(minX, minY, minZ, maxX, maxY, maxZ);
			}
		}
	}

	private static final class ScorpionHuntGoal extends Goal {
		private final GlyphScorpion mob;
		private int repath;

		ScorpionHuntGoal(GlyphScorpion mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			LivingEntity target = mob.getTarget();
			return target != null && target.isAlive() && mob.waterAbortCooldown <= 0;
		}

		@Override
		public void stop() {
			mob.getNavigation().stop();
		}

		@Override
		public void tick() {
			LivingEntity target = mob.getTarget();
			if (target == null) return;

			if (shouldAbortForWater(isEntityInWater(target))) {
				mob.triggerWaterRecoil(target);
				return;
			}

			mob.getLookControl().setLookAt(target, 50.0F, 45.0F);
			double distSqr = mob.distanceToSqr(target);
			boolean sting = mob.nextIsSting;
			double reachSqr = sting ? 10.24 : 6.76;

			if (distSqr <= reachSqr && mob.canAttack()) {
				mob.getNavigation().stop();
				mob.startAttack(target, sting);
				return;
			}

			if (--repath <= 0) {
				repath = 7;
				mob.getNavigation().moveTo(target, 1.15);
			}
		}
	}
}
