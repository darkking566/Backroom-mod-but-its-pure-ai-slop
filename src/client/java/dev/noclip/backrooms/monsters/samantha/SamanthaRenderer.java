package dev.noclip.backrooms.monsters.samantha;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

/**
 * Renders Entity 26 ("Samantha" / 薩曼莎) one size smaller than a vanilla cat,
 * with softly glowing emerald-green eyes in darkness.
 */
public final class SamanthaRenderer extends MobRenderer<Samantha, SamanthaRenderer.State, SamanthaModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/samantha.png");
	private static final RenderType GLOW = RenderTypes.eyes(BackroomsMod.id("textures/entity/samantha_glow.png"));

	public SamanthaRenderer(EntityRendererProvider.Context context) {
		super(context, new SamanthaModel(context.bakeLayer(SamanthaModel.LAYER)), 0.26F);
		addLayer(new EyesLayer<>(this) {
			@Override
			public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, State state,
					float yRot, float xRot) {
				super.submit(poseStack, collector, light, state, yRot, xRot);
			}

			@Override
			public RenderType renderType() {
				return GLOW;
			}
		});
	}

	@Override
	protected void scale(State state, PoseStack poseStack) {
		poseStack.scale(0.86F, 0.86F, 0.86F);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Samantha mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.aiState = mob.aiState();
		state.talk.copyFrom(mob.talkAnimation);
		state.scratch.copyFrom(mob.scratchAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		int aiState;
		final AnimationState talk = new AnimationState();
		final AnimationState scratch = new AnimationState();
	}
}
