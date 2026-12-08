package dev.noclip.backrooms.level7;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.noclip.backrooms.BackroomsMod;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.phys.AABB;

/**
 * Renders {@link Level7MirrorReflection} hanging upside down from the underside of Level 7's Mirror Sea using the
 * target player's own skin, followed by an emissive uncanny face overlay whose expression evolves across stages.
 */
public final class Level7MirrorReflectionRenderer
		extends EntityRenderer<Level7MirrorReflection, Level7MirrorReflectionRenderer.State> {
	private static final Identifier[] FACE_TEXTURES = {
			BackroomsMod.id("textures/entity/level7/l7_mirror_face_0.png"),
			BackroomsMod.id("textures/entity/level7/l7_mirror_face_1.png"),
			BackroomsMod.id("textures/entity/level7/l7_mirror_face_2.png"),
			BackroomsMod.id("textures/entity/level7/l7_mirror_face_3.png")
	};
	private static final Identifier TETHER_TEXTURE = BackroomsMod.id("textures/block/level7/l7_gravity_water.png");
	private static final int FULL_BRIGHT = 0xF000F0;

	private final MirrorPlayerModel wideModel;
	private final MirrorPlayerModel slimModel;
	private final MirrorFaceModel wideFaceModel;
	private final MirrorFaceModel slimFaceModel;

	public Level7MirrorReflectionRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.0F;
		this.wideModel = new MirrorPlayerModel(context.bakeLayer(ModelLayers.PLAYER), false);
		this.slimModel = new MirrorPlayerModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
		this.wideFaceModel = new MirrorFaceModel(context.bakeLayer(ModelLayers.PLAYER), false);
		this.slimFaceModel = new MirrorFaceModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
	}

	@Override
	protected AABB getBoundingBoxForCulling(Level7MirrorReflection entity) {
		return entity.getBoundingBox().inflate(8.0, 48.0, 8.0);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Level7MirrorReflection entity, State state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		UUID ownerId = entity.ownerUuid();
		PlayerSkin skin = resolveSkin(ownerId);
		state.skinTex = skin.body().texturePath();
		state.slim = skin.model() == PlayerModelType.SLIM;
		state.stage = entity.stage();
		state.expression = Math.floorMod(entity.expression(), FACE_TEXTURES.length);
		state.stageTicks = entity.stageTicks();
		state.bodyYaw = entity.mimicYaw();
		state.mimicWalk = entity.mimicWalk();
		state.flashlightFlinch = entity.flashlightFlinch();
		state.anchorOffsetY = Math.max(0.0F, (float) (entity.anchorY() - entity.getY()));
		state.visualScale = Level7Visuals.mirrorLensScale(Math.sqrt(Math.max(0.0, state.distanceToCameraSq)));
		// Once it stops mimicking it leans out of the sea toward you, so from below you see its face, not its soles
		float lean = switch (state.stage) {
			case Level7MirrorReflection.STAGE_MIMIC -> 0.0F;
			case Level7MirrorReflection.STAGE_DESYNC -> 30.0F * Mth.clamp(state.stageTicks / 25.0F, 0.0F, 1.0F);
			case Level7MirrorReflection.STAGE_REACH -> Mth.lerp(Mth.clamp(state.stageTicks / 28.0F, 0.0F, 1.0F), 30.0F, 65.0F);
			default -> 65.0F;
		};
		state.lean = lean * (1.0F - 0.6F * state.flashlightFlinch);

		// Aim head downward toward the observing player below when stages 1..3 break mimicry.
		float aimYaw = 0.0F;
		float aimPitch = 25.0F;
		Minecraft client = Minecraft.getInstance();
		if (client.level != null && ownerId != null) {
			Player owner = client.level.getPlayerByUUID(ownerId);
			if (owner != null) {
				double dx = owner.getX() - entity.getX();
				double dy = owner.getEyeY() - (entity.getY() - 1.6);
				double dz = owner.getZ() - entity.getZ();
				double horiz = Math.max(0.1, Math.hypot(dx, dz));
				float targetYaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
				aimYaw = Mth.clamp(Mth.wrapDegrees(targetYaw - state.bodyYaw), -65.0F, 65.0F);
				aimPitch = Mth.clamp((float) -Math.toDegrees(Math.atan2(dy, horiz)), -55.0F, 70.0F);
			}
		}
		state.avatar.skin = skin;
		state.avatar.ageInTicks = state.ageInTicks;
		state.avatar.walkAnimationPos = state.ageInTicks * 0.45F;
		state.avatar.walkAnimationSpeed = state.stage == Level7MirrorReflection.STAGE_MIMIC ? state.mimicWalk : 0.0F;
		state.avatar.showHat = true;
		state.avatar.showJacket = true;
		state.avatar.showLeftSleeve = true;
		state.avatar.showRightSleeve = true;
		state.avatar.showLeftPants = true;
		state.avatar.showRightPants = true;
		state.avatar.showCape = false;
		state.avatar.stage = state.stage;
		state.avatar.expression = state.expression;
		state.avatar.stageTicks = state.stageTicks;
		state.avatar.aimHeadYaw = aimYaw;
		state.avatar.aimHeadPitch = aimPitch;
		state.avatar.flashlightFlinch = state.flashlightFlinch;
	}

	private static PlayerSkin resolveSkin(UUID ownerId) {
		Minecraft client = Minecraft.getInstance();
		if (client.level != null && ownerId != null) {
			Player owner = client.level.getPlayerByUUID(ownerId);
			if (owner instanceof AbstractClientPlayer acp) {
				return acp.getSkin();
			}
		}
		return ownerId != null ? DefaultPlayerSkin.get(ownerId) : DefaultPlayerSkin.getDefaultSkin();
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submit(state, poseStack, collector, camera);
		float time = state.ageInTicks;

		poseStack.pushPose();
		// Subtle nervous jitter when pinned by a lit flashlight or shattering
		if (state.flashlightFlinch > 0.05F || state.stage == Level7MirrorReflection.STAGE_SHATTER) {
			float amp = state.stage == Level7MirrorReflection.STAGE_SHATTER ? 0.12F : 0.05F * state.flashlightFlinch;
			poseStack.translate(Math.sin(time * 2.1) * amp, Math.cos(time * 2.7) * amp * 0.5, Math.sin(time * 3.3) * amp);
		}

		// Mirror surface tension bob in Mimic stage
		if (state.stage == Level7MirrorReflection.STAGE_MIMIC) {
			poseStack.translate(0.0, Math.sin(time * 0.14) * 0.05, 0.0);
		}

		// Determinant +1 upside-down transform anchored with boots at y = 0 and head hanging down toward world -Y.
		poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - state.bodyYaw));
		poseStack.mulPose(Axis.XP.rotationDegrees(-state.lean)); // pivots on its feet in the sea, head swinging toward you
		poseStack.scale(state.visualScale, state.visualScale, state.visualScale);
		poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
		poseStack.scale(-1.0F, -1.0F, 1.0F);
		poseStack.translate(0.0F, -1.501F, 0.0F);

		float baseAlpha = 0.86F;
		if (state.stage == Level7MirrorReflection.STAGE_MIMIC) {
			baseAlpha = Mth.clamp(state.stageTicks / 16.0F, 0.2F, 0.86F);
		} else if (state.stage == Level7MirrorReflection.STAGE_SHATTER) {
			baseAlpha = Mth.clamp(1.0F - state.stageTicks / 14.0F, 0.15F, 0.90F);
		}
		if (state.flashlightFlinch > 0.05F) {
			float pulse = (Mth.sin(time * 2.6F) * 0.5F + 0.5F);
			baseAlpha *= (1.0F - 0.35F * state.flashlightFlinch * pulse);
		}
		int bodyTint = (Mth.clamp(Math.round(baseAlpha * 255.0F), 20, 255) << 24) | 0xCFEAF2;

		MirrorPlayerModel bodyModel = state.slim ? slimModel : wideModel;
		RenderType bodyType = RenderTypes.entityTranslucent(state.skinTex);
		// The full overload: the short one's int is the outline colour, which drew a pale rim and dropped the tint
		collector.submitModel(bodyModel, state.avatar, poseStack, bodyType, state.lightCoords, OverlayTexture.NO_OVERLAY,
				bodyTint, null, 0, null);

		if (state.stage >= Level7MirrorReflection.STAGE_DESYNC) {
			float faceAlpha = state.stage == Level7MirrorReflection.STAGE_DESYNC
					? Mth.clamp(state.stageTicks / 24.0F, 0.0F, 0.96F)
					: baseAlpha;
			int faceTint = (Mth.clamp(Math.round(faceAlpha * 255.0F), 0, 255) << 24) | 0xFFFFFF;
			MirrorFaceModel faceModel = state.slim ? slimFaceModel : wideFaceModel;
			RenderType faceType = RenderTypes.entityTranslucentEmissive(FACE_TEXTURES[state.expression]);
			collector.submitModel(faceModel, state.avatar, poseStack, faceType, FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
					faceTint, null, 0, null);
		}

		poseStack.popPose();

		// Vertical translucent water-siphon column connecting the Mirror Sea down to the reflection's ankles
		if (state.anchorOffsetY > 0.6F && state.stage < Level7MirrorReflection.STAGE_SHATTER) {
			submitWaterTether(poseStack, collector, state, time);
		}
	}

	private static void submitWaterTether(PoseStack poseStack, SubmitNodeCollector collector, State state, float time) {
		float topY = state.anchorOffsetY + 0.15F;
		float botY = 0.05F;
		float rBot = 0.10F * state.visualScale;
		float rTop = 0.32F * state.visualScale;
		int light = state.lightCoords;
		float pulse = 0.85F + 0.15F * Mth.sin(time * 0.16F);
		int botAlpha = Mth.clamp(Math.round(70 * pulse), 30, 110);
		int topAlpha = Mth.clamp(Math.round(22 * pulse), 10, 50);
		collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(TETHER_TEXTURE), (pose, vc) -> {
			for (int i = 0; i < 8; i++) {
				double a0 = i * (Math.PI / 4.0);
				double a1 = (i + 1) * (Math.PI / 4.0);
				float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
				float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
				float nx = (float) Math.cos((a0 + a1) * 0.5);
				float nz = (float) Math.sin((a0 + a1) * 0.5);
				// Outward CCW winding
				vc.addVertex(pose, c0 * rBot, botY, s0 * rBot).setColor(174, 219, 235, botAlpha)
						.setUv(0.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
						.setNormal(pose, nx, 0.0F, nz);
				vc.addVertex(pose, c0 * rTop, topY, s0 * rTop).setColor(140, 199, 219, topAlpha)
						.setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
						.setNormal(pose, nx, 0.0F, nz);
				vc.addVertex(pose, c1 * rTop, topY, s1 * rTop).setColor(140, 199, 219, topAlpha)
						.setUv(1.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
						.setNormal(pose, nx, 0.0F, nz);
				vc.addVertex(pose, c1 * rBot, botY, s1 * rBot).setColor(174, 219, 235, botAlpha)
						.setUv(1.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
						.setNormal(pose, nx, 0.0F, nz);
				// Inward face so the siphon looks solid even if viewed from nearly directly beneath
				vc.addVertex(pose, c1 * rBot, botY, s1 * rBot).setColor(174, 219, 235, botAlpha)
						.setUv(1.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
						.setNormal(pose, -nx, 0.0F, -nz);
				vc.addVertex(pose, c1 * rTop, topY, s1 * rTop).setColor(140, 199, 219, topAlpha)
						.setUv(1.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
						.setNormal(pose, -nx, 0.0F, -nz);
				vc.addVertex(pose, c0 * rTop, topY, s0 * rTop).setColor(140, 199, 219, topAlpha)
						.setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
						.setNormal(pose, -nx, 0.0F, -nz);
				vc.addVertex(pose, c0 * rBot, botY, s0 * rBot).setColor(174, 219, 235, botAlpha)
						.setUv(0.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
						.setNormal(pose, -nx, 0.0F, -nz);
			}
		});
	}

	public static final class State extends EntityRenderState {
		Identifier skinTex = DefaultPlayerSkin.getDefaultTexture();
		boolean slim;
		int stage;
		int expression;
		int stageTicks;
		float bodyYaw;
		float mimicWalk;
		float flashlightFlinch;
		float anchorOffsetY;
		float visualScale = 1.0F;
		float lean;
		final MirrorAvatarState avatar = new MirrorAvatarState();
	}

	private static final class MirrorAvatarState extends AvatarRenderState {
		int stage;
		int expression;
		int stageTicks;
		float aimHeadYaw;
		float aimHeadPitch;
		float flashlightFlinch;
	}

	/**
	 * Applies uncanny upside-down limb & head poses during {@code setupAnim} so deferred {@code submitModel}
	 * rendering preserves them rather than resetting to default walking.
	 */
	private static class MirrorPlayerModel extends PlayerModel {
		MirrorPlayerModel(ModelPart root, boolean slim) {
			super(root, slim);
		}

		@Override
		public void setupAnim(AvatarRenderState rawState) {
			super.setupAnim(rawState);
			if (!(rawState instanceof MirrorAvatarState s)) return;

			float t = s.ageInTicks;
			float armWave = Mth.sin(t * 0.11F) * 0.08F;

			if (s.stage == Level7MirrorReflection.STAGE_MIMIC) {
				// Subtle lagged mirror stare; arms hang toward the sea surface naturally
				this.head.xRot = -0.18F;
			} else if (s.stage == Level7MirrorReflection.STAGE_DESYNC) {
				float blend = Mth.clamp(s.stageTicks / 25.0F, 0.0F, 1.0F);
				// Note: in unflipped upside-down PoseStack (world -Y = model -Y), negative xRot looks DOWN at player
				this.head.xRot = Mth.lerp(blend, -0.18F, -s.aimHeadPitch * Mth.DEG_TO_RAD);
				this.head.yRot = Mth.lerp(blend, 0.0F, -s.aimHeadYaw * Mth.DEG_TO_RAD);
				float unnaturalTilt = s.expression == 2 ? 0.52F : 0.24F;
				this.head.zRot = blend * unnaturalTilt + Mth.sin(t * 0.16F) * 0.06F;

				if (s.expression == 2) {
					// Slow eerie beckoning wave with right arm reaching downward
					this.rightArm.xRot = -2.25F * blend;
					this.rightArm.zRot = 0.28F + Mth.sin(t * 0.28F) * 0.32F;
					this.leftArm.xRot = -0.25F * blend + armWave;
				} else {
					this.rightArm.xRot = -0.35F * blend + armWave;
					this.leftArm.xRot = -0.35F * blend - armWave;
				}
			} else {
				// STAGE_REACH or STAGE_SHATTER: unblinking lock on player, both arms reaching down & forward (-2.35 rad)
				this.head.xRot = -s.aimHeadPitch * Mth.DEG_TO_RAD;
				this.head.yRot = -s.aimHeadYaw * Mth.DEG_TO_RAD;
				this.head.zRot = (s.expression == 2 ? 0.42F : 0.18F) + Mth.sin(t * 0.22F) * 0.05F;
				float reach = s.stage == Level7MirrorReflection.STAGE_SHATTER
						? -2.55F
						: Mth.lerp(Mth.clamp(s.stageTicks / 28.0F, 0.0F, 1.0F), -1.4F, -2.35F);
				this.rightArm.xRot = reach + Mth.sin(t * 0.18F) * 0.10F;
				this.leftArm.xRot = reach - Mth.sin(t * 0.18F) * 0.10F;
				this.rightArm.zRot = 0.14F;
				this.leftArm.zRot = -0.14F;
				this.rightLeg.xRot = 0.18F;
				this.leftLeg.xRot = -0.18F;
			}

			if (s.flashlightFlinch > 0.05F) {
				// Recoils & shields face when burned by a lit flashlight beam
				float f = s.flashlightFlinch;
				this.head.xRot += 0.45F * f;
				this.rightArm.xRot = Mth.lerp(f, this.rightArm.xRot, -1.95F);
				this.rightArm.yRot = -0.48F * f;
			}
		}
	}

	/** Head-only overlay model scaled slightly outward so glowing eyes/mouth never Z-fight with the player's skin. */
	private static final class MirrorFaceModel extends MirrorPlayerModel {
		MirrorFaceModel(ModelPart root, boolean slim) {
			super(root, slim);
		}

		@Override
		public void setupAnim(AvatarRenderState rawState) {
			super.setupAnim(rawState);
			this.body.visible = false;
			this.jacket.visible = false;
			this.leftArm.visible = false;
			this.rightArm.visible = false;
			this.leftSleeve.visible = false;
			this.rightSleeve.visible = false;
			this.leftLeg.visible = false;
			this.rightLeg.visible = false;
			this.leftPants.visible = false;
			this.rightPants.visible = false;
			this.head.visible = true;
			this.hat.visible = true;
			this.head.xScale = 1.03F;
			this.head.yScale = 1.03F;
			this.head.zScale = 1.03F;
		}
	}
}
