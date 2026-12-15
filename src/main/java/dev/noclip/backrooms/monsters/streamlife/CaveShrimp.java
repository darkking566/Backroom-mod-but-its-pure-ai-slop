package dev.noclip.backrooms.monsters.streamlife;

import dev.noclip.backrooms.monsters.Monsters;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Translucent milky-white subterranean cave shrimp foraging on sunken stream debris. */
public class CaveShrimp extends CaveStreamCritter {
	public CaveShrimp(EntityType<? extends CaveShrimp> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return createMobAttributes()
				.add(Attributes.MAX_HEALTH, 5.0)
				.add(Attributes.MOVEMENT_SPEED, 0.20);
	}

	@Override
	protected boolean aquaticOnly() {
		return true;
	}

	@Override
	protected Item bucketItem() {
		return Monsters.CAVE_SHRIMP_BUCKET;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.CAVE_SHRIMP_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.CAVE_SHRIMP_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.CAVE_SHRIMP_DEATH;
	}
}
