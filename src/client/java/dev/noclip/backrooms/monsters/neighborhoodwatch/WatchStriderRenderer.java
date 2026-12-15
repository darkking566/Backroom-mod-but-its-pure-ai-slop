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

public final class WatchStriderRenderer extends MobRenderer<WatchStrider, WatchStriderRenderer.State, WatchStriderModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/watch_strider.png");
	private static final RenderType EYES = RenderTypes.eyes(BackroomsMod.id("textures/entity/watch_strider_eyes.png"));

	public WatchStriderRenderer(EntityRendererProvider.Context context) {
		super(context, new WatchStriderModel(context.bakeLayer(WatchStriderModel.LAYER)), 0.72F);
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
	public void extractRenderState(WatchStrider mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.stunned = mob.isStunned();
		state.grab.copyFrom(mob.grabAnimation);
		state.slam.copyFrom(mob.slamAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		boolean stunned;
		final AnimationState grab = new AnimationState();
		final AnimationState slam = new AnimationState();
	}
}
