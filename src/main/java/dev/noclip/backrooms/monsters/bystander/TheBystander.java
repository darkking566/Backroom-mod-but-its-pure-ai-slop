package dev.noclip.backrooms.monsters.bystander;

import dev.noclip.backrooms.core.field.FieldKit;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import dev.noclip.backrooms.monsters.Monsters;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Bystander (旁觀者, Entity 161):
 * A silent, non-aggressive peripheral silhouette standing in dim streets or behind hedges.
 * The moment a wanderer directly looks at it, tries to inspect it through optics, approaches closely,
 * or triggers a camera flash, it vanishes without leaving photographic proof.
 */
public class TheBystander extends PathfinderMob {
	private int stareTicks;
	private int whisperCooldown;
	private int lifeTicks;
	private boolean vanished;

	public TheBystander(EntityType<? extends TheBystander> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.MOVEMENT_SPEED, 0.0)
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	/** Pure check: whether a viewer triggers The Bystander's instant disappearance. */
	public static boolean shouldVanish(Vec3 viewerEye, Vec3 viewerLook, Vec3 bystanderEye, boolean holdingOptics) {
		Vec3 diff = bystanderEye.subtract(viewerEye);
		double dist = diff.length();
		if (dist < 9.0) return true;
		if (viewerLook.lengthSqr() < 1e-6) return false;
		Vec3 dir = diff.scale(1.0 / dist);
		double dot = viewerLook.normalize().dot(dir);
		if (holdingOptics && dist <= 44.0 && dot > 0.65) return true;
		return dist <= 36.0 && dot > 0.82;
	}

	/** Checks whether the player holds a camera, camcorder, or spyglass in either hand. */
	public static boolean isHoldingOptics(Player player) {
		for (InteractionHand hand : InteractionHand.values()) {
			ItemStack stack = player.getItemInHand(hand);
			if (stack.isEmpty()) continue;
			if (stack.is(FieldKit.CAMERA) || stack.is(FieldKit.CAMCORDER) || stack.is(Items.SPYGLASS)) return true;
			String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
			if (path.contains("camera") || path.contains("camcorder") || path.contains("spyglass")) return true;
		}
		return false;
	}

	/** Dissolves into ash/smoke with sound; sends blank-film note when triggered by camera shutter. */
	public void vanish(ServerLevel level, @Nullable ServerPlayer viewer, boolean byPhoto) {
		if (vanished || isRemoved()) return;
		vanished = true;
		level.sendParticles(ParticleTypes.ASH, getX(), getY() + 1.1, getZ(), 24, 0.3, 0.7, 0.3, 0.02);
		level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1.0, getZ(), 14, 0.25, 0.6, 0.25, 0.01);
		level.playSound(null, getX(), getY(), getZ(), Monsters.THE_BYSTANDER_VANISH, getSoundSource(), 0.7F, 0.85F);
		if (byPhoto && viewer != null) {
			viewer.sendOverlayMessage(Component.translatable("message.noclip_backrooms.bystander.photo_blank")
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		}
		discard();
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 40.0F));
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		ServerPlayer attacker = source.getEntity() instanceof ServerPlayer sp ? sp : null;
		vanish(level, attacker, false);
		return false;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (vanished || isRemoved()) return;
		lifeTicks++;
		if (whisperCooldown > 0) whisperCooldown--;

		// Stand motionless; dissolve if sunlit/lamp-lit too brightly or nobody is around
		if (level.getBrightness(LightLayer.BLOCK, blockPosition()) > 9 || lifeTicks > 20 * 120) {
			vanish(level, null, false);
			return;
		}

		boolean anyLooked = false;
		ServerPlayer closestPeripheral = null;
		double bestPeripDist = 32.0 * 32.0;

		for (ServerPlayer sp : level.players()) {
			if (!sp.isAlive() || sp.isSpectator()) continue;
			boolean optics = isHoldingOptics(sp);
			if (shouldVanish(sp.getEyePosition(), sp.getLookAngle(), getEyePosition(), optics) && hasLineOfSight(sp)) {
				if (optics) {
					vanish(level, sp, false);
					return;
				}
				anyLooked = true;
				if (++stareTicks >= 4) {
					vanish(level, sp, false);
					return;
				}
			} else if (!sp.isCreative()) {
				double d2 = distanceToSqr(sp);
				if (d2 < bestPeripDist) {
					bestPeripDist = d2;
					closestPeripheral = sp;
				}
			}
		}

		if (!anyLooked) stareTicks = 0;

		if (closestPeripheral != null && whisperCooldown == 0) {
			whisperCooldown = 140;
			playSound(Monsters.THE_BYSTANDER_WHISPER, 0.55F, 0.9F);
			String key = "message.noclip_backrooms.bystander.watched_" + random.nextInt(3);
			closestPeripheral.sendOverlayMessage(Component.translatable(key).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
			PlayerRpg.drainSanity(closestPeripheral, 0.5F);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.THE_BYSTANDER_WHISPER;
	}
}
