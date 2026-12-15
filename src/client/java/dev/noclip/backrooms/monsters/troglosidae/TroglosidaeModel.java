package dev.noclip.backrooms.monsters.troglosidae;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/**
 * Blender 5.3 BoxRig model for Troglosidae (菌蛛): broad stone-camouflaged crablike cephalothorax with scattered
 * minuscule eyespots, glossy black-chitin segmented abdomen and forelegs, 4 pairs of ultra-long web-spinning legs,
 * and short whip-like piercing mandibles.
 */
public final class TroglosidaeModel extends EntityModel<TroglosidaeRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("troglosidae"), "main");
	public static final BoxRig RIG = BoxRig.load("troglosidae");
	private static final float FADE_IN_MS = 60.0F, FADE_OUT_MS = 120.0F;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip idle = RIG.clip("idle");
	private final BoxRig.Clip walk = RIG.clip("walk");
	private final BoxRig.Clip strike = RIG.clip("whip_strike");
	private final BoxRig.Clip webSpin = RIG.clip("web_spin");
	private final BoxRig.Clip waterRecoil = RIG.clip("water_recoil");

	public TroglosidaeModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(TroglosidaeRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		float moveWeight = Mth.clamp(state.walkAnimationSpeed * 2.4F, 0.0F, 1.0F);
		idle.apply(joints, timeSec, 1.0F);
		if (moveWeight > 0.01F) {
			walk.apply(joints, state.walkAnimationPos / 7.5F, moveWeight);
		}
		applyOneShot(strike, state.strike, state.ageInTicks);
		applyOneShot(webSpin, state.webSpin, state.ageInTicks);
		applyOneShot(waterRecoil, state.waterRecoil, state.ageInTicks);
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
