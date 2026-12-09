package dev.noclip.backrooms.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.noclip.backrooms.core.gravity.GravityZones;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.item.FallingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A falling block in a sideways zone lands when it hits something the zone's way (vanilla only knows world-y ground)
 * and checks "would it keep falling" toward that side too.
 */
@Mixin(FallingBlockEntity.class)
public abstract class FallingBlockEntityGravity {
	@org.spongepowered.asm.mixin.Unique
	private Direction noclip$down() {
		FallingBlockEntity self = (FallingBlockEntity) (Object) this;
		return GravityZones.at(self.level(), self.position()).direction();
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/FallingBlockEntity;onGround()Z"))
	private boolean noclip$landed(FallingBlockEntity self, Operation<Boolean> original) {
		Direction d = noclip$down();
		if (d == Direction.DOWN) return original.call(self);
		return !self.level().noCollision(self, self.getBoundingBox().move(d.getStepX() * 0.01, d.getStepY() * 0.01, d.getStepZ() * 0.01));
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"))
	private BlockPos noclip$floorSide(BlockPos pos, Operation<BlockPos> original) {
		Direction d = noclip$down();
		return d == Direction.DOWN ? original.call(pos) : pos.relative(d);
	}
}
