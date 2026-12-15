package dev.noclip.backrooms.monsters.arachnid;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

/** Renders the Cave Arachnid Swarm as a ground-hugging cluster or crawling up the target's lower legs. */
public final class CaveArachnidSwarmRenderer extends MobRenderer<CaveArachnidSwarm, CaveArachnidSwarmRenderer.State, CaveArachnidSwarmModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/cave_arachnid_swarm.png");

	public CaveArachnidSwarmRenderer(EntityRendererProvider.Context context) {
		super(context, new CaveArachnidSwarmModel(context.bakeLayer(CaveArachnidSwarmModel.LAYER)), 0.35F);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(CaveArachnidSwarm mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.clinging = mob.isClinging();
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		boolean clinging;
	}
}
