package dev.noclip.backrooms.monsters.mangled;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

public final class TheMangledRenderer extends MobRenderer<TheMangled, TheMangledRenderer.State, TheMangledModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/the_mangled.png");
	private static final RenderType EYES = RenderTypes.eyes(BackroomsMod.id("textures/entity/the_mangled_eyes.png"));

	public TheMangledRenderer(EntityRendererProvider.Context context) {
		super(context, new TheMangledModel(context.bakeLayer(TheMangledModel.LAYER)), 1.6F);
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
	public void extractRenderState(TheMangled mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.telegraph.copyFrom(mob.telegraphAnimation);
		state.snatch.copyFrom(mob.snatchAnimation);
		state.stomp.copyFrom(mob.stompAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		final AnimationState telegraph = new AnimationState();
		final AnimationState snatch = new AnimationState();
		final AnimationState stomp = new AnimationState();
	}
}
