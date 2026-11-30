package dev.noclip.backrooms.monsters.photoshop;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.noclip.backrooms.BackroomsMod;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/**
 * Renders Entity 104 ("Photoshop"):
 * switches emissive overlays between cyan-white Photoshop transform handles and crimson rage glitch,
 * and draws the shrinking translucent black-bordered Crop Box directly around trapped victims.
 */
public final class PhotoshopRenderer
		extends MobRenderer<Photoshop, PhotoshopRenderer.State, PhotoshopModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/photoshop.png");
	private static final Identifier WHITE_TEX = BackroomsMod.id("textures/item/blender_white.png");
	private static final RenderType GLOW_NORMAL =
			RenderTypes.eyes(BackroomsMod.id("textures/entity/photoshop_glow.png"));
	private static final RenderType GLOW_RAGE =
			RenderTypes.eyes(BackroomsMod.id("textures/entity/photoshop_rage_glow.png"));
	private static final int FULL_BRIGHT = 0xF000F0;

	public PhotoshopRenderer(EntityRendererProvider.Context context) {
		super(context, new PhotoshopModel(context.bakeLayer(PhotoshopModel.LAYER)), 0.72F);
		addLayer(new EyesLayer<>(this) {
			@Override
			public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, State state,
					float yRot, float xRot) {
				if (!isRageVisual(state)) {
					super.submit(poseStack, collector, light, state, yRot, xRot);
				}
			}

			@Override
			public RenderType renderType() {
				return GLOW_NORMAL;
			}
		});
		addLayer(new EyesLayer<>(this) {
			@Override
			public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, State state,
					float yRot, float xRot) {
				if (isRageVisual(state)) {
					super.submit(poseStack, collector, light, state, yRot, xRot);
				}
			}

			@Override
			public RenderType renderType() {
				return GLOW_RAGE;
			}
		});
	}

	private static boolean isRageVisual(State state) {
		return state.aiState == Photoshop.STATE_CROPPING
				|| state.aiState == Photoshop.STATE_EXTRUDING
				|| state.aiState == Photoshop.STATE_PROWLING
				|| state.aiState == Photoshop.STATE_BETRAYAL;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Photoshop mob, State state, float partialTick) {
		super.extractRenderState(mob, state, partialTick);
		state.aiState = mob.aiState();
		state.hasLegs = mob.hasLegs();
		state.cropProgress = mob.cropProgress();
		state.cropOx = mob.cropOffsetX();
		state.cropOy = mob.cropOffsetY();
		state.cropOz = mob.cropOffsetZ();
		state.cropDeploy.copyFrom(mob.cropDeployAnimation);
		state.cropBetrayal.copyFrom(mob.betrayalAnimation);
		state.armGrab.copyFrom(mob.armGrabAnimation);
		state.legsExtrude.copyFrom(mob.extrudeAnimation);
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submit(state, poseStack, collector, camera);
		if (state.cropProgress <= 0.01F) return;

		boolean betrayal = state.aiState == Photoshop.STATE_BETRAYAL;
		float halfW = Mth.lerp(state.cropProgress, 1.35F, 0.28F);
		float boxH = Mth.lerp(state.cropProgress, 2.35F, 0.70F);

		poseStack.pushPose();
		poseStack.translate(state.cropOx, state.cropOy, state.cropOz);

		int fillR = betrayal ? 215 : 175;
		int fillG = betrayal ? 24 : 215;
		int fillB = betrayal ? 34 : 230;
		int fillA = betrayal ? 95 : 58;

		// Translucent bounding faces (drawn double-sided so both trapped player and onlookers see them)
		collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(WHITE_TEX), (pose, vc) -> {
			emitDoubleFace(pose, vc, -halfW, 0.0F, -halfW, halfW, boxH, -halfW, 0, 0, -1, fillR, fillG, fillB, fillA);
			emitDoubleFace(pose, vc, halfW, 0.0F, halfW, -halfW, boxH, halfW, 0, 0, 1, fillR, fillG, fillB, fillA);
			emitDoubleFace(pose, vc, -halfW, 0.0F, halfW, -halfW, boxH, -halfW, -1, 0, 0, fillR, fillG, fillB, fillA);
			emitDoubleFace(pose, vc, halfW, 0.0F, -halfW, halfW, boxH, halfW, 1, 0, 0, fillR, fillG, fillB, fillA);
			emitBoxFaceY(pose, vc, -halfW, boxH, -halfW, halfW, boxH, halfW, 1, fillR, fillG, fillB, fillA);
			emitBoxFaceY(pose, vc, -halfW, 0.02F, -halfW, halfW, 0.02F, halfW, -1, fillR, fillG, fillB, fillA);
		});

		// Crisp opaque black Photoshop crop-box edges & corner anchor handles
		collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(WHITE_TEX), (pose, vc) -> {
			float e = 0.032F;
			// 4 vertical pillars
			for (float sx : new float[]{-halfW, halfW}) {
				for (float sz : new float[]{-halfW, halfW}) {
					emitSolidBox(pose, vc, sx - e, 0.0F, sz - e, sx + e, boxH, sz + e, 12, 12, 16);
				}
			}
			// 8 horizontal perimeter bars (top & bottom)
			for (float sy : new float[]{0.02F, boxH}) {
				emitSolidBox(pose, vc, -halfW - e, sy - e, -halfW - e, halfW + e, sy + e, -halfW + e, 12, 12, 16);
				emitSolidBox(pose, vc, -halfW - e, sy - e, halfW - e, halfW + e, sy + e, halfW + e, 12, 12, 16);
				emitSolidBox(pose, vc, -halfW - e, sy - e, -halfW - e, -halfW + e, sy + e, halfW + e, 12, 12, 16);
				emitSolidBox(pose, vc, halfW - e, sy - e, -halfW - e, halfW + e, sy + e, halfW + e, 12, 12, 16);
			}
			// 8 corner anchor squares
			float h = 0.075F;
			for (float sx : new float[]{-halfW, halfW}) {
				for (float sy : new float[]{0.02F, boxH}) {
					for (float sz : new float[]{-halfW, halfW}) {
						emitSolidBox(pose, vc, sx - h, sy - h, sz - h, sx + h, sy + h, sz + h, 10, 10, 14);
					}
				}
			}
		});

		poseStack.popPose();
	}

	private static void emitDoubleFace(PoseStack.Pose pose, VertexConsumer vc,
			float x0, float y0, float z0, float x1, float y1, float z1,
			float nx, float ny, float nz, int r, int g, int b, int a) {
		quad(pose, vc, x0, y0, z0, x1, y0, z1, x1, y1, z1, x0, y1, z0, nx, ny, nz, r, g, b, a);
		quad(pose, vc, x0, y1, z0, x1, y1, z1, x1, y0, z1, x0, y0, z0, -nx, -ny, -nz, r, g, b, a);
	}

	private static void emitBoxFaceY(PoseStack.Pose pose, VertexConsumer vc,
			float x0, float y, float z0, float x1, float y2, float z1,
			float ny, int r, int g, int b, int a) {
		quad(pose, vc, x0, y, z0, x1, y, z0, x1, y2, z1, x0, y2, z1, 0, ny, 0, r, g, b, a);
		quad(pose, vc, x0, y2, z1, x1, y2, z1, x1, y, z0, x0, y, z0, 0, -ny, 0, r, g, b, a);
	}

	private static void emitSolidBox(PoseStack.Pose pose, VertexConsumer vc,
			float x0, float y0, float z0, float x1, float y1, float z1, int r, int g, int b) {
		quad(pose, vc, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, 0, 0, -1, r, g, b, 255);
		quad(pose, vc, x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, 0, 0, 1, r, g, b, 255);
		quad(pose, vc, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, -1, 0, 0, r, g, b, 255);
		quad(pose, vc, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, 1, 0, 0, r, g, b, 255);
		quad(pose, vc, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, 0, 1, 0, r, g, b, 255);
		quad(pose, vc, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, 0, -1, 0, r, g, b, 255);
	}

	private static void quad(PoseStack.Pose pose, VertexConsumer vc,
			float x0, float y0, float z0, float x1, float y1, float z1,
			float x2, float y2, float z2, float x3, float y3, float z3,
			float nx, float ny, float nz, int r, int g, int b, int a) {
		vtx(pose, vc, x0, y0, z0, nx, ny, nz, r, g, b, a);
		vtx(pose, vc, x1, y1, z1, nx, ny, nz, r, g, b, a);
		vtx(pose, vc, x2, y2, z2, nx, ny, nz, r, g, b, a);
		vtx(pose, vc, x3, y3, z3, nx, ny, nz, r, g, b, a);
	}

	private static void vtx(PoseStack.Pose pose, VertexConsumer vc,
			float x, float y, float z, float nx, float ny, float nz, int r, int g, int b, int a) {
		vc.addVertex(pose, x, y, z)
				.setColor(r, g, b, a)
				.setUv(0.5F, 0.5F)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(FULL_BRIGHT)
				.setNormal(pose, nx, ny, nz);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	public static final class State extends LivingEntityRenderState {
		int aiState;
		boolean hasLegs;
		float cropProgress;
		float cropOx;
		float cropOy;
		float cropOz;
		final AnimationState cropDeploy = new AnimationState();
		final AnimationState cropBetrayal = new AnimationState();
		final AnimationState armGrab = new AnimationState();
		final AnimationState legsExtrude = new AnimationState();
	}
}
