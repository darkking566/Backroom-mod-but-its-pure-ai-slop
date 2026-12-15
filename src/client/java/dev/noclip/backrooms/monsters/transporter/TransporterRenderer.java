package dev.noclip.backrooms.monsters.transporter;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

public final class TransporterRenderer extends MobRenderer<Transporter, TransporterRenderer.State, TransporterModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/transporter.png");
	private static final RenderType EYES = RenderTypes.eyes(BackroomsMod.id("textures/entity/transporter_eyes.png"));

	public TransporterRenderer(EntityRendererProvider.Context context) {
		super(context, new TransporterModel(context.bakeLayer(TransporterModel.LAYER)), 0.55F);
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
	public void extractRenderState(Transporter mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.entityState = mob.state();
		state.grab.copyFrom(mob.grabAnimation);
		state.stagger.copyFrom(mob.staggerAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		int entityState;
		final AnimationState grab = new AnimationState();
		final AnimationState stagger = new AnimationState();
	}
}
