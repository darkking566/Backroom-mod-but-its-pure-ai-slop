package dev.noclip.backrooms.monsters.streamlife;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;

/** Blender 5.3 BoxRig model for Eyeless Cave Fish (無眼洞魚). */
public final class EyelessFishModel extends CaveStreamCritterModel {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("eyeless_fish"), "main");
	public static final BoxRig RIG = BoxRig.load("eyeless_fish");

	public EyelessFishModel(ModelPart root) {
		super(root, RIG, "swim");
	}
}
