package dev.noclip.backrooms.monsters.streamlife;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;

/** Blender 5.3 BoxRig model for Blind Cave Shrimp (盲眼洞蝦). */
public final class CaveShrimpModel extends CaveStreamCritterModel {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("cave_shrimp"), "main");
	public static final BoxRig RIG = BoxRig.load("cave_shrimp");

	public CaveShrimpModel(ModelPart root) {
		super(root, RIG, "swim");
	}
}
