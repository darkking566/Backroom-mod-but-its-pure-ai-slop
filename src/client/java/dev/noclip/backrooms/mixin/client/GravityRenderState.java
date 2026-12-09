package dev.noclip.backrooms.mixin.client;

import dev.noclip.backrooms.core.gravity.GravityRenderStateHolder;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** The gravity a body was drawn with this frame (LivingEntityRendererGravity). */
@Mixin(LivingEntityRenderState.class)
public abstract class GravityRenderState implements GravityRenderStateHolder {
	@Unique
	private Direction noclip$gravity = Direction.DOWN;

	@Override
	public Direction noclip$gravity() {
		return noclip$gravity;
	}

	@Override
	public void noclip$setGravity(Direction gravity) {
		noclip$gravity = gravity;
	}
}
