package dev.noclip.backrooms.mixin.client;

import dev.noclip.backrooms.level0.NoclipFallClient;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Suppresses WASD, jump, sprint, and sneak until the player finishes standing up after falling into the Backrooms. */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputNoclipFall extends ClientInput {
	@Inject(method = "tick", at = @At("TAIL"))
	private void noclip_backrooms$lockMovementDuringFall(CallbackInfo ci) {
		if (!NoclipFallClient.isLocked() && !dev.noclip.backrooms.frontrooms.BriefingClient.isLocked()) return;
		this.keyPresses = Input.EMPTY;
		this.moveVector = Vec2.ZERO;
	}
}
