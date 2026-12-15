package dev.noclip.backrooms.monsters.favoredbird;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/** Blender 5.3 BoxRig model for Favored Bird (受眷鳥). */
public final class FavoredBirdModel extends EntityModel<FavoredBirdRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("favored_bird"), "main");
	public static final BoxRig RIG = BoxRig.load("favored_bird");
	private static final float FADE_IN_MS = 60.0F, FADE_OUT_MS = 120.0F;

	private final Map<String, ModelPart> joints;
	private final BoxRig.Clip hover = RIG.clip("hover");
	private final BoxRig.Clip move = RIG.clip("move");
	private final BoxRig.Clip lure = RIG.clip("lure");
	private final BoxRig.Clip talonStrike = RIG.clip("talon_strike");

	public FavoredBirdModel(ModelPart root) {
		super(root);
		joints = RIG.bind(root);
	}

	@Override
	public void setupAnim(FavoredBirdRenderer.State state) {
		super.setupAnim(state);
		float timeSec = state.ageInTicks / 20.0F;
		if (state.aiState == FavoredBird.STATE_LURE) {
			lure.apply(joints, timeSec, 1.0F);
		} else {
			hover.apply(joints, timeSec, 1.0F);
		}
		float moveWeight = Mth.clamp(state.walkAnimationSpeed * 2.5F, 0.0F, 1.0F);
		if (moveWeight > 0.01F && state.aiState != FavoredBird.STATE_LURE) {
			move.apply(joints, state.ageInTicks / 16.0F, moveWeight);
		}
		applyOneShot(talonStrike, state.strike, state.ageInTicks);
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
