package dev.noclip.backrooms.monsters.streamlife;

import dev.noclip.backrooms.monsters.Monsters;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Pale eyeless cavefish dwelling inside Level 8's non-almond streams. */
public class EyelessFish extends CaveStreamCritter {
	public EyelessFish(EntityType<? extends EyelessFish> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return createMobAttributes()
				.add(Attributes.MAX_HEALTH, 6.0)
				.add(Attributes.MOVEMENT_SPEED, 0.22);
	}

	@Override
	protected boolean aquaticOnly() {
		return true;
	}

	@Override
	protected Item bucketItem() {
		return Monsters.EYELESS_FISH_BUCKET;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.EYELESS_FISH_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.EYELESS_FISH_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.EYELESS_FISH_DEATH;
	}
}
