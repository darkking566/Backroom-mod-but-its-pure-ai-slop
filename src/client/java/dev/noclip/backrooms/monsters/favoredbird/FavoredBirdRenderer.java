package dev.noclip.backrooms.monsters.favoredbird;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

/** Renders Favored Bird with glowing lime-green Curabitur Gel float sac and luring tongue via {@link EyesLayer}. */
public final class FavoredBirdRenderer extends MobRenderer<FavoredBird, FavoredBirdRenderer.State, FavoredBirdModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/favored_bird.png");
	private static final RenderType GLOW = RenderTypes.eyes(BackroomsMod.id("textures/entity/favored_bird_glow.png"));

	public FavoredBirdRenderer(EntityRendererProvider.Context context) {
		super(context, new FavoredBirdModel(context.bakeLayer(FavoredBirdModel.LAYER)), 0.45F);
		addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return GLOW;
			}
		});
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(FavoredBird mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.aiState = mob.aiState();
		state.female = mob.isFemale();
		state.strike.copyFrom(mob.strikeAnimation);
	}

	@Override
	protected void scale(State state, PoseStack poseStack) {
		if (!state.female) {
			poseStack.scale(0.82F, 0.82F, 0.82F);
		}
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		int aiState;
		boolean female;
		final AnimationState strike = new AnimationState();
	}
}
