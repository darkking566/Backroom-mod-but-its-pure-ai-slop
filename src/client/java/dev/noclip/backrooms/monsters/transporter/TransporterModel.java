package dev.noclip.backrooms.monsters.transporter;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/** Blender 5.3 BoxRig model for Transporter (傳送者, Entity 13). */
public final class TransporterModel extends EntityModel<TransporterRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("transporter"), "main");
	public static final BoxRig RIG = BoxRig.load("transporter");
	private static final float FADE_IN_MS = 70.0F, FADE_OUT_MS = 120.0F;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip floatIdle = RIG.clip("float_idle");
	private final BoxRig.Clip glideChase = RIG.clip("glide_chase");
	private final BoxRig.Clip wallGrab = RIG.clip("wall_grab");
	private final BoxRig.Clip staggerRecoil = RIG.clip("stagger_recoil");

	public TransporterModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(TransporterRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		floatIdle.apply(joints, timeSec, 1.0F);
		float chaseWeight = state.entityState == Transporter.STATE_CHASE ? 1.0F : Mth.clamp(state.walkAnimationSpeed * 2.0F, 0.0F, 1.0F);
		if (chaseWeight > 0.01F) {
			glideChase.apply(joints, timeSec * 1.25F, chaseWeight);
		}
		if (state.entityState == Transporter.STATE_GRABBING) {
			wallGrab.apply(joints, Math.min(wallGrab.length(), timeSec % wallGrab.length()), 1.0F);
		}
		applyOneShot(wallGrab, state.grab, state.ageInTicks);
		applyOneShot(staggerRecoil, state.stagger, state.ageInTicks);

		ModelPart head = joints.get("Head");
		if (head != null) {
			head.yRot += Mth.clamp(state.yRot, -45.0F, 45.0F) * Mth.DEG_TO_RAD * 0.6F;
			head.xRot += Mth.clamp(state.xRot, -25.0F, 25.0F) * Mth.DEG_TO_RAD * 0.5F;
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
