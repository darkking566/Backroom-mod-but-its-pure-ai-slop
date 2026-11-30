package dev.noclip.backrooms.monsters.deathrat;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/**
 * The 3D Entity 24 ("Death Rat" / 屍鼠) built in Blender 5.3 (art/monsters/death_rat):
 * hunched rodent body, ringed 4-segment tail, twin curved brown horns with glowing red tips,
 * and 6 articulated animation clips for sniffing, scurrying, rearing Screech Events,
 * lunge bites, trap setting, and gnawing.
 */
public final class DeathRatModel extends EntityModel<DeathRatRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("death_rat"), "main");
	public static final BoxRig RIG = BoxRig.load("death_rat");
	private static final float FADE_IN_MS = 65, FADE_OUT_MS = 120;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip idle = RIG.clip("idle_sniff");
	private final BoxRig.Clip scurry = RIG.clip("scurry_run");
	private final BoxRig.Clip screech = RIG.clip("screech_event");
	private final BoxRig.Clip bite = RIG.clip("lunge_bite");
	private final BoxRig.Clip trapDig = RIG.clip("trap_dig");
	private final BoxRig.Clip eat = RIG.clip("eat_gnaw");

	public DeathRatModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(DeathRatRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		float walkWeight = Mth.clamp(state.walkAnimationSpeed * 2.8F, 0.0F, 1.0F);

		idle.apply(joints, timeSec, 1.0F);
		if (walkWeight > 0.01F) {
			scurry.apply(joints, state.walkAnimationPos * 0.34F, walkWeight);
		}
		if (state.aiState == DeathRat.STATE_EAT) {
			eat.apply(joints, timeSec, 0.92F);
		}

		applyOneShot(screech, state.screech, state.ageInTicks);
		applyOneShot(bite, state.bite, state.ageInTicks);
		applyOneShot(trapDig, state.trapSet, state.ageInTicks);

		float yaw = Mth.clamp(state.yRot, -50, 50) * Mth.DEG_TO_RAD;
		float pitch = Mth.clamp(state.xRot, -32, 32) * Mth.DEG_TO_RAD;
		ModelPart neck = joints.get("Neck"), head = joints.get("Head");
		if (neck != null) neck.yRot += yaw * 0.30F;
		if (head != null) {
			head.yRot += yaw * 0.55F;
			head.xRot += pitch * 0.50F;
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
