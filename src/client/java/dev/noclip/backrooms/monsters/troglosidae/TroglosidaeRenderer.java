package dev.noclip.backrooms.monsters.troglosidae;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

/** Renders Troglosidae with scattered crimson eyespots softly glinting in dark spider-nest caverns. */
public final class TroglosidaeRenderer extends MobRenderer<Troglosidae, TroglosidaeRenderer.State, TroglosidaeModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/troglosidae.png");
	private static final RenderType EYES = RenderTypes.eyes(BackroomsMod.id("textures/entity/troglosidae_eyes.png"));

	public TroglosidaeRenderer(EntityRendererProvider.Context context) {
		super(context, new TroglosidaeModel(context.bakeLayer(TroglosidaeModel.LAYER)), 0.75F);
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
	public void extractRenderState(Troglosidae mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.strike.copyFrom(mob.strikeAnimation);
		state.webSpin.copyFrom(mob.webAnimation);
		state.waterRecoil.copyFrom(mob.waterRecoilAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		final AnimationState strike = new AnimationState();
		final AnimationState webSpin = new AnimationState();
		final AnimationState waterRecoil = new AnimationState();
	}
}
