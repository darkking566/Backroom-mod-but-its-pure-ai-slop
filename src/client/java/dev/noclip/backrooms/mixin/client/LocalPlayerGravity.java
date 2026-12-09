package dev.noclip.backrooms.mixin.client;

import dev.noclip.backrooms.core.gravity.Gravity;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla's "push out of a block sideways" works in world x/z; on a wall it would shove you into the rock. */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerGravity {
	@Inject(method = "moveTowardsClosestSpace", at = @At("HEAD"), cancellable = true)
	private void noclip$noUprightPush(double x, double z, CallbackInfo ci) {
		if (Gravity.of((LocalPlayer) (Object) this) != Direction.DOWN) ci.cancel();
	}
}
