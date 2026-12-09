package dev.noclip.backrooms.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Whether the jump key is held (swimming up in core.gravity.StillWaterBlock). */
@Mixin(LivingEntity.class)
public interface LivingEntityJumping {
	@Accessor("jumping")
	boolean noclip$jumping();
}
