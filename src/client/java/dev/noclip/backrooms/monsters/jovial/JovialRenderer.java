package dev.noclip.backrooms.monsters.jovial;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

public final class JovialRenderer extends MobRenderer<Jovial, JovialRenderer.State, JovialModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/jovial.png");
	private static final RenderType EYES = RenderTypes.eyes(BackroomsMod.id("textures/entity/jovial_eyes.png"));

	public JovialRenderer(EntityRendererProvider.Context context) {
		super(context, new JovialModel(context.bakeLayer(JovialModel.LAYER)), 0.45F);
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
	public void extractRenderState(Jovial mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.enraged = mob.isEnraged();
		state.rush.copyFrom(mob.rushAnimation);
		state.stun.copyFrom(mob.stunAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		boolean enraged;
		final AnimationState rush = new AnimationState();
		final AnimationState stun = new AnimationState();
	}
}
