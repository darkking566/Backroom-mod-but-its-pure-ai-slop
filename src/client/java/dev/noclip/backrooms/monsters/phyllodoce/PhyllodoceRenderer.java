package dev.noclip.backrooms.monsters.phyllodoce;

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

/**
 * Scales the Greenhouse Phyllodoce dynamically across calm (1.0x), intimidate (1.6x),
 * and full hunt gigantification (3.8x), with subtle bioluminescent eyes when agitated.
 */
public final class PhyllodoceRenderer extends MobRenderer<Phyllodoce, PhyllodoceRenderer.State, PhyllodoceModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/phyllodoce.png");
	private static final RenderType GLOW = RenderTypes.eyes(BackroomsMod.id("textures/entity/phyllodoce_glow.png"));

	public PhyllodoceRenderer(EntityRendererProvider.Context context) {
		super(context, new PhyllodoceModel(context.bakeLayer(PhyllodoceModel.LAYER)), 0.35F);
		addLayer(new EyesLayer<>(this) {
			@Override
			public void submit(PoseStack pose, SubmitNodeCollector collector, int light, State state, float yRot, float xRot) {
				if (state.behaviorState == Phyllodoce.State.HUNT || state.behaviorState == Phyllodoce.State.INTIMIDATE) {
					super.submit(pose, collector, light, state, yRot, xRot);
				}
			}

			@Override
			public RenderType renderType() {
				return GLOW;
			}
		});
	}

	@Override
	protected void scale(State state, PoseStack pose) {
		float s = state.visualScale;
		pose.scale(s, s, s);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Phyllodoce mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.behaviorState = mob.state();
		state.visualScale = mob.visualScale();
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		Phyllodoce.State behaviorState = Phyllodoce.State.HIDE_FORAGE;
		float visualScale = Phyllodoce.SCALE_NORMAL;
	}
}
