package dev.noclip.backrooms.monsters.antcolony;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Draws a colony from monsters/ant_colony.json: huddled, scurrying, or spread up someone's legs. */
public final class AntColonyRenderer extends MobRenderer<AntColony, AntColonyRenderer.State, AntColonyRenderer.Model> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("ant_colony"), "main");
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/ant_colony.png");

	public AntColonyRenderer(EntityRendererProvider.Context context, BoxRig rig) {
		super(context, new Model(context.bakeLayer(LAYER), rig), 0.0F);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(AntColony mob, State state, float partialTick) {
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

	public static final class Model extends EntityModel<State> {
		private final BoxRig rig;
		private final Map<String, ModelPart> joints;

		Model(ModelPart root, BoxRig rig) {
			super(root);
			this.rig = rig;
			joints = rig.bind(root);
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			float seconds = state.ageInTicks / 20.0F;
			if (state.clinging) {
				rig.clip("cling").apply(joints, seconds, 1.0F);
				return;
			}
			rig.clip("idle").apply(joints, seconds, 1.0F);
			float walk = Mth.clamp(state.walkAnimationSpeed * 4.0F, 0.0F, 1.0F);
			if (walk > 0.01F) rig.clip("walk").apply(joints, seconds, walk);
		}
	}
}
