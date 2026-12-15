package dev.noclip.backrooms.monsters.landshrimp;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

/** Renders the harmless Cambrian Land Shrimp (旱蝦). */
public final class LandShrimpRenderer extends MobRenderer<LandShrimp, LandShrimpRenderer.State, LandShrimpModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/land_shrimp.png");

	public LandShrimpRenderer(EntityRendererProvider.Context context) {
		super(context, new LandShrimpModel(context.bakeLayer(LandShrimpModel.LAYER)), 0.30F);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(LandShrimp mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.split.copyFrom(mob.splitAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		final AnimationState split = new AnimationState();
	}
}
