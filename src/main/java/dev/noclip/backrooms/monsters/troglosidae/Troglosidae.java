package dev.noclip.backrooms.monsters.troglosidae;

import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.Retreat;
import dev.noclip.backrooms.monsters.Tuning;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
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
 * Troglosidae (菌蛛, Fandom Level 8 "Crablike Arachnid"):
 * Broad stone-camouflaged cephalothorax lined with minuscule eyespots, glossy pitch-black segmented abdomen and
 * first leg pair, four pairs of extra-long web-spinning legs, and short whip-like piercing mandibles.
 * <ul>
 *   <li>Coagulating venom: Slowness II + 4s bleed ({@link TroglosidaeVenom}, cured by Almond Water).</li>
 *   <li>Web weaver: immune to cobwebs; spins temporary webs in combat and weaves expansive cobweb canopies inside
 *       its native habitat ({@link #setNestHome}).</li>
 *   <li>Hydrophobic (Wikidot arachnids): cannot swim and breaks off pursuit immediately when prey enters water.</li>
 * </ul>
 */
public class Troglosidae extends Monster {
	private static final byte EVENT_STRIKE = 4, EVENT_WEB = 5, EVENT_WATER_RECOIL = 6;
	private static final int STRIKE_HIT_AT = 5, STRIKE_TICKS = 13;
	public static final double LOCAL_NEST_RADIUS = 8.0;
	private static final DustParticleOptions SILK_DUST = new DustParticleOptions(0xEAECEE, 0.95F);

	public final AnimationState strikeAnimation = new AnimationState();
	public final AnimationState webAnimation = new AnimationState();
	public final AnimationState waterRecoilAnimation = new AnimationState();

	private int strikeTimer = -1, strikeCooldown;
	private int combatWebCooldown = 60;
	private int nestWeaveCooldown = 80;
	private int waterAbortCooldown;
	private @Nullable LivingEntity strikeTarget;

	private @Nullable AABB nestHome;
	private @Nullable BlockPos nestDoor;
	private int nestWebCap = TroglosidaeWebs.MAX_NEST_WEBS;

	public Troglosidae(EntityType<? extends Troglosidae> type, Level level) {
		super(type, level);
		setPathfindingMalus(PathType.WATER, -1.0F);
		setPathfindingMalus(PathType.WATER_BORDER, 8.0F);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, Tuning.hp(34))
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.MOVEMENT_SPEED, 0.29)
				.add(Attributes.FOLLOW_RANGE, 24.0)
				.add(Attributes.ARMOR, 4.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.25)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	public void setNestHome(AABB bounds, BlockPos doorPos) {
		this.nestHome = bounds;
		this.nestDoor = doorPos.immutable();
		this.nestWebCap = TroglosidaeWebs.MAX_NEST_WEBS;
	}

	public boolean isNativeNest() {
		return nestHome != null && nestDoor != null;
	}

	public boolean hasNestHome() {
		return nestHome != null;
	}

	/** Weaves an initial multi-layer cobweb canopy across its native cave without blocking doorway or water. */
	public void weaveInitialNest(ServerLevel level) {
		if (nestHome == null) return;
		TroglosidaeWebs.weaveNestCluster(level, nestHome, nestDoor, blockPosition(), 12, nestWebCap, level.getRandom());
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return !isNativeNest() && super.removeWhenFarAway(distanceToClosestPlayer);
	}

	@Override
	protected void registerGoals() {
		Retreat.add(this, goalSelector, targetSelector);
		goalSelector.addGoal(1, new TroglosidaeHuntGoal(this));
		goalSelector.addGoal(3, new NestWeaveGoal(this));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.72));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
				(entity, level) -> waterAbortCooldown <= 0 && !isEntityInWater(entity)));
	}

	@Override
	public void makeStuckInBlock(BlockState state, Vec3 motionMultiplier) {
		if (state.is(Blocks.COBWEB)) return; // Moves effortlessly across its own webs.
		super.makeStuckInBlock(state, motionMultiplier);
	}

	/** Pure test helper: Troglosidae aborts pursuit whenever target enters water. */
	public static boolean shouldAbortForWater(boolean targetInWater) {
		return targetInWater;
	}

	static boolean isEntityInWater(@Nullable LivingEntity entity) {
		if (entity == null) return false;
		if (entity.isInWater() || entity.isUnderWater()) return true;
		BlockPos mid = BlockPos.containing(entity.getBoundingBox().getCenter());
		BlockState state = entity.level().getBlockState(mid);
		if (state.is(Blocks.WATER)) return true;
		String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
		return path.contains("still_water");
	}

	void startStrike(LivingEntity target) {
		strikeTarget = target;
		strikeTimer = 0;
		level().broadcastEntityEvent(this, EVENT_STRIKE);
		playSound(Monsters.TROGLOSIDAE_STRIKE, 0.9F, 1.0F);
	}

	boolean canStrike() {
		return strikeTimer < 0 && tickCount >= strikeCooldown;
	}

	void triggerWaterRecoil(@Nullable LivingEntity awayFrom) {
		waterAbortCooldown = 45;
		setTarget(null);
		getNavigation().stop();
		level().broadcastEntityEvent(this, EVENT_WATER_RECOIL);
		playSound(Monsters.TROGLOSIDAE_WATER_RECOIL, 0.95F, 1.15F);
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
		if (combatWebCooldown > 0) combatWebCooldown--;
		if (nestWeaveCooldown > 0) nestWeaveCooldown--;
		if (waterAbortCooldown > 0) waterAbortCooldown--;

		// If the spider itself touches water, recoil immediately toward dry stone.
		if (isInWater() || isEntityInWater(this)) {
			if (waterAbortCooldown <= 20) triggerWaterRecoil(getTarget());
			return;
		}

		// Lazily assign a smaller local web-weaving territory for spawn-egg / non-native individuals.
		if (nestHome == null) {
			BlockPos pos = blockPosition();
			nestHome = new AABB(pos.getX() - LOCAL_NEST_RADIUS, pos.getY() - 2, pos.getZ() - LOCAL_NEST_RADIUS,
					pos.getX() + LOCAL_NEST_RADIUS + 1, pos.getY() + 6, pos.getZ() + LOCAL_NEST_RADIUS + 1);
			nestDoor = null;
			nestWebCap = TroglosidaeWebs.SPAWN_EGG_MAX_WEBS;
			nestWeaveCooldown = Math.min(nestWeaveCooldown, 40);
		}

		// Soft leash inside native cave so nest guardians don't wander out onto Ninth Avenue.
		if (isNativeNest() && tickCount % 20 == 0 && !nestHome.inflate(2.0).contains(position())) {
			Vec3 center = nestHome.getCenter();
			getNavigation().moveTo(center.x, blockPosition().getY(), center.z, 1.15);
		}

		if (strikeTimer >= 0) {
			strikeTimer++;
			if (strikeTarget != null && strikeTarget.isAlive()) {
				getLookControl().setLookAt(strikeTarget, 60.0F, 45.0F);
				if (strikeTimer == STRIKE_HIT_AT && distanceToSqr(strikeTarget) <= 7.5 && !isEntityInWater(strikeTarget)) {
					if (doHurtTarget(level, strikeTarget) && strikeTarget instanceof ServerPlayer sp) {
						TroglosidaeVenom.apply(sp);
					}
				}
			}
			if (strikeTimer >= STRIKE_TICKS) {
				strikeTimer = -1;
				strikeTarget = null;
				strikeCooldown = tickCount + 16;
			}
		}
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_STRIKE) {
			strikeAnimation.start(tickCount);
		} else if (id == EVENT_WEB) {
			webAnimation.start(tickCount);
		} else if (id == EVENT_WATER_RECOIL) {
			waterRecoilAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.TROGLOSIDAE_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.TROGLOSIDAE_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.TROGLOSIDAE_DEATH;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		if (nestHome != null) {
			output.putDouble("NestMinX", nestHome.minX);
			output.putDouble("NestMinY", nestHome.minY);
			output.putDouble("NestMinZ", nestHome.minZ);
			output.putDouble("NestMaxX", nestHome.maxX);
			output.putDouble("NestMaxY", nestHome.maxY);
			output.putDouble("NestMaxZ", nestHome.maxZ);
			output.putInt("NestWebCap", nestWebCap);
			output.putBoolean("HasNestDoor", nestDoor != null);
			if (nestDoor != null) {
				output.putInt("DoorX", nestDoor.getX());
				output.putInt("DoorY", nestDoor.getY());
				output.putInt("DoorZ", nestDoor.getZ());
			}
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		if (input.getDoubleOr("NestMaxX", Double.NaN) > -1.0E8) {
			double minX = input.getDoubleOr("NestMinX", 0);
			double minY = input.getDoubleOr("NestMinY", 0);
			double minZ = input.getDoubleOr("NestMinZ", 0);
			double maxX = input.getDoubleOr("NestMaxX", 0);
			double maxY = input.getDoubleOr("NestMaxY", 0);
			double maxZ = input.getDoubleOr("NestMaxZ", 0);
			if (maxX > minX && maxZ > minZ) {
				nestHome = new AABB(minX, minY, minZ, maxX, maxY, maxZ);
				nestWebCap = Math.max(1, input.getIntOr("NestWebCap", TroglosidaeWebs.MAX_NEST_WEBS));
				nestDoor = input.getBooleanOr("HasNestDoor", input.getIntOr("DoorY", Integer.MIN_VALUE) != Integer.MIN_VALUE)
						? new BlockPos(input.getIntOr("DoorX", 0), input.getIntOr("DoorY", 0), input.getIntOr("DoorZ", 0))
						: null;
			}
		}
	}

	private static final class TroglosidaeHuntGoal extends Goal {
		private final Troglosidae mob;
		private int repath;

		TroglosidaeHuntGoal(Troglosidae mob) {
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
			if (target == null || !(mob.level() instanceof ServerLevel level)) return;

			if (shouldAbortForWater(isEntityInWater(target))) {
				mob.triggerWaterRecoil(target);
				return;
			}

			mob.getLookControl().setLookAt(target, 50.0F, 45.0F);
			double distSqr = mob.distanceToSqr(target);

			// Spin a temporary cobweb trap under dry prey every ~10 s
			if (mob.combatWebCooldown <= 0 && distSqr >= 6.0 && distSqr <= 42.0 && mob.hasLineOfSight(target)) {
				if (TroglosidaeWebs.placeTemporaryWeb(level, target.blockPosition())) {
					mob.combatWebCooldown = 200;
					level.broadcastEntityEvent(mob, EVENT_WEB);
					mob.playSound(Monsters.TROGLOSIDAE_WEB, 0.85F, 1.15F);
					level.sendParticles(SILK_DUST, target.getX(), target.getY() + 0.5, target.getZ(), 8, 0.25, 0.2, 0.25, 0.02);
				} else {
					mob.combatWebCooldown = 40;
				}
			}

			if (distSqr <= 6.76 && mob.canStrike()) {
				mob.getNavigation().stop();
				mob.startStrike(target);
				return;
			}

			if (--repath <= 0) {
				repath = 7;
				mob.getNavigation().moveTo(target, 1.18);
			}
		}
	}

	private static final class NestWeaveGoal extends Goal {
		private final Troglosidae mob;
		private int spinTicks;

		NestWeaveGoal(Troglosidae mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return mob.hasNestHome() && mob.getTarget() == null && mob.nestWeaveCooldown <= 0 && mob.onGround();
		}

		@Override
		public boolean canContinueToUse() {
			return spinTicks > 0 && mob.getTarget() == null;
		}

		@Override
		public void start() {
			spinTicks = 24;
			mob.getNavigation().stop();
			if (mob.level() instanceof ServerLevel sl && mob.nestHome != null) {
				sl.broadcastEntityEvent(mob, EVENT_WEB);
				int added = TroglosidaeWebs.weaveNestCluster(sl, mob.nestHome, mob.nestDoor, mob.blockPosition(), 6, mob.nestWebCap, mob.getRandom());
				if (added > 0) {
					mob.playSound(Monsters.TROGLOSIDAE_WEB, 0.65F, 1.0F + mob.getRandom().nextFloat() * 0.2F);
					sl.sendParticles(SILK_DUST, mob.getX(), mob.getY() + 0.5, mob.getZ(), 8, 0.4, 0.3, 0.4, 0.02);
				}
			}
			mob.nestWeaveCooldown = 140 + mob.getRandom().nextInt(120);
		}

		@Override
		public void tick() {
			spinTicks--;
		}
	}
}
