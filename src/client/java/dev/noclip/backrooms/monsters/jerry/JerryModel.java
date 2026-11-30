package dev.noclip.backrooms.monsters.jerry;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/**
 * The 3D Entity 7 ("Jerry" / Hyacinth Macaw) built in Blender 5.3 (art/monsters/jerry):
 * cobalt-indigo plumage, hooked black beak, golden-yellow eye-rings, long tapered tail,
 * and articulated 3-segment wings for curious head tilts, hypnotic wing-spreads, and swoop-pounces.
 */
public final class JerryModel extends EntityModel<JerryRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("jerry"), "main");
	public static final BoxRig RIG = BoxRig.load("jerry");
	private static final float FADE_IN_MS = 70, FADE_OUT_MS = 130;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip idle = RIG.clip("idle_perch");
	private final BoxRig.Clip walk = RIG.clip("hop_walk");
	private final BoxRig.Clip curious = RIG.clip("curious_tilt");
	private final BoxRig.Clip indoctrinate = RIG.clip("indoctrinate_stare");
	private final BoxRig.Clip pounce = RIG.clip("pounce_screech");
	private final BoxRig.Clip glide = RIG.clip("glide_flap");

	public JerryModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(JerryRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		float walkWeight = Mth.clamp(state.walkAnimationSpeed * 2.4F, 0.0F, 1.0F);

		idle.apply(joints, timeSec, 1.0F);
		if (walkWeight > 0.01F) {
			walk.apply(joints, state.walkAnimationPos * 0.45F, walkWeight);
		}
		if (state.aiState == Jerry.STATE_CURIOUS || state.aiState == Jerry.STATE_TAMED) {
			float curiousWeight = state.aiState == Jerry.STATE_CURIOUS ? 0.88F : 0.45F;
			curious.apply(joints, timeSec, curiousWeight * (1.0F - walkWeight * 0.55F));
		}
		if (state.airborne) {
			glide.apply(joints, timeSec * 1.15F, 0.95F);
		}

		applyOneShot(indoctrinate, state.indoctrinate, state.ageInTicks);
		applyOneShot(pounce, state.pounce, state.ageInTicks);

		float yaw = Mth.clamp(state.yRot, -55, 55) * Mth.DEG_TO_RAD;
		float pitch = Mth.clamp(state.xRot, -35, 35) * Mth.DEG_TO_RAD;
		ModelPart neck = joints.get("Neck"), head = joints.get("Head");
		if (neck != null) neck.yRot += yaw * 0.30F;
		if (head != null) {
			head.yRot += yaw * 0.55F;
			head.xRot += pitch * 0.50F;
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
