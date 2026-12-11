package dev.noclip.backrooms.skybreak;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.noclip.backrooms.BackroomsMod;
import java.util.Random;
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
 * Renders the Skybreak scenic sky & true 3D volumetric cloud atmosphere in-world using standard Minecraft 26.2
 * render types (fully compatible with both vanilla rendering and Iris + Complementary Unbound shaders):
 * <ol>
 *   <li>360-degree clear sunlit cerulean sky dome (seen genuinely shining through the 3D hole in the cloud deck).</li>
 *   <li>True 3D volumetric storm-cloud sea (~500 sculpted 3D cumulus puffs across 100+ blocks of vertical thickness,
 *       back-to-front depth-sorted every frame with spherical camera billboarding and slow organic wind drift) with
 *       a real tilted 3D cavern/hole torn through it, backlit silver-white cumulus rims, and a lower pastel rainbow
 *       corona.</li>
 *   <li>Whisper-thin atmospheric catenary power lines strung between loaded 62m steel pylons.</li>
 *   <li>Sweeping cerulean horizon mist weaving behind the golden meadow valley and receding pylons.</li>
 *   <li>Cathedral-scale 3D volumetric diagonal blue &amp; pastel rainbow god rays piercing straight through the 3D
 *       cloud hole onto the glowing golden sunlit meadow strip.</li>
 * </ol>
 */
public final class SkybreakPhenomenonRenderer
		extends EntityRenderer<SkybreakPhenomenonEntity, SkybreakPhenomenonRenderer.State> {
	private static final Identifier SKY_DOME = BackroomsMod.id("textures/entity/skybreak/skybreak_storm_dome.png");
	private static final Identifier CLOUD_PUFFS = BackroomsMod.id("textures/entity/skybreak/skybreak_cloud_puffs.png");
	private static final Identifier MEADOW_TURF = BackroomsMod.id("textures/block/skybreak/sb_shadow_turf.png");
	private static final Identifier SUNLIT_TURF = BackroomsMod.id("textures/block/skybreak/sb_sunlit_turf.png");
	private static final Identifier GODRAY_BLUE = BackroomsMod.id("textures/entity/skybreak/skybreak_godray_blue.png");
	private static final Identifier GODRAY_RAINBOW = BackroomsMod.id("textures/entity/skybreak/skybreak_godray_rainbow.png");
	private static final Identifier HORIZON_MIST = BackroomsMod.id("textures/entity/skybreak/skybreak_horizon_mist.png");
	private static final int FULL_BRIGHT = 0xF000F0;

	/** Center of the 3D tilted cloud hole relative to focal center (0.5, 65.0, SUN_CENTER_Z). */
	private static final float HOLE_CX = 14.0F;
	private static final float HOLE_CY = 154.0F;
	private static final float HOLE_CZ = -56.0F;
	private static final float HOLE_RX = 74.0F;
	private static final float HOLE_RZ = 116.0F;
	/** 3D tunnel axis tilt: aligned with the spawn sightline & diagonal god rays so you look straight through the 3D cavern! */
	private static final float TUNNEL_TILT_X = 0.20F;
	private static final float TUNNEL_TILT_Z = -0.82F;

	/** Immutable 3D volumetric cloud puff definition. */
	private record CloudPuff(
			float x, float y, float z,
			float radius,
			int spriteIdx,
			float rollRad,
			float driftPhase,
			float driftAmp,
			int r, int g, int b, int a) {
	}

	private static final CloudPuff[] PUFFS = buildVolumetricCloudDeck();
	/** Reusable per-frame back-to-front sort scratch arrays (zero GC allocation per frame). */
	private final int[] sortOrder = new int[PUFFS.length];
	private final float[] sortDistSq = new float[PUFFS.length];

	public SkybreakPhenomenonRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.0F;
		for (int i = 0; i < sortOrder.length; i++) sortOrder[i] = i;
	}

	/**
	 * Builds ~500 true 3D volumetric cumulus puffs forming a 105-block-thick storm-cloud canopy with a real tilted
	 * 3D cavern/hole torn through it: deep storm-navy ceiling outside, dramatic dark outer wall billows, luminous
	 * silver-white backlit inner cumulus rims, and a delicate pastel rainbow corona on the lower inner rim.
	 */
	private static CloudPuff[] buildVolumetricCloudDeck() {
		java.util.ArrayList<CloudPuff> list = new java.util.ArrayList<>(560);
		Random rng = new Random(20261208L);

		// A. 360-degree thick multi-altitude storm-cloud blanket covering the entire sky except the 3D hole
		float[] deckLayersY = { 126.0F, 156.0F, 188.0F };
		int[] ringCounts = { 16, 24, 32, 40, 48 };
		float[] ringRadii = { 96.0F, 148.0F, 202.0F, 258.0F, 316.0F };

		for (int li = 0; li < deckLayersY.length; li++) {
			float baseY = deckLayersY[li];
			for (int ri = 0; ri < ringRadii.length; ri++) {
				int count = ringCounts[ri];
				float rad = ringRadii[ri];
				if (li == 2 && ri >= 4) continue;
				for (int i = 0; i < count; i++) {
					float ang = (i / (float) count) * Mth.TWO_PI + li * 0.37F + (rng.nextFloat() - 0.5F) * 0.22F;
					float r = rad + (rng.nextFloat() - 0.5F) * 26.0F;
					float px = HOLE_CX + Mth.cos(ang) * r;
					float pz = HOLE_CZ + Mth.sin(ang) * r;
					// Gentle sky curvature keeping a clean luminous cerulean horizon band below the clouds
					float py = baseY - (r * r) * 0.00034F + (rng.nextFloat() - 0.5F) * 16.0F;

					float hd = holeDistance(px, py, pz);
					if (hd < 1.26F) continue; // Keep the entire 3D tunnel completely clear!

					float nearRim = Mth.clamp(1.0F - (hd - 1.26F) / 1.15F, 0.0F, 1.0F);
					float altLift = li * 0.14F + rng.nextFloat() * 0.10F;
					float horizonLift = Mth.clamp((r - 200.0F) / 130.0F, 0.0F, 1.0F);

					int cr = Mth.clamp(Math.round(14 + 26 * altLift + 32 * nearRim + 30 * horizonLift), 10, 140);
					int cg = Mth.clamp(Math.round(36 + 38 * altLift + 48 * nearRim + 52 * horizonLift), 24, 175);
					int cb = Mth.clamp(Math.round(74 + 46 * altLift + 64 * nearRim + 66 * horizonLift), 52, 220);
					int ca = Mth.clamp(Math.round(218 + rng.nextInt(32) - horizonLift * 28), 155, 250);

					float size = 54.0F + ri * 8.0F + rng.nextFloat() * 24.0F;
					list.add(new CloudPuff(px, py, pz, size, rng.nextInt(8),
							rng.nextFloat() * Mth.TWO_PI, rng.nextFloat() * Mth.TWO_PI, 1.8F, cr, cg, cb, ca));
				}
			}
		}

		// B. 3D Cloud-Hole Walls: 6 stacked altitude strata rising 72 blocks vertically along the open tilted tunnel!
		int strata = 6;
		for (int s = 0; s < strata; s++) {
			float frac = s / (float) (strata - 1); // 0 = bottom cloud base, 1 = sunlit cloud top
			float py = Mth.lerp(frac, 120.0F, 192.0F);
			float dh = py - HOLE_CY;
			float cx = HOLE_CX + dh * TUNNEL_TILT_X;
			float cz = HOLE_CZ + dh * TUNNEL_TILT_Z;
			// Slightly wider at base, gently tapering near sunlit top
			float taper = 1.06F - 0.16F * frac;
			float rx = HOLE_RX * taper;
			float rz = HOLE_RZ * taper;

			// 1) Outer dramatic dark storm-cloud wall ring (thick 3D shadow mass right behind the silver rim)
			int outerN = 20;
			for (int i = 0; i < outerN; i++) {
				float ang = (i / (float) outerN) * Mth.TWO_PI + s * 0.21F + (rng.nextFloat() - 0.5F) * 0.14F;
				float scale = 1.26F + rng.nextFloat() * 0.22F;
				float px = cx + Mth.cos(ang) * rx * scale;
				float pz = cz + Mth.sin(ang) * rz * scale;
				float yJit = py + (rng.nextFloat() - 0.5F) * 12.0F;

				float shade = 0.72F + 0.28F * frac + rng.nextFloat() * 0.12F;
				int cr = Mth.clamp(Math.round(22 * shade + 14 * frac), 14, 80);
				int cg = Mth.clamp(Math.round(52 * shade + 24 * frac), 36, 120);
				int cb = Mth.clamp(Math.round(98 * shade + 34 * frac), 72, 175);
				float size = 36.0F + rng.nextFloat() * 18.0F;
				list.add(new CloudPuff(px, yJit, pz, size, rng.nextInt(8),
						rng.nextFloat() * Mth.TWO_PI, rng.nextFloat() * Mth.TWO_PI, 1.5F, cr, cg, cb, 232));
			}

			// 2) Inner backlit silver-white cumulus rim ring (crisp cauliflower puffs ringing the wide-open blue sky!)
			int rimN = 26;
			for (int i = 0; i < rimN; i++) {
				float ang = (i / (float) rimN) * Mth.TWO_PI + s * 0.17F + (rng.nextFloat() - 0.5F) * 0.10F;
				float puffWave = 1.02F + 0.06F * Mth.sin(ang * 5.0F + s) + (rng.nextFloat() - 0.5F) * 0.08F;
				float px = cx + Mth.cos(ang) * rx * puffWave;
				float pz = cz + Mth.sin(ang) * rz * puffWave;
				float yJit = py + (rng.nextFloat() - 0.5F) * 9.0F;

				float bright = 0.80F + 0.20F * frac;
				int cr = Mth.clamp(Math.round(Mth.lerp(bright, 180, 255)), 170, 255);
				int cg = Mth.clamp(Math.round(Mth.lerp(bright, 212, 255)), 200, 255);
				int cb = 255;

				// Lower-front inner rim catches the pastel iridescent rainbow corona!
				boolean lowerFront = (s <= 2) && (Mth.sin(ang) > 0.18F);
				if (lowerFront && rng.nextFloat() < 0.72F) {
					float t = (Mth.cos(ang) * 0.5F + 0.5F) + s * 0.18F;
					cr = Mth.clamp(Math.round(225 + 30 * Mth.sin(t * Mth.TWO_PI + 0.2F)), 195, 255);
					cg = Mth.clamp(Math.round(212 + 34 * Mth.sin(t * Mth.TWO_PI + 2.2F)), 180, 255);
					cb = Mth.clamp(Math.round(232 + 23 * Mth.sin(t * Mth.TWO_PI + 4.1F)), 210, 255);
				}

				float size = 19.0F + rng.nextFloat() * 11.0F;
				int alpha = lowerFront ? 190 : 220;
				list.add(new CloudPuff(px, yJit, pz, size, rng.nextInt(8),
						rng.nextFloat() * Mth.TWO_PI, rng.nextFloat() * Mth.TWO_PI, 1.3F, cr, cg, cb, alpha));
			}
		}

		return list.toArray(CloudPuff[]::new);
	}

	/** Normalized elliptical distance from the tilted 3D cloud-hole axis (< 1.0 = inside the open sky tunnel). */
	private static float holeDistance(float x, float y, float z) {
		float dh = y - HOLE_CY;
		float cx = HOLE_CX + dh * TUNNEL_TILT_X;
		float cz = HOLE_CZ + dh * TUNNEL_TILT_Z;
		float dx = (x - cx) / HOLE_RX;
		float dz = (z - cz) / HOLE_RZ;
		return Mth.sqrt(dx * dx + dz * dz);
	}

	@Override
	protected AABB getBoundingBoxForCulling(SkybreakPhenomenonEntity entity) {
		return entity.getBoundingBox().inflate(1024.0, 1024.0, 1024.0);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(SkybreakPhenomenonEntity entity, State state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.time = entity.tickCount + partialTick;
		state.entityX = entity.getX();
		state.entityY = entity.getY();
		state.entityZ = entity.getZ();
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submit(state, poseStack, collector, camera);
		float time = state.time;

		// 1. 360-degree clear sunlit cerulean sky dome + seamless infinite LOD meadow floor & distant storm-cloud deck
		//    centered on camera XZ so neither the meadow nor the storm-cloud canopy ever abruptly ends!
		poseStack.pushPose();
		poseStack.translate(
				(float) (camera.pos.x - state.entityX),
				(float) (SkybreakLayout.GROUND_Y + 1.0 - state.entityY),
				(float) (camera.pos.z - state.entityZ));
		submitSkyDome(poseStack, collector);
		submitInfiniteMeadowFloor(poseStack, collector);
		submitDistantCloudCanopy(poseStack, collector);
		poseStack.popPose();

		// World-locked focal space centered at (0.5, 65.0, SUN_CENTER_Z)
		float originX = 0.5F;
		float originY = SkybreakLayout.GROUND_Y + 1.0F;
		float originZ = (float) SkybreakLayout.SUN_CENTER_Z;
		float camLocalX = (float) (camera.pos.x - originX);
		float camLocalY = (float) (camera.pos.y - originY);
		float camLocalZ = (float) (camera.pos.z - originZ);

		poseStack.pushPose();
		poseStack.translate(
				(float) (originX - state.entityX),
				(float) (originY - state.entityY),
				(float) (originZ - state.entityZ));

		// 1b. World-locked LOD golden sunlit meadow strip (sits 5cm under real turf so loaded grass occludes it,
		//     while unloaded distant chunks still display the blazing golden sunlit strip seamlessly!)
		submitSunlitMeadowLod(poseStack, collector);

		// 2. True 3D volumetric storm-cloud deck with a real 105-block-thick torn cloud hole (sorted back-to-front!)
		submitVolumetricClouds(poseStack, collector, camLocalX, camLocalY, camLocalZ, time);

		// 3. Whisper-thin atmospheric high-voltage cables (drawn before mist & rays so they sit naturally in the haze)
		submitPowerLines(poseStack, collector);

		// 4. Sweeping cerulean horizon mist behind the golden valley and weaving between the colossal 62m pylons
		submitHorizonMist(poseStack, collector, -84.0F, 260.0F, 64.0F, 195);
		submitPylonMist(poseStack, collector);

		// 5. Cathedral-scale 3D volumetric diagonal blue & pastel rainbow god rays piercing through the 3D cloud hole
		submitGodRays(poseStack, collector, time);

		poseStack.popPose();
	}

	private static void submitSkyDome(PoseStack poseStack, SubmitNodeCollector collector) {
		collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(SKY_DOME), (pose, vc) -> {
			float radius = 370.0F;
			int lonSegs = 32;
			int latSegs = 12;
			for (int lat = 0; lat < latSegs; lat++) {
				float v0 = (float) lat / latSegs;
				float v1 = (float) (lat + 1) / latSegs;
				float p0 = Mth.lerp(v0, (float) (Math.PI * 0.5), -0.07F);
				float p1 = Mth.lerp(v1, (float) (Math.PI * 0.5), -0.07F);
				float y0 = Mth.sin(p0) * radius;
				float r0 = Mth.cos(p0) * radius;
				float y1 = Mth.sin(p1) * radius;
				float r1 = Mth.cos(p1) * radius;

				for (int lon = 0; lon < lonSegs; lon++) {
					float u0 = (float) lon / lonSegs;
					float u1 = (float) (lon + 1) / lonSegs;
					float a0 = u0 * Mth.TWO_PI;
					float a1 = u1 * Mth.TWO_PI;
					float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
					float c1 = Mth.cos(a1), s1 = Mth.sin(a1);

					addVert(vc, pose, c0 * r0, y0, s0 * r0, u0, v0, 255, 255, 255, 255);
					addVert(vc, pose, c0 * r1, y1, s0 * r1, u0, v1, 255, 255, 255, 255);
					addVert(vc, pose, c1 * r1, y1, s1 * r1, u1, v1, 255, 255, 255, 255);
					addVert(vc, pose, c1 * r0, y0, s1 * r0, u1, v0, 255, 255, 255, 255);
				}
			}
		});
	}

	/**
	 * Seamless 360-degree opaque LOD meadow floor disc extending all the way to the 370-block sky dome. Sits 12cm
	 * below real ground (y=65.0) so loaded chunks cleanly occlude it, while any unloaded distant chunks continue as
	 * dark storm-shadowed meadow fading softly into misty dark horizon blue-green instead of showing a blue void.
	 */
	private static void submitInfiniteMeadowFloor(PoseStack poseStack, SubmitNodeCollector collector) {
		collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(MEADOW_TURF), (pose, vc) -> {
			float y = -0.12F;
			int segs = 48;
			float[] rings = { 0.0F, 120.0F, 240.0F, 368.0F };
			// Dark storm-shadowed meadow tint near loaded chunks -> subtly cooler misty dark teal at far horizon
			int[][] tints = {
					{ 108, 122, 126 },
					{ 102, 120, 126 },
					{  92, 124, 144 },
					{  88, 134, 168 }
			};
			for (int ri = 0; ri < rings.length - 1; ri++) {
				float r0 = rings[ri];
				float r1 = rings[ri + 1];
				int[] c0 = tints[ri];
				int[] c1 = tints[ri + 1];
				for (int i = 0; i < segs; i++) {
					float a0 = (i / (float) segs) * Mth.TWO_PI;
					float a1 = ((i + 1) / (float) segs) * Mth.TWO_PI;
					float cos0 = Mth.cos(a0), sin0 = Mth.sin(a0);
					float cos1 = Mth.cos(a1), sin1 = Mth.sin(a1);

					float x00 = cos0 * r0, z00 = sin0 * r0;
					float x01 = cos0 * r1, z01 = sin0 * r1;
					float x11 = cos1 * r1, z11 = sin1 * r1;
					float x10 = cos1 * r0, z10 = sin1 * r0;

					// Counter-clockwise winding viewed from +Y (facing upward!) so entitySolid never backface-culls it
					addVertUp(vc, pose, x00, y, z00, x00 * 0.125F, z00 * 0.125F, c0[0], c0[1], c0[2], 255);
					addVertUp(vc, pose, x10, y, z10, x10 * 0.125F, z10 * 0.125F, c0[0], c0[1], c0[2], 255);
					addVertUp(vc, pose, x11, y, z11, x11 * 0.125F, z11 * 0.125F, c1[0], c1[1], c1[2], 255);
					addVertUp(vc, pose, x01, y, z01, x01 * 0.125F, z01 * 0.125F, c1[0], c1[1], c1[2], 255);
				}
			}
		});
	}

	/**
	 * Seamless 360-degree distant storm-cloud canopy ring (camera-centered, r = 175..368) that smoothly continues the
	 * 3D volumetric storm-cloud sea all the way to the horizon in every direction without ever cutting off, while
	 * leaving the central overhead opening completely clear for the 3D cloud tunnel and blue sky.
	 */
	private static void submitDistantCloudCanopy(PoseStack poseStack, SubmitNodeCollector collector) {
		collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(CLOUD_PUFFS), (pose, vc) -> {
			int segs = 40;
			// Radial rings from mid-sky out to the 368-block sky dome, dissolving smoothly all the way to the horizon
			float[] radii = { 175.0F, 240.0F, 310.0F, 368.0F, 368.0F };
			float[] ys =    { 126.0F, 106.0F,  74.0F,  38.0F,  -2.0F };
			int[][] rgba = {
					{ 14, 36,  74,   0 }, // Invisible inner edge (blends smoothly behind the 3D volumetric puffs)
					{ 14, 38,  76, 175 }, // Thick brooding storm-navy cloud underside
					{ 24, 54,  96, 220 }, // Distant storm canopy
					{ 48, 86, 134, 150 }, // Soft mid-horizon storm mist
					{ 68, 114, 162,  0 }  // Completely seamless fade into the horizon sky (zero band line!)
			};
			for (int ri = 0; ri < radii.length - 1; ri++) {
				float r0 = radii[ri], r1 = radii[ri + 1];
				float y0 = ys[ri], y1 = ys[ri + 1];
				int[] c0 = rgba[ri], c1 = rgba[ri + 1];
				for (int i = 0; i < segs; i++) {
					float a0 = (i / (float) segs) * Mth.TWO_PI;
					float a1 = ((i + 1) / (float) segs) * Mth.TWO_PI;
					float cos0 = Mth.cos(a0), sin0 = Mth.sin(a0);
					float cos1 = Mth.cos(a1), sin1 = Mth.sin(a1);

					// Sample the dense opaque core of puff #0 (u=0.08..0.17, v=0.18..0.34) for organic stormy texture
					float u0 = 0.08F + (i & 1) * 0.09F;
					float u1 = 0.08F + ((i + 1) & 1) * 0.09F;
					float v0 = 0.18F + (ri & 1) * 0.14F;
					float v1 = 0.18F + ((ri + 1) & 1) * 0.14F;

					// Downward-facing underside visible from the meadow below
					addVert(vc, pose, cos0 * r0, y0, sin0 * r0, u0, v0, c0[0], c0[1], c0[2], c0[3]);
					addVert(vc, pose, cos0 * r1, y1, sin0 * r1, u0, v1, c1[0], c1[1], c1[2], c1[3]);
					addVert(vc, pose, cos1 * r1, y1, sin1 * r1, u1, v1, c1[0], c1[1], c1[2], c1[3]);
					addVert(vc, pose, cos1 * r0, y0, sin1 * r0, u1, v0, c0[0], c0[1], c0[2], c0[3]);
				}
			}
		});
	}

	/**
	 * World-locked LOD golden sunlit meadow strip sitting 6cm below real turf (y=64.94) so even at low render distance
	 * the glowing golden sunlit grass band on the horizon is always visible and seamlessly replaced as chunks load.
	 */
	private static void submitSunlitMeadowLod(PoseStack poseStack, SubmitNodeCollector collector) {
		collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(SUNLIT_TURF), (pose, vc) -> {
			emitSunlitOval(vc, pose, (float) (SkybreakLayout.SUN_CENTER_X - 0.5), 0.0F, 62.0F, 18.0F, -0.06F);
			emitSunlitOval(vc, pose, -114.5F, 10.0F, 24.0F, 7.0F, -0.06F);
		});
	}

	private static void emitSunlitOval(VertexConsumer vc, PoseStack.Pose pose,
			float cx, float cz, float rx, float rz, float y) {
		int segs = 24;
		for (int i = 0; i < segs; i++) {
			float a0 = (i / (float) segs) * Mth.TWO_PI;
			float a1 = ((i + 1) / (float) segs) * Mth.TWO_PI;
			float x0 = cx + Mth.cos(a0) * rx;
			float z0 = cz + Mth.sin(a0) * rz;
			float x1 = cx + Mth.cos(a1) * rx;
			float z1 = cz + Mth.sin(a1) * rz;
			// Counter-clockwise winding viewed from +Y (facing upward!)
			addVertUp(vc, pose, cx, y, cz, 0.5F, 0.5F, 255, 252, 180, 255);
			addVertUp(vc, pose, x1, y, z1, x1 * 0.125F, z1 * 0.125F, 250, 242, 145, 255);
			addVertUp(vc, pose, x0, y, z0, x0 * 0.125F, z0 * 0.125F, 250, 242, 145, 255);
			addVertUp(vc, pose, cx, y, cz, 0.5F, 0.5F, 255, 252, 180, 255);
		}
	}

	private static void addVertUp(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z,
			float u, float v, int r, int g, int b, int a) {
		vc.addVertex(pose, x, y, z)
				.setColor(r, g, b, a)
				.setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(FULL_BRIGHT)
				.setNormal(pose, 0.0F, 1.0F, 0.0F);
	}

	/**
	 * Renders all ~500 3D volumetric cumulus puffs in exact back-to-front depth order relative to the camera, using
	 * true spherical camera-facing billboards so every cloud volume has genuine 3D parallax from every angle.
	 */
	private void submitVolumetricClouds(PoseStack poseStack, SubmitNodeCollector collector,
			float camX, float camY, float camZ, float time) {
		int n = PUFFS.length;
		for (int i = 0; i < n; i++) {
			CloudPuff p = PUFFS[i];
			float dx = p.x() - camX;
			float dy = p.y() - camY;
			float dz = p.z() - camZ;
			sortDistSq[i] = dx * dx + dy * dy + dz * dz;
			sortOrder[i] = i;
		}
		// Fast in-place descending quicksort (farthest first -> nearest last, ~0.02 ms for 500 puffs)
		quickSortDesc(sortOrder, sortDistSq, 0, n - 1);

		collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(CLOUD_PUFFS), (pose, vc) -> {
			for (int idx = 0; idx < n; idx++) {
				CloudPuff p = PUFFS[sortOrder[idx]];
				float px = p.x() + Mth.sin(time * 0.008F + p.driftPhase()) * p.driftAmp();
				float py = p.y() + Mth.cos(time * 0.006F + p.driftPhase() * 1.3F) * (p.driftAmp() * 0.45F);
				float pz = p.z() + Mth.cos(time * 0.007F + p.driftPhase()) * p.driftAmp();

				// Spherical billboard basis facing the camera eye (zero distortion even directly overhead!)
				float vx = camX - px;
				float vy = camY - py;
				float vz = camZ - pz;
				float len = Mth.sqrt(vx * vx + vy * vy + vz * vz);
				if (len < 1.0F) continue;
				float invL = 1.0F / len;
				vx *= invL;
				vy *= invL;
				vz *= invL;

				// right = normalize(cross(worldUp, toCam))
				float rx = vz;
				float rz = -vx;
				float rLen = Mth.sqrt(rx * rx + rz * rz);
				float ry = 0.0F;
				if (rLen < 0.001F) {
					rx = 1.0F;
					rz = 0.0F;
				} else {
					float invR = 1.0F / rLen;
					rx *= invR;
					rz *= invR;
				}
				// up = cross(toCam, right)
				float ux = vy * rz - vz * ry;
				float uy = vz * rx - vx * rz;
				float uz = vx * ry - vy * rx;

				// Apply per-puff 2D roll angle so every cumulus cloud has a unique natural orientation
				float cr = Mth.cos(p.rollRad());
				float sr = Mth.sin(p.rollRad());
				float rad = p.radius();
				float bx = (rx * cr + ux * sr) * rad;
				float by = (ry * cr + uy * sr) * rad;
				float bz = (rz * cr + uz * sr) * rad;
				float tx = (-rx * sr + ux * cr) * rad;
				float ty = (-ry * sr + uy * cr) * rad;
				float tz = (-rz * sr + uz * cr) * rad;

				// 4x2 atlas UVs
				int col = p.spriteIdx() & 3;
				int row = (p.spriteIdx() >> 2) & 1;
				float u0 = col * 0.25F;
				float u1 = u0 + 0.25F;
				float v0 = row * 0.5F;
				float v1 = v0 + 0.5F;

				addVert(vc, pose, px - bx + tx, py - by + ty, pz - bz + tz, u0, v0, p.r(), p.g(), p.b(), p.a());
				addVert(vc, pose, px - bx - tx, py - by - ty, pz - bz - tz, u0, v1, p.r(), p.g(), p.b(), p.a());
				addVert(vc, pose, px + bx - tx, py + by - ty, pz + bz - tz, u1, v1, p.r(), p.g(), p.b(), p.a());
				addVert(vc, pose, px + bx + tx, py + by + ty, pz + bz + tz, u1, v0, p.r(), p.g(), p.b(), p.a());
			}
		});
	}

	private static void quickSortDesc(int[] order, float[] keys, int lo, int hi) {
		if (lo >= hi) return;
		float pivot = keys[order[(lo + hi) >>> 1]];
		int i = lo, j = hi;
		while (i <= j) {
			while (keys[order[i]] > pivot) i++;
			while (keys[order[j]] < pivot) j--;
			if (i <= j) {
				int tmp = order[i];
				order[i] = order[j];
				order[j] = tmp;
				i++;
				j--;
			}
		}
		if (lo < j) quickSortDesc(order, keys, lo, j);
		if (i < hi) quickSortDesc(order, keys, i, hi);
	}

	private static void submitHorizonMist(PoseStack poseStack, SubmitNodeCollector collector,
			float zCenter, float halfWidth, float height, int alpha) {
		collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(HORIZON_MIST), (pose, vc) -> {
			int segs = 14;
			for (int i = 0; i < segs; i++) {
				float u0 = (float) i / segs;
				float u1 = (float) (i + 1) / segs;
				float a0 = Mth.lerp(u0, -0.85F, 0.85F);
				float a1 = Mth.lerp(u1, -0.85F, 0.85F);
				float x0 = Mth.sin(a0) * halfWidth;
				float z0 = zCenter + (1.0F - Mth.cos(a0)) * 96.0F;
				float x1 = Mth.sin(a1) * halfWidth;
				float z1 = zCenter + (1.0F - Mth.cos(a1)) * 96.0F;

				float[] p00 = { x0, height, z0 };
				float[] p01 = { x0, -1.5F, z0 };
				float[] p11 = { x1, -1.5F, z1 };
				float[] p10 = { x1, height, z1 };
				addQuadDouble(vc, pose, p00, p01, p11, p10, u0, 0.0F, u1, 1.0F, 235, 246, 255, alpha);
			}
		});
	}

	/** Subtle misty haze planes weaving between the distant colossal right-horizon power pylons. */
	private static void submitPylonMist(PoseStack poseStack, SubmitNodeCollector collector) {
		collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(HORIZON_MIST), (pose, vc) -> {
			float[] zPlanes = { 22.0F, -28.0F, -84.0F };
			int[] alphas = { 60, 95, 135 };
			for (int i = 0; i < zPlanes.length; i++) {
				float z = zPlanes[i];
				float[] p00 = { 48.0F, 76.0F, z };
				float[] p01 = { 48.0F, -1.0F, z };
				float[] p11 = { 165.0F, -1.0F, z };
				float[] p10 = { 165.0F, 76.0F, z };
				addQuadDouble(vc, pose, p00, p01, p11, p10, 0.0F, 0.0F, 1.0F, 1.0F, 165, 206, 242, alphas[i]);
			}
		});
	}

	/** Renders whisper-thin atmospheric steel-blue catenary cables connecting loaded colossal pylons. */
	private static void submitPowerLines(PoseStack poseStack, SubmitNodeCollector collector) {
		var clientLevel = Minecraft.getInstance().level;
		if (clientLevel == null) return;
		collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SKY_DOME), (pose, vc) -> {
			int[][] armAnchors = {
					{ -12, 35 }, { 12, 35 },
					{ -15, 45 }, { 15, 45 },
					{ -10, 54 }, { 10, 54 }
			};
			int segs = 10;
			float sag = 4.2F;
			float halfThick = 0.055F;
			float zRef = (float) SkybreakLayout.SUN_CENTER_Z;
			int[] spanAlphas = { 46, 26, 14, 8 };
			for (int p = 0; p < SkybreakLayout.PYLONS.length - 1; p++) {
				SkybreakLayout.PylonSpec a = SkybreakLayout.PYLONS[p];
				SkybreakLayout.PylonSpec b = SkybreakLayout.PYLONS[p + 1];
				if (!clientLevel.hasChunk(a.x() >> 4, a.z() >> 4) || !clientLevel.hasChunk(b.x() >> 4, b.z() >> 4)) {
					continue;
				}
				int alpha = spanAlphas[Math.min(p, spanAlphas.length - 1)];
				int r = 40 + p * 8;
				int g = 66 + p * 10;
				int bl = 98 + p * 12;
				for (int[] off : armAnchors) {
					float ax = a.x() + off[0] - 0.5F;
					float az = a.z() - zRef;
					float bx = b.x() + off[0] - 0.5F;
					float bz = b.z() - zRef;
					float baseY = off[1] + 0.3F;
					for (int s = 0; s < segs; s++) {
						float t0 = (float) s / segs;
						float t1 = (float) (s + 1) / segs;
						float x0 = Mth.lerp(t0, ax, bx);
						float z0 = Mth.lerp(t0, az, bz);
						float y0 = baseY - 4.0F * sag * t0 * (1.0F - t0);
						float x1 = Mth.lerp(t1, ax, bx);
						float z1 = Mth.lerp(t1, az, bz);
						float y1 = baseY - 4.0F * sag * t1 * (1.0F - t1);

						float[] q00 = { x0, y0 + halfThick, z0 };
						float[] q01 = { x0, y0 - halfThick, z0 };
						float[] q11 = { x1, y1 - halfThick, z1 };
						float[] q10 = { x1, y1 + halfThick, z1 };
						addQuadDouble(vc, pose, q00, q01, q11, q10, 0.0F, 0.0F, 0.05F, 0.05F, r, g, bl, alpha);
					}
				}
			}
		});
	}

	/**
	 * Renders cathedral-scale 3D volumetric diagonal light-beam curtains piercing straight through the 3D cloud hole
	 * down onto the glowing golden sunlit meadow strip.
	 */
	private static void submitGodRays(PoseStack poseStack, SubmitNodeCollector collector, float time) {
		float[][] blueShafts = {
				{ -18.0F, 168.0F, -98.0F, 28.0F, -18.0F, 128.0F, 0.0F },
				{  -2.0F, 188.0F, -70.0F, 32.0F,  -8.0F, 125.0F, 1.1F },
				{  14.0F, 196.0F, -42.0F, 34.0F,   4.0F, 102.0F, 2.2F },
				{  32.0F, 188.0F, -10.0F, 32.0F, -12.0F, 112.0F, 3.3F },
				{  48.0F, 172.0F,  20.0F, 28.0F, -22.0F, 124.0F, 4.4F },
				{  60.0F, 150.0F,  42.0F, 24.0F,  -5.0F, 105.0F, 5.1F }
		};

		float[][] rainbowShafts = {
				{  6.0F, 184.0F, -48.0F, 24.0F,  8.0F, 130.0F, 0.5F },
				{ 20.0F, 196.0F, -24.0F, 28.0F, 16.0F, 148.0F, 1.7F },
				{ 34.0F, 192.0F,  -4.0F, 26.0F,  3.0F, 142.0F, 2.9F },
				{ 46.0F, 176.0F,  14.0F, 24.0F, 10.0F, 128.0F, 4.1F }
		};

		collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(GODRAY_BLUE), (pose, vc) -> {
			for (float[] s : blueShafts) {
				float pulse = 0.90F + 0.10F * Mth.sin(time * 0.025F + s[6]);
				int a = Mth.clamp(Math.round(s[5] * pulse), 20, 210);
				emitBeamCurtain(vc, pose, s[0], s[1], s[2], s[3], s[4], 200, 234, 255, a);
			}
		});

		collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(GODRAY_RAINBOW), (pose, vc) -> {
			for (float[] s : rainbowShafts) {
				float pulse = 0.88F + 0.12F * Mth.sin(time * 0.032F + s[6]);
				int a = Mth.clamp(Math.round(s[5] * pulse), 20, 220);
				emitBeamCurtain(vc, pose, s[0], s[1], s[2], s[3], s[4], 255, 255, 255, a);
			}
		});

		collector.submitCustomGeometry(poseStack, RenderTypes.eyes(GODRAY_BLUE), (pose, vc) -> {
			for (float[] s : blueShafts) {
				float pulse = 0.88F + 0.12F * Mth.sin(time * 0.028F + s[6]);
				int c = Mth.clamp(Math.round(74.0F * pulse), 30, 115);
				emitBeamCurtain(vc, pose, s[0], s[1], s[2], s[3] * 0.88F, s[4] + 3.5F, c, (int) (c * 1.2F), 255, 90);
			}
		});

		collector.submitCustomGeometry(poseStack, RenderTypes.eyes(GODRAY_RAINBOW), (pose, vc) -> {
			for (float[] s : rainbowShafts) {
				float pulse = 0.86F + 0.14F * Mth.sin(time * 0.035F + s[6]);
				int c = Mth.clamp(Math.round(130.0F * pulse), 45, 180);
				emitBeamCurtain(vc, pose, s[0], s[1], s[2], s[3] * 0.88F, s[4] + 6.0F, c, c, c, 120);
			}
		});
	}

	private static void emitBeamCurtain(VertexConsumer vc, PoseStack.Pose pose,
			float topX, float topY, float botX, float halfW, float zOff, int r, int g, int b, int a) {
		float topZ = HOLE_CZ + zOff * 0.55F;
		float botZ = zOff;
		float topW = halfW * 0.78F;
		float botW = halfW * 1.24F;
		float botY = -0.8F;

		float[] p00 = { topX - topW, topY, topZ };
		float[] p01 = { botX - botW, botY, botZ };
		float[] p11 = { botX + botW, botY, botZ };
		float[] p10 = { topX + topW, topY, topZ };
		addQuadDouble(vc, pose, p00, p01, p11, p10, 0.0F, 0.0F, 1.0F, 1.0F, r, g, b, a);
	}

	private static void addQuadDouble(VertexConsumer vc, PoseStack.Pose pose,
			float[] p00, float[] p01, float[] p11, float[] p10,
			float u0, float v0, float u1, float v1, int r, int g, int b, int a) {
		addVert(vc, pose, p00[0], p00[1], p00[2], u0, v0, r, g, b, a);
		addVert(vc, pose, p01[0], p01[1], p01[2], u0, v1, r, g, b, a);
		addVert(vc, pose, p11[0], p11[1], p11[2], u1, v1, r, g, b, a);
		addVert(vc, pose, p10[0], p10[1], p10[2], u1, v0, r, g, b, a);

		addVert(vc, pose, p10[0], p10[1], p10[2], u1, v0, r, g, b, a);
		addVert(vc, pose, p11[0], p11[1], p11[2], u1, v1, r, g, b, a);
		addVert(vc, pose, p01[0], p01[1], p01[2], u0, v1, r, g, b, a);
		addVert(vc, pose, p00[0], p00[1], p00[2], u0, v0, r, g, b, a);
	}

	private static void addVert(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z,
			float u, float v, int r, int g, int b, int a) {
		vc.addVertex(pose, x, y, z)
				.setColor(r, g, b, a)
				.setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(FULL_BRIGHT)
				.setNormal(pose, 0.0F, 0.0F, 1.0F);
	}

	public static final class State extends EntityRenderState {
		float time;
		double entityX;
		double entityY;
		double entityZ;
	}
}
