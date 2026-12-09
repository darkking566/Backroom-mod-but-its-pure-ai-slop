package dev.noclip.backrooms.mixin;

import dev.noclip.backrooms.core.PlayerTicks;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Runs core.PlayerTicks at the end of each player's tick (gravity zones, Level 8 cave shuffling). */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerTick {
	@Inject(method = "tick", at = @At("TAIL"))
	private void noclip$playerTicks(CallbackInfo ci) {
		PlayerTicks.run((ServerPlayer) (Object) this);
	}
}
