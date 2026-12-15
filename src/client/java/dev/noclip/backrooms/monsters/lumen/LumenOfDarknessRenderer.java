package dev.noclip.backrooms.monsters.lumen;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

public final class LumenOfDarknessRenderer extends MobRenderer<LumenOfDarkness, LumenOfDarknessRenderer.State, LumenOfDarknessModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/lumen_of_darkness.png");
	private static final RenderType EYES = RenderTypes.eyes(BackroomsMod.id("textures/entity/lumen_of_darkness_eyes.png"));

	public LumenOfDarknessRenderer(EntityRendererProvider.Context context) {
		super(context, new LumenOfDarknessModel(context.bakeLayer(LumenOfDarknessModel.LAYER)), 0.4F);
		addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return EYES;
			}
		});
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(LumenOfDarkness mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.entityState = mob.state();
		state.pounce.copyFrom(mob.pounceAnimation);
		state.reveal.copyFrom(mob.revealAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		int entityState;
		final AnimationState pounce = new AnimationState();
		final AnimationState reveal = new AnimationState();
	}
}
