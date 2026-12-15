package dev.noclip.backrooms.monsters.tarhands;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

/** Renders Hands of Tar with subtle 95°C boiling tar ember glow fissures via {@link EyesLayer}. */
public final class HandsOfTarRenderer extends MobRenderer<HandsOfTar, HandsOfTarRenderer.State, HandsOfTarModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/hands_of_tar.png");
	private static final RenderType HEAT_GLOW = RenderTypes.eyes(BackroomsMod.id("textures/entity/hands_of_tar_heat.png"));

	public HandsOfTarRenderer(EntityRendererProvider.Context context) {
		super(context, new HandsOfTarModel(context.bakeLayer(HandsOfTarModel.LAYER)), 0.0F);
		addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return HEAT_GLOW;
			}
		});
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(HandsOfTar mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.tarState = mob.tarState();
		state.recoil.copyFrom(mob.recoilAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		int tarState;
		final AnimationState recoil = new AnimationState();
	}
}
