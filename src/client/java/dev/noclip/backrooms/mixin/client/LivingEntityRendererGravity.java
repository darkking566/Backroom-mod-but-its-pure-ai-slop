package dev.noclip.backrooms.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.noclip.backrooms.core.gravity.Gravity;
import dev.noclip.backrooms.core.gravity.GravityRenderStateHolder;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws a body standing on a wall or ceiling turned with its gravity, about its feet (core.gravity.Gravity). */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererGravity {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
			at = @At("TAIL"))
	private void noclip$keepGravity(LivingEntity entity, LivingEntityRenderState state, float partialTicks, CallbackInfo ci) {
		// Players carry it in their body; anything else only if the server attached it (a stand-in in tests).
		Direction g = entity instanceof net.minecraft.world.entity.player.Player ? Gravity.of(entity)
				: entity.getAttachedOrElse(Gravity.Synced.DIRECTION, Direction.DOWN);
		((GravityRenderStateHolder) state).noclip$setGravity(g);
	}

	@Inject(method = "submit", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = At.Shift.AFTER))
	private void noclip$turnBody(LivingEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera,
			CallbackInfo ci) {
		Direction g = ((GravityRenderStateHolder) state).noclip$gravity();
		if (g != Direction.DOWN) poseStack.mulPose(Gravity.rotation(g));
	}
}
