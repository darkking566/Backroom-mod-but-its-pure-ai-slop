package dev.noclip.backrooms.monsters.arachnid;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

/** Renders the Glyph Cave Scorpion with glowing Veiled arcane glyph markings via {@link EyesLayer}. */
public final class GlyphScorpionRenderer extends MobRenderer<GlyphScorpion, GlyphScorpionRenderer.State, GlyphScorpionModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/glyph_scorpion.png");
	private static final RenderType GLOW = RenderTypes.eyes(BackroomsMod.id("textures/entity/glyph_scorpion_glow.png"));

	public GlyphScorpionRenderer(EntityRendererProvider.Context context) {
		super(context, new GlyphScorpionModel(context.bakeLayer(GlyphScorpionModel.LAYER)), 0.85F);
		addLayer(new EyesLayer<>(this) {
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
	public void extractRenderState(GlyphScorpion mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.pincerCrush.copyFrom(mob.pincerAnimation);
		state.tailSting.copyFrom(mob.stingAnimation);
		state.waterRecoil.copyFrom(mob.waterRecoilAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		final AnimationState pincerCrush = new AnimationState();
		final AnimationState tailSting = new AnimationState();
		final AnimationState waterRecoil = new AnimationState();
	}
}
