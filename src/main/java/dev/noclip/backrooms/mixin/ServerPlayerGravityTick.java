package dev.noclip.backrooms.mixin;

import dev.noclip.backrooms.core.gravity.Gravity;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Each player follows the gravity zone it is in (core.gravity.Gravity#tick); per player, not a server-wide tick. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerGravityTick {
	@Inject(method = "tick", at = @At("TAIL"))
	private void noclip$followGravity(CallbackInfo ci) {
		Gravity.tick((ServerPlayer) (Object) this);
	}
}
