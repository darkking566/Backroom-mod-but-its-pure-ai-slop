package dev.noclip.backrooms.monsters.camocrawler;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

/** Renders Camo Crawler with texture switching when camouflaged against cave rock/moss. */
public final class CamoCrawlerRenderer extends MobRenderer<CamoCrawler, CamoCrawlerRenderer.State, CamoCrawlerModel> {
	private static final Identifier TEXTURE_NORMAL = BackroomsMod.id("textures/entity/camo_crawler.png");
	private static final Identifier TEXTURE_CAMO = BackroomsMod.id("textures/entity/camo_crawler_camo.png");

	public CamoCrawlerRenderer(EntityRendererProvider.Context context) {
		super(context, new CamoCrawlerModel(context.bakeLayer(CamoCrawlerModel.LAYER)), 0.55F);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(CamoCrawler mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.camouflaged = mob.isCamouflaged();
		state.investigate.copyFrom(mob.investigateAnimation);
		state.slash.copyFrom(mob.slashAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return state.camouflaged ? TEXTURE_CAMO : TEXTURE_NORMAL;
	}

	public static final class State extends LivingEntityRenderState {
		boolean camouflaged;
		final AnimationState investigate = new AnimationState();
		final AnimationState slash = new AnimationState();
	}
}
