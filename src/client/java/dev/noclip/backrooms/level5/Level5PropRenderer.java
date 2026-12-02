package dev.noclip.backrooms.level5;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.weapons.BlenderWeaponMesh;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Renders Level 5's 1920s-1930s Blender 3D hotel furniture & back-of-house equipment meshes. */
public final class Level5PropRenderer implements BlockEntityRenderer<Level5PropBlockEntity, Level5PropRenderer.State> {
	private static final Identifier WHITE_TEX = BackroomsMod.id("textures/item/blender_white.png");
	private static final String PROP_OBJ_PREFIX = "/assets/noclip_backrooms/models/blender_props/";
	private static final int FULL_BRIGHT = 0xF000F0;

	public static final class State extends BlockEntityRenderState {
		public String propId;
		public Direction facing = Direction.NORTH;
	}

	public Level5PropRenderer(BlockEntityRendererProvider.Context ctx) {
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Level5PropBlockEntity entity, State state, float partialTicks,
			Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
		BlockEntityRenderState.extractBase(entity, state, crumblingOverlay);
		BlockState bs = entity.getBlockState();
		if (bs.hasProperty(Level5BigBlock.PART) && bs.getValue(Level5BigBlock.PART) != 0) {
			state.propId = null;
			return;
		}
		state.propId = BuiltInRegistries.BLOCK.getKey(bs.getBlock()).getPath();
		state.facing = bs.hasProperty(Level5FacingBlock.FACING) ? bs.getValue(Level5FacingBlock.FACING) : Direction.NORTH;
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.propId == null) return;
		BlenderWeaponMesh mesh = BlenderWeaponMesh.getFromResource(PROP_OBJ_PREFIX + state.propId);
		if (mesh.isEmpty()) return;

		poseStack.pushPose();
		poseStack.translate(0.5F, 0.0F, 0.5F);
		float yaw = switch (state.facing) {
			case NORTH -> 0.0F;
			case WEST -> 90.0F;
			case SOUTH -> 180.0F;
			case EAST -> -90.0F;
			default -> 0.0F;
		};
		poseStack.mulPose(Axis.YP.rotationDegrees(yaw));

		final int packedLight = state.lightCoords;
		if (mesh.shaded.length > 0) {
			final float[] buf = mesh.shaded;
			collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(WHITE_TEX), (pose, vc) -> {
				for (int i = 0; i < buf.length; i += 27) {
					emitShaded(pose, vc, buf, i, packedLight);
					emitShaded(pose, vc, buf, i + 9, packedLight);
					emitShaded(pose, vc, buf, i + 18, packedLight);
					emitShaded(pose, vc, buf, i + 18, packedLight);
				}
			});
		}

		if (mesh.emitMain.length > 0 || mesh.emitHot.length > 0 || mesh.emitAlt.length > 0) {
			collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(WHITE_TEX), (pose, vc) -> {
				emitColored(pose, vc, mesh.emitMain, 255, 176, 62);
				emitColored(pose, vc, mesh.emitHot, 255, 102, 32);
				emitColored(pose, vc, mesh.emitAlt, 72, 224, 112);
			});
			collector.submitCustomGeometry(poseStack, RenderTypes.eyes(WHITE_TEX), (pose, vc) -> {
				emitColored(pose, vc, mesh.emitMain, 115, 76, 26);
				emitColored(pose, vc, mesh.emitHot, 130, 50, 14);
				emitColored(pose, vc, mesh.emitAlt, 32, 98, 48);
			});
		}

		poseStack.popPose();
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	private static void emitShaded(PoseStack.Pose pose, VertexConsumer vc, float[] buf, int o, int light) {
		int r = Math.clamp((int) (buf[o + 6] * 255.0F), 0, 255);
		int g = Math.clamp((int) (buf[o + 7] * 255.0F), 0, 255);
		int b = Math.clamp((int) (buf[o + 8] * 255.0F), 0, 255);
		vc.addVertex(pose, buf[o], buf[o + 1], buf[o + 2])
				.setColor(r, g, b, 255)
				.setUv(0.5F, 0.5F)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(light)
				.setNormal(pose, buf[o + 3], buf[o + 4], buf[o + 5]);
	}

	private static void emitColored(PoseStack.Pose pose, VertexConsumer vc, float[] buf, int r, int g, int b) {
		for (int i = 0; i < buf.length; i += 18) {
			emitVert(pose, vc, buf, i, r, g, b);
			emitVert(pose, vc, buf, i + 6, r, g, b);
			emitVert(pose, vc, buf, i + 12, r, g, b);
			emitVert(pose, vc, buf, i + 12, r, g, b);
		}
	}

	private static void emitVert(PoseStack.Pose pose, VertexConsumer vc, float[] buf, int o, int r, int g, int b) {
		vc.addVertex(pose, buf[o], buf[o + 1], buf[o + 2])
				.setColor(r, g, b, 255)
				.setUv(0.5F, 0.5F)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(FULL_BRIGHT)
				.setNormal(pose, buf[o + 3], buf[o + 4], buf[o + 5]);
	}
}
