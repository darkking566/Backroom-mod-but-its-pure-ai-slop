package dev.noclip.backrooms.monsters.arachnid;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Blender 5.3 BoxRig model for Cave Arachnid Swarm (idle/walk cluster + radial calf-clinging loop). */
public final class CaveArachnidSwarmModel extends EntityModel<CaveArachnidSwarmRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("cave_arachnid_swarm"), "main");
	public static final BoxRig RIG = BoxRig.load("cave_arachnid_swarm");

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip idle = RIG.clip("idle");
	private final BoxRig.Clip walk = RIG.clip("walk");
	private final BoxRig.Clip cling = RIG.clip("cling");

	public CaveArachnidSwarmModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(CaveArachnidSwarmRenderer.State state) {
		super.setupAnim(state);
		float seconds = state.ageInTicks / 20.0F;
		if (state.clinging) {
			cling.apply(joints, seconds, 1.0F);
			return;
		}
		idle.apply(joints, seconds, 1.0F);
		float moveWeight = Mth.clamp(state.walkAnimationSpeed * 3.5F, 0.0F, 1.0F);
		if (moveWeight > 0.01F) {
			walk.apply(joints, seconds, moveWeight);
		}
	}
}
