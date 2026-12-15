package dev.noclip.backrooms.monsters.neighborhoodwatch;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Blender 5.3 BoxRig model for Neighborhood Watch: Watcher. */
public final class WatchWatcherModel extends EntityModel<WatchWatcherRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("watch_watcher"), "main");
	public static final BoxRig RIG = BoxRig.load("watch_watcher");
	private static final float FADE_IN_MS = 80.0F, FADE_OUT_MS = 140.0F;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip hoverIdle = RIG.clip("hover_idle");
	private final BoxRig.Clip glidePatrol = RIG.clip("glide_patrol");
	private final BoxRig.Clip beamCharge = RIG.clip("beam_charge");
	private final BoxRig.Clip beamFire = RIG.clip("beam_fire");

	public WatchWatcherModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(WatchWatcherRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		hoverIdle.apply(joints, timeSec, 1.0F);
		float moveWeight = Mth.clamp(state.walkAnimationSpeed * 2.0F, 0.0F, 1.0F);
		if (moveWeight > 0.01F) {
			glidePatrol.apply(joints, timeSec * 1.15F, moveWeight);
		}
		if (state.beamState == WatchWatcher.BEAM_FIRING) {
			beamFire.apply(joints, timeSec * 1.4F, 1.0F);
		} else if (state.beamState == WatchWatcher.BEAM_CHARGING && state.charge.isStarted()) {
			float ms = state.charge.getTimeInMillis(state.ageInTicks);
			float length = beamCharge.length() * 1000.0F;
			if (ms < length) {
				float weight = Math.min(Math.min(ms / FADE_IN_MS, (length - ms) / FADE_OUT_MS), 1.0F);
				beamCharge.apply(joints, ms / 1000.0F, weight);
			}
		}
		ModelPart eye = joints.get("EyeRoot");
		if (eye != null) {
			eye.yRot += Mth.clamp(state.yRot, -45.0F, 45.0F) * Mth.DEG_TO_RAD * 0.45F;
			eye.xRot += Mth.clamp(state.xRot, -30.0F, 30.0F) * Mth.DEG_TO_RAD * 0.5F;
		}
	}
}
