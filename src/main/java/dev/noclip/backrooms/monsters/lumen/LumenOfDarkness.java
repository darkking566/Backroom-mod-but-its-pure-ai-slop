package dev.noclip.backrooms.monsters.lumen;

import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.monsters.Monsters;
import java.util.EnumSet;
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
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Lumen of Darkness (黯之流明):
 * A Level 9 exclusive nocturnal mimic-stalker whose body absorbs 99% of light while 3..20 amber-cyan eyes
 * flicker among dark trees. It whispers false hope to lure isolated wanderers closer (6.5..26 blocks) before
 * rushing in; using a BioScanner reveals its silhouette and amplifies damage taken.
 */
public class LumenOfDarkness extends Monster {
	public static final int STATE_LURK = 0;
	public static final int STATE_LURE = 1;
	public static final int STATE_POUNCE = 2;
	public static final int STATE_REVEALED = 3;

	public static final double POUNCE_TRIGGER_DIST = 6.5;
	public static final double LURE_MAX_DIST = 26.0;
	public static final double ESCAPE_DIST = 28.0;

	private static final byte EVENT_POUNCE = 4;
	private static final byte EVENT_REVEAL = 5;

	private static final EntityDataAccessor<Integer> DATA_STATE =
			SynchedEntityData.defineId(LumenOfDarkness.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_REVEALED_TICKS =
			SynchedEntityData.defineId(LumenOfDarkness.class, EntityDataSerializers.INT);

	public final AnimationState pounceAnimation = new AnimationState();
	public final AnimationState revealAnimation = new AnimationState();

	private int stareTicks;
	private int lureWhisperCooldown;
	private int recoilTicks;
	private int attackCooldown;

	public LumenOfDarkness(EntityType<? extends LumenOfDarkness> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 48.0)
				.add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.MOVEMENT_SPEED, 0.27)
				.add(Attributes.FOLLOW_RANGE, 32.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.25);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_LURK);
		builder.define(DATA_REVEALED_TICKS, 0);
	}

	public int state() {
		return entityData.get(DATA_STATE);
	}

	private void setState(int state) {
		entityData.set(DATA_STATE, state);
	}

	public int revealedTicks() {
		return entityData.get(DATA_REVEALED_TICKS);
	}

	public boolean isRevealed() {
		return revealedTicks() > 0;
	}

	/** Pure rule: canon 3..20 twinkling eyes increasing as a wanderer keeps staring. */
	public static int eyeCountForStare(int stareTicks) {
		return Math.min(20, 3 + Math.max(0, stareTicks) / 20);
	}

	/** Pure rule: false-hope lure distance band (6.5 < d <= 26.0). */
	public static boolean isLureBand(double distance) {
		return distance > POUNCE_TRIGGER_DIST && distance <= LURE_MAX_DIST;
	}

	/** Pure rule: damage multiplier when obscured in darkness vs revealed by BioScanner. */
	public static float damageMultiplier(boolean revealed) {
		return revealed ? 1.5F : 0.6F;
	}

	/** Called by FieldKit.BioScanner to force visibility and strip the Lumen's stealth advantage. */
	public void revealByScanner(int ticks) {
		entityData.set(DATA_REVEALED_TICKS, Math.max(revealedTicks(), ticks));
		addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0));
		addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1));
		addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0));
		recoilTicks = 22;
		setState(STATE_REVEALED);
		playSound(Monsters.LUMEN_REVEAL, 1.1F, 1.0F);
		if (level() instanceof ServerLevel sl) {
			sl.broadcastEntityEvent(this, EVENT_REVEAL);
		}
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new LumenChaseGoal(this));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.75) {
			@Override
			public boolean canUse() {
				return state() == STATE_LURK && super.canUse();
			}
		});
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 28.0F));
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		float scaled = amount * damageMultiplier(isRevealed());
		return super.hurtServer(level, source, scaled);
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		boolean hit = super.doHurtTarget(level, target);
		if (hit && target instanceof LivingEntity living) {
			playSound(Monsters.LUMEN_POUNCE, 1.1F, 0.9F);
			living.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0));
			living.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0));
			if (living instanceof ServerPlayer sp) {
				PlayerRpg.drainSanity(sp, 10.0F);
			}
		}
		return hit;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		int rev = revealedTicks();
		if (rev > 0) entityData.set(DATA_REVEALED_TICKS, rev - 1);
		if (lureWhisperCooldown > 0) lureWhisperCooldown--;
		if (attackCooldown > 0) attackCooldown--;
		if (recoilTicks > 0) {
			recoilTicks--;
			if (recoilTicks == 0 && state() == STATE_REVEALED) setState(STATE_LURK);
			return;
		}

		BlockPos pos = blockPosition();
		int selfLight = level.getBrightness(LightLayer.BLOCK, pos);
		if (selfLight >= 11 && tickCount % 20 == 0) {
			// Avoid standing right under sodium street lamps
			Vec3 away = Vec3.atBottomCenterOf(pos.offset(random.nextInt(9) - 4, 0, random.nextInt(9) - 4));
			getNavigation().moveTo(away.x, away.y, away.z, 1.0);
		}

		ServerPlayer prey = findNearestPrey(level, 32.0);
		if (prey == null) {
			stareTicks = Math.max(0, stareTicks - 2);
			setState(STATE_LURK);
			return;
		}

		double dist = distanceTo(prey);
		int preyLight = level.getBrightness(LightLayer.BLOCK, prey.blockPosition());
		if (dist > ESCAPE_DIST || preyLight >= 12) {
			stareTicks = 0;
			setState(STATE_LURK);
			setTarget(null);
			return;
		}

		Vec3 toLumen = getEyePosition().subtract(prey.getEyePosition());
		double lookDot = toLumen.lengthSqr() > 1e-4 ? prey.getLookAngle().normalize().dot(toLumen.normalize()) : 1.0;
		if (lookDot > 0.72) {
			stareTicks = Math.min(400, stareTicks + 1);
		} else {
			stareTicks = Math.max(0, stareTicks - 1);
		}

		if (dist <= POUNCE_TRIGGER_DIST || (state() == STATE_POUNCE && dist <= ESCAPE_DIST)) {
			if (state() != STATE_POUNCE) {
				setState(STATE_POUNCE);
				level.broadcastEntityEvent(this, EVENT_POUNCE);
				playSound(Monsters.LUMEN_POUNCE, 1.0F, 1.0F);
			}
			setTarget(prey);
			return;
		}

		if (isLureBand(dist)) {
			setState(STATE_LURE);
			setTarget(null);
			getLookControl().setLookAt(prey, 24.0F, 24.0F);
			if (tickCount % 4 == 0) {
				spawnTwinklingEyes(level, eyeCountForStare(stareTicks));
			}
			if (lookDot > 0.72 && tickCount % 20 == 0) {
				PlayerRpg.drainSanity(prey, 0.8F);
			}
			if (lureWhisperCooldown == 0) {
				lureWhisperCooldown = 120;
				playSound(Monsters.LUMEN_LURE, 0.9F, 0.95F);
				String key = "message.noclip_backrooms.lumen.lure_" + random.nextInt(3);
				prey.sendOverlayMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
			}
			return;
		}

		setState(STATE_LURK);
	}

	private void spawnTwinklingEyes(ServerLevel level, int count) {
		RandomSource r = level.getRandom();
		Vec3 base = getEyePosition();
		for (int i = 0; i < count; i++) {
			double ox = (r.nextDouble() - 0.5) * 1.4;
			double oy = (r.nextDouble() - 0.4) * 1.1;
			double oz = (r.nextDouble() - 0.5) * 1.4;
			level.sendParticles(ParticleTypes.GLOW, base.x + ox, base.y + oy, base.z + oz, 1, 0.0, 0.0, 0.0, 0.0);
		}
	}

	private @Nullable ServerPlayer findNearestPrey(ServerLevel level, double radius) {
		ServerPlayer best = null;
		double bestDist = radius * radius;
		for (ServerPlayer sp : level.players()) {
			if (!sp.isAlive() || sp.isCreative() || sp.isSpectator()) continue;
			double d = distanceToSqr(sp);
			if (d < bestDist) {
				bestDist = d;
				best = sp;
			}
		}
		return best;
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_POUNCE) {
			pounceAnimation.start(tickCount);
		} else if (id == EVENT_REVEAL) {
			revealAnimation.start(tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.LUMEN_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.LUMEN_REVEAL;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.LUMEN_REVEAL;
	}

	private static final class LumenChaseGoal extends Goal {
		private final LumenOfDarkness lumen;

		LumenChaseGoal(LumenOfDarkness lumen) {
			this.lumen = lumen;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			LivingEntity tgt = lumen.getTarget();
			return lumen.state() == STATE_POUNCE && tgt != null && tgt.isAlive();
		}

		@Override
		public void tick() {
			LivingEntity tgt = lumen.getTarget();
			if (tgt == null || !(lumen.level() instanceof ServerLevel sl)) return;
			lumen.getLookControl().setLookAt(tgt, 30.0F, 30.0F);
			lumen.getNavigation().moveTo(tgt, 1.35);
			if (lumen.attackCooldown == 0 && lumen.distanceToSqr(tgt) <= 4.4 && lumen.hasLineOfSight(tgt)) {
				lumen.attackCooldown = 18;
				lumen.doHurtTarget(sl, tgt);
			}
		}
	}
}
