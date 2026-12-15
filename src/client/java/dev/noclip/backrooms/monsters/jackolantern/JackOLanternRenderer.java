package dev.noclip.backrooms.monsters.jackolantern;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

public final class JackOLanternRenderer extends MobRenderer<JackOLantern, JackOLanternRenderer.State, JackOLanternModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/jack_o_lantern.png");
	private static final RenderType EYES = RenderTypes.eyes(BackroomsMod.id("textures/entity/jack_o_lantern_eyes.png"));

	public JackOLanternRenderer(EntityRendererProvider.Context context) {
		super(context, new JackOLanternModel(context.bakeLayer(JackOLanternModel.LAYER)), 0.45F);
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
	public void extractRenderState(JackOLantern mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.burst.copyFrom(mob.burstAnimation);
		state.swipe.copyFrom(mob.swipeAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		final AnimationState burst = new AnimationState();
		final AnimationState swipe = new AnimationState();
	}
}
