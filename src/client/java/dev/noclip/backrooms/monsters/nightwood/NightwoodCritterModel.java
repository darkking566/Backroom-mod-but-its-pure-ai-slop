package dev.noclip.backrooms.monsters.nightwood;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Blender 5.3 BoxRig model for Nightwood Critter (夜林默獸). */
public final class NightwoodCritterModel extends EntityModel<NightwoodCritterRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("nightwood_critter"), "main");
	public static final BoxRig RIG = BoxRig.load("nightwood_critter");

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip idleFreeze = RIG.clip("idle_freeze");
	private final BoxRig.Clip hopFlee = RIG.clip("hop_flee");
	private final BoxRig.Clip noseTwitch = RIG.clip("nose_twitch");

	public NightwoodCritterModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(NightwoodCritterRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		float moveWeight = Mth.clamp(state.walkAnimationSpeed * 1.9F, 0.0F, 1.0F);
		if (moveWeight < 0.95F) {
			idleFreeze.apply(joints, timeSec, 1.0F);
			if (state.posture == NightwoodCritter.STATE_FREEZE && moveWeight < 0.15F) {
				noseTwitch.apply(joints, timeSec, 0.45F);
			}
		}
		if (moveWeight > 0.01F) {
			hopFlee.apply(joints, state.walkAnimationPos / 9.5F, moveWeight);
		}
		ModelPart head = joints.get("Head");
		if (head != null) {
			head.yRot += Mth.clamp(state.yRot, -45.0F, 45.0F) * Mth.DEG_TO_RAD * 0.6F;
			head.xRot += Mth.clamp(state.xRot, -25.0F, 25.0F) * Mth.DEG_TO_RAD * 0.5F;
		}
	}
}
