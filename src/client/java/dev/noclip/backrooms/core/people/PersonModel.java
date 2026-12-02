package dev.noclip.backrooms.core.people;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * The people as modelled in Blender (art/people): joints for the body and two-piece arms and legs, plus accessories
 * (hats, packs, coats, tools) that each look shows or hides. Standing they breathe (idle), moving they walk, and a
 * swung arm plays the work clip (a hammering stroke); an activity plays the clip of its name.
 */
public final class PersonModel extends EntityModel<PersonRenderer.State> implements ArmedModel<PersonRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("people"), "main");
	public static final BoxRig RIG = BoxRig.load("people");
	/** Walk animation distance per cycle of the walk clip (vanilla swings its limbs at 0.6662 radians a unit). */
	private static final float STRIDE = 9.4F;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip idle = RIG.clip("idle"), walk = RIG.clip("walk"), work = RIG.clip("work");

	public PersonModel(ModelPart root, String look) {
		super(root);
		joints = RIG.bind(root);
		List<String> shown = RIG.look(look);
		for (String accessory : RIG.accessories()) joints.get(accessory).visible = shown.contains(accessory);
	}

	@Override
	public void setupAnim(PersonRenderer.State state) {
		super.setupAnim(state);
		idle.apply(joints, state.ageInTicks / 20, 1);
		walk.apply(joints, state.walkAnimationPos / STRIDE, Mth.clamp(state.walkAnimationSpeed * 6, 0, 1));
		if (state.swing > 0) work.apply(joints, state.swing * work.length(), 1);
		boolean playingCards = state.activity == Activity.CARDS;
		ModelPart cardFan = joints.get("Cards"), cardRight = joints.get("CardR");
		if (cardFan != null) cardFan.visible = playingCards;
		if (cardRight != null) {
			float phaseTime = Mth.positiveModulo(state.activitySeconds + state.activityPhase, 8.0F);
			cardRight.visible = playingCards && phaseTime >= 2.05F && phaseTime <= 5.55F;
		}
		if (state.activity != Activity.NONE) {
			float clipTime = state.activitySeconds + (state.activity.length == 0 ? state.activityPhase : 0);
			float weight = playingCards ? 1.0F : Math.min(1, state.activitySeconds * 4);
			RIG.clip(state.activity.name().toLowerCase(Locale.ROOT)).apply(joints, clipTime, weight);
		}
		float yaw = Mth.clamp(state.yRot, -70, 70) * Mth.DEG_TO_RAD, pitch = Mth.clamp(state.xRot, -45, 45) * Mth.DEG_TO_RAD;
		joints.get("Head").yRot += yaw;
		joints.get("Head").xRot += pitch;
	}

	@Override
	public void translateToHand(PersonRenderer.State state, HumanoidArm arm, PoseStack pose) {
		String side = arm == HumanoidArm.RIGHT ? "R" : "L";
		root().translateAndRotate(pose);
		for (String joint : new String[] {"Body", "Arm" + side, "Fore" + side}) joints.get(joint).translateAndRotate(pose);
		// To the middle of the fist, 5.75 px below the elbow.
		pose.translate(0, 5.75F / 16, 0);
		// Keep what is held upright however the arm is bent; raised past the chest (drinking) it tips to the face.
		float bend = joints.get("Arm" + side).xRot + joints.get("Fore" + side).xRot;
		pose.mulPose(Axis.XP.rotation(-bend));
		pose.mulPose(Axis.YP.rotation(-joints.get("Arm" + side).yRot));
		pose.mulPose(Axis.XP.rotation(-Mth.HALF_PI - Math.max(0, -bend - 2) * 3));
		// Undo the offset the vanilla item layer adds for a hand at the end of a straight arm.
		pose.translate(0, -10F / 16, 2F / 16);
	}
}
