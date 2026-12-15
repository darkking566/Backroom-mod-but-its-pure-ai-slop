package dev.noclip.backrooms.monsters.frankenspider;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

public final class FrankenSpiderRenderer extends MobRenderer<FrankenSpider, FrankenSpiderRenderer.State, FrankenSpiderModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/franken_spider.png");
	private static final RenderType EYES = RenderTypes.eyes(BackroomsMod.id("textures/entity/franken_spider_eyes.png"));

	public FrankenSpiderRenderer(EntityRendererProvider.Context context) {
		super(context, new FrankenSpiderModel(context.bakeLayer(FrankenSpiderModel.LAYER)), 0.75F);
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
	public void extractRenderState(FrankenSpider mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.cauterized = mob.isCauterized();
		state.lunge.copyFrom(mob.lungeAnimation);
		state.cauterizeRecoil.copyFrom(mob.cauterizedAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		boolean cauterized;
		final AnimationState lunge = new AnimationState();
		final AnimationState cauterizeRecoil = new AnimationState();
	}
}
