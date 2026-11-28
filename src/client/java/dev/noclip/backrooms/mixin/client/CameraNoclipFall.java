package dev.noclip.backrooms.mixin.client;

import dev.noclip.backrooms.level0.NoclipFallClient;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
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

/** Applies the fall-against-wall and slow stand-up camera pose (position offset, pitch, yaw, and Z-roll). */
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
}
