package dev.noclip.backrooms.monsters.streamlife;

import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/** Shared BoxRig idle + move + nibble one-shot animation mixer for stream critters. */
abstract class CaveStreamCritterModel extends EntityModel<CaveStreamRendererState> {
	private static final float FADE_IN_MS = 60.0F;
	private static final float FADE_OUT_MS = 120.0F;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip idle;
	private final BoxRig.Clip move;
	private final BoxRig.Clip nibble;

	protected CaveStreamCritterModel(ModelPart root, BoxRig rig, String moveClip) {
		super(root);
		this.joints = rig.bind(root);
		this.idle = rig.clip("idle");
		this.move = rig.clip(moveClip);
		this.nibble = rig.clip("nibble");
	}

	@Override
	public void setupAnim(CaveStreamRendererState state) {
		super.setupAnim(state);
		idle.apply(joints, state.ageInTicks / 20.0F, 1.0F);
		float moveWeight = Mth.clamp(state.walkAnimationSpeed * 3.0F, 0.0F, 1.0F);
		if (moveWeight > 0.01F) {
			move.apply(joints, state.ageInTicks / 14.0F, moveWeight);
		}
		applyOneShot(nibble, state.nibble, state.ageInTicks);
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
