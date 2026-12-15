package dev.noclip.backrooms.monsters.predatorydoor;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.AnimationState;

/** Blender 5.3 BoxRig model for Predatory Door (捕食性門). */
public final class PredatoryDoorModel extends EntityModel<PredatoryDoorRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("predatory_door"), "main");
	public static final BoxRig RIG = BoxRig.load("predatory_door");
	private static final float FADE_IN_MS = 50.0F, FADE_OUT_MS = 100.0F;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip dormantStill = RIG.clip("dormant_still");
	private final BoxRig.Clip ajarCreak = RIG.clip("ajar_creak");
	private final BoxRig.Clip mawAmbush = RIG.clip("maw_ambush");
	private final BoxRig.Clip slamBite = RIG.clip("slam_bite");

	public PredatoryDoorModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(PredatoryDoorRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		if (state.entityState == PredatoryDoor.STATE_DORMANT) {
			dormantStill.apply(joints, timeSec, 1.0F);
		} else {
			ajarCreak.apply(joints, timeSec, 1.0F);
		}
		applyOneShot(mawAmbush, state.ambush, state.ageInTicks);
		applyOneShot(slamBite, state.bite, state.ageInTicks);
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
