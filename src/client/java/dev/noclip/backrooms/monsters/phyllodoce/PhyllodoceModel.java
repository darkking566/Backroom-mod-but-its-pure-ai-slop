package dev.noclip.backrooms.monsters.phyllodoce;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Multi-segment scaly worm model for Greenhouse Phyllodoce with leafy lateral parapodia fins.
 */
public final class PhyllodoceModel extends EntityModel<PhyllodoceRenderer.State> {
	public static final ModelLayerLocation LAYER =
			new ModelLayerLocation(BackroomsMod.id("phyllodoce"), "main");

	private static final int SEGMENTS = 7;
	private final ModelPart[] segs = new ModelPart[SEGMENTS];

	public PhyllodoceModel(ModelPart root) {
		super(root);
		for (int i = 0; i < SEGMENTS; i++) {
			segs[i] = root.getChild("seg" + i);
		}
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		for (int i = 0; i < SEGMENTS; i++) {
			int w = (i == 0 || i == SEGMENTS - 1) ? 4 : 6;
			int h = (i == 0 || i == SEGMENTS - 1) ? 3 : 4;
			PartDefinition seg = root.addOrReplaceChild("seg" + i,
					CubeListBuilder.create()
							.texOffs(0, (i * 12) % 80)
							.addBox(-w / 2.0F, 24.0F - h, -2.0F + i * 3.8F - 11.0F, w, h, 4),
					PartPose.ZERO);
			// Leafy bristle fins on sides
			seg.addOrReplaceChild("finL" + i,
					CubeListBuilder.create().texOffs(24, (i * 8) % 64)
							.addBox(-w / 2.0F - 2.0F, 24.0F - h + 1.0F, -1.5F + i * 3.8F - 11.0F, 2, 1, 3),
					PartPose.ZERO);
			seg.addOrReplaceChild("finR" + i,
					CubeListBuilder.create().texOffs(24, (i * 8) % 64)
							.addBox(w / 2.0F, 24.0F - h + 1.0F, -1.5F + i * 3.8F - 11.0F, 2, 1, 3),
					PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	@Override
	public void setupAnim(PhyllodoceRenderer.State state) {
		super.setupAnim(state);
		// Freeze completely motionless during STILL_WARNING!
		boolean frozen = state.behaviorState == Phyllodoce.State.STILL_WARNING;
		float amp = frozen ? 0.0F : (state.behaviorState == Phyllodoce.State.HUNT ? 0.24F : 0.12F);
		float freq = state.behaviorState == Phyllodoce.State.HUNT ? 0.55F : 0.22F;
		for (int i = 0; i < SEGMENTS; i++) {
			float wave = Mth.sin(state.ageInTicks * freq + i * 0.9F);
			segs[i].yRot = wave * amp;
			segs[i].x = wave * (amp * 3.0F);
		}
	}
}
