package dev.noclip.backrooms.mixin.client;

import com.mojang.blaze3d.audio.Channel;
import dev.noclip.backrooms.core.field.TapeAudio;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Muffles sounds starting while a video tape plays. */
@Mixin(Channel.class)
public abstract class ChannelTape {
	@Shadow
	@Final
	private int source;

	@Inject(method = "play", at = @At("HEAD"))
	private void noclip_backrooms$tapeMuffle(CallbackInfo ci) {
		TapeAudio.started(source);
	}
}
