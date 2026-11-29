package dev.noclip.backrooms.mixin.client;

import dev.noclip.backrooms.core.field.Tape;
import dev.noclip.backrooms.level0.NoclipFallClient;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies the fall-against-wall and slow stand-up camera pose (position offset, pitch, yaw, and Z-roll), and the video recorder's hand-held shake. */
@Mixin(Camera.class)
public abstract class CameraNoclipFall {
	@Shadow
	@Final
	private Minecraft minecraft;
	@Shadow
	private Entity entity;
	@Shadow
	private Vec3 position;
	@Shadow
	private float xRot;
	@Shadow
	private float yRot;
	@Shadow
	@Final
	private Quaternionf rotation;
	@Shadow
	@Final
	private Vector3f forwards;
	@Shadow
	@Final
	private Vector3f up;
	@Shadow
	@Final
	private Vector3f left;
	@Shadow
	private int matrixPropertiesDirty;
	@Shadow
	@Final
	private static Vector3fc FORWARDS;
	@Shadow
	@Final
	private static Vector3fc UP;
	@Shadow
	@Final
	private static Vector3fc LEFT;

	@Shadow
	protected abstract void setPosition(double x, double y, double z);

	@Shadow
	public abstract float getCameraEntityPartialTicks(DeltaTracker deltaTracker);

	@Inject(
			method = "update",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/Camera;alignWithEntity(F)V",
					shift = At.Shift.AFTER
			)
	)
	private void noclip_backrooms$applyFallCamera(DeltaTracker deltaTracker, CallbackInfo ci) {
		if (!NoclipFallClient.isLocked() || this.entity == null || this.entity != this.minecraft.player) return;

		float partial = this.getCameraEntityPartialTicks(deltaTracker);
		NoclipFallClient.CameraPose pose = NoclipFallClient.sample(partial);

		this.setPosition(
				this.position.x + pose.offsetX(),
				this.position.y + pose.offsetY(),
				this.position.z + pose.offsetZ()
		);

		this.yRot = pose.yawDeg();
		this.xRot = pose.pitchDeg();
		float yawRad = (float) Math.PI - pose.yawDeg() * ((float) Math.PI / 180.0F);
		float pitchRad = -pose.pitchDeg() * ((float) Math.PI / 180.0F);
		float rollRad = pose.rollDeg() * ((float) Math.PI / 180.0F);
		this.rotation.rotationYXZ(yawRad, pitchRad, rollRad);
		FORWARDS.rotate(this.rotation, this.forwards);
		UP.rotate(this.rotation, this.up);
		LEFT.rotate(this.rotation, this.left);
		this.matrixPropertiesDirty |= 3;
	}

	/** While recording video the camera is hand-held: it drifts, and jolts with steps and hurts. Aim is not moved. */
	@Inject(
			method = "update",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/Camera;alignWithEntity(F)V",
					shift = At.Shift.AFTER
			)
	)
	private void noclip_backrooms$handheld(DeltaTracker deltaTracker, CallbackInfo ci) {
		if (!Tape.recording() || !(this.entity instanceof LocalPlayer player) || player != this.minecraft.player) return;
		// The Distortion Effects slider turns it down, for those it makes sick.
		float strength = this.minecraft.options.screenEffectScale().get().floatValue() * (float) Math.PI / 180;
		float walk = Math.min(1, player.walkAnimation.speed(this.getCameraEntityPartialTicks(deltaTracker)));
		float t = System.nanoTime() % 1_000_000_000_000L / 1e9F;
		float drift = strength * (1 + 2 * walk + 0.3F * player.hurtTime);
		this.rotation.rotateY(drift * 0.35F * (Mth.sin(t * 1.7F) + 0.5F * Mth.sin(t * 4.3F)));
		this.rotation.rotateX(drift * 0.30F * (Mth.sin(t * 2.3F) + 0.4F * Mth.sin(t * 5.9F)) + strength * 0.8F * walk * Mth.sin(t * 11));
		this.rotation.rotateZ(drift * 0.45F * Mth.sin(t * 1.1F));
		FORWARDS.rotate(this.rotation, this.forwards);
		UP.rotate(this.rotation, this.up);
		LEFT.rotate(this.rotation, this.left);
		this.matrixPropertiesDirty |= 3;
	}
}
