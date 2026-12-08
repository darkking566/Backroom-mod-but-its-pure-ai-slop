package dev.noclip.backrooms.monsters.thingoflevel7;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.phys.AABB;

/**
 * Draws the 116-block-long Thing of Level 7 using real-time path-following skeletal skinning
 * ({@link ThingOfLevel7Mesh}) plus a bioluminescent glow pass for its pale abyssal eyes and angler lantern.
 */
public final class ThingOfLevel7Renderer extends EntityRenderer<ThingOfLevel7, ThingOfLevel7Renderer.State> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/thing_of_level7.png");
	private static final Identifier GLOW_TEXTURE = BackroomsMod.id("textures/entity/thing_of_level7_glow.png");
	private static final int FULL_BRIGHT = 0xF000F0;

	public ThingOfLevel7Renderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.0F;
	}

	/** The body trails ~214 blocks behind the head: keep drawing it while any part could be on screen. */
	@Override
	protected AABB getBoundingBoxForCulling(ThingOfLevel7 mob) {
		return mob.getBoundingBox().inflate(260);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ThingOfLevel7 mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.bodyRot = Mth.rotLerp(partialTick, mob.yBodyRotO, mob.yBodyRot);
		state.pitch = mob.getXRot(partialTick);
		state.mode = mob.mode();
		state.bite.copyFrom(mob.biteAnimation);
		mob.sampleSpineRelative(partialTick, state.spineX, state.spineY, state.spineZ);
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submit(state, poseStack, collector, camera);
		ThingOfLevel7Mesh mesh = ThingOfLevel7Mesh.get();
		mesh.invalidateFrameCache();
		final int packedLight = state.lightCoords;

		// Spine joints are already in world-aligned entity-relative coordinates, so no rigid root rotation here
		collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEXTURE), (pose, vc) -> {
			mesh.ensureEvaluated(state);
			mesh.emitBody(pose, vc, packedLight);
		});

		if (mesh.glowTris.length > 0) {
			collector.submitCustomGeometry(poseStack, RenderTypes.eyes(GLOW_TEXTURE), (pose, vc) -> {
				mesh.ensureEvaluated(state);
				mesh.emitGlow(pose, vc, FULL_BRIGHT);
			});
		}
	}

	public static final class State extends EntityRenderState {
		float bodyRot;
		float pitch;
		ThingOfLevel7.Mode mode = ThingOfLevel7.Mode.PATROL;
		final AnimationState bite = new AnimationState();
		final float[] spineX = new float[ThingOfLevel7.SPINE_COUNT];
		final float[] spineY = new float[ThingOfLevel7.SPINE_COUNT];
		final float[] spineZ = new float[ThingOfLevel7.SPINE_COUNT];
	}
}
