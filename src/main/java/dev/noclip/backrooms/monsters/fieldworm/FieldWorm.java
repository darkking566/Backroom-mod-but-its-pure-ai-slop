package dev.noclip.backrooms.monsters.fieldworm;

import dev.noclip.backrooms.BackroomsMod;
import java.util.EnumSet;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A worm from under Level 10's field (docs/5-樓層/017-Level10-豐裕麥田.md 四.3): a finger-long, pale, ringed thing.
 * They only come out of a hole dug too deep, crawl at whoever is near it, bite (armour first: they chew through
 * clothes), and after a while burrow back in. They never roam the surface, never follow far, and are never saved.
 */
public class FieldWorm extends PathfinderMob {
	public static final EntityType<FieldWorm> TYPE = register();
	/** How far from its hole a worm crawls. */
	static final double REACH = 4.5;
	/** How long a worm is out (ticks), plus up to {@link #LINGER} more. */
	public static final int OUT = 200, LINGER = 40;
	static final int BITE_EVERY = 24;
	/** A bite: half a heart; armour worn is chewed first. */
	static final float BITE = 1.0F;
	static final int CHEW = 3;

	private @Nullable BlockPos hole;
	private int life = OUT;
	private int biteCooldown;
	/** Wheat on the ground it has a nibble at (only a look; 四.3 the story's worm). */
	private @Nullable ItemEntity snack;

	public FieldWorm(EntityType<? extends FieldWorm> type, Level level) {
		super(type, level);
	}

	private static EntityType<FieldWorm> register() {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, BackroomsMod.id("field_worm"));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.of(FieldWorm::new, MobCategory.MISC)
				.sized(0.35F, 0.18F).eyeHeight(0.1F).clientTrackingRange(6).noSave().build(key));
	}

	public static void registerAll() {
		FabricDefaultAttributeRegistry.register(TYPE, createAttributes());
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 2.0).add(Attributes.ATTACK_DAMAGE, BITE)
				.add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.FOLLOW_RANGE, 8.0).add(Attributes.STEP_HEIGHT, 1.0);
	}

	/** Out of a hole: a worm with its hole and a slightly different time above ground. */
	public void emerge(BlockPos hole, int life) {
		this.hole = hole.immutable();
		this.life = life;
	}

	public @Nullable BlockPos hole() {
		return hole;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new CrawlGoal(this));
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (biteCooldown > 0) biteCooldown--;
		if (hole == null || --life <= 0) {
			burrow(level);
			return;
		}
		for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(0.35, 0.6, 0.35))) {
			if (p.isSpectator() || p.isCreative() || biteCooldown > 0) continue;
			bite(level, p);
		}
		// the story's worm: a bite at wheat lying on the ground, then it moves on
		if (snack == null && tickCount % 20 == 0) {
			for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(3))) {
				if (isWheat(item.getItem())) {
					snack = item;
					break;
				}
			}
		}
	}

	static boolean isWheat(ItemStack stack) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals("l10_wheat_bundle");
	}

	void bite(ServerLevel level, Player p) {
		biteCooldown = BITE_EVERY + random.nextInt(10);
		swing(net.minecraft.world.InteractionHand.MAIN_HAND);
		// they come up from the ground: boots and legs first
		for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST}) {
			ItemStack worn = p.getItemBySlot(slot);
			if (!worn.isEmpty() && worn.isDamageableItem()) {
				worn.hurtAndBreak(CHEW, p, slot);
				break;
			}
		}
		p.hurtServer(level, damageSources().mobAttack(this), BITE);
		playSound(SoundEvents.SILVERFISH_AMBIENT, 0.5F, 1.6F + random.nextFloat() * 0.3F);
	}

	/** Back into the earth: a puff of soil, gone. */
	void burrow(ServerLevel level) {
		BlockState below = level.getBlockState(blockPosition().below());
		if (!below.isAir()) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), getX(), getY() + 0.1, getZ(), 6, 0.15, 0.05, 0.15, 0.05);
		}
		playSound(SoundEvents.ROOTED_DIRT_BREAK, 0.4F, 1.4F);
		discard();
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return true;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.SILVERFISH_AMBIENT;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 60;
	}

	@Override
	protected float getSoundVolume() {
		return 0.35F;
	}

	@Override
	public float getVoicePitch() {
		return 1.5F + random.nextFloat() * 0.3F;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.SILVERFISH_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.SILVERFISH_DEATH;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		playSound(SoundEvents.SILVERFISH_STEP, 0.08F, 1.4F);
	}

	/** Crawl at the nearest player near the hole; otherwise wriggle about the hole; or nose at dropped wheat. */
	private static final class CrawlGoal extends Goal {
		private final FieldWorm worm;
		private int repath;

		CrawlGoal(FieldWorm worm) {
			this.worm = worm;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return worm.hole != null;
		}

		@Override
		public void tick() {
			if (--repath > 0) return;
			repath = 8 + worm.random.nextInt(6);
			BlockPos hole = worm.hole;
			Vec3 home = Vec3.atBottomCenterOf(hole);
			Player near = null;
			double best = REACH * REACH;
			for (Player p : worm.level().players()) {
				if (p.isSpectator() || p.isCreative()) continue;
				double d = p.position().distanceToSqr(home);
				if (d < best) {
					best = d;
					near = p;
				}
			}
			if (near != null) {
				worm.getNavigation().moveTo(near, 1.0);
				worm.getLookControl().setLookAt(near);
				return;
			}
			ItemEntity snack = worm.snack;
			if (snack != null && snack.isAlive() && snack.position().distanceToSqr(home) < 64) {
				worm.getNavigation().moveTo(snack.getX(), snack.getY(), snack.getZ(), 0.8);
				if (worm.distanceToSqr(snack) < 0.6 && worm.level() instanceof ServerLevel sl) {
					worm.playSound(SoundEvents.GENERIC_EAT.value(), 0.3F, 1.8F);
					sl.sendParticles(ParticleTypes.CRIT, snack.getX(), snack.getY() + 0.1, snack.getZ(), 3, 0.05, 0.05, 0.05, 0.01);
					worm.snack = null;
					worm.life = Math.min(worm.life, 30);
				}
				return;
			}
			double a = worm.random.nextDouble() * Math.PI * 2, r = 0.5 + worm.random.nextDouble() * 2.5;
			worm.getNavigation().moveTo(home.x + Math.cos(a) * r, home.y + 1, home.z + Math.sin(a) * r, 0.7);
		}
	}
}
