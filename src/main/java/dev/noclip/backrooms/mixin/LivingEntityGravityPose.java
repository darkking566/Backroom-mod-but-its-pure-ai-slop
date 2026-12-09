package dev.noclip.backrooms.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.noclip.backrooms.core.gravity.Gravity;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Crouching and standing up check the turned box, not an upright one (core.gravity.Gravity). */
@Mixin(LivingEntity.class)
public abstract class LivingEntityGravityPose {
	@WrapOperation(method = "wouldNotSuffocateAtTargetPose", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/EntityDimensions;makeBoundingBox(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/AABB;"))
	private AABB noclip$turnedPoseBox(EntityDimensions dimensions, Vec3 position, Operation<AABB> original) {
		Direction g = Gravity.of((LivingEntity) (Object) this);
		if (g == Direction.DOWN) return original.call(dimensions, position);
		return Gravity.box(g, position, dimensions.width(), dimensions.height());
	}
}
