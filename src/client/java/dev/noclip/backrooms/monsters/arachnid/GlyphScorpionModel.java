package dev.noclip.backrooms.monsters.arachnid;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/** Blender 5.3 BoxRig model for Glyph Cave Scorpion (pincer crush, tail sting, water recoil). */
public final class GlyphScorpionModel extends EntityModel<GlyphScorpionRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("glyph_scorpion"), "main");
	public static final BoxRig RIG = BoxRig.load("glyph_scorpion");
	private static final float FADE_IN_MS = 60.0F, FADE_OUT_MS = 120.0F;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip idle = RIG.clip("idle");
	private final BoxRig.Clip walk = RIG.clip("walk");
	private final BoxRig.Clip pincerCrush = RIG.clip("pincer_crush");
	private final BoxRig.Clip tailSting = RIG.clip("tail_sting");
	private final BoxRig.Clip waterRecoil = RIG.clip("water_recoil");

	public GlyphScorpionModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(GlyphScorpionRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		float moveWeight = Mth.clamp(state.walkAnimationSpeed * 2.4F, 0.0F, 1.0F);
		idle.apply(joints, timeSec, 1.0F);
		if (moveWeight > 0.01F) {
			walk.apply(joints, state.walkAnimationPos / 7.5F, moveWeight);
		}
		applyOneShot(pincerCrush, state.pincerCrush, state.ageInTicks);
		applyOneShot(tailSting, state.tailSting, state.ageInTicks);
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
