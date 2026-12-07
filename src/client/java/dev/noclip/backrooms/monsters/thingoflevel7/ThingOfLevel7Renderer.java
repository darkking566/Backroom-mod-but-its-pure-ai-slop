package dev.noclip.backrooms.monsters.thingoflevel7;

import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.phys.AABB;

/** Draws the Thing of Level 7: no shadow (it is always far under you), no name tag. */
public final class ThingOfLevel7Renderer extends MobRenderer<ThingOfLevel7, ThingOfLevel7Renderer.State, ThingOfLevel7Model> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/thing_of_level7.png");

	public ThingOfLevel7Renderer(EntityRendererProvider.Context context) {
		super(context, new ThingOfLevel7Model(context.bakeLayer(ThingOfLevel7Model.LAYER)), 0.0F);
	}

	/** The body trails 40 blocks behind the head: keep drawing it while any of it could be on screen. */
	@Override
	protected AABB getBoundingBoxForCulling(ThingOfLevel7 mob) {
		return mob.getBoundingBox().inflate(44);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ThingOfLevel7 mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.mode = mob.mode();
		state.bite.copyFrom(mob.biteAnimation);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		ThingOfLevel7.Mode mode = ThingOfLevel7.Mode.PATROL;
		final AnimationState bite = new AnimationState();
	}
}
