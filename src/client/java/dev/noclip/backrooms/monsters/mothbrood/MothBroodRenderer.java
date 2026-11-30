package dev.noclip.backrooms.monsters.mothbrood;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

/** Renders a brood moth from monsters/NAME.json, with its eyes (and the queen's embers) glowing in the dark. */
public final class MothBroodRenderer extends MobRenderer<BroodMoth, MothBroodRenderer.State, MothBroodModel> {
	private final Identifier texture;

	public MothBroodRenderer(EntityRendererProvider.Context context, String name, BoxRig rig, float shadow) {
		super(context, new MothBroodModel(context.bakeLayer(MothBroodModel.layer(name)), rig), shadow);
		texture = BackroomsMod.id("textures/entity/" + name + ".png");
		RenderType eyes = RenderTypes.eyes(BackroomsMod.id("textures/entity/" + name + "_eyes.png"));
		addLayer(new EyesLayer<State, MothBroodModel>(this) {
			@Override
			public RenderType renderType() {
				return eyes;
			}
		});
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(BroodMoth mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.poseClip = mob.poseClip();
		state.actionClip = mob.actionClip();
		state.action.copyFrom(mob.actionAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return texture;
	}

	public static final class State extends LivingEntityRenderState {
		String poseClip, actionClip;
		final AnimationState action = new AnimationState();
	}
}
