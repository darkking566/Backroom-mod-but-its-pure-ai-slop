package dev.noclip.backrooms.monsters.bystander;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

public final class TheBystanderRenderer extends MobRenderer<TheBystander, TheBystanderRenderer.State, TheBystanderModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/the_bystander.png");

	public TheBystanderRenderer(EntityRendererProvider.Context context) {
		super(context, new TheBystanderModel(context.bakeLayer(TheBystanderModel.LAYER)), 0.35F);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
	}
}
