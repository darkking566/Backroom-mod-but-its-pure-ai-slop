package dev.noclip.backrooms.monsters.streamlife;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/** Shared MobRenderer extracting nibble animation state and texture for Level 8 cave-stream critters. */
abstract class CaveStreamCritterRenderer<T extends CaveStreamCritter>
		extends MobRenderer<T, CaveStreamRendererState, CaveStreamCritterModel> {
	private final Identifier texture;

	protected CaveStreamCritterRenderer(
			EntityRendererProvider.Context context,
			CaveStreamCritterModel model,
			float shadowRadius,
			Identifier texture) {
		super(context, model, shadowRadius);
		this.texture = texture;
	}

	@Override
	public CaveStreamRendererState createRenderState() {
		return new CaveStreamRendererState();
	}

	@Override
	public void extractRenderState(T mob, CaveStreamRendererState state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.nibble.copyFrom(mob.nibbleAnimation);
	}

	@Override
	public Identifier getTextureLocation(CaveStreamRendererState state) {
		return texture;
	}
}
