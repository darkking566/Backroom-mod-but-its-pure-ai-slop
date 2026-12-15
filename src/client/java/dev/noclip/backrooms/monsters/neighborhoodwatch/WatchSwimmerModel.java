package dev.noclip.backrooms.monsters.neighborhoodwatch;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Blender 5.3 BoxRig model for Neighborhood Watch: Swimmer. */
public final class WatchSwimmerModel extends EntityModel<WatchSwimmerRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("watch_swimmer"), "main");
	public static final BoxRig RIG = BoxRig.load("watch_swimmer");
	private static final float FADE_IN_MS = 60.0F, FADE_OUT_MS = 110.0F;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip swimIdle = RIG.clip("swim_idle");
	private final BoxRig.Clip crawlChase = RIG.clip("crawl_chase");
	private final BoxRig.Clip dragDrown = RIG.clip("drag_drown");

	public WatchSwimmerModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(WatchSwimmerRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		swimIdle.apply(joints, timeSec, 1.0F);
		float moveWeight = Mth.clamp(state.walkAnimationSpeed * 2.5F, 0.0F, 1.0F);
		if (moveWeight > 0.01F) {
			crawlChase.apply(joints, state.walkAnimationPos / 4.2F, moveWeight);
		}
		if (state.drag.isStarted()) {
			float ms = state.drag.getTimeInMillis(state.ageInTicks);
			float length = dragDrown.length() * 1000.0F;
			if (ms < length) {
				float weight = Math.min(Math.min(ms / FADE_IN_MS, (length - ms) / FADE_OUT_MS), 1.0F);
				dragDrown.apply(joints, ms / 1000.0F, weight);
			}
		}
	}
}
