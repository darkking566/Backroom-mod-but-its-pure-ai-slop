package dev.noclip.backrooms.monsters.landshrimp;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/** Blender 5.3 BoxRig model for Land Shrimp (旱蝦). */
public final class LandShrimpModel extends EntityModel<LandShrimpRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("land_shrimp"), "main");
	public static final BoxRig RIG = BoxRig.load("land_shrimp");
	private static final float FADE_IN_MS = 60.0F, FADE_OUT_MS = 120.0F;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip idle = RIG.clip("idle");
	private final BoxRig.Clip walk = RIG.clip("walk");
	private final BoxRig.Clip split = RIG.clip("split");

	public LandShrimpModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(LandShrimpRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		idle.apply(joints, timeSec, 1.0F);
		float moveWeight = Mth.clamp(state.walkAnimationSpeed * 3.0F, 0.0F, 1.0F);
		if (moveWeight > 0.01F) {
			walk.apply(joints, state.walkAnimationPos / 3.8F, moveWeight);
		}
		applyOneShot(split, state.split, state.ageInTicks);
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
