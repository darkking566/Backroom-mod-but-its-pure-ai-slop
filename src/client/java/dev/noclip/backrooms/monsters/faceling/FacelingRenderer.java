package dev.noclip.backrooms.monsters.faceling;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

public final class FacelingRenderer extends MobRenderer<Faceling, FacelingRenderer.State, FacelingModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/faceling.png");
	private static final Identifier TEXTURE_HOSTILE = BackroomsMod.id("textures/entity/faceling_hostile.png");

	public FacelingRenderer(EntityRendererProvider.Context context) {
		super(context, new FacelingModel(context.bakeLayer(FacelingModel.LAYER)), 0.42F);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Faceling mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.aiState = mob.aiState();
		state.variant = mob.variant();
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return state.variant == Faceling.VARIANT_HOSTILE_ARMED ? TEXTURE_HOSTILE : TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		int aiState;
		int variant;
	}
}
