package dev.noclip.backrooms.monsters.cannibalcuisine;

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
 * Renders Entity 36 ("人製品售貨機" / "Cannibal Cuisine"):
 * switches emissive glow from a pale showcase fluorescent + 0.00 readout while dormant
 * to an overloaded crimson rage glow when awakened or enraged.
 */
public final class CannibalCuisineRenderer
		extends MobRenderer<CannibalCuisine, CannibalCuisineRenderer.State, CannibalCuisineModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/cannibal_cuisine.png");
	private static final RenderType GLOW_DORMANT =
			RenderTypes.eyes(BackroomsMod.id("textures/entity/cannibal_cuisine_glow.png"));
	private static final RenderType GLOW_RAGE =
			RenderTypes.eyes(BackroomsMod.id("textures/entity/cannibal_cuisine_rage_glow.png"));

	public CannibalCuisineRenderer(EntityRendererProvider.Context context) {
		super(context, new CannibalCuisineModel(context.bakeLayer(CannibalCuisineModel.LAYER)), 0.65F);
		addLayer(new EyesLayer<>(this) {
			@Override
			public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, State state,
					float yRot, float xRot) {
				if (state.aiState == CannibalCuisine.STATE_STUNNED && ((int) state.ageInTicks % 4) < 2) {
					return;
				}
				if (state.aiState <= CannibalCuisine.STATE_WHISPER) {
					super.submit(poseStack, collector, light, state, yRot, xRot);
				}
			}

			@Override
			public RenderType renderType() {
				return GLOW_DORMANT;
			}
		});
		addLayer(new EyesLayer<>(this) {
			@Override
			public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, State state,
					float yRot, float xRot) {
				if (state.aiState == CannibalCuisine.STATE_AWAKENING
						|| state.aiState == CannibalCuisine.STATE_STALK_CHASE
						|| state.aiState == CannibalCuisine.STATE_HYPER_RAGE) {
					super.submit(poseStack, collector, light, state, yRot, xRot);
				}
			}

			@Override
			public RenderType renderType() {
				return GLOW_RAGE;
			}
		});
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(CannibalCuisine mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.aiState = mob.aiState();
		state.dispense.copyFrom(mob.dispenseAnimation);
		state.awaken.copyFrom(mob.awakenAnimation);
		state.slash.copyFrom(mob.slashAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		int aiState;
		final AnimationState dispense = new AnimationState();
		final AnimationState awaken = new AnimationState();
		final AnimationState slash = new AnimationState();
	}
}
