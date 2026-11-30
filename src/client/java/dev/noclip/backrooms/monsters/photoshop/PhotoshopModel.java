package dev.noclip.backrooms.monsters.photoshop;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/**
 * 3D Entity 104 ("Photoshop") BoxRig model:
 * 6-sided striated muscle cube with Photoshop bounding handles, flat 3-photo face
 * (two human eyes + open bulldog mouth), CRT screen portal + bloody white arm,
 * and 4 dark-red rendered item-amalgam legs.
 */
public final class PhotoshopModel extends EntityModel<PhotoshopRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("photoshop"), "main");
	public static final BoxRig RIG = BoxRig.load("photoshop");
	private static final float FADE_IN_MS = 70, FADE_OUT_MS = 120;

	private final Map<String, ModelPart> joints;
	private final ModelPart legRoot;
	private final ModelPart screenPortal;

	private final BoxRig.Clip statueIdle = RIG.clip("statue_idle");
	private final BoxRig.Clip poseFlattered = RIG.clip("pose_flattered");
	private final BoxRig.Clip cropDeploy = RIG.clip("crop_deploy");
	private final BoxRig.Clip cropBetrayal = RIG.clip("crop_betrayal");
	private final BoxRig.Clip armGrab = RIG.clip("arm_grab");
	private final BoxRig.Clip legsExtrude = RIG.clip("legs_extrude");
	private final BoxRig.Clip prowlWalk = RIG.clip("prowl_walk");

	public PhotoshopModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
		legRoot = joints.get("LegRoot");
		screenPortal = joints.get("ScreenPortal");
	}

	@Override
	public void setupAnim(PhotoshopRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		int ai = state.aiState;

		if (legRoot != null) {
			legRoot.visible = state.hasLegs || ai == Photoshop.STATE_EXTRUDING;
		}
		if (screenPortal != null) {
			screenPortal.visible = state.armGrab.isStarted() || ai == Photoshop.STATE_FEEDING;
		}

		if (ai == Photoshop.STATE_FLATTERED) {
			poseFlattered.apply(joints, timeSec, 1.0F);
		} else if (state.hasLegs && (ai == Photoshop.STATE_PROWLING || ai == Photoshop.STATE_CROPPING)) {
			float walkWeight = Mth.clamp(state.walkAnimationSpeed * 2.5F, 0.25F, 1.0F);
			prowlWalk.apply(joints, state.walkAnimationPos * 0.36F + timeSec * 0.18F, walkWeight);
		} else {
			statueIdle.apply(joints, timeSec, 1.0F);
		}

		applyOneShot(cropDeploy, state.cropDeploy, state.ageInTicks);
		applyOneShot(cropBetrayal, state.cropBetrayal, state.ageInTicks);
		applyOneShot(armGrab, state.armGrab, state.ageInTicks);
		applyOneShot(legsExtrude, state.legsExtrude, state.ageInTicks);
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
