package dev.noclip.backrooms.monsters.jovial;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/** Blender 5.3 BoxRig model for Jovial (歡愉者, Phenomenon 35-A / Entity 67-A). */
public final class JovialModel extends EntityModel<JovialRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("jovial"), "main");
	public static final BoxRig RIG = BoxRig.load("jovial");
	private static final float FADE_IN_MS = 55.0F, FADE_OUT_MS = 105.0F;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip manicIdle = RIG.clip("manic_idle");
	private final BoxRig.Clip skipChase = RIG.clip("skip_chase");
	private final BoxRig.Clip confettiRush = RIG.clip("confetti_rush");
	private final BoxRig.Clip giggleStun = RIG.clip("giggle_stun");

	public JovialModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(JovialRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		manicIdle.apply(joints, timeSec, 1.0F);
		float moveWeight = Mth.clamp(state.walkAnimationSpeed * 2.2F, 0.0F, 1.0F);
		if (moveWeight > 0.01F || state.enraged) {
			skipChase.apply(joints, state.walkAnimationPos / 3.8F, Math.max(moveWeight, state.enraged ? 0.65F : 0.0F));
		}
		applyOneShot(confettiRush, state.rush, state.ageInTicks);
		applyOneShot(giggleStun, state.stun, state.ageInTicks);
		ModelPart head = joints.get("MaskHead");
		if (head != null) {
			head.yRot += Mth.clamp(state.yRot, -45.0F, 45.0F) * Mth.DEG_TO_RAD * 0.6F;
			head.xRot += Mth.clamp(state.xRot, -25.0F, 25.0F) * Mth.DEG_TO_RAD * 0.5F;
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
