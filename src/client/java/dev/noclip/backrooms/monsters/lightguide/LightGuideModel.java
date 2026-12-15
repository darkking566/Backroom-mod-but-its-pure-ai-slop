package dev.noclip.backrooms.monsters.lightguide;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.AnimationState;

/**
 * Blender 5.3 BoxRig model for Entity 35 (Light Guide): a faceted 15 cm glowing singularity orb wrapped in two
 * counter-rotating crystal rings and four orbiting light-mote satellites.
 */
public final class LightGuideModel extends EntityModel<LightGuideRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("light_guide"), "main");
	public static final BoxRig RIG = BoxRig.load("light_guide");
	private static final float FADE_MS = 120.0F;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip hover = RIG.clip("hover");
	private final BoxRig.Clip dance = RIG.clip("dance");
	private final BoxRig.Clip warn = RIG.clip("warn");
	private final BoxRig.Clip disturbed = RIG.clip("disturbed");

	public LightGuideModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(LightGuideRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		hover.apply(joints, timeSec, 1.0F);
		if (state.mode == LightGuide.MODE_DANCE || state.mode == LightGuide.MODE_SUPPLY) {
			dance.apply(joints, timeSec, 1.0F);
		} else if (state.mode == LightGuide.MODE_WARN) {
			warn.apply(joints, timeSec, 1.0F);
		}
		once(disturbed, state.disturbed, state.ageInTicks);
	}

	private void once(BoxRig.Clip clip, AnimationState anim, float age) {
		if (!anim.isStarted()) return;
		float ms = anim.getTimeInMillis(age);
		float length = clip.length() * 1000.0F;
		if (ms < length) {
			clip.apply(joints, ms / 1000.0F, Math.min(1.0F, Math.min(ms, length - ms) / FADE_MS));
		}
	}
}
