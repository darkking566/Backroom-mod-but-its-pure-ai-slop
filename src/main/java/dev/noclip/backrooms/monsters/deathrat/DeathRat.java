package dev.noclip.backrooms.monsters.deathrat;

import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.level2.Level2;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.Retreat;
import dev.noclip.backrooms.monsters.Tuning;
import dev.noclip.backrooms.monsters.crawler.Crawler;
import dev.noclip.backrooms.monsters.deathmoth.Deathmoth;
import dev.noclip.backrooms.monsters.smiler.Smiler;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Entity 24 - Death Rat (屍鼠):
 * Adaptive, horned rodents native across Backrooms levels.
 * - Common (0): black fur, brown horns with glowing crimson tips; skittish unless provoked or hunting.
 * - Hairless (1): Level 2 heat-adapted furless variant; fire-immune and faster.
 * - Trapper (2): rare cunning variant that digs improvised floor snares along player paths.
 *
 * Signature mechanics:
 * - Hunts Deathmoths/Crawlers/small creatures and triggers a "Screech Event" that makes nearby
 *   lamps flicker wildly until the chase ends or the prey dies.
 * - Unpredictable retaliation & pack panic/aggro when provoked.
 */
public class DeathRat extends PathfinderMob {
	public static final int VARIANT_COMMON = 0;
	public static final int VARIANT_HAIRLESS = 1;
	public static final int VARIANT_TRAPPER = 2;

	public static final int STATE_IDLE = 0;
	public static final int STATE_SCURRY = 1;
	public static final int STATE_FLEE = 2;
	public static final int STATE_SCREECH = 3;
	public static final int STATE_TRAP_SET = 4;
	public static final int STATE_ATTACK = 5;
	public static final int STATE_EAT = 6;

	private static final byte EVENT_SCREECH = 4;
	private static final byte EVENT_BITE = 5;
	private static final byte EVENT_TRAP_SET = 6;

	private static final int MAX_FLICKER_LAMPS = 48;
	private static final int MAX_ACTIVE_TRAPS = 2;

	private static final EntityDataAccessor<Integer> DATA_STATE =
			SynchedEntityData.defineId(DeathRat.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_VARIANT =
			SynchedEntityData.defineId(DeathRat.class, EntityDataSerializers.INT);

	public final AnimationState screechAnimation = new AnimationState();
	public final AnimationState biteAnimation = new AnimationState();
	public final AnimationState trapSetAnimation = new AnimationState();

	private boolean variantInit;
	private int angerTicks;
	private int pacifyTicks;
	private int eatTicks;
	private int panicFleeTicks;
	private int screechEventTicks;
	private int screechEventMaxTicks;
	private int screechCooldown = 80;
	private int flickerToggleTimer;
	private boolean screechWarned;
	private int trapCooldown = 140;
	private int scurrySoundCooldown;

	private final Map<BlockPos, Boolean> flickeredLamps = new HashMap<>();
	private final List<SnareTrap> activeTraps = new ArrayList<>();

	public DeathRat(EntityType<? extends DeathRat> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, Tuning.hp(6))
				.add(Attributes.ATTACK_DAMAGE, 2.0)
				.add(Attributes.MOVEMENT_SPEED, 0.30)
				.add(Attributes.FOLLOW_RANGE, 24.0)
				.add(Attributes.ARMOR, 0.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_IDLE);
		builder.define(DATA_VARIANT, VARIANT_COMMON);
	}

	public int aiState() {
		return entityData.get(DATA_STATE);
	}

	void setAiState(int state) {
		entityData.set(DATA_STATE, state);
	}

	public int variant() {
		return entityData.get(DATA_VARIANT);
	}

	public void setVariant(int variant) {
		int clamped = Math.max(VARIANT_COMMON, Math.min(VARIANT_TRAPPER, variant));
		entityData.set(DATA_VARIANT, clamped);
		variantInit = true;
		applyVariantAttributes(clamped);
	}

	private void applyVariantAttributes(int variant) {
		AttributeInstance hp = getAttribute(Attributes.MAX_HEALTH);
		AttributeInstance dmg = getAttribute(Attributes.ATTACK_DAMAGE);
		AttributeInstance spd = getAttribute(Attributes.MOVEMENT_SPEED);
		if (variant == VARIANT_TRAPPER) {
			if (hp != null) hp.setBaseValue(Tuning.hp(9));
			if (dmg != null) dmg.setBaseValue(3.0);
			if (spd != null) spd.setBaseValue(0.30);
			setHealth(getMaxHealth());
		} else if (variant == VARIANT_HAIRLESS) {
			if (hp != null) hp.setBaseValue(Tuning.hp(6));
			if (dmg != null) dmg.setBaseValue(2.0);
			if (spd != null) spd.setBaseValue(0.33);
		} else {
			if (hp != null) hp.setBaseValue(Tuning.hp(6));
			if (dmg != null) dmg.setBaseValue(2.0);
			if (spd != null) spd.setBaseValue(0.30);
		}
	}

	@Override
	public boolean fireImmune() {
		return variant() == VARIANT_HAIRLESS || super.fireImmune();
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putInt("Variant", variant());
		out.putBoolean("VariantInit", variantInit);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		variantInit = in.getBooleanOr("VariantInit", false);
		int v = in.getIntOr("Variant", VARIANT_COMMON);
		entityData.set(DATA_VARIANT, Math.max(VARIANT_COMMON, Math.min(VARIANT_TRAPPER, v)));
		if (variantInit) {
			applyVariantAttributes(variant());
		}
	}

	@Override
	protected void registerGoals() {
		Retreat.add(this, goalSelector, targetSelector);
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new FleePlayerGoal(this));
		goalSelector.addGoal(2, new HuntAndAttackGoal(this));
		goalSelector.addGoal(3, new TrapperSnareGoal(this));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.78));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
	}

	private static boolean isFeedItem(ItemStack stack) {
		return stack.is(Items.RED_MUSHROOM)
				|| stack.is(Items.BROWN_MUSHROOM)
				|| stack.is(Items.BEEF)
				|| stack.is(Items.PORKCHOP)
				|| stack.is(Items.CHICKEN)
				|| stack.is(Items.MUTTON)
				|| stack.is(Items.RABBIT)
				|| stack.is(Items.ROTTEN_FLESH);
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (isFeedItem(stack) && angerTicks <= 0 && getTarget() == null) {
			if (!level().isClientSide() && level() instanceof ServerLevel serverLevel && player instanceof ServerPlayer sp) {
				if (!player.getAbilities().instabuild) {
					stack.shrink(1);
				}
				eatTicks = 60;
				pacifyTicks = 600;
				panicFleeTicks = 0;
				getNavigation().stop();
				setAiState(STATE_EAT);
				serverLevel.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.45, getZ(), 4, 0.2, 0.15, 0.2, 0.02);
				playSound(Monsters.DEATH_RAT_AMBIENT, 0.75F, 1.15F);
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.death_rat.fed").withStyle(ChatFormatting.GRAY));
			}
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	private void ensureVariantInitialized(ServerLevel level) {
		if (variantInit) return;
		variantInit = true;
		int roll = random.nextInt(100);
		int chosen;
		if (Level2.is(level)) {
			chosen = roll < 75 ? VARIANT_HAIRLESS : (roll < 90 ? VARIANT_TRAPPER : VARIANT_COMMON);
		} else {
			chosen = roll < 82 ? VARIANT_COMMON : VARIANT_TRAPPER;
		}
		setVariant(chosen);
	}

	private boolean isValidPrey(LivingEntity entity) {
		if (!entity.isAlive() || entity == this) return false;
		return entity instanceof Deathmoth
				|| entity instanceof Crawler
				|| entity instanceof Bat
				|| entity instanceof Silverfish
				|| entity instanceof Spider;
	}

	private void startScreechEvent(ServerLevel level) {
		if (screechEventTicks > 0 || screechCooldown > 0) return;
		screechEventTicks = 120;
		screechEventMaxTicks = 200;
		screechCooldown = 20 * 35;
		flickerToggleTimer = 2;
		screechWarned = false;
		setAiState(STATE_SCREECH);

		level.broadcastEntityEvent(this, EVENT_SCREECH);
		playSound(Monsters.DEATH_RAT_SCREECH, 1.25F, 0.95F + random.nextFloat() * 0.12F);
		level.sendParticles(ParticleTypes.CRIMSON_SPORE, getX(), getY() + 0.45, getZ(), 18, 0.4, 0.3, 0.4, 0.04);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.45, getZ(), 10, 0.3, 0.3, 0.3, 0.06);

		collectNearbyLamps(level);
		warnPlayersOfScreech(level);
	}

	private void collectNearbyLamps(ServerLevel level) {
		BlockPos origin = blockPosition();
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int dy = -5; dy <= 5; dy++) {
			for (int dx = -14; dx <= 14; dx++) {
				for (int dz = -14; dz <= 14; dz++) {
					if (flickeredLamps.size() >= MAX_FLICKER_LAMPS) return;
					if (dx * dx + dz * dz > 196) continue;
					cursor.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
					if (!level.isLoaded(cursor)) continue;
					BlockState state = level.getBlockState(cursor);
					if (state.hasProperty(BlockStateProperties.LIT)) {
						BlockPos immutable = cursor.immutable();
						flickeredLamps.putIfAbsent(immutable, state.getValue(BlockStateProperties.LIT));
					}
				}
			}
		}
	}

	private void warnPlayersOfScreech(ServerLevel level) {
		if (screechWarned) return;
		screechWarned = true;
		AABB box = getBoundingBox().inflate(18, 8, 18);
		for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, box)) {
			if (sp.isCreative() || sp.isSpectator()) continue;
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.death_rat.screech_event").withStyle(ChatFormatting.RED));
		}
	}

	private void tickScreechEvent(ServerLevel level) {
		if (screechEventTicks <= 0) return;
		LivingEntity target = getTarget();
		if (target == null || !target.isAlive() || screechEventMaxTicks <= 0) {
			screechEventTicks = 0;
			restoreFlickeredLamps(level);
			return;
		}
		// Keep event alive briefly while actively chasing prey, up to screechEventMaxTicks
		screechEventMaxTicks--;
		if (screechEventTicks > 1) {
			screechEventTicks--;
		} else if (!isValidPrey(target) || distanceToSqr(target) > 324.0) {
			screechEventTicks = 0;
			restoreFlickeredLamps(level);
			return;
		}

		if (tickCount % 6 == 0) {
			level.sendParticles(ParticleTypes.CRIMSON_SPORE, getX(), getY() + 0.45, getZ(), 4, 0.25, 0.25, 0.25, 0.02);
		}

		if (--flickerToggleTimer <= 0) {
			flickerToggleTimer = 4 + random.nextInt(4);
			for (Map.Entry<BlockPos, Boolean> entry : flickeredLamps.entrySet()) {
				BlockPos pos = entry.getKey();
				if (!level.isLoaded(pos)) continue;
				BlockState state = level.getBlockState(pos);
				if (!state.hasProperty(BlockStateProperties.LIT)) continue;
				boolean newLit = random.nextInt(10) < 3;
				if (state.getValue(BlockStateProperties.LIT) != newLit) {
					level.setBlock(pos, state.setValue(BlockStateProperties.LIT, newLit), Block.UPDATE_CLIENTS);
				}
			}
		}

		if (tickCount % 25 == 0) {
			AABB box = getBoundingBox().inflate(18, 6, 18);
			for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, box)) {
				if (sp.isCreative() || sp.isSpectator()) continue;
				sp.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 26, 0, true, false));
			}
		}

		if (screechEventTicks <= 0 || screechEventMaxTicks <= 0) {
			screechEventTicks = 0;
			restoreFlickeredLamps(level);
		}
	}

	private void restoreFlickeredLamps(ServerLevel level) {
		if (flickeredLamps.isEmpty()) return;
		for (Map.Entry<BlockPos, Boolean> entry : flickeredLamps.entrySet()) {
			BlockPos pos = entry.getKey();
			if (!level.isLoaded(pos)) continue;
			BlockState state = level.getBlockState(pos);
			if (state.hasProperty(BlockStateProperties.LIT)) {
				boolean original = entry.getValue();
				if (state.getValue(BlockStateProperties.LIT) != original) {
					level.setBlock(pos, state.setValue(BlockStateProperties.LIT, original), Block.UPDATE_CLIENTS);
				}
			}
		}
		flickeredLamps.clear();
	}

	private void tickActiveTraps(ServerLevel level) {
		if (activeTraps.isEmpty()) return;
		Iterator<SnareTrap> it = activeTraps.iterator();
		while (it.hasNext()) {
			SnareTrap trap = it.next();
			trap.remainingTicks--;
			if (trap.remainingTicks <= 0) {
				it.remove();
				continue;
			}
			if (trap.remainingTicks % 10 == 0) {
				level.sendParticles(ParticleTypes.SMOKE, trap.x, trap.y + 0.06, trap.z, 1, 0.14, 0.02, 0.14, 0.005);
				if (trap.remainingTicks % 30 == 0) {
					level.sendParticles(ParticleTypes.CRIT, trap.x, trap.y + 0.08, trap.z, 2, 0.18, 0.02, 0.18, 0.01);
				}
			}

			AABB triggerBox = new AABB(trap.x - 1.15, trap.y - 0.5, trap.z - 1.15, trap.x + 1.15, trap.y + 1.4, trap.z + 1.15);
			LivingEntity victim = null;
			for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, triggerBox)) {
				if (!sp.isCreative() && !sp.isSpectator() && sp.isAlive()) {
					victim = sp;
					break;
				}
			}
			if (victim == null) {
				for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, triggerBox)) {
					if (isValidPrey(mob)) {
						victim = mob;
						break;
					}
				}
			}
			if (victim != null) {
				level.playSound(null, trap.x, trap.y, trap.z, Monsters.DEATH_RAT_TRAP_SNAP, getSoundSource(), 1.05F, 0.95F + random.nextFloat() * 0.12F);
				level.sendParticles(ParticleTypes.CRIT, trap.x, trap.y + 0.25, trap.z, 12, 0.25, 0.15, 0.25, 0.12);
				victim.hurtServer(level, damageSources().mobAttack(this), 2.5F);
				victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2));
				if (victim instanceof ServerPlayer sp) {
					PlayerRpg.drainSanity(sp, 4.0F);
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.death_rat.trap_sprung").withStyle(ChatFormatting.RED));
				}
				setTarget(victim);
				angerTicks = 300;
				it.remove();
			}
		}
	}

	void placeSnareTrap(ServerLevel level) {
		if (activeTraps.size() >= MAX_ACTIVE_TRAPS) return;
		activeTraps.add(new SnareTrap(getX(), getY(), getZ(), 900));
		level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.08, getZ(), 6, 0.22, 0.04, 0.22, 0.01);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!level().isClientSide()) {
			double horizSpeed = getDeltaMovement().horizontalDistance();
			if (onGround() && horizSpeed > 0.09) {
				if (scurrySoundCooldown <= 0) {
					scurrySoundCooldown = 12 + random.nextInt(7);
					playSound(Monsters.DEATH_RAT_SCURRY, 0.42F, 0.92F + random.nextFloat() * 0.18F);
				}
			}
			if (scurrySoundCooldown > 0) scurrySoundCooldown--;
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		ensureVariantInitialized(level);

		if (angerTicks > 0) angerTicks--;
		if (pacifyTicks > 0) pacifyTicks--;
		if (eatTicks > 0) eatTicks--;
		if (panicFleeTicks > 0) panicFleeTicks--;
		if (screechCooldown > 0) screechCooldown--;
		if (trapCooldown > 0) trapCooldown--;

		tickActiveTraps(level);
		tickScreechEvent(level);

		if (eatTicks > 0) {
			getNavigation().stop();
			setAiState(STATE_EAT);
			return;
		}

		LivingEntity target = getTarget();
		if (target != null && (!target.isAlive() || (angerTicks <= 0 && !isValidPrey(target)))) {
			setTarget(null);
			target = null;
		}

		// Scan for natural prey (Deathmoths, Crawlers, small creatures) to trigger iconic Screech Events
		if (target == null && angerTicks <= 0 && panicFleeTicks <= 0 && tickCount % 18 == 0 && level.getDifficulty() != Difficulty.PEACEFUL) {
			AABB scan = getBoundingBox().inflate(18, 6, 18);
			LivingEntity prey = null;
			double bestDist = Double.MAX_VALUE;
			for (LivingEntity cand : level.getEntitiesOfClass(LivingEntity.class, scan)) {
				if (!isValidPrey(cand) || !hasLineOfSight(cand)) continue;
				double d = distanceToSqr(cand);
				if (d < bestDist) {
					bestDist = d;
					prey = cand;
				}
			}
			if (prey != null) {
				setTarget(prey);
				target = prey;
				startScreechEvent(level);
			}
		}

		if (screechEventTicks > 0) {
			setAiState(STATE_SCREECH);
		} else if (target != null && target.isAlive()) {
			setAiState(STATE_ATTACK);
		} else if (panicFleeTicks > 0) {
			setAiState(STATE_FLEE);
		} else if (getDeltaMovement().horizontalDistanceSqr() > 0.004) {
			setAiState(STATE_SCURRY);
		} else {
			setAiState(STATE_IDLE);
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && source.getEntity() instanceof LivingEntity attacker) {
			if (!(attacker instanceof Player p) || (!p.isCreative() && !p.isSpectator())) {
				eatTicks = 0;
				pacifyTicks = 0;
				panicFleeTicks = 0;
				angerTicks = 360;
				setTarget(attacker);
				playSound(Monsters.DEATH_RAT_HISS, 0.95F, 0.92F + random.nextFloat() * 0.16F);

				// Unpredictable erratic counter-leap
				Vec3 dir = attacker.position().subtract(position());
				Vec3 flat = new Vec3(dir.x, 0, dir.z);
				if (flat.lengthSqr() > 1.0E-4) {
					flat = flat.normalize();
					double side = random.nextBoolean() ? 1.0 : -1.0;
					setDeltaMovement(
							flat.x * 0.25 - flat.z * side * 0.22,
							0.24,
							flat.z * 0.25 + flat.x * side * 0.22);
				}

				if (attacker instanceof ServerPlayer sp && random.nextInt(4) == 0) {
					sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.death_rat.provoked").withStyle(ChatFormatting.YELLOW));
				}

				// Occasionally trigger a panicked Screech Event when cornered/provoked
				if (random.nextInt(4) == 0) {
					startScreechEvent(level);
				}

				// Alert nearby Death Rats: unpredictable pack reaction (either join attack or panic-scatter)
				AABB packBox = getBoundingBox().inflate(10, 4, 10);
				for (DeathRat ally : level.getEntitiesOfClass(DeathRat.class, packBox)) {
					if (ally == this || !ally.isAlive() || ally.getTarget() != null) continue;
					int roll = random.nextInt(100);
					if (roll < 35) {
						ally.angerTicks = 280;
						ally.setTarget(attacker);
					} else if (roll < 70) {
						ally.panicFleeTicks = 120;
					}
				}
			}
		}
		return hurt;
	}

	@Override
	public void die(DamageSource cause) {
		if (level() instanceof ServerLevel sl) {
			restoreFlickeredLamps(sl);
		}
		activeTraps.clear();
		super.die(cause);
	}

	@Override
	public void remove(RemovalReason reason) {
		if (level() instanceof ServerLevel sl) {
			restoreFlickeredLamps(sl);
		}
		activeTraps.clear();
		super.remove(reason);
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_SCREECH) {
			screechAnimation.start(tickCount);
		} else if (id == EVENT_BITE) {
			biteAnimation.start(tickCount);
		} else if (id == EVENT_TRAP_SET) {
			trapSetAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.DEATH_RAT_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.DEATH_RAT_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.DEATH_RAT_DEATH;
	}

	private static boolean playerHoldsLight(Player player) {
		return Smiler.isLightItem(player.getMainHandItem()) || Smiler.isLightItem(player.getOffhandItem());
	}

	private static final class SnareTrap {
		final double x, y, z;
		int remainingTicks;

		SnareTrap(double x, double y, double z, int remainingTicks) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.remainingTicks = remainingTicks;
		}
	}

	private static final class FleePlayerGoal extends Goal {
		private final DeathRat mob;
		private Player threat;
		private int repath;

		FleePlayerGoal(DeathRat mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (mob.eatTicks > 0 || mob.angerTicks > 0 || mob.getTarget() != null) return false;
			if (mob.variant() == VARIANT_TRAPPER && mob.panicFleeTicks <= 0) return false;
			if (mob.pacifyTicks > 0 && mob.panicFleeTicks <= 0) return false;

			Player nearest = mob.level().getNearestPlayer(mob, 9.5);
			if (nearest == null || nearest.isCreative() || nearest.isSpectator()) return false;
			double triggerDist = playerHoldsLight(nearest) ? 9.0 : 6.0;
			if (mob.panicFleeTicks <= 0 && mob.distanceTo(nearest) > triggerDist) return false;
			threat = nearest;
			return true;
		}

		@Override
		public boolean canContinueToUse() {
			if (mob.angerTicks > 0 || mob.getTarget() != null || threat == null || !threat.isAlive()) return false;
			return mob.panicFleeTicks > 0 || mob.distanceToSqr(threat) < 121.0;
		}

		@Override
		public void start() {
			repath = 0;
			mob.setAiState(STATE_FLEE);
		}

		@Override
		public void stop() {
			threat = null;
			mob.getNavigation().stop();
		}

		@Override
		public void tick() {
			if (threat == null) return;
			mob.setAiState(STATE_FLEE);
			if (--repath <= 0 || mob.getNavigation().isDone()) {
				repath = 12;
				Vec3 best = null;
				int bestLight = Integer.MAX_VALUE;
				for (int i = 0; i < 4; i++) {
					Vec3 cand = DefaultRandomPos.getPosAway(mob, 12, 5, threat.position());
					if (cand == null) continue;
					int light = mob.level().getBrightness(LightLayer.BLOCK, BlockPos.containing(cand));
					if (light < bestLight) {
						bestLight = light;
						best = cand;
					}
				}
				if (best != null) {
					mob.getNavigation().moveTo(best.x, best.y, best.z, 1.38);
				}
			}
		}
	}

	private static final class HuntAndAttackGoal extends Goal {
		private final DeathRat mob;
		private int attackCooldown;
		private int repath;

		HuntAndAttackGoal(DeathRat mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (mob.level().getDifficulty() == Difficulty.PEACEFUL) return false;
			LivingEntity target = mob.getTarget();
			return target != null && target.isAlive() && (mob.angerTicks > 0 || mob.isValidPrey(target));
		}

		@Override
		public void stop() {
			mob.getNavigation().stop();
		}

		@Override
		public void tick() {
			LivingEntity target = mob.getTarget();
			if (target == null || !(mob.level() instanceof ServerLevel sl)) return;
			if (attackCooldown > 0) attackCooldown--;

			mob.getLookControl().setLookAt(target, 50, 45);
			double distSqr = mob.distanceToSqr(target);

			if (distSqr <= 2.9) {
				mob.getNavigation().stop();
				if (attackCooldown <= 0) {
					attackCooldown = 16;
					sl.broadcastEntityEvent(mob, EVENT_BITE);
					mob.playSound(Monsters.DEATH_RAT_HISS, 0.85F, 1.08F);
					Vec3 hop = target.position().subtract(mob.position()).normalize().scale(0.28);
					mob.setDeltaMovement(hop.x, 0.22, hop.z);
					if (mob.doHurtTarget(sl, target) && mob.random.nextInt(10) < 3) {
						target.addEffect(new MobEffectInstance(
								mob.random.nextBoolean() ? MobEffects.HUNGER : MobEffects.POISON, 60, 0));
					}
				}
				return;
			}

			if (--repath <= 0) {
				repath = 6;
				mob.getNavigation().moveTo(target, 1.34);
			}
		}
	}

	private static final class TrapperSnareGoal extends Goal {
		private final DeathRat mob;
		private int digTicks;

		TrapperSnareGoal(DeathRat mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (mob.variant() != VARIANT_TRAPPER) return false;
			if (mob.level().getDifficulty() == Difficulty.PEACEFUL) return false;
			if (mob.trapCooldown > 0 || mob.activeTraps.size() >= MAX_ACTIVE_TRAPS) return false;
			if (mob.eatTicks > 0 || mob.angerTicks > 0) return false;
			Player nearest = mob.level().getNearestPlayer(mob, 18.0);
			if (nearest == null || nearest.isCreative() || nearest.isSpectator()) return false;
			double d = mob.distanceTo(nearest);
			return d >= 7.0 && d <= 18.0 && mob.onGround();
		}

		@Override
		public boolean canContinueToUse() {
			return digTicks > 0;
		}

		@Override
		public void start() {
			digTicks = 24;
			mob.getNavigation().stop();
			mob.setAiState(STATE_TRAP_SET);
			if (mob.level() instanceof ServerLevel sl) {
				sl.broadcastEntityEvent(mob, EVENT_TRAP_SET);
				mob.playSound(Monsters.DEATH_RAT_TRAP_SET, 0.85F, 0.95F + mob.random.nextFloat() * 0.1F);
			}
		}

		@Override
		public void tick() {
			digTicks--;
			mob.getNavigation().stop();
			mob.setAiState(STATE_TRAP_SET);
			if (digTicks <= 0 && mob.level() instanceof ServerLevel sl) {
				mob.placeSnareTrap(sl);
				mob.trapCooldown = 260;
			}
		}
	}
}
