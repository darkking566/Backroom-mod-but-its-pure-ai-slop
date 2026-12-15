package dev.noclip.backrooms.monsters.tarhands;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.AnimationState;

/** Blender 5.3 BoxRig model for Hands of Tar (submerged twitching, emerging cluster, pulling grab, recoil). */
public final class HandsOfTarModel extends EntityModel<HandsOfTarRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("hands_of_tar"), "main");
	public static final BoxRig RIG = BoxRig.load("hands_of_tar");
	private static final float FADE_IN_MS = 60.0F, FADE_OUT_MS = 140.0F;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip submerged = RIG.clip("submerged");
	private final BoxRig.Clip emerge = RIG.clip("emerge");
	private final BoxRig.Clip grabPull = RIG.clip("grab_pull");
	private final BoxRig.Clip recoil = RIG.clip("recoil");

	public HandsOfTarModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(HandsOfTarRenderer.State state) {
		super.setupAnim(state);
		float seconds = state.ageInTicks / 20.0F;
		BoxRig.Clip base = switch (state.tarState) {
			case HandsOfTar.STATE_GRABBING -> grabPull;
			case HandsOfTar.STATE_EMERGED -> emerge;
			default -> submerged;
		};
		base.apply(joints, seconds, 1.0F);
		applyOneShot(recoil, state.recoil, state.ageInTicks);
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
