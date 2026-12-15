package dev.noclip.backrooms.monsters.neighborhoodwatch;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/** Blender 5.3 BoxRig model for Neighborhood Watch: Strider. */
public final class WatchStriderModel extends EntityModel<WatchStriderRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("watch_strider"), "main");
	public static final BoxRig RIG = BoxRig.load("watch_strider");
	private static final float FADE_IN_MS = 65.0F, FADE_OUT_MS = 120.0F;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip idle = RIG.clip("idle");
	private final BoxRig.Clip stalkRun = RIG.clip("stalk_run");
	private final BoxRig.Clip reachGrab = RIG.clip("reach_grab");
	private final BoxRig.Clip slamAttack = RIG.clip("slam_attack");
	private final BoxRig.Clip stunned = RIG.clip("stunned");

	public WatchStriderModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(WatchStriderRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		if (state.stunned) {
			stunned.apply(joints, timeSec, 1.0F);
		} else {
			idle.apply(joints, timeSec, 1.0F);
			float moveWeight = Mth.clamp(state.walkAnimationSpeed * 1.8F, 0.0F, 1.0F);
			if (moveWeight > 0.01F) {
				stalkRun.apply(joints, state.walkAnimationPos / 12.5F, moveWeight);
			}
			applyOneShot(reachGrab, state.grab, state.ageInTicks);
			applyOneShot(slamAttack, state.slam, state.ageInTicks);
		}
		ModelPart eye = joints.get("EyeCrown");
		if (eye != null) {
			eye.yRot += Mth.clamp(state.yRot, -50.0F, 50.0F) * Mth.DEG_TO_RAD * 0.55F;
			eye.xRot += Mth.clamp(state.xRot, -30.0F, 30.0F) * Mth.DEG_TO_RAD * 0.45F;
		}
	}

	private void applyOneShot(BoxRig.Clip clip, AnimationState anim, float ageInTicks) {
		if (!anim.isStarted()) return;
		float ms = anim.getTimeInMillis(ageInTicks);
		float length = clip.length() * 1000.0F;
		if (ms < length) {
			float weight = Math.min(Math.min(ms / FADE_IN_MS, (length - ms) / FADE_OUT_MS), 1.0F);
			clip.apply(joints, ms / 1000.0F, weight);
		}
	}
}
