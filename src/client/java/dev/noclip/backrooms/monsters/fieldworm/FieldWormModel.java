package dev.noclip.backrooms.monsters.fieldworm;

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
 * A field worm (四.3): a finger-thick pale body of seven rings, a darker blunt head with a ring of tiny teeth. Each
 * ring hangs off the one before, so the crawl is a sine wave down the chain, and the head lifts and casts about.
 */
public final class FieldWormModel extends EntityModel<FieldWormRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("field_worm"), "main");
	static final int RINGS = 7;
	private final ModelPart[] rings = new ModelPart[RINGS];

	public FieldWormModel(ModelPart root) {
		super(root);
		ModelPart p = root;
		for (int i = 0; i < RINGS; i++) {
			p = p.getChild("ring" + i);
			rings[i] = p;
		}
	}

	public static LayerDefinition layer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition part = mesh.getRoot();
		// the head ring sits forward (-z); each next ring is 1.6 px further back, thinning to the tail
		for (int i = 0; i < RINGS; i++) {
			float w = i == 0 ? 2.4F : 2.6F - i * 0.22F;
			float h = i == 0 ? 2.2F : 2.3F - i * 0.18F;
			CubeListBuilder cube = CubeListBuilder.create().texOffs(0, i * 4).addBox(-w / 2, -h, -0.9F, w, h, 1.8F);
			if (i == 0) cube.texOffs(16, 0).addBox(-0.8F, -1.7F, -1.5F, 1.6F, 1.2F, 0.6F); // the mouth
			part = part.addOrReplaceChild("ring" + i, cube, i == 0 ? PartPose.offset(0, 24, -4.8F) : PartPose.offset(0, 0, 1.6F));
		}
		return LayerDefinition.create(mesh, 32, 32);
	}

	@Override
	public void setupAnim(FieldWormRenderer.State state) {
		super.setupAnim(state);
		float t = state.ageInTicks;
		float crawl = Mth.clamp(state.walkAnimationSpeed * 3.0F, 0.15F, 1.0F);
		float phase = state.walkAnimationPos * 1.6F + t * 0.12F;
		for (int i = 0; i < RINGS; i++) {
			ModelPart r = rings[i];
			r.yRot += Mth.sin(phase - i * 0.9F) * 0.32F * crawl;
			r.xRot += Mth.sin(phase * 0.5F - i * 0.7F) * 0.05F;
		}
		// the head lifts off the ground and casts about, and when it bites it rears
		ModelPart head = rings[0];
		head.xRot += -0.25F - (state.attackTime > 0 ? Mth.sin(state.attackTime * Mth.PI) * 0.7F : 0) + Mth.sin(t * 0.21F) * 0.08F;
		head.yRot += Mth.sin(t * 0.17F) * 0.25F + state.yRot * Mth.DEG_TO_RAD * 0.4F;
	}
}
