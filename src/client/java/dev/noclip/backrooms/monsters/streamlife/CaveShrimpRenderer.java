package dev.noclip.backrooms.monsters.streamlife;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Renderer for Blind Cave Shrimp (盲眼洞蝦). */
public final class CaveShrimpRenderer extends CaveStreamCritterRenderer<CaveShrimp> {
	public CaveShrimpRenderer(EntityRendererProvider.Context context) {
		super(context, new CaveShrimpModel(context.bakeLayer(CaveShrimpModel.LAYER)), 0.16F,
				BackroomsMod.id("textures/entity/cave_shrimp.png"));
	}
}
