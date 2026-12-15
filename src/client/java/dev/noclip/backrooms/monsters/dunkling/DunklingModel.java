package dev.noclip.backrooms.monsters.dunkling;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/** Blender 5.3 BoxRig model for Woodland Dunkling Subspecies (林地灌籃崽). */
public final class DunklingModel extends EntityModel<DunklingRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("dunkling"), "main");
	public static final BoxRig RIG = BoxRig.load("dunkling");
	private static final float FADE_IN_MS = 60.0F, FADE_OUT_MS = 120.0F;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip idle = RIG.clip("idle");
	private final BoxRig.Clip walk = RIG.clip("walk");
	private final BoxRig.Clip shyTuck = RIG.clip("shy_tuck");
	private final BoxRig.Clip sit = RIG.clip("sit");
	private final BoxRig.Clip ramGrab = RIG.clip("ram_grab");

	public DunklingModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(DunklingRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		if (state.aiState == Dunkling.STATE_SITTING) {
			sit.apply(joints, timeSec, 1.0F);
		} else if (state.aiState == Dunkling.STATE_SHY) {
			shyTuck.apply(joints, timeSec, 1.0F);
		} else {
			idle.apply(joints, timeSec, 1.0F);
		}
		float moveWeight = Mth.clamp(state.walkAnimationSpeed * 2.8F, 0.0F, 1.0F);
		if (moveWeight > 0.01F && state.aiState != Dunkling.STATE_SITTING) {
			walk.apply(joints, state.walkAnimationPos / 4.5F, moveWeight);
		}
		applyOneShot(ramGrab, state.ramGrab, state.ageInTicks);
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
