package dev.noclip.backrooms.monsters.samantha;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/**
 * The 3D Entity 26 ("Samantha" / 薩曼莎) built in Blender 5.3 (art/monsters/samantha):
 * petite black-and-white tuxedo cat with luminous green slit eyes, serrated teeth,
 * and 6 articulated clips for grooming, staring, tail-thump warnings, bristling, speaking, and scratching.
 */
public final class SamanthaModel extends EntityModel<SamanthaRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("samantha"), "main");
	public static final BoxRig RIG = BoxRig.load("samantha");
	private static final float FADE_IN_MS = 65, FADE_OUT_MS = 120;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip lieGroom = RIG.clip("lie_groom");
	private final BoxRig.Clip sitStare = RIG.clip("sit_stare");
	private final BoxRig.Clip tailThump = RIG.clip("tail_thump");
	private final BoxRig.Clip bristleHiss = RIG.clip("bristle_hiss");
	private final BoxRig.Clip talkRead = RIG.clip("talk_read");
	private final BoxRig.Clip scratchLunge = RIG.clip("scratch_lunge");

	public SamanthaModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(SamanthaRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;

		BoxRig.Clip base = switch (state.aiState) {
			case Samantha.STATE_STARE -> sitStare;
			case Samantha.STATE_TAIL_WARN -> tailThump;
			case Samantha.STATE_BRISTLE -> bristleHiss;
			default -> lieGroom;
		};
		base.apply(joints, timeSec, 1.0F);

		applyOneShot(talkRead, state.talk, state.ageInTicks);
		applyOneShot(scratchLunge, state.scratch, state.ageInTicks);

		if (state.aiState != Samantha.STATE_GROOM) {
			float yaw = Mth.clamp(state.yRot, -55, 55) * Mth.DEG_TO_RAD;
			float pitch = Mth.clamp(state.xRot, -35, 35) * Mth.DEG_TO_RAD;
			ModelPart neck = joints.get("Neck"), head = joints.get("Head");
			if (neck != null) neck.yRot += yaw * 0.30F;
			if (head != null) {
				head.yRot += yaw * 0.55F;
				head.xRot += pitch * 0.55F;
			}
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
