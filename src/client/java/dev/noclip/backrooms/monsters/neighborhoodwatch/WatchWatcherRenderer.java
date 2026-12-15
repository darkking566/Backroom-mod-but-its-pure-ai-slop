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

public final class WatchWatcherRenderer extends MobRenderer<WatchWatcher, WatchWatcherRenderer.State, WatchWatcherModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/watch_watcher.png");
	private static final RenderType EYES = RenderTypes.eyes(BackroomsMod.id("textures/entity/watch_watcher_eyes.png"));

	public WatchWatcherRenderer(EntityRendererProvider.Context context) {
		super(context, new WatchWatcherModel(context.bakeLayer(WatchWatcherModel.LAYER)), 0.85F);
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
	public void extractRenderState(WatchWatcher mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.beamState = mob.beamState();
		state.charge.copyFrom(mob.chargeAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		int beamState;
		final AnimationState charge = new AnimationState();
	}
}
