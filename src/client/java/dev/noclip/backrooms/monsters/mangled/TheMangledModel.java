package dev.noclip.backrooms.monsters.mangled;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/** Blender 5.3 BoxRig model for The Mangled (殘缺者). */
public final class TheMangledModel extends EntityModel<TheMangledRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("the_mangled"), "main");
	public static final BoxRig RIG = BoxRig.load("the_mangled");
	private static final float FADE_IN_MS = 70.0F, FADE_OUT_MS = 130.0F;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip idleSway = RIG.clip("idle_sway");
	private final BoxRig.Clip stalkStride = RIG.clip("stalk_stride");
	private final BoxRig.Clip tendrilTelegraph = RIG.clip("tendril_telegraph");
	private final BoxRig.Clip tendrilSnatch = RIG.clip("tendril_snatch");
	private final BoxRig.Clip stompSlam = RIG.clip("stomp_slam");

	public TheMangledModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(TheMangledRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		idleSway.apply(joints, timeSec, 1.0F);
		float moveWeight = Mth.clamp(state.walkAnimationSpeed * 2.2F, 0.0F, 1.0F);
		if (moveWeight > 0.01F) {
			stalkStride.apply(joints, state.walkAnimationPos / 4.2F, moveWeight);
		}
		applyOneShot(tendrilTelegraph, state.telegraph, state.ageInTicks);
		applyOneShot(tendrilSnatch, state.snatch, state.ageInTicks);
		applyOneShot(stompSlam, state.stomp, state.ageInTicks);

		ModelPart crown = joints.get("CrownHub");
		if (crown != null) {
			crown.yRot += Mth.clamp(state.yRot, -40.0F, 40.0F) * Mth.DEG_TO_RAD * 0.45F;
			crown.xRot += Mth.clamp(state.xRot, -25.0F, 25.0F) * Mth.DEG_TO_RAD * 0.35F;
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
