package dev.noclip.backrooms.headquarters;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.noclip.backrooms.core.field.PhotoClient;
import dev.noclip.backrooms.core.field.Photos;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;

/**
 * Draws a codex frame's photo (Codex): the player's own picture, the size of a polaroid's print, on the frame's backing,
 * and the level's number on the frame's bottom rail. An empty frame shows only the number.
 */
public final class CodexFrameRenderer implements BlockEntityRenderer<CodexFrameBlockEntity, CodexFrameRenderer.State> {
	/** The print, in sixteenths of a block on the frame's face: 4:3 like the photos (PhotoImage 144 x 108). */
	private static final float X0 = 2.5F / 16, X1 = 13.5F / 16, Y0 = 4.5F / 16, Y1 = Y0 + (X1 - X0) * 3 / 4, Z = 1.05F / 16;

	public static final class State extends BlockEntityRenderState {
		Identifier photo;
		String level = "";
		Direction facing = Direction.SOUTH;
	}

	public CodexFrameRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(CodexFrameBlockEntity entity, State state, float partialTicks, Vec3 cameraPos,
			ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
		BlockEntityRenderState.extractBase(entity, state, crumblingOverlay);
		state.level = entity.level();
		state.facing = entity.getBlockState().hasProperty(CodexFrameBlock.FACING) ? entity.getBlockState().getValue(CodexFrameBlock.FACING) : Direction.SOUTH;
		UUID id = entity.photo().isEmpty() ? null : Photos.id(entity.photo());
		state.photo = id == null ? null : PhotoClient.texture(id);
		if (id != null && state.photo == null) PhotoClient.request(id);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		// The frame is modelled facing south with its back to the north; turn it the way it faces.
		pose.translate(0.5F, 0.0F, 0.5F);
		pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot()));
		pose.translate(-0.5F, 0.0F, -0.5F);
		int light = state.lightCoords;
		if (state.photo != null) {
			collector.submitCustomGeometry(pose, RenderTypes.entitySolid(state.photo), (p, vc) -> {
				vertex(p, vc, X0, Y0, 0, 1, light);
				vertex(p, vc, X1, Y0, 1, 1, light);
				vertex(p, vc, X1, Y1, 1, 0, light);
				vertex(p, vc, X0, Y1, 0, 0, light);
			});
		}
		if (!state.level.isEmpty()) {
			Font font = Minecraft.getInstance().font;
			FormattedCharSequence text = Component.literal("Level " + state.level).getVisualOrderText();
			float scale = 1.0F / 160;
			pose.pushPose();
			pose.translate(0.5F, 3.4F / 16, Z + 0.002F);
			pose.scale(scale, -scale, scale);
			collector.submitText(pose, -font.width(text) / 2.0F, 0, text, false, Font.DisplayMode.POLYGON_OFFSET, light, 0xFFE8E0C8, 0, 0);
			pose.popPose();
		}
		pose.popPose();
	}

	private static void vertex(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float u, float v, int light) {
		vc.addVertex(pose, x, y, Z).setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
				.setNormal(pose, 0, 0, 1);
	}
}
