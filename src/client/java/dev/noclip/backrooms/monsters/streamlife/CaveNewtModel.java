package dev.noclip.backrooms.monsters.streamlife;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.monsters.BoxRig;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;

/** Blender 5.3 BoxRig model for Cave Newt (洞穴盲蠑螈). */
public final class CaveNewtModel extends CaveStreamCritterModel {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BackroomsMod.id("cave_newt"), "main");
	public static final BoxRig RIG = BoxRig.load("cave_newt");

	public CaveNewtModel(ModelPart root) {
		super(root, RIG, "walk");
	}
}
