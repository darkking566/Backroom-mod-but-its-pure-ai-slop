package dev.noclip.backrooms.monsters.lumen;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/** Blender 5.3 BoxRig model for Lumen of Darkness (黯之流明). */
public final class LumenOfDarknessModel extends EntityModel<LumenOfDarknessRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("lumen_of_darkness"), "main");
	public static final BoxRig RIG = BoxRig.load("lumen_of_darkness");
	private static final float FADE_IN_MS = 60.0F, FADE_OUT_MS = 110.0F;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip lurkShimmer = RIG.clip("lurk_shimmer");
	private final BoxRig.Clip lureBeckon = RIG.clip("lure_beckon");
	private final BoxRig.Clip pounceRush = RIG.clip("pounce_rush");
	private final BoxRig.Clip revealedRecoil = RIG.clip("revealed_recoil");

	public LumenOfDarknessModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(LumenOfDarknessRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		if (state.entityState == LumenOfDarkness.STATE_LURE) {
			lureBeckon.apply(joints, timeSec, 1.0F);
		} else {
			lurkShimmer.apply(joints, timeSec, 1.0F);
		}
		float moveWeight = Mth.clamp(state.walkAnimationSpeed * 2.4F, 0.0F, 1.0F);
		if (moveWeight > 0.01F || state.entityState == LumenOfDarkness.STATE_POUNCE) {
			pounceRush.apply(joints, state.walkAnimationPos / 3.8F, Math.max(moveWeight, state.entityState == LumenOfDarkness.STATE_POUNCE ? 0.9F : 0.0F));
		}
		applyOneShot(pounceRush, state.pounce, state.ageInTicks);
		applyOneShot(revealedRecoil, state.reveal, state.ageInTicks);

		ModelPart head = joints.get("HeadCluster");
		if (head != null) {
			head.yRot += Mth.clamp(state.yRot, -45.0F, 45.0F) * Mth.DEG_TO_RAD * 0.65F;
			head.xRot += Mth.clamp(state.xRot, -30.0F, 30.0F) * Mth.DEG_TO_RAD * 0.55F;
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
