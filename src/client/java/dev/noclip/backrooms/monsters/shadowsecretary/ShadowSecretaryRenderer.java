package dev.noclip.backrooms.monsters.shadowsecretary;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.item.ItemDisplayContext;

/**
 * Renders the 3-block-tall Shadow Secretary with real-time skeletal skinning and softly glowing
 * white almond eyes in dark Backrooms corridors.
 */
public final class ShadowSecretaryRenderer extends EntityRenderer<ShadowSecretary, ShadowSecretaryRenderer.State> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/shadow_secretary.png");
	private static final Identifier GLOW_TEXTURE = BackroomsMod.id("textures/entity/shadow_secretary_glow.png");
	private static final int FULL_BRIGHT = 0xF000F0;
	private final ItemModelResolver itemModelResolver;
	private final float[] giftAt = new float[3];

	public ShadowSecretaryRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.42F;
		this.itemModelResolver = context.getItemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ShadowSecretary mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.bodyRot = Mth.rotLerp(partialTick, mob.yBodyRotO, mob.yBodyRot);
		float headRot = Mth.rotLerp(partialTick, mob.yHeadRotO, mob.yHeadRot);
		state.headYaw = Mth.wrapDegrees(headRot - state.bodyRot);
		state.headPitch = mob.getXRot(partialTick);
		state.walkPos = mob.walkAnimation.position(partialTick);
		state.walkSpeed = mob.walkAnimation.speed(partialTick);
		state.ducking = mob.isDucking();
		state.holding = mob.isHoldingPlayer();
		state.lean.copyFrom(mob.leanAnimation);
		state.wave.copyFrom(mob.waveAnimation);
		state.crouch.copyFrom(mob.crouchAnimation);
		state.duckEnter.copyFrom(mob.duckEnterAnimation);
		state.pickupLift.copyFrom(mob.pickupLiftAnimation);
		state.pat.copyFrom(mob.patAnimation);
		state.cheek.copyFrom(mob.cheekAnimation);
		state.hug.copyFrom(mob.hugAnimation);
		state.hugRelease.copyFrom(mob.hugReleaseAnimation);
		state.gift.copyFrom(mob.giftAnimation);
		state.giftRelease.copyFrom(mob.giftReleaseAnimation);
		itemModelResolver.updateForNonLiving(state.giftItem, mob.giftItem(), ItemDisplayContext.GROUND, mob);
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submit(state, poseStack, collector, camera);
		ShadowSecretaryMesh mesh = ShadowSecretaryMesh.get();
		mesh.invalidateFrameCache();
		final int packedLight = state.lightCoords;

		poseStack.pushPose();
		poseStack.mulPose(Axis.YP.rotationDegrees(-state.bodyRot));

		collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEXTURE), (pose, vc) -> {
			mesh.ensureEvaluated(state);
			mesh.emitBody(pose, vc, packedLight);
		});

		collector.submitCustomGeometry(poseStack, RenderTypes.eyes(GLOW_TEXTURE), (pose, vc) -> {
			mesh.ensureEvaluated(state);
			mesh.emitEyes(pose, vc, FULL_BRIGHT);
		});

		if (!state.giftItem.isEmpty() && state.gift.isStarted()) {
			mesh.ensureEvaluated(state);
			mesh.giftAnchor(giftAt);
			poseStack.pushPose();
			poseStack.translate(giftAt[0], giftAt[1], giftAt[2]);
			poseStack.scale(0.75F, 0.75F, 0.75F);
			state.giftItem.submit(poseStack, collector, packedLight, OverlayTexture.NO_OVERLAY, state.outlineColor);
			poseStack.popPose();
		}

		poseStack.popPose();
	}

	public static final class State extends EntityRenderState {
		float bodyRot;
		float headYaw;
		float headPitch;
		float walkPos;
		float walkSpeed;
		boolean ducking;
		boolean holding;
		final AnimationState lean = new AnimationState();
		final AnimationState wave = new AnimationState();
		final AnimationState crouch = new AnimationState();
		final AnimationState duckEnter = new AnimationState();
		final AnimationState pickupLift = new AnimationState();
		final AnimationState pat = new AnimationState();
		final AnimationState cheek = new AnimationState();
		final AnimationState hug = new AnimationState();
		final AnimationState hugRelease = new AnimationState();
		final AnimationState gift = new AnimationState();
		final AnimationState giftRelease = new AnimationState();
		final ItemStackRenderState giftItem = new ItemStackRenderState();
	}
}
