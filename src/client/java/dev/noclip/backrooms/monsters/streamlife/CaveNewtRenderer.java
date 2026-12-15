package dev.noclip.backrooms.monsters.streamlife;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Renderer for Cave Newt (洞穴盲蠑螈). */
public final class CaveNewtRenderer extends CaveStreamCritterRenderer<CaveNewt> {
	public CaveNewtRenderer(EntityRendererProvider.Context context) {
		super(context, new CaveNewtModel(context.bakeLayer(CaveNewtModel.LAYER)), 0.20F,
				BackroomsMod.id("textures/entity/cave_newt.png"));
	}
}
