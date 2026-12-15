package dev.noclip.backrooms.monsters.landshrimp;

import dev.noclip.backrooms.monsters.Monsters;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Entity 20 - Land Shrimp (旱蝦):
 * Harmless, aimlessly wandering amphibious anomalocaridid found nearly everywhere in the Backrooms
 * (Wikidot Entity 20). Does not eat or attack; reproduces rarely by asexual mitosis; completely safe to eat raw
 * and hunted by Deathmoths and Dullers.
 */
public class LandShrimp extends PathfinderMob {
	public static final int MAX_LOCAL_SHRIMP = 10;
	private static final byte EVENT_SPLIT = 4;

	public final AnimationState splitAnimation = new AnimationState();

	private int mitosisTimer = 7200 + random.nextInt(4800);

	public LandShrimp(EntityType<? extends LandShrimp> type, Level level) {
		super(type, level);
		// Equally comfortable crawling on land or gliding through Arm Woodland puddles
		setPathfindingMalus(PathType.WATER, 0.0F);
		setPathfindingMalus(PathType.WATER_BORDER, 0.0F);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 8.0)
				.add(Attributes.MOVEMENT_SPEED, 0.18)
				.add(Attributes.STEP_HEIGHT, 0.75);
	}

	/** Pure helper tested directly: prevents unbounded mitosis crowding. */
	public static boolean canMitosis(int nearbyCount) {
		return nearbyCount < MAX_LOCAL_SHRIMP;
	}

	/** Performs one asexual fission split if local count is under {@link #MAX_LOCAL_SHRIMP}. */
	public @Nullable LandShrimp tryMitosis(ServerLevel level) {
		List<LandShrimp> nearby = level.getEntitiesOfClass(LandShrimp.class, getBoundingBox().inflate(24.0));
		if (!canMitosis(nearby.size())) return null;
		LandShrimp twin = Monsters.LAND_SHRIMP.create(level, EntitySpawnReason.BREEDING);
		if (twin == null) return null;
		double angle = random.nextDouble() * Math.PI * 2.0;
		twin.snapTo(getX() + Math.cos(angle) * 0.6, getY(), getZ() + Math.sin(angle) * 0.6, getYRot(), 0.0F);
		level.addFreshEntity(twin);
		level.broadcastEntityEvent(this, EVENT_SPLIT);
		playSound(Monsters.LAND_SHRIMP_SPLIT, 0.7F, 1.15F);
		level.sendParticles(ParticleTypes.BUBBLE_POP, getX(), getY() + 0.2, getZ(), 6, 0.25, 0.15, 0.25, 0.02);
		mitosisTimer = 8400 + random.nextInt(3600);
		return twin;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new RandomStrollGoal(this, 0.9, 40));
		goalSelector.addGoal(2, new RandomLookAroundGoal(this));
	}

	@Override
	public void aiStep() {
		super.aiStep();
		// Amphibious: never suffocate in water puddles
		setAirSupply(getMaxAirSupply());
		if (isInWater()) {
			Vec3 vel = getDeltaMovement();
			Vec3 fwd = Vec3.directionFromRotation(0.0F, getYRot()).scale(0.018);
			setDeltaMovement(vel.x + fwd.x, Math.max(vel.y, -0.02), vel.z + fwd.z);
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (mitosisTimer > 0) {
			mitosisTimer--;
			if (mitosisTimer == 0) {
				tryMitosis(level);
			}
		}
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		ItemStack held = player.getItemInHand(hand);
		if (!held.isEmpty()) return super.mobInteract(player, hand);

		if (level() instanceof ServerLevel server) {
			if (player.isCrouching()) {
				ItemStack stack = new ItemStack(Monsters.LAND_SHRIMP_ITEM);
				if (!player.getInventory().add(stack)) {
					player.drop(stack, false);
				}
				playSound(SoundEvents.ITEM_PICKUP, 0.85F, 1.25F);
				server.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.18, getZ(), 6, 0.2, 0.1, 0.2, 0.04);
				discard();
			} else {
				player.sendOverlayMessage(Component.translatable("message.noclip_backrooms.land_shrimp.scoop_hint"));
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_SPLIT) {
			splitAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return false;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.LAND_SHRIMP_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.LAND_SHRIMP_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.LAND_SHRIMP_DEATH;
	}
}
