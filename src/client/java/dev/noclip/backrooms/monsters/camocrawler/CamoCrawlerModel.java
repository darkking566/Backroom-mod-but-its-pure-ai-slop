package dev.noclip.backrooms.monsters.camocrawler;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/** Blender 5.3 BoxRig model for Camo Crawler (迷彩爬行者). */
public final class CamoCrawlerModel extends EntityModel<CamoCrawlerRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("camo_crawler"), "main");
	public static final BoxRig RIG = BoxRig.load("camo_crawler");
	private static final float FADE_IN_MS = 60.0F, FADE_OUT_MS = 120.0F;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip idle = RIG.clip("idle");
	private final BoxRig.Clip walk = RIG.clip("walk");
	private final BoxRig.Clip camoHide = RIG.clip("camo_hide");
	private final BoxRig.Clip investigate = RIG.clip("investigate");
	private final BoxRig.Clip slash = RIG.clip("slash");

	public CamoCrawlerModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(CamoCrawlerRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		if (state.camouflaged) {
			camoHide.apply(joints, timeSec, 1.0F);
		} else {
			idle.apply(joints, timeSec, 1.0F);
		}
		float moveWeight = Mth.clamp(state.walkAnimationSpeed * 2.5F, 0.0F, 1.0F);
		if (moveWeight > 0.01F) {
			walk.apply(joints, state.walkAnimationPos / 5.5F, moveWeight);
		}
		applyOneShot(investigate, state.investigate, state.ageInTicks);
		applyOneShot(slash, state.slash, state.ageInTicks);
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
