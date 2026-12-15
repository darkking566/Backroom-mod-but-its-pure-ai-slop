package dev.noclip.backrooms.monsters.jackolantern;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/** Blender 5.3 BoxRig model for Jack-O-Lantern (傑克燈籠). */
public final class JackOLanternModel extends EntityModel<JackOLanternRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("jack_o_lantern"), "main");
	public static final BoxRig RIG = BoxRig.load("jack_o_lantern");
	private static final float FADE_IN_MS = 60.0F, FADE_OUT_MS = 110.0F;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip lurkSway = RIG.clip("lurk_sway");
	private final BoxRig.Clip stalkWalk = RIG.clip("stalk_walk");
	private final BoxRig.Clip emberBurst = RIG.clip("ember_burst");
	private final BoxRig.Clip slashSwipe = RIG.clip("slash_swipe");

	public JackOLanternModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(JackOLanternRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		lurkSway.apply(joints, timeSec, 1.0F);
		float moveWeight = Mth.clamp(state.walkAnimationSpeed * 2.2F, 0.0F, 1.0F);
		if (moveWeight > 0.01F) {
			stalkWalk.apply(joints, state.walkAnimationPos / 4.2F, moveWeight);
		}
		applyOneShot(emberBurst, state.burst, state.ageInTicks);
		applyOneShot(slashSwipe, state.swipe, state.ageInTicks);
		ModelPart head = joints.get("PumpkinHead");
		if (head != null) {
			head.yRot += Mth.clamp(state.yRot, -45.0F, 45.0F) * Mth.DEG_TO_RAD * 0.55F;
			head.xRot += Mth.clamp(state.xRot, -25.0F, 25.0F) * Mth.DEG_TO_RAD * 0.45F;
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
