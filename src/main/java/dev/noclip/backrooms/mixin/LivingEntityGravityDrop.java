package dev.noclip.backrooms.mixin;

import dev.noclip.backrooms.core.gravity.Gravity;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Dropping from a body on a wall: out of the hand (not the feet) and the way you face in the world (core.gravity.Gravity). */
@Mixin(LivingEntity.class)
public abstract class LivingEntityGravityDrop {
	@Inject(method = "createItemStackToDrop", at = @At("RETURN"))
	private void noclip$dropFromTheHand(ItemStack stack, boolean randomly, boolean thrownFromHand, CallbackInfoReturnable<ItemEntity> info) {
		ItemEntity item = info.getReturnValue();
		LivingEntity self = (LivingEntity) (Object) this;
		Direction g = Gravity.of(self);
		if (item == null || g == Direction.DOWN) return;
		Vec3 hand = self.getEyePosition().subtract(Gravity.up(g).scale(0.3));
		item.setPos(hand.x, hand.y, hand.z);
		item.setDeltaMovement(Gravity.toWorld(g, item.getDeltaMovement()));
	}
}
