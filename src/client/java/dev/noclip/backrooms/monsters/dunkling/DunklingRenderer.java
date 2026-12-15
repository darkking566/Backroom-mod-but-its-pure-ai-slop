package dev.noclip.backrooms.monsters.dunkling;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

/** Renders Woodland Dunkling (scales younger clonal offspring slightly smaller). */
public final class DunklingRenderer extends MobRenderer<Dunkling, DunklingRenderer.State, DunklingModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/dunkling.png");

	public DunklingRenderer(EntityRendererProvider.Context context) {
		super(context, new DunklingModel(context.bakeLayer(DunklingModel.LAYER)), 0.55F);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Dunkling mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.aiState = mob.aiState();
		state.babyClone = mob.isBabyClone();
		state.ramGrab.copyFrom(mob.ramGrabAnimation);
	}

	@Override
	protected void scale(State state, PoseStack poseStack) {
		if (state.babyClone) {
			poseStack.scale(0.72F, 0.72F, 0.72F);
		}
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		int aiState;
		boolean babyClone;
		final AnimationState ramGrab = new AnimationState();
	}
}
