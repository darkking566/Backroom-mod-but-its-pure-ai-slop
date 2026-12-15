package dev.noclip.backrooms.monsters.streamlife;

import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Shared base for the three harmless Level 8 cave-stream critters
 * (Eyeless Cave Fish, Blind Cave Shrimp, and amphibious Cave Newt):
 * <ul>
 *   <li>Feed on floating/sunken organic debris items dropped in cave streams.</li>
 *   <li>Detect footsteps/water vibrations from nearby moving non-crouching players and dart aside.</li>
 *   <li>Live-captured cleanly with a Water Bucket into companion aquarium buckets.</li>
 * </ul>
 */
public abstract class CaveStreamCritter extends PathfinderMob {
	private static final byte EVENT_NIBBLE = 4;
	private static final double DART_RADIUS = 2.6;
	private static final double DEBRIS_RANGE = 8.0;

	public final AnimationState nibbleAnimation = new AnimationState();

	private int outOfWaterTicks;

	protected CaveStreamCritter(EntityType<? extends CaveStreamCritter> type, Level level) {
		super(type, level);
		setPathfindingMalus(PathType.WATER, 0.0F);
		setPathfindingMalus(PathType.WATER_BORDER, aquaticOnly() ? 8.0F : 0.0F);
	}

	/** True for strictly aquatic fish/shrimp; false for amphibious Cave Newts. */
	protected abstract boolean aquaticOnly();

	/** Water bucket item returned when capturing this critter alive. */
	protected abstract Item bucketItem();

	/** Pure helper tested directly: identifies organic debris items these cave critters eat. */
	public static boolean isOrganicDebris(ItemStack stack) {
		return !stack.isEmpty() && isOrganicDebrisItem(stack.getItem());
	}

	/** Item-level variant safe to test under Bootstrap without ItemStack default components. */
	public static boolean isOrganicDebrisItem(Item item) {
		return item == Items.BROWN_MUSHROOM
				|| item == Items.RED_MUSHROOM
				|| item == Items.GLOW_LICHEN
				|| item == Items.WHEAT_SEEDS
				|| item == Items.KELP
				|| item == Items.SEAGRASS
				|| item == Items.ROTTEN_FLESH
				|| item == Items.CRIMSON_ROOTS
				|| item == Items.BONE_MEAL;
	}

	/** Pure helper tested directly: blind stream fauna sense non-crouching movement nearby. */
	public static boolean shouldDartFromPlayer(double distSqr, boolean crouching, boolean moving) {
		return !crouching && moving && distSqr <= DART_RADIUS * DART_RADIUS;
	}

	/** Eats one organic debris item from the stream/floor, triggering the nibble animation and healing. */
	public boolean feedDebris(ServerLevel level, ItemEntity debris) {
		if (!debris.isAlive() || !isOrganicDebris(debris.getItem())) return false;
		debris.getItem().shrink(1);
		if (debris.getItem().isEmpty()) {
			debris.discard();
		}
		heal(2.0F);
		level.broadcastEntityEvent(this, EVENT_NIBBLE);
		playSound(SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 0.85F, 1.15F + random.nextFloat() * 0.25F);
		level.sendParticles(ParticleTypes.BUBBLE_POP, getX(), getY() + 0.16, getZ(), 6, 0.2, 0.12, 0.2, 0.02);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 0.22, getZ(), 3, 0.18, 0.12, 0.18, 0.01);
		return true;
	}

	/** Captures this critter alive into its corresponding water bucket item. */
	public boolean captureIntoBucket(ServerLevel level, Player player, InteractionHand hand) {
		ItemStack result = new ItemStack(bucketItem());
		ItemStack held = player.getItemInHand(hand);
		if (!player.getAbilities().instabuild) {
			if (held.getCount() == 1 && held.is(Items.WATER_BUCKET)) {
				player.setItemInHand(hand, result);
			} else {
				if (held.is(Items.WATER_BUCKET)) held.shrink(1);
				if (!player.getInventory().add(result)) {
					player.drop(result, false);
				}
			}
		} else {
			if (!player.getInventory().add(result)) {
				player.drop(result, false);
			}
		}
		playSound(SoundEvents.BUCKET_FILL_FISH, 0.9F, 1.1F);
		level.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.18, getZ(), 8, 0.2, 0.1, 0.2, 0.04);
		discard();
		return true;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new StreamCritterMoveAndFeedGoal(this));
		if (!aquaticOnly()) {
			goalSelector.addGoal(3, new RandomStrollGoal(this, 0.85, 35));
		}
		goalSelector.addGoal(5, new RandomLookAroundGoal(this));
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!aquaticOnly() || isInWater()) {
			setAirSupply(getMaxAirSupply());
			outOfWaterTicks = 0;
		} else {
			outOfWaterTicks++;
			if (!level().isClientSide() && outOfWaterTicks > 140 && outOfWaterTicks % 20 == 0) {
				hurtServer((ServerLevel) level(), damageSources().dryOut(), 1.0F);
			}
		}
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		ItemStack held = player.getItemInHand(hand);
		if (held.is(Items.WATER_BUCKET)) {
			if (level() instanceof ServerLevel server) {
				captureIntoBucket(server, player, hand);
			}
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_NIBBLE) {
			nibbleAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return !isPersistenceRequired();
	}

	private static final class StreamCritterMoveAndFeedGoal extends Goal {
		private final CaveStreamCritter critter;
		private int swimCooldown;
		private @Nullable BlockPos waterTarget;

		StreamCritterMoveAndFeedGoal(CaveStreamCritter critter) {
			this.critter = critter;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return critter.isAlive();
		}

		@Override
		public void tick() {
			if (!(critter.level() instanceof ServerLevel level)) return;

			// 1. Vibration dodge: dart aside from non-crouching nearby footsteps
			Player near = level.getNearestPlayer(critter, DART_RADIUS);
			if (near != null && !near.isSpectator() && !near.isCreative()) {
				boolean moving = near.getDeltaMovement().horizontalDistanceSqr() > 0.002;
				if (shouldDartFromPlayer(critter.distanceToSqr(near), near.isCrouching(), moving)) {
					Vec3 away = critter.position().subtract(near.position());
					Vec3 horiz = new Vec3(away.x, 0.0, away.z);
					if (horiz.lengthSqr() > 1.0E-4) {
						Vec3 dir = horiz.normalize();
						steerVelocity(level, dir, 0.065);
						return;
					}
				}
			}

			// 2. Organic debris foraging
			if (critter.tickCount % 6 == 0 || critter.distanceToSqr(critter.position()) >= 0) {
				List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class,
						critter.getBoundingBox().inflate(DEBRIS_RANGE),
						item -> isOrganicDebris(item.getItem()));
				if (!items.isEmpty()) {
					ItemEntity best = items.stream()
							.min(java.util.Comparator.comparingDouble(critter::distanceToSqr))
							.orElse(items.getFirst());
					double d2 = critter.distanceToSqr(best);
					if (d2 <= 1.35 * 1.35) {
						critter.feedDebris(level, best);
						return;
					}
					if (!critter.aquaticOnly() || level.getFluidState(best.blockPosition()).is(FluidTags.WATER)) {
						Vec3 to = best.position().subtract(critter.position());
						Vec3 h = new Vec3(to.x, 0.0, to.z);
						if (h.lengthSqr() > 1.0E-4) {
							steerVelocity(level, h.normalize(), 0.042);
							return;
						}
					}
				}
			}

			// 3. Recovery toward water if an aquatic critter slipped onto a bank
			if (critter.aquaticOnly() && !critter.isInWater()) {
				BlockPos nearestWater = findAdjacentWater(level, critter.blockPosition(), 4);
				if (nearestWater != null) {
					Vec3 to = Vec3.atCenterOf(nearestWater).subtract(critter.position());
					Vec3 h = new Vec3(to.x, 0.0, to.z);
					if (h.lengthSqr() > 1.0E-4) {
						critter.setDeltaMovement(h.normalize().scale(0.08).add(0.0, 0.04, 0.0));
						return;
					}
				}
			}

			// 4. Calm stream channel patrol
			if (--swimCooldown <= 0 || waterTarget == null || critter.blockPosition().distSqr(waterTarget) <= 1.2) {
				swimCooldown = 35 + critter.random.nextInt(45);
				waterTarget = findAdjacentWater(level, critter.blockPosition(), 3);
			}
			if (waterTarget != null) {
				Vec3 to = Vec3.atCenterOf(waterTarget).subtract(critter.position());
				Vec3 h = new Vec3(to.x, 0.0, to.z);
				if (h.lengthSqr() > 0.04) {
					steerVelocity(level, h.normalize(), 0.028);
				}
			}
		}

		private void steerVelocity(ServerLevel level, Vec3 horizDir, double push) {
			Vec3 nextPos = critter.position().add(horizDir.scale(0.45));
			BlockPos nextBlock = BlockPos.containing(nextPos);
			if (critter.aquaticOnly() && critter.isInWater() && !level.getFluidState(nextBlock).is(FluidTags.WATER)) {
				waterTarget = null;
				return;
			}
			Vec3 cur = critter.getDeltaMovement();
			double vy = critter.isInWater() ? -0.004 : cur.y;
			critter.setDeltaMovement(cur.x * 0.72 + horizDir.x * push, vy, cur.z * 0.72 + horizDir.z * push);
			float yaw = (float) Math.toDegrees(Math.atan2(-horizDir.x, horizDir.z));
			critter.setYRot(yaw);
			critter.setYBodyRot(yaw);
		}

		private @Nullable BlockPos findAdjacentWater(ServerLevel level, BlockPos origin, int radius) {
			BlockPos chosen = null;
			for (int attempt = 0; attempt < 10; attempt++) {
				int dx = critter.random.nextInt(radius * 2 + 1) - radius;
				int dy = critter.random.nextInt(3) - 1;
				int dz = critter.random.nextInt(radius * 2 + 1) - radius;
				if (dx == 0 && dz == 0) continue;
				BlockPos cand = origin.offset(dx, dy, dz);
				if (level.getFluidState(cand).is(FluidTags.WATER)) {
					chosen = cand;
					if (critter.random.nextBoolean()) break;
				}
			}
			return chosen;
		}
	}
}
