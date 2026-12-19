package dev.noclip.backrooms.level13_fd;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.noclip.backrooms.BackroomsMod;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * Renders Plan C megalophobia mirage vistas for Level 13_fd without relying on depth-buffer
 * post-processing (works cleanly in both vanilla and Complementary Unbound shader pipelines):
 * <ul>
 *   <li>Vista 0: Colossal Flower Sea — towering 120-block botanical walls beyond the glass.</li>
 *   <li>Vista 1: Colossal Mother Greenhouse Dome — cavernous 200-block vault enclosing the corridor.</li>
 *   <li>Vista 2: Parted-Fog Abyss — vast dark ocean and lifeless desert stretching far below.</li>
 * </ul>
 */
public final class Level13FdMirageRenderer
		extends EntityRenderer<Level13FdMirageEntity, Level13FdMirageRenderer.State> {
	private static final Identifier TEX_BLOOMS = BackroomsMod.id("textures/entity/level13_fd/mirage_blooms.png");
	private static final Identifier TEX_DOME = BackroomsMod.id("textures/entity/level13_fd/mirage_dome.png");
	private static final Identifier TEX_ABYSS = BackroomsMod.id("textures/entity/level13_fd/mirage_abyss.png");
	private static final int FULL_BRIGHT = 0xF000F0;

	public Level13FdMirageRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.0F;
	}

	@Override
	protected AABB getBoundingBoxForCulling(Level13FdMirageEntity entity) {
		return entity.getBoundingBox().inflate(256.0, 256.0, 256.0);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Level13FdMirageEntity entity, State state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.ownerUuid = entity.ownerUuid();
		state.vista = entity.vista();
		state.intensity = entity.intensity();
		state.facingYaw = entity.facingYaw();
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) return;
		if (state.ownerUuid != null && !state.ownerUuid.equals(client.player.getUUID()) && !client.player.isSpectator()) {
			return;
		}
		float alpha = Mth.clamp(state.intensity, 0.0F, 1.0F);
		if (alpha <= 0.02F) return;
		int a = Mth.clamp(Math.round(alpha * 238.0F), 12, 240);
		float sway = Mth.sin(state.ageInTicks * 0.025F) * 2.5F;

		switch (state.vista) {
			case Level13FdState.VISTA_DOME -> renderMegaDome(poseStack, collector, a, state.ageInTicks);
			case Level13FdState.VISTA_ABYSS -> renderAbyssFloor(poseStack, collector, a);
			default -> renderColossalBlooms(poseStack, collector, a, state.facingYaw, sway);
		}
	}

	private static void renderColossalBlooms(PoseStack poseStack, SubmitNodeCollector collector, int a, float yaw, float sway) {
		poseStack.pushPose();
		poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
		collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(TEX_BLOOMS), (pose, vc) -> {
			// Primary colossal wall 120 blocks wide, 110 blocks tall
			doubleQuad(vc, pose, -64.0F + sway, -36.0F, 0.0F, 64.0F + sway, 74.0F, 0.0F, 220, 255, 220, a);
			// Flanking curved giant petal panels for wrapping claustrophobic megalophobia
			doubleQuadAngled(vc, pose, -108.0F, -32.0F, -26.0F, -54.0F, 70.0F, 10.0F, 200, 248, 206, (int) (a * 0.88F));
			doubleQuadAngled(vc, pose, 54.0F, -32.0F, 10.0F, 108.0F, 70.0F, -26.0F, 200, 248, 206, (int) (a * 0.88F));
		});
		poseStack.popPose();
	}

	private static void renderMegaDome(PoseStack poseStack, SubmitNodeCollector collector, int a, float time) {
		poseStack.pushPose();
		float breath = 1.0F + 0.02F * Mth.sin(time * 0.03F);
		poseStack.scale(breath, breath, breath);
		collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(TEX_DOME), (pose, vc) -> {
			float r = 104.0F;
			float hBot = -96.0F;
			float hTop = 44.0F;
			int sides = 10;
			for (int i = 0; i < sides; i++) {
				double a0 = i * (2.0 * Math.PI / sides);
				double a1 = (i + 1) * (2.0 * Math.PI / sides);
				float x0 = (float) Math.cos(a0) * r;
				float z0 = (float) Math.sin(a0) * r;
				float x1 = (float) Math.cos(a1) * r;
				float z1 = (float) Math.sin(a1) * r;
				doubleQuadAngled(vc, pose, x0, hBot, z0, x1, hTop, z1, 185, 224, 202, a);
			}
			// Overhead colossal cap rib canopy
			flatQuad(vc, pose, -r, hTop, -r, r, hTop, r, 155, 198, 178, (int) (a * 0.90F));
		});
		poseStack.popPose();
	}

	private static void renderAbyssFloor(PoseStack poseStack, SubmitNodeCollector collector, int a) {
		poseStack.pushPose();
		collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(TEX_ABYSS), (pose, vc) -> {
			float half = 36.0F;
			flatQuad(vc, pose, -half, 0.0F, -half, half, 0.0F, half, 255, 255, 255, a);
		});
		poseStack.popPose();
	}

	private static void doubleQuad(VertexConsumer vc, PoseStack.Pose pose, float x0, float y0, float z,
			float x1, float y1, float z1, int r, int g, int b, int a) {
		quad(vc, pose, x0, y0, z, x1, y0, z1, x1, y1, z1, x0, y1, z, r, g, b, a, 0.0F, 0.0F, 1.0F);
		quad(vc, pose, x1, y0, z1, x0, y0, z, x0, y1, z, x1, y1, z1, r, g, b, a, 0.0F, 0.0F, -1.0F);
	}

	private static void doubleQuadAngled(VertexConsumer vc, PoseStack.Pose pose, float x0, float y0, float z0,
			float x1, float y1, float z1, int r, int g, int b, int a) {
		quad(vc, pose, x0, y0, z0, x1, y0, z1, x1, y1, z1, x0, y1, z0, r, g, b, a, 0.0F, 0.0F, 1.0F);
		quad(vc, pose, x1, y0, z1, x0, y0, z0, x0, y1, z0, x1, y1, z1, r, g, b, a, 0.0F, 0.0F, -1.0F);
	}

	private static void flatQuad(VertexConsumer vc, PoseStack.Pose pose, float x0, float y, float z0,
			float x1, float y1, float z1, int r, int g, int b, int a) {
		quad(vc, pose, x0, y, z0, x1, y, z0, x1, y1, z1, x0, y1, z1, r, g, b, a, 0.0F, 1.0F, 0.0F);
		quad(vc, pose, x0, y1, z1, x1, y1, z1, x1, y, z0, x0, y, z0, r, g, b, a, 0.0F, -1.0F, 0.0F);
	}

	private static void quad(VertexConsumer vc, PoseStack.Pose pose,
			float x0, float y0, float z0, float x1, float y1, float z1,
			float x2, float y2, float z2, float x3, float y3, float z3,
			int r, int g, int b, int a, float nx, float ny, float nz) {
		vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(0.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, nx, ny, nz);
		vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(1.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, nx, ny, nz);
		vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setUv(1.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, nx, ny, nz);
		vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, a).setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, nx, ny, nz);
	}

	public static final class State extends EntityRenderState {
		UUID ownerUuid;
		int vista = Level13FdState.VISTA_BLOOMS;
		float intensity;
		float facingYaw;
	}
}
