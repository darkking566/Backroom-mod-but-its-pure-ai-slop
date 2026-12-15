package dev.noclip.backrooms.monsters.streamlife;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.AnimationState;

/** Shared client render state for the three Level 8 cave-stream critters. */
final class CaveStreamRendererState extends LivingEntityRenderState {
	final AnimationState nibble = new AnimationState();
}
