package dev.noclip.backrooms.monsters.streamlife;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Renderer for Eyeless Cave Fish (無眼洞魚). */
public final class EyelessFishRenderer extends CaveStreamCritterRenderer<EyelessFish> {
	public EyelessFishRenderer(EntityRendererProvider.Context context) {
		super(context, new EyelessFishModel(context.bakeLayer(EyelessFishModel.LAYER)), 0.18F,
				BackroomsMod.id("textures/entity/eyeless_fish.png"));
	}
}
