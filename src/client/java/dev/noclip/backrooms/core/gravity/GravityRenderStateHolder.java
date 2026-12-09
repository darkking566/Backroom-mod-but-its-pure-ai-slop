package dev.noclip.backrooms.core.gravity;

import net.minecraft.core.Direction;

/** The gravity a body is drawn with this frame (mixin.client.GravityRenderState on LivingEntityRenderState). */
public interface GravityRenderStateHolder {
	Direction noclip$gravity();

	void noclip$setGravity(Direction gravity);
}
