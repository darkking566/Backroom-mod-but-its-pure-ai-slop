package dev.noclip.backrooms.monsters.camocrawler;

import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.Retreat;
import dev.noclip.backrooms.monsters.Tuning;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Entity 31 - Camo Crawler (迷彩爬行者):
 * A blind, four-armed, dry-skinned predatory humanoid with insectoid mandibles and huge sightless white eyes
 * (Wikidot Entity 31 / Level 8 Arm Woodland).
 * <ul>
 *   <li>Camouflage: crouches still against cave stone, calcite spikes, or crimson moss, blending its hide.</li>
 *   <li>Acoustic hunting: sightless; ignores crouching/quiet wanderers unless they inspect within ~2.4 blocks,
 *       detonates pursuit on footsteps/sprinting/combat sounds, and rallies nearby packmates.</li>
 *   <li>Sound distraction: thrown projectiles or freshly dropped items draw the pack to investigate the landing spot.</li>
 * </ul>
 */
public class CamoCrawler extends Monster {
	public static final int STATE_CAMOUFLAGED = 0;
	public static final int STATE_INVESTIGATING = 1;
	public static final int STATE_HUNTING = 2;

	private static final byte EVENT_SLASH = 4;
	private static final byte EVENT_INVESTIGATE = 5;

	private static final int SLASH_TICKS = 14;
	private static final int SLASH_HIT_AT = 6;
	private static final double DISTRACTION_RANGE = 18.0;
	private static final double PACK_ALERT_RANGE = 20.0;
	private static final double CLOSE_INSPECT_DIST = 2.4;

	private static final EntityDataAccessor<Integer> DATA_STATE =
			SynchedEntityData.defineId(CamoCrawler.class, EntityDataSerializers.INT);

	public final AnimationState slashAnimation = new AnimationState();
	public final AnimationState investigateAnimation = new AnimationState();

	private int slashTimer = -1;
	private int slashCooldown;
	private @Nullable LivingEntity slashTarget;
	private @Nullable Vec3 investigatePos;
	private int investigateTicks;
	private int calmTicks;
	private int inspectTicks;
	private int distractionCooldown;

	public CamoCrawler(EntityType<? extends CamoCrawler> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, Tuning.hp(46))
				.add(Attributes.ATTACK_DAMAGE, 7.5)
				.add(Attributes.MOVEMENT_SPEED, 0.29)
				.add(Attributes.FOLLOW_RANGE, 28.0)
				.add(Attributes.ARMOR, 4.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.35)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_CAMOUFLAGED);
	}

	public int aiState() {
		return entityData.get(DATA_STATE);
	}

	private void setAiState(int state) {
		entityData.set(DATA_STATE, state);
	}

	public boolean isCamouflaged() {
		return aiState() == STATE_CAMOUFLAGED;
	}

	/** Acoustic detection radius in blocks based on player noise; crouching moves silently past blind ears. */
	public static double hearingRange(boolean crouching, boolean sprinting, boolean moving, boolean swinging) {
		if (swinging) return 14.0;
		if (sprinting) return 16.0;
		if (crouching) return 0.0;
		if (moving) return 10.0;
		return 2.0;
	}

	/** Returns true when a tossed item or flying projectile can pull a Camo Crawler away toward its sound. */
	public static boolean isDistractionCandidate(double distSqr, boolean isProjectile, int itemAge) {
		if (distSqr > DISTRACTION_RANGE * DISTRACTION_RANGE) return false;
		return isProjectile || (itemAge >= 0 && itemAge <= 25);
	}

	/** Diverts this crawler toward a sound source; drops active chase if quarry is not right on top of it. */
	public void attractToSound(Vec3 soundPos) {
		investigatePos = soundPos;
		investigateTicks = 100;
		calmTicks = 0;
		LivingEntity target = getTarget();
		if (target == null || distanceToSqr(target) > 3.5 * 3.5) {
			setTarget(null);
		}
		setAiState(STATE_INVESTIGATING);
		level().broadcastEntityEvent(this, EVENT_INVESTIGATE);
		playSound(Monsters.CAMO_CRAWLER_INVESTIGATE, 0.8F, 0.9F + random.nextFloat() * 0.15F);
	}

	public void alertPack(ServerLevel level, LivingEntity target) {
		if (!canTargetLiving(target)) return;
		setTarget(target);
		setAiState(STATE_HUNTING);
		List<CamoCrawler> allies = level.getEntitiesOfClass(CamoCrawler.class, getBoundingBox().inflate(PACK_ALERT_RANGE),
				other -> other != this && other.isAlive() && other.getTarget() == null);
		for (CamoCrawler ally : allies) {
			ally.setTarget(target);
			ally.setAiState(STATE_HUNTING);
			ally.investigateTicks = 0;
		}
	}

	private boolean canTargetLiving(LivingEntity entity) {
		if (!entity.isAlive()) return false;
		if (entity instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
		return level().getDifficulty() != Difficulty.PEACEFUL || !(entity instanceof Player);
	}

	@Override
	protected void registerGoals() {
		Retreat.add(this, goalSelector, targetSelector);
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new CrawlerAcousticGoal(this));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.45) {
			@Override
			public boolean canUse() {
				return !isCamouflaged() && investigateTicks <= 0 && super.canUse();
			}
		});
		goalSelector.addGoal(7, new RandomLookAroundGoal(this) {
			@Override
			public boolean canUse() {
				return !isCamouflaged() && super.canUse();
			}
		});
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);

		if (distractionCooldown > 0) distractionCooldown--;

		// Check thrown projectiles or freshly dropped items as sound decoys every 4 ticks
		if (tickCount % 4 == 0 && distractionCooldown <= 0) {
			Vec3 soundOrigin = findNearbySoundDecoy(level);
			if (soundOrigin != null) {
				distractionCooldown = 45;
				attractToSound(soundOrigin);
				for (CamoCrawler ally : level.getEntitiesOfClass(CamoCrawler.class, getBoundingBox().inflate(PACK_ALERT_RANGE),
						a -> a != this && a.isAlive())) {
					ally.attractToSound(soundOrigin);
				}
			}
		}

		// Blind acoustic sensor: detect noisy or overly close players
		if (tickCount % 4 == 0 && level.getDifficulty() != Difficulty.PEACEFUL) {
			boolean closeInspected = false;
			for (ServerPlayer player : level.players()) {
				if (player.isCreative() || player.isSpectator() || !player.isAlive()) continue;
				double d2 = distanceToSqr(player);
				boolean moving = player.getDeltaMovement().horizontalDistanceSqr() > 0.0022;
				double range = hearingRange(player.isCrouching(), player.isSprinting(), moving, player.swinging);
				if (range > 0.0 && d2 <= range * range && hasLineOfSightOrAcousticPath(player, d2)) {
					if (aiState() != STATE_HUNTING) {
						playSound(Monsters.CAMO_CRAWLER_ALERT, 0.9F, 0.95F);
					}
					alertPack(level, player);
					inspectTicks = 0;
					break;
				}
				if (d2 <= CLOSE_INSPECT_DIST * CLOSE_INSPECT_DIST) {
					closeInspected = true;
					inspectTicks += 4;
					if (inspectTicks >= 24) {
						playSound(Monsters.CAMO_CRAWLER_ALERT, 0.9F, 0.85F);
						alertPack(level, player);
						inspectTicks = 0;
						break;
					}
				}
			}
			if (!closeInspected && inspectTicks > 0) {
				inspectTicks = Math.max(0, inspectTicks - 2);
			}
		}

		// Resolve active combat vs sound investigation vs returning to rock camouflage
		LivingEntity target = getTarget();
		if (target != null && canTargetLiving(target)) {
			if (distanceToSqr(target) > 26.0 * 26.0) {
				setTarget(null);
			} else {
				setAiState(STATE_HUNTING);
				calmTicks = 0;
			}
		} else {
			if (target != null) setTarget(null);
			if (investigateTicks > 0) {
				investigateTicks--;
				setAiState(STATE_INVESTIGATING);
				if (investigateTicks == 0) {
					investigatePos = null;
				}
			} else {
				calmTicks++;
				if (calmTicks >= 40) {
					setAiState(STATE_CAMOUFLAGED);
				}
			}
		}

		// Active melee 4-arm slash timer
		if (slashTimer >= 0) {
			slashTimer++;
			if (slashTarget != null && slashTarget.isAlive()) {
				getLookControl().setLookAt(slashTarget, 45.0F, 45.0F);
				if (slashTimer == SLASH_HIT_AT && distanceToSqr(slashTarget) <= 7.2) {
					if (doHurtTarget(level, slashTarget)) {
						Vec3 push = slashTarget.position().subtract(position());
						Vec3 horiz = new Vec3(push.x, 0.0, push.z);
						if (horiz.lengthSqr() > 1.0E-4) {
							horiz = horiz.normalize();
							slashTarget.push(horiz.x * 0.38, 0.14, horiz.z * 0.38);
						}
					}
				}
			}
			if (slashTimer >= SLASH_TICKS) {
				slashTimer = -1;
				slashTarget = null;
				slashCooldown = tickCount + 16;
			}
		}

		// Subtle stone-dust flakes when dropping into camouflage
		if (isCamouflaged() && tickCount % 40 == 0 && random.nextInt(3) == 0) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CALCITE.defaultBlockState()),
					getX(), getY() + 0.4, getZ(), 2, 0.25, 0.2, 0.25, 0.01);
		}
	}

	private boolean hasLineOfSightOrAcousticPath(ServerPlayer player, double distSqr) {
		return distSqr <= 64.0 || hasLineOfSight(player);
	}

	private @Nullable Vec3 findNearbySoundDecoy(ServerLevel level) {
		double bestD2 = DISTRACTION_RANGE * DISTRACTION_RANGE;
		Vec3 best = null;
		var box = getBoundingBox().inflate(DISTRACTION_RANGE);
		for (Projectile proj : level.getEntitiesOfClass(Projectile.class, box)) {
			if (proj.getOwner() == this) continue;
			boolean moving = proj.getDeltaMovement().lengthSqr() > 0.02 || proj.tickCount <= 12;
			if (!moving) continue;
			double d2 = distanceToSqr(proj);
			if (d2 < bestD2 && isDistractionCandidate(d2, true, proj.tickCount)) {
				bestD2 = d2;
				best = proj.position();
			}
		}
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box)) {
			double d2 = distanceToSqr(item);
			if (d2 < bestD2 && isDistractionCandidate(d2, false, item.tickCount)) {
				bestD2 = d2;
				best = item.position();
			}
		}
		return best;
	}

	void startSlash(LivingEntity target) {
		slashTarget = target;
		slashTimer = 0;
		level().broadcastEntityEvent(this, EVENT_SLASH);
		playSound(Monsters.CAMO_CRAWLER_SLASH, 1.0F, 0.9F + random.nextFloat() * 0.15F);
	}

	boolean canSlash() {
		return slashTimer < 0 && tickCount >= slashCooldown;
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_SLASH) {
			slashAnimation.start(tickCount);
		} else if (id == EVENT_INVESTIGATE) {
			investigateAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt) {
			investigateTicks = 0;
			calmTicks = 0;
			if (source.getEntity() instanceof LivingEntity attacker && canTargetLiving(attacker)) {
				alertPack(level, attacker);
			}
		}
		return hurt;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return isCamouflaged() ? null : Monsters.CAMO_CRAWLER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.CAMO_CRAWLER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.CAMO_CRAWLER_DEATH;
	}

	private static final class CrawlerAcousticGoal extends Goal {
		private final CamoCrawler crawler;
		private int repathTicks;

		CrawlerAcousticGoal(CamoCrawler crawler) {
			this.crawler = crawler;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (crawler.getTarget() != null && crawler.getTarget().isAlive()) return true;
			return crawler.investigateTicks > 0 && crawler.investigatePos != null;
		}

		@Override
		public void start() {
			repathTicks = 0;
		}

		@Override
		public void tick() {
			LivingEntity target = crawler.getTarget();
			if (target != null && target.isAlive()) {
				crawler.getLookControl().setLookAt(target, 35.0F, 35.0F);
				double d2 = crawler.distanceToSqr(target);
				if (d2 <= 5.4 && crawler.canSlash()) {
					crawler.getNavigation().stop();
					crawler.startSlash(target);
				} else if (--repathTicks <= 0) {
					repathTicks = 6;
					crawler.getNavigation().moveTo(target, 1.24);
				}
				return;
			}
			Vec3 decoy = crawler.investigatePos;
			if (decoy != null) {
				crawler.getLookControl().setLookAt(decoy.x, decoy.y + 0.3, decoy.z);
				double d2 = crawler.distanceToSqr(decoy);
				if (d2 <= 3.0) {
					crawler.getNavigation().stop();
				} else if (--repathTicks <= 0) {
					repathTicks = 8;
					crawler.getNavigation().moveTo(decoy.x, decoy.y, decoy.z, 1.05);
				}
			}
		}

		@Override
		public void stop() {
			crawler.getNavigation().stop();
		}
	}
}
