package dev.noclip.backrooms.monsters.mothbrood;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** One model class for the three brood rigs: idle, walk, a held pose and a timed action, all picked by clip name. */
public final class MothBroodModel extends EntityModel<MothBroodRenderer.State> {
	private static final float FADE_MS = 100;

	private final BoxRig rig;
	private final Map<String, ModelPart> joints;

	public MothBroodModel(ModelPart root, BoxRig rig) {
		super(root);
		this.rig = rig;
		joints = rig.bind(root);
	}

	public static ModelLayerLocation layer(String name) {
		return new ModelLayerLocation(BackroomsMod.id(name), "main");
	}

	@Override
	public void setupAnim(MothBroodRenderer.State state) {
		super.setupAnim(state);
		float seconds = state.ageInTicks / 20.0F;
		float walk = Mth.clamp(state.walkAnimationSpeed * 2.4F, 0.0F, 1.0F);
		rig.clip("idle").apply(joints, seconds, 1.0F);
		if (walk > 0.01F) rig.clip("walk").apply(joints, state.walkAnimationPos * 0.4F, walk);
		if (state.poseClip != null) {
			rig.clip(state.poseClip).apply(joints, seconds, 1.0F);
		} else {
			ModelPart head = joints.get("Head");
			head.yRot += Mth.clamp(state.yRot, -50, 50) * Mth.DEG_TO_RAD * 0.7F;
			head.xRot += Mth.clamp(state.xRot, -30, 30) * Mth.DEG_TO_RAD * 0.5F;
		}
		if (state.actionClip != null && state.action.isStarted()) {
			BoxRig.Clip clip = rig.clip(state.actionClip);
			float ms = state.action.getTimeInMillis(state.ageInTicks);
			float length = clip.length() * 1000.0F;
			if (ms < length) clip.apply(joints, ms / 1000.0F, Math.min(Math.min(ms / FADE_MS, (length - ms) / FADE_MS), 1.0F));
		}
	}
}
