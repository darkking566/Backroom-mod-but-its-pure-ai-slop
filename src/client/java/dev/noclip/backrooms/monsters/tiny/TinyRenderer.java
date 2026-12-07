package dev.noclip.backrooms.monsters.tiny;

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
 * Draws Tiny with its two eyes and the worn spots glowing: bright where it is dark (deep in the twilight), dull near
 * the surface (trimmed:entity-720: the darker it is, the brighter the eyes; surfaced, they are dim).
 */
public final class TinyRenderer extends MobRenderer<Tiny, TinyRenderer.State, TinyModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/tiny_level7.png");
	private static final RenderType GLOW = RenderTypes.eyes(BackroomsMod.id("textures/entity/tiny_level7_glow.png"));
	private static final RenderType GLOW_DIM = RenderTypes.eyes(BackroomsMod.id("textures/entity/tiny_level7_glow_dim.png"));
	/** Darkness (0 surface, 1 pact line) past which the bright sheet is used. */
	static final float BRIGHT_FROM = 0.35F;

	public TinyRenderer(EntityRendererProvider.Context context) {
		super(context, new TinyModel(context.bakeLayer(TinyModel.LAYER)), 0.0F);
		addLayer(new Glow(true));
		addLayer(new Glow(false));
	}

	private final class Glow extends EyesLayer<State, TinyModel> {
		private final boolean bright;

		Glow(boolean bright) {
			super(TinyRenderer.this);
			this.bright = bright;
		}

		@Override
		public void submit(PoseStack pose, SubmitNodeCollector collector, int light, State state, float yRot, float xRot) {
			if ((state.darkness >= BRIGHT_FROM) == bright) super.submit(pose, collector, light, state, yRot, xRot);
		}

		@Override
		public RenderType renderType() {
			return bright ? GLOW : GLOW_DIM;
		}
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Tiny mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.mode = mob.mode();
		state.darkness = (float) mob.darkness();
		state.speed = (float) mob.getDeltaMovement().length();
		state.thrust.copyFrom(mob.thrustAnimation);
		state.tar.copyFrom(mob.tarAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		Tiny.Mode mode = Tiny.Mode.IDLE;
		float darkness, speed;
		final AnimationState thrust = new AnimationState();
		final AnimationState tar = new AnimationState();
	}
}
