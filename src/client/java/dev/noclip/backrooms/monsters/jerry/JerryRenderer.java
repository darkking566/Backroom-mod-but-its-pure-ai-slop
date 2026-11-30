package dev.noclip.backrooms.monsters.jerry;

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

/** Renders Entity 7 ("Jerry"), a Hyacinth Macaw with an eerie glint in its eyes when indoctrinating or provoked. */
public final class JerryRenderer extends MobRenderer<Jerry, JerryRenderer.State, JerryModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/jerry.png");
	private static final RenderType EYES = RenderTypes.eyes(BackroomsMod.id("textures/entity/jerry_eyes.png"));

	public JerryRenderer(EntityRendererProvider.Context context) {
		super(context, new JerryModel(context.bakeLayer(JerryModel.LAYER)), 0.38F);
		addLayer(new EyesLayer<>(this) {
			@Override
			public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, State state,
					float yRot, float xRot) {
				if (state.aiState == Jerry.STATE_TAMED) return;
				super.submit(poseStack, collector, light, state, yRot, xRot);
			}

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
	public void extractRenderState(Jerry mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.aiState = mob.aiState();
		state.airborne = mob.isAirborne();
		state.indoctrinate.copyFrom(mob.indoctrinateAnimation);
		state.pounce.copyFrom(mob.pounceAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		int aiState;
		boolean airborne;
		final AnimationState indoctrinate = new AnimationState();
		final AnimationState pounce = new AnimationState();
	}
}
