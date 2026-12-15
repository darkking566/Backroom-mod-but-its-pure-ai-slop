package dev.noclip.backrooms.monsters.frankenspider;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/** Blender 5.3 BoxRig model for Franken-Spider (弗蘭肯蜘蛛, Entity 39). */
public final class FrankenSpiderModel extends EntityModel<FrankenSpiderRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("franken_spider"), "main");
	public static final BoxRig RIG = BoxRig.load("franken_spider");
	private static final float FADE_IN_MS = 50.0F, FADE_OUT_MS = 100.0F;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip idlePulse = RIG.clip("idle_pulse");
	private final BoxRig.Clip scuttleRun = RIG.clip("scuttle_run");
	private final BoxRig.Clip venomLunge = RIG.clip("venom_lunge");
	private final BoxRig.Clip glandCauterized = RIG.clip("gland_cauterized");

	public FrankenSpiderModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(FrankenSpiderRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		if (state.cauterized) {
			glandCauterized.apply(joints, timeSec, 1.0F);
		} else {
			idlePulse.apply(joints, timeSec, 1.0F);
		}
		float moveWeight = Mth.clamp(state.walkAnimationSpeed * 2.2F, 0.0F, 1.0F);
		if (moveWeight > 0.01F) {
			scuttleRun.apply(joints, state.walkAnimationPos / 3.6F, moveWeight);
		}
		applyOneShot(venomLunge, state.lunge, state.ageInTicks);
		applyOneShot(glandCauterized, state.cauterizeRecoil, state.ageInTicks);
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
