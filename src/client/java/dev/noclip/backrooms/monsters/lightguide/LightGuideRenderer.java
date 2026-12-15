package dev.noclip.backrooms.monsters.lightguide;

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
 * Renders the Light Guide with mode-switched full-bright EyesLayers so its color changes (blue-green calm,
 * gold-cyan guidance, amber-red warning, pale disturbed) pierce cavern darkness and shaders.
 */
public final class LightGuideRenderer extends MobRenderer<LightGuide, LightGuideRenderer.State, LightGuideModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/light_guide.png");
	private static final RenderType GLOW_CYAN = RenderTypes.eyes(BackroomsMod.id("textures/entity/light_guide_glow_cyan.png"));
	private static final RenderType GLOW_GOLD = RenderTypes.eyes(BackroomsMod.id("textures/entity/light_guide_glow_gold.png"));
	private static final RenderType GLOW_WARN = RenderTypes.eyes(BackroomsMod.id("textures/entity/light_guide_glow_warn.png"));
	private static final RenderType GLOW_DISTURBED = RenderTypes.eyes(BackroomsMod.id("textures/entity/light_guide_glow_disturbed.png"));

	public LightGuideRenderer(EntityRendererProvider.Context context) {
		super(context, new LightGuideModel(context.bakeLayer(LightGuideModel.LAYER)), 0.0F);
		addLayer(new ModeGlow(GLOW_CYAN, m -> m == LightGuide.MODE_HOVER || m == LightGuide.MODE_DANCE));
		addLayer(new ModeGlow(GLOW_GOLD, m -> m == LightGuide.MODE_SUPPLY));
		addLayer(new ModeGlow(GLOW_WARN, m -> m == LightGuide.MODE_WARN));
		addLayer(new ModeGlow(GLOW_DISTURBED, m -> m == LightGuide.MODE_DISTURBED));
	}

	private final class ModeGlow extends EyesLayer<State, LightGuideModel> {
		private final RenderType type;
		private final java.util.function.IntPredicate active;

		ModeGlow(RenderType type, java.util.function.IntPredicate active) {
			super(LightGuideRenderer.this);
			this.type = type;
			this.active = active;
		}

		@Override
		public void submit(PoseStack pose, SubmitNodeCollector collector, int light, State state, float yRot, float xRot) {
			if (!state.phased && active.test(state.mode)) {
				super.submit(pose, collector, light, state, yRot, xRot);
			}
		}

		@Override
		public RenderType renderType() {
			return type;
		}
	}

	@Override
	protected void scale(State state, PoseStack poseStack) {
		if (state.phased) {
			poseStack.scale(0.01F, 0.01F, 0.01F);
		}
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(LightGuide mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.mode = mob.mode();
		state.phased = mob.isPhased();
		state.disturbed.copyFrom(mob.disturbedAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		int mode = LightGuide.MODE_HOVER;
		boolean phased;
		final AnimationState disturbed = new AnimationState();
	}
}
