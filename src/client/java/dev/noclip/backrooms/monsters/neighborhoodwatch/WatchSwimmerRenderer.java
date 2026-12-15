package dev.noclip.backrooms.monsters.neighborhoodwatch;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

public final class WatchSwimmerRenderer extends MobRenderer<WatchSwimmer, WatchSwimmerRenderer.State, WatchSwimmerModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/watch_swimmer.png");
	private static final RenderType EYES = RenderTypes.eyes(BackroomsMod.id("textures/entity/watch_swimmer_eyes.png"));

	public WatchSwimmerRenderer(EntityRendererProvider.Context context) {
		super(context, new WatchSwimmerModel(context.bakeLayer(WatchSwimmerModel.LAYER)), 0.45F);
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
	public void extractRenderState(WatchSwimmer mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.drag.copyFrom(mob.dragAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		final AnimationState drag = new AnimationState();
	}
}
