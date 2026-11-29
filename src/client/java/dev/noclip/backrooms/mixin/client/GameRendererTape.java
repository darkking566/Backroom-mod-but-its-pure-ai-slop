package dev.noclip.backrooms.mixin.client;

import dev.noclip.backrooms.core.field.Tape;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hands the video recorder the picture with the world drawn and the HUD not yet. */
@Mixin(GameRenderer.class)
public abstract class GameRendererTape {
	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render()V"))
	private void noclip_backrooms$tapeFrame(CallbackInfo ci) {
		Tape.frame();
	}
}
