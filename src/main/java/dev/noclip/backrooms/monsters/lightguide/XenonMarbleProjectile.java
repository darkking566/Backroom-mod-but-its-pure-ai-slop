package dev.noclip.backrooms.monsters.lightguide;

import dev.noclip.backrooms.monsters.Monsters;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Thrown Xenon Marble projectile: tough enough for light impact on threats, shatters on landing to release
 * 1–3 Light Guides (biased toward 2) where it breaks.
 */
public class XenonMarbleProjectile extends ThrowableItemProjectile {
	private boolean sealedSplash;

	public XenonMarbleProjectile(EntityType<? extends XenonMarbleProjectile> type, Level level) {
		super(type, level);
	}

	public XenonMarbleProjectile(ServerLevel level, LivingEntity owner, ItemStack stack, boolean sealedSplash) {
		super(Monsters.XENON_MARBLE_PROJECTILE, owner, level, stack);
		this.sealedSplash = sealedSplash;
	}

	@Override
	protected Item getDefaultItem() {
		return Monsters.XENON_MARBLE;
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		super.onHitEntity(result);
		Entity hit = result.getEntity();
		if (level() instanceof ServerLevel sl && hit instanceof LivingEntity target && target instanceof Enemy) {
			target.hurtServer(sl, damageSources().thrown(this, getOwner()), 1.0F);
			Vec3 push = getDeltaMovement().multiply(1.0, 0.0, 1.0);
			if (push.lengthSqr() > 1.0E-4) {
				push = push.normalize().scale(0.45);
				target.push(push.x, 0.15, push.z);
			}
		}
	}

	@Override
	protected void onHit(HitResult result) {
		super.onHit(result);
		if (!(level() instanceof ServerLevel sl) || isRemoved()) return;

		Vec3 spawnAt = result.getLocation();
		if (result instanceof BlockHitResult bhr) {
			Vec3 normal = Vec3.atLowerCornerOf(bhr.getDirection().getUnitVec3i());
			spawnAt = spawnAt.add(normal.scale(0.45));
		} else {
			spawnAt = spawnAt.add(0.0, 0.35, 0.0);
		}

		sl.playSound(null, spawnAt.x, spawnAt.y, spawnAt.z, Monsters.XENON_MARBLE_SHATTER, SoundSource.PLAYERS, 0.9F, 1.15F);
		sl.playSound(null, spawnAt.x, spawnAt.y, spawnAt.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.75F, 1.3F);
		sl.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, getItem().getItem()), spawnAt.x, spawnAt.y, spawnAt.z, 14, 0.2, 0.2, 0.2, 0.08);
		sl.sendParticles(new DustParticleOptions(0x3FE0C8, 1.2F), spawnAt.x, spawnAt.y, spawnAt.z, 22, 0.35, 0.35, 0.35, 0.03);
		if (sealedSplash) {
			sl.sendParticles(ParticleTypes.SPLASH, spawnAt.x, spawnAt.y, spawnAt.z, 12, 0.3, 0.2, 0.3, 0.05);
		}

		// Spawn 1–3 Light Guides (biased to 2) per Wiki Object 69 ("several Light Guides released").
		int roll = sl.getRandom().nextInt(6);
		int count = roll == 0 ? 1 : (roll <= 4 ? 2 : 3);
		Entity owner = getOwner();
		for (int i = 0; i < count; i++) {
			LightGuide guide = Monsters.LIGHT_GUIDE.create(sl, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
			if (guide == null) continue;
			double angle = i * (Math.PI * 2.0 / count);
			double ox = count > 1 ? Math.cos(angle) * 0.45 : 0.0;
			double oz = count > 1 ? Math.sin(angle) * 0.45 : 0.0;
			guide.setPos(spawnAt.x + ox, spawnAt.y + 0.15, spawnAt.z + oz);
			guide.setLifetimeTicks(LightGuide.DEFAULT_MARBLE_LIFETIME_TICKS);
			if (owner != null) guide.setOwnerUuid(owner.getUUID());
			sl.addFreshEntity(guide);
		}
		discard();
	}
}
