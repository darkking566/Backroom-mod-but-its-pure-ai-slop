package dev.noclip.backrooms.monsters.bystander;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Blender 5.3 BoxRig model for The Bystander (旁觀者). */
public final class TheBystanderModel extends EntityModel<TheBystanderRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("the_bystander"), "main");
	public static final BoxRig RIG = BoxRig.load("the_bystander");

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip watchStill = RIG.clip("watch_still");
	private final BoxRig.Clip leanPeek = RIG.clip("lean_peek");

	public TheBystanderModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(TheBystanderRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		watchStill.apply(joints, timeSec, 1.0F);
		leanPeek.apply(joints, timeSec * 0.65F, 0.35F);
		ModelPart head = joints.get("Head");
		if (head != null) {
			head.yRot += Mth.clamp(state.yRot, -45.0F, 45.0F) * Mth.DEG_TO_RAD * 0.55F;
			head.xRot += Mth.clamp(state.xRot, -25.0F, 25.0F) * Mth.DEG_TO_RAD * 0.45F;
		}
	}
}
