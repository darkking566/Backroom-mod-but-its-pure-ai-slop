package dev.noclip.backrooms.monsters.fieldworm;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

/** Draws a field worm (FieldWormModel): small, low, a faint shadow. */
public final class FieldWormRenderer extends MobRenderer<FieldWorm, FieldWormRenderer.State, FieldWormModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/field_worm.png");

	public FieldWormRenderer(EntityRendererProvider.Context context) {
		super(context, new FieldWormModel(context.bakeLayer(FieldWormModel.LAYER)), 0.12F);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(FieldWorm worm, State state, float partialTick) {
		super.extractRenderState(worm, state, partialTick);
		state.attackTime = worm.getAttackAnim(partialTick);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		float attackTime;
	}
}
