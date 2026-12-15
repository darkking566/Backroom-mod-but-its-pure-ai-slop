package dev.noclip.backrooms.monsters.streamlife;

import dev.noclip.backrooms.monsters.Monsters;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Pale amphibious blind cave newt (olm-like salamander) with rosy external gills. */
public class CaveNewt extends CaveStreamCritter {
	public CaveNewt(EntityType<? extends CaveNewt> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return createMobAttributes()
				.add(Attributes.MAX_HEALTH, 8.0)
				.add(Attributes.MOVEMENT_SPEED, 0.19)
				.add(Attributes.STEP_HEIGHT, 0.75);
	}

	@Override
	protected boolean aquaticOnly() {
		return false;
	}

	@Override
	protected Item bucketItem() {
		return Monsters.CAVE_NEWT_BUCKET;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Monsters.CAVE_NEWT_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Monsters.CAVE_NEWT_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Monsters.CAVE_NEWT_DEATH;
	}
}
