package dev.noclip.backrooms.monsters.nightwood;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

public final class NightwoodCritterRenderer extends MobRenderer<NightwoodCritter, NightwoodCritterRenderer.State, NightwoodCritterModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/nightwood_critter.png");
	private static final RenderType EYES = RenderTypes.eyes(BackroomsMod.id("textures/entity/nightwood_critter_eyes.png"));

	public NightwoodCritterRenderer(EntityRendererProvider.Context context) {
		super(context, new NightwoodCritterModel(context.bakeLayer(NightwoodCritterModel.LAYER)), 0.3F);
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
	public void extractRenderState(NightwoodCritter mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.posture = mob.posture();
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		int posture;
	}
}
