package dev.noclip.backrooms.mixin.client;

import dev.noclip.backrooms.core.gravity.Gravity;
import dev.noclip.backrooms.core.gravity.GravityClient;
import net.minecraft.client.Camera;
import net.minecraft.core.Direction;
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

/**
 * First-person camera of a body standing on a wall or ceiling (core.gravity.Gravity): eyes out from the feet along the
 * body's own up, view turned with the body; inside alignWithEntity, so the hand-held camcorder shake still adds on top.
 */
@Mixin(Camera.class)
public abstract class CameraGravity {
	@Shadow
	private Entity entity;
	@Shadow
	private Vec3 position;
	@Shadow
	private boolean detached;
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
	protected abstract void setPosition(Vec3 position);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void noclip$turnWithGravity(float partialTicks, CallbackInfo ci) {
		if (entity == null) return;
		Direction g = Gravity.of(entity);
		if (g == Direction.DOWN && !GravityClient.turning()) return;
		// shortcut: third person keeps vanilla's upright orbit; only first person turns (B05 if wanted).
		if (detached) return;
		if (g != Direction.DOWN) {
			double eye = position.y - Mth.lerp(partialTicks, entity.yo, entity.getY());
			Vec3 feet = new Vec3(position.x, position.y - eye, position.z);
			setPosition(feet.add(Gravity.toWorld(g, new Vec3(0, eye, 0))));
		}
		rotation.premul(GravityClient.cameraFrame(g));
		FORWARDS.rotate(rotation, forwards);
		UP.rotate(rotation, up);
		LEFT.rotate(rotation, left);
		matrixPropertiesDirty |= 3;
	}
}
