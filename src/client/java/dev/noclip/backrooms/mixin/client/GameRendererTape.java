package dev.noclip.backrooms.mixin.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import dev.noclip.backrooms.core.field.Tape;
import dev.noclip.backrooms.core.field.TapeViewfinder;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The camcorder's two moments: with the world just drawn, its depth blurs the view; before the HUD, the frame goes on
 * the tape.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererTape {
	@Shadow
	@Final
	private CrossFrameResourcePool resourcePool;

	@Shadow
	public abstract RenderTarget mainRenderTarget();

	/** Here the world's depth is about to be thrown away for the hand. */
	@Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearDepthTexture(Lcom/mojang/blaze3d/textures/GpuTexture;D)V"))
	private void noclip_backrooms$camcorderFocus(CallbackInfo ci) {
		dev.noclip.backrooms.core.look.Look.screenPass(mainRenderTarget(), resourcePool);
		TapeViewfinder.focus(mainRenderTarget(), resourcePool);
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render()V"))
	private void noclip_backrooms$tapeFrame(CallbackInfo ci) {
		Tape.frame();
	}
}
