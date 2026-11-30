package dev.noclip.backrooms.monsters.cannibalcuisine;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/**
 * 3D Entity 36 ("人製品售貨機" / "Cannibal Cuisine") BoxRig model:
 * weathered vending machine cabinet with recessed glass showcase, rear Eric Family plaque,
 * severed white skeletal dispenser hand, and twin 54-inch metallic-coated skeletal weapon arms
 * and walking legs that unfold from concealed top/bottom hatches.
 */
public final class CannibalCuisineModel extends EntityModel<CannibalCuisineRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("cannibal_cuisine"), "main");
	public static final BoxRig RIG = BoxRig.load("cannibal_cuisine");
	private static final float FADE_IN_MS = 70, FADE_OUT_MS = 120;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip dormant = RIG.clip("dormant_hum");
	private final BoxRig.Clip dispense = RIG.clip("dispense_hand");
	private final BoxRig.Clip whisper = RIG.clip("whisper_shudder");
	private final BoxRig.Clip awaken = RIG.clip("awaken_unfold");
	private final BoxRig.Clip chase = RIG.clip("chase_stride");
	private final BoxRig.Clip slash = RIG.clip("arm_slash");
	private final BoxRig.Clip stun = RIG.clip("electric_stun");

	public CannibalCuisineModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(CannibalCuisineRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		int ai = state.aiState;

		if (ai == CannibalCuisine.STATE_STUNNED) {
			stun.apply(joints, timeSec, 1.0F);
		} else if (ai == CannibalCuisine.STATE_STALK_CHASE || ai == CannibalCuisine.STATE_HYPER_RAGE) {
			float speedScale = ai == CannibalCuisine.STATE_HYPER_RAGE ? 0.42F : 0.34F;
			float walkWeight = Mth.clamp(state.walkAnimationSpeed * 2.4F, 0.25F, 1.0F);
			chase.apply(joints, state.walkAnimationPos * speedScale + timeSec * 0.2F, walkWeight);
		} else if (ai == CannibalCuisine.STATE_WHISPER) {
			whisper.apply(joints, timeSec, 1.0F);
		} else {
			dormant.apply(joints, timeSec, 1.0F);
		}

		applyOneShot(dispense, state.dispense, state.ageInTicks);
		applyOneShot(awaken, state.awaken, state.ageInTicks);
		applyOneShot(slash, state.slash, state.ageInTicks);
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
