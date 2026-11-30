package dev.noclip.backrooms.monsters.deathrat;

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
 * Renders Entity 24 ("Death Rat" / 屍鼠), switching between Common black-furred,
 * Level 2 Hairless heat-adapted, and rare Trapper textures, with an emissive
 * glow layer for its red-tipped horns and crimson eye glint.
 */
public final class DeathRatRenderer extends MobRenderer<DeathRat, DeathRatRenderer.State, DeathRatModel> {
	private static final Identifier TEX_COMMON = BackroomsMod.id("textures/entity/death_rat.png");
	private static final Identifier TEX_HAIRLESS = BackroomsMod.id("textures/entity/death_rat_hairless.png");
	private static final Identifier TEX_TRAPPER = BackroomsMod.id("textures/entity/death_rat_trapper.png");
	private static final RenderType GLOW = RenderTypes.eyes(BackroomsMod.id("textures/entity/death_rat_glow.png"));

	public DeathRatRenderer(EntityRendererProvider.Context context) {
		super(context, new DeathRatModel(context.bakeLayer(DeathRatModel.LAYER)), 0.34F);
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
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(DeathRat mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.variant = mob.variant();
		state.aiState = mob.aiState();
		state.screech.copyFrom(mob.screechAnimation);
		state.bite.copyFrom(mob.biteAnimation);
		state.trapSet.copyFrom(mob.trapSetAnimation);
	}

	@Override
	protected void scale(State state, PoseStack poseStack) {
		if (state.variant == DeathRat.VARIANT_TRAPPER) {
			poseStack.scale(1.12F, 1.12F, 1.12F);
		}
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return switch (state.variant) {
			case DeathRat.VARIANT_HAIRLESS -> TEX_HAIRLESS;
			case DeathRat.VARIANT_TRAPPER -> TEX_TRAPPER;
			default -> TEX_COMMON;
		};
	}

	public static final class State extends LivingEntityRenderState {
		int variant;
		int aiState;
		final AnimationState screech = new AnimationState();
		final AnimationState bite = new AnimationState();
		final AnimationState trapSet = new AnimationState();
	}
}
