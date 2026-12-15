package dev.noclip.backrooms.monsters.warningkite;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

public final class WarningKiteRenderer extends MobRenderer<WarningKite, WarningKiteRenderer.State, WarningKiteModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/warning_kite.png");

	public WarningKiteRenderer(EntityRendererProvider.Context context) {
		super(context, new WarningKiteModel(context.bakeLayer(WarningKiteModel.LAYER)), 0.25F);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(WarningKite mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.urgent = mob.isUrgent();
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		boolean urgent;
	}
}
