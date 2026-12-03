package dev.noclip.backrooms.monsters.shadowsecretary;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.noclip.backrooms.BackroomsMod;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/**
 * Loads and skins the smooth 3-block-tall Shadow Secretary mesh (`shadow_secretary_mesh.bin`)
 * and its skeletal animation clips (`shadow_secretary_anims.json`; the affection clips come from
 * `tools/shadow_secretary_affection.py`), supporting real-time crossfade
 * blending and live head/neck gaze tracking without boxy cube quantization.
 */
public final class ShadowSecretaryMesh {
	private static final String MESH_RES = "/assets/" + BackroomsMod.MOD_ID + "/monsters/shadow_secretary_mesh.bin";
	private static final String ANIM_RES = "/assets/" + BackroomsMod.MOD_ID + "/monsters/shadow_secretary_anims.json";

	private static ShadowSecretaryMesh instance;

	public final int boneCount;
	public final String[] boneNames;
	private final int neckIdx;
	private final int headIdx;
	private final int handLIdx;
	private final int handRIdx;
	private final float[] restHx, restHy, restHz;

	public final int vertCount;
	private final float[] px, py, pz;
	private final float[] nx, ny, nz;
	private final float[] u, v;
	private final int[] b0, b1, b2, b3;
	private final float[] w0, w1, w2, w3;

	public final int[] bodyTris;
	public final int[] eyeTris;
	private final Map<String, Clip> clips;

	// Render-thread scratch buffers (zero per-frame heap allocation)
	private final float[] poseHx, poseHy, poseHz;
	private final float[] poseQx, poseQy, poseQz, poseQw;
	private final float[] tmpHx, tmpHy, tmpHz;
	private final float[] tmpQx, tmpQy, tmpQz, tmpQw;
	private final float[] mat12; // 12 floats per bone: [r00,r01,r02,tx, r10,r11,r12,ty, r20,r21,r22,tz]
	private final float[] outPx, outPy, outPz;
	private final float[] outNx, outNy, outNz;

	private ShadowSecretaryMesh(int boneCount, String[] boneNames, float[] restHx, float[] restHy, float[] restHz,
			int vertCount, float[] px, float[] py, float[] pz, float[] nx, float[] ny, float[] nz,
			float[] u, float[] v, int[] b0, int[] b1, int[] b2, int[] b3,
			float[] w0, float[] w1, float[] w2, float[] w3,
			int[] bodyTris, int[] eyeTris, Map<String, Clip> clips) {
		this.boneCount = boneCount;
		this.boneNames = boneNames;
		this.restHx = restHx;
		this.restHy = restHy;
		this.restHz = restHz;
		int foundNeck = -1, foundHead = -1;
		for (int i = 0; i < boneCount; i++) {
			if ("Neck".equals(boneNames[i])) foundNeck = i;
			else if ("Head".equals(boneNames[i])) foundHead = i;
		}
		this.neckIdx = foundNeck;
		this.headIdx = foundHead;
		this.handLIdx = java.util.Arrays.asList(boneNames).indexOf("Hand_L");
		this.handRIdx = java.util.Arrays.asList(boneNames).indexOf("Hand_R");

		this.vertCount = vertCount;
		this.px = px; this.py = py; this.pz = pz;
		this.nx = nx; this.ny = ny; this.nz = nz;
		this.u = u; this.v = v;
		this.b0 = b0; this.b1 = b1; this.b2 = b2; this.b3 = b3;
		this.w0 = w0; this.w1 = w1; this.w2 = w2; this.w3 = w3;
		this.bodyTris = bodyTris;
		this.eyeTris = eyeTris;
		this.clips = clips;

		this.poseHx = new float[boneCount]; this.poseHy = new float[boneCount]; this.poseHz = new float[boneCount];
		this.poseQx = new float[boneCount]; this.poseQy = new float[boneCount]; this.poseQz = new float[boneCount]; this.poseQw = new float[boneCount];
		this.tmpHx = new float[boneCount];  this.tmpHy = new float[boneCount];  this.tmpHz = new float[boneCount];
		this.tmpQx = new float[boneCount];  this.tmpQy = new float[boneCount];  this.tmpQz = new float[boneCount];  this.tmpQw = new float[boneCount];
		this.mat12 = new float[boneCount * 12];
		this.outPx = new float[vertCount]; this.outPy = new float[vertCount]; this.outPz = new float[vertCount];
		this.outNx = new float[vertCount]; this.outNy = new float[vertCount]; this.outNz = new float[vertCount];
	}

	public static synchronized ShadowSecretaryMesh get() {
		if (instance == null) {
			instance = loadFromResources();
		}
		return instance;
	}

	public static ShadowSecretaryMesh loadFromResources() {
		try (InputStream mStream = ShadowSecretaryMesh.class.getResourceAsStream(MESH_RES);
			 InputStream aStream = ShadowSecretaryMesh.class.getResourceAsStream(ANIM_RES)) {
			if (mStream == null || aStream == null) {
				throw new IllegalStateException("Missing Shadow Secretary resources: " + MESH_RES + " / " + ANIM_RES);
			}
			DataInputStream in = new DataInputStream(new BufferedInputStream(mStream));
			byte[] magic = new byte[4];
			in.readFully(magic);
			if (magic[0] != 'S' || magic[1] != 'S' || magic[2] != 'K' || magic[3] != 'M') {
				throw new IllegalStateException("Invalid magic in " + MESH_RES);
			}
			int version = in.readInt();
			if (version != 1) throw new IllegalStateException("Unsupported version: " + version);

			int boneCount = in.readInt();
			String[] boneNames = new String[boneCount];
			float[] restHx = new float[boneCount], restHy = new float[boneCount], restHz = new float[boneCount];
			for (int i = 0; i < boneCount; i++) {
				int nameLen = in.readUnsignedShort();
				byte[] nb = new byte[nameLen];
				in.readFully(nb);
				boneNames[i] = new String(nb, StandardCharsets.UTF_8);
				restHx[i] = in.readFloat();
				restHy[i] = in.readFloat();
				restHz[i] = in.readFloat();
			}

			int vertCount = in.readInt();
			float[] px = new float[vertCount], py = new float[vertCount], pz = new float[vertCount];
			float[] nx = new float[vertCount], ny = new float[vertCount], nz = new float[vertCount];
			float[] u = new float[vertCount], v = new float[vertCount];
			int[] b0 = new int[vertCount], b1 = new int[vertCount], b2 = new int[vertCount], b3 = new int[vertCount];
			float[] w0 = new float[vertCount], w1 = new float[vertCount], w2 = new float[vertCount], w3 = new float[vertCount];

			for (int i = 0; i < vertCount; i++) {
				px[i] = in.readFloat(); py[i] = in.readFloat(); pz[i] = in.readFloat();
				nx[i] = in.readFloat(); ny[i] = in.readFloat(); nz[i] = in.readFloat();
				u[i] = in.readFloat();  v[i] = in.readFloat();
				b0[i] = in.readUnsignedByte(); b1[i] = in.readUnsignedByte();
				b2[i] = in.readUnsignedByte(); b3[i] = in.readUnsignedByte();
				w0[i] = in.readFloat(); w1[i] = in.readFloat(); w2[i] = in.readFloat(); w3[i] = in.readFloat();
			}

			int bodyIdxCount = in.readInt();
			int[] bodyTris = new int[bodyIdxCount];
			for (int i = 0; i < bodyIdxCount; i++) bodyTris[i] = in.readUnsignedShort();

			int eyeIdxCount = in.readInt();
			int[] eyeTris = new int[eyeIdxCount];
			for (int i = 0; i < eyeIdxCount; i++) eyeTris[i] = in.readUnsignedShort();

			JsonObject animRoot = JsonParser.parseReader(new InputStreamReader(aStream, StandardCharsets.UTF_8)).getAsJsonObject();
			JsonObject clipsObj = animRoot.getAsJsonObject("clips");
			Map<String, Clip> clips = new HashMap<>();
			for (Map.Entry<String, JsonElement> entry : clipsObj.entrySet()) {
				clips.put(entry.getKey(), new Clip(entry.getValue().getAsJsonObject(), boneCount));
			}

			return new ShadowSecretaryMesh(boneCount, boneNames, restHx, restHy, restHz,
					vertCount, px, py, pz, nx, ny, nz, u, v, b0, b1, b2, b3, w0, w1, w2, w3,
					bodyTris, eyeTris, clips);
		} catch (IOException e) {
			throw new IllegalStateException("Failed to read Shadow Secretary rig", e);
		}
	}

	private Object lastEvaluatedState;

	public boolean hasClip(String name) {
		return clips.containsKey(name);
	}

	public void ensureEvaluated(ShadowSecretaryRenderer.State state) {
		if (lastEvaluatedState != state) {
			evaluateAndSkin(state);
			lastEvaluatedState = state;
		}
	}

	public void invalidateFrameCache() {
		lastEvaluatedState = null;
	}

	public void evaluateAndSkin(ShadowSecretaryRenderer.State state) {
		float timeSec = state.ageInTicks / 20.0F;
		Clip idle = clips.get("idle_observe");
		idle.sample(timeSec, poseHx, poseHy, poseHz, poseQx, poseQy, poseQz, poseQw);

		float walkWeight = Mth.clamp(state.walkSpeed * 3.2F, 0.0F, 1.0F);
		if (walkWeight > 0.01F && !state.ducking) {
			Clip walk = clips.get("walk_graceful");
			walk.sample(state.walkPos * 0.24F, tmpHx, tmpHy, tmpHz, tmpQx, tmpQy, tmpQz, tmpQw);
			blendPose(walkWeight);
		}

		float gazeScale = 1.0F;
		if (state.holding) {
			gazeScale = 0.22F;
			float liftMs = state.pickupLift.isStarted() ? state.pickupLift.getTimeInMillis(state.ageInTicks) : 1200.0F;
			Clip liftClip = clips.get("pickup_lift");
			float liftLenMs = liftClip != null ? liftClip.lengthSec * 1000.0F : 960.0F;
			if (liftClip != null && liftMs < liftLenMs) {
				liftClip.sampleClamped(liftMs / 1000.0F, tmpHx, tmpHy, tmpHz, tmpQx, tmpQy, tmpQz, tmpQw);
				blendPose(Mth.clamp(liftMs / 140.0F, 0.0F, 1.0F));
			} else {
				Clip holdClip = clips.getOrDefault("pickup_hold_pat", clips.get("pickup_hold"));
				if (holdClip != null) {
					float holdSec = Math.max(0.0F, (liftMs - liftLenMs) / 1000.0F);
					holdClip.sample(holdSec, poseHx, poseHy, poseHz, poseQx, poseQy, poseQz, poseQw);
				}
				Clip carry = clips.get("carry_walk");
				if (carry != null && walkWeight > 0.01F) {
					carry.sample(state.walkPos * 0.24F, tmpHx, tmpHy, tmpHz, tmpQx, tmpQy, tmpQz, tmpQw);
					blendPose(walkWeight);
				}
			}
		} else if (state.ducking) {
			gazeScale = 0.35F;
			float duckMs = state.duckEnter.isStarted() ? state.duckEnter.getTimeInMillis(state.ageInTicks) : 1000.0F;
			if (duckMs < 720.0F) {
				Clip duckFull = clips.get("duck_doorway");
				float sec = (duckMs / 1000.0F);
				duckFull.sampleClamped(sec, tmpHx, tmpHy, tmpHz, tmpQx, tmpQy, tmpQz, tmpQw);
				blendPose(Mth.clamp(duckMs / 240.0F, 0.0F, 1.0F));
			} else {
				Clip duckLoop = clips.get("duck_walk_loop");
				float loopSec = walkWeight > 0.05F ? (state.walkPos * 0.26F) : 0.0F;
				duckLoop.sample(loopSec, poseHx, poseHy, poseHz, poseQx, poseQy, poseQz, poseQw);
			}
		} else {
			gazeScale = applyOneShotIfActive(state.lean, state.ageInTicks, "curious_lean", 220.0F, 300.0F, gazeScale, 0.25F);
			gazeScale = applyOneShotIfActive(state.wave, state.ageInTicks, "gentle_wave", 180.0F, 240.0F, gazeScale, 0.55F);
			gazeScale = applyOneShotIfActive(state.crouch, state.ageInTicks, "crouch_inspect", 220.0F, 300.0F, gazeScale, 0.45F);
			gazeScale = applyOneShotIfActive(state.pat, state.ageInTicks, "head_pat", 240.0F, 300.0F, gazeScale, 0.3F);
			gazeScale = applyOneShotIfActive(state.cheek, state.ageInTicks, "cheek_touch", 240.0F, 300.0F, gazeScale, 0.3F);
			gazeScale = applyHeldIfActive(state.hug, state.hugRelease, state.ageInTicks, "back_hug", 500.0F, 450.0F, gazeScale, 0.1F);
			gazeScale = applyHeldIfActive(state.gift, state.giftRelease, state.ageInTicks, "gift_offer", 200.0F, 900.0F, gazeScale, 0.35F);
		}

		// Live head & neck gaze tracking toward nearby observer
		float yawRad = -Mth.clamp(state.headYaw, -55.0F, 55.0F) * Mth.DEG_TO_RAD * gazeScale;
		float pitchRad = Mth.clamp(state.headPitch, -32.0F, 32.0F) * Mth.DEG_TO_RAD * gazeScale;
		if ((Math.abs(yawRad) > 0.002F || Math.abs(pitchRad) > 0.002F) && neckIdx >= 0 && headIdx >= 0) {
			applyExtraLookRotation(yawRad, pitchRad);
		}

		// Build 3x4 affine skinning matrices and transform vertices
		for (int b = 0; b < boneCount; b++) {
			float qx = poseQx[b], qy = poseQy[b], qz = poseQz[b], qw = poseQw[b];
			float xx = qx * qx, yy = qy * qy, zz = qz * qz;
			float xy = qx * qy, xz = qx * qz, yz = qy * qz;
			float wx = qw * qx, wy = qw * qy, wz = qw * qz;

			float r00 = 1.0F - 2.0F * (yy + zz);
			float r01 = 2.0F * (xy - wz);
			float r02 = 2.0F * (xz + wy);
			float r10 = 2.0F * (xy + wz);
			float r11 = 1.0F - 2.0F * (xx + zz);
			float r12 = 2.0F * (yz - wx);
			float r20 = 2.0F * (xz - wy);
			float r21 = 2.0F * (yz + wx);
			float r22 = 1.0F - 2.0F * (xx + yy);

			float rhx = restHx[b], rhy = restHy[b], rhz = restHz[b];
			int o = b * 12;
			mat12[o]     = r00; mat12[o + 1] = r01; mat12[o + 2]  = r02;
			mat12[o + 3] = poseHx[b] - (r00 * rhx + r01 * rhy + r02 * rhz);
			mat12[o + 4] = r10; mat12[o + 5] = r11; mat12[o + 6]  = r12;
			mat12[o + 7] = poseHy[b] - (r10 * rhx + r11 * rhy + r12 * rhz);
			mat12[o + 8] = r20; mat12[o + 9] = r21; mat12[o + 10] = r22;
			mat12[o + 11] = poseHz[b] - (r20 * rhx + r21 * rhy + r22 * rhz);
		}

		for (int i = 0; i < vertCount; i++) {
			float vx = px[i], vy = py[i], vz = pz[i];
			float vnx = nx[i], vny = ny[i], vnz = nz[i];

			int o0 = b0[i] * 12; float wt0 = w0[i];
			float sx = wt0 * (mat12[o0] * vx + mat12[o0 + 1] * vy + mat12[o0 + 2] * vz + mat12[o0 + 3]);
			float sy = wt0 * (mat12[o0 + 4] * vx + mat12[o0 + 5] * vy + mat12[o0 + 6] * vz + mat12[o0 + 7]);
			float sz = wt0 * (mat12[o0 + 8] * vx + mat12[o0 + 9] * vy + mat12[o0 + 10] * vz + mat12[o0 + 11]);
			float snx = wt0 * (mat12[o0] * vnx + mat12[o0 + 1] * vny + mat12[o0 + 2] * vnz);
			float sny = wt0 * (mat12[o0 + 4] * vnx + mat12[o0 + 5] * vny + mat12[o0 + 6] * vnz);
			float snz = wt0 * (mat12[o0 + 8] * vnx + mat12[o0 + 9] * vny + mat12[o0 + 10] * vnz);

			float wt1 = w1[i];
			if (wt1 > 0.0F) {
				int o1 = b1[i] * 12;
				sx += wt1 * (mat12[o1] * vx + mat12[o1 + 1] * vy + mat12[o1 + 2] * vz + mat12[o1 + 3]);
				sy += wt1 * (mat12[o1 + 4] * vx + mat12[o1 + 5] * vy + mat12[o1 + 6] * vz + mat12[o1 + 7]);
				sz += wt1 * (mat12[o1 + 8] * vx + mat12[o1 + 9] * vy + mat12[o1 + 10] * vz + mat12[o1 + 11]);
				snx += wt1 * (mat12[o1] * vnx + mat12[o1 + 1] * vny + mat12[o1 + 2] * vnz);
				sny += wt1 * (mat12[o1 + 4] * vnx + mat12[o1 + 5] * vny + mat12[o1 + 6] * vnz);
				snz += wt1 * (mat12[o1 + 8] * vnx + mat12[o1 + 9] * vny + mat12[o1 + 10] * vnz);

				float wt2 = w2[i];
				if (wt2 > 0.0F) {
					int o2 = b2[i] * 12;
					sx += wt2 * (mat12[o2] * vx + mat12[o2 + 1] * vy + mat12[o2 + 2] * vz + mat12[o2 + 3]);
					sy += wt2 * (mat12[o2 + 4] * vx + mat12[o2 + 5] * vy + mat12[o2 + 6] * vz + mat12[o2 + 7]);
					sz += wt2 * (mat12[o2 + 8] * vx + mat12[o2 + 9] * vy + mat12[o2 + 10] * vz + mat12[o2 + 11]);
					snx += wt2 * (mat12[o2] * vnx + mat12[o2 + 1] * vny + mat12[o2 + 2] * vnz);
					sny += wt2 * (mat12[o2 + 4] * vnx + mat12[o2 + 5] * vny + mat12[o2 + 6] * vnz);
					snz += wt2 * (mat12[o2 + 8] * vnx + mat12[o2 + 9] * vny + mat12[o2 + 10] * vnz);

					float wt3 = w3[i];
					if (wt3 > 0.0F) {
						int o3 = b3[i] * 12;
						sx += wt3 * (mat12[o3] * vx + mat12[o3 + 1] * vy + mat12[o3 + 2] * vz + mat12[o3 + 3]);
						sy += wt3 * (mat12[o3 + 4] * vx + mat12[o3 + 5] * vy + mat12[o3 + 6] * vz + mat12[o3 + 7]);
						sz += wt3 * (mat12[o3 + 8] * vx + mat12[o3 + 9] * vy + mat12[o3 + 10] * vz + mat12[o3 + 11]);
						snx += wt3 * (mat12[o3] * vnx + mat12[o3 + 1] * vny + mat12[o3 + 2] * vnz);
						sny += wt3 * (mat12[o3 + 4] * vnx + mat12[o3 + 5] * vny + mat12[o3 + 6] * vnz);
						snz += wt3 * (mat12[o3 + 8] * vnx + mat12[o3 + 9] * vny + mat12[o3 + 10] * vnz);
					}
				}
			}

			float nLen = Mth.sqrt(snx * snx + sny * sny + snz * snz);
			if (nLen > 1.0E-5F) {
				float inv = 1.0F / nLen;
				snx *= inv; sny *= inv; snz *= inv;
			}
			outPx[i] = sx; outPy[i] = sy; outPz[i] = sz;
			outNx[i] = snx; outNy[i] = sny; outNz[i] = snz;
		}
	}

	private float applyOneShotIfActive(net.minecraft.world.entity.AnimationState animState, float ageInTicks,
			String clipName, float fadeInMs, float fadeOutMs, float curGaze, float targetGaze) {
		if (!animState.isStarted()) return curGaze;
		Clip clip = clips.get(clipName);
		if (clip == null) return curGaze;
		float ms = animState.getTimeInMillis(ageInTicks);
		float lenMs = clip.lengthSec * 1000.0F;
		if (ms >= lenMs) return curGaze;
		float weight = Math.min(Math.min(ms / fadeInMs, (lenMs - ms) / fadeOutMs), 1.0F);
		weight = Mth.clamp(weight, 0.0F, 1.0F);
		clip.sampleClamped(ms / 1000.0F, tmpHx, tmpHy, tmpHz, tmpQx, tmpQy, tmpQz, tmpQw);
		blendPose(weight);
		return Mth.lerp(weight, curGaze, targetGaze);
	}

	/** A clip that stays on while its synced state lasts (looping, or holding its last frame), then fades out. */
	private float applyHeldIfActive(net.minecraft.world.entity.AnimationState on, net.minecraft.world.entity.AnimationState off,
			float ageInTicks, String clipName, float fadeInMs, float fadeOutMs, float curGaze, float targetGaze) {
		Clip clip = clips.get(clipName);
		if (clip == null) return curGaze;
		float weight;
		if (on.isStarted()) {
			float ms = on.getTimeInMillis(ageInTicks);
			weight = Math.min(ms / fadeInMs, 1.0F);
			clip.sample(ms / 1000.0F, tmpHx, tmpHy, tmpHz, tmpQx, tmpQy, tmpQz, tmpQw);
		} else if (off.isStarted()) {
			float ms = off.getTimeInMillis(ageInTicks);
			if (ms >= fadeOutMs) return curGaze;
			weight = 1.0F - ms / fadeOutMs;
			clip.sample(clip.loop ? 0.0F : clip.lengthSec, tmpHx, tmpHy, tmpHz, tmpQx, tmpQy, tmpQz, tmpQw);
		} else {
			return curGaze;
		}
		blendPose(Mth.clamp(weight, 0.0F, 1.0F));
		return Mth.lerp(weight, curGaze, targetGaze);
	}

	/** Model-space point between her (posed) hands, a little in front of the palms; valid after evaluation. */
	public void giftAnchor(float[] out) {
		out[0] = (poseHx[handLIdx] + poseHx[handRIdx]) * 0.5F;
		out[1] = (poseHy[handLIdx] + poseHy[handRIdx]) * 0.5F + 0.04F;
		out[2] = (poseHz[handLIdx] + poseHz[handRIdx]) * 0.5F + 0.12F;
	}

	private void blendPose(float weight) {
		float inv = 1.0F - weight;
		for (int b = 0; b < boneCount; b++) {
			poseHx[b] = poseHx[b] * inv + tmpHx[b] * weight;
			poseHy[b] = poseHy[b] * inv + tmpHy[b] * weight;
			poseHz[b] = poseHz[b] * inv + tmpHz[b] * weight;

			float tx = tmpQx[b], ty = tmpQy[b], tz = tmpQz[b], tw = tmpQw[b];
			if (poseQx[b] * tx + poseQy[b] * ty + poseQz[b] * tz + poseQw[b] * tw < 0.0F) {
				tx = -tx; ty = -ty; tz = -tz; tw = -tw;
			}
			float qx = poseQx[b] * inv + tx * weight;
			float qy = poseQy[b] * inv + ty * weight;
			float qz = poseQz[b] * inv + tz * weight;
			float qw = poseQw[b] * inv + tw * weight;
			float len = Mth.sqrt(qx * qx + qy * qy + qz * qz + qw * qw);
			if (len > 1.0E-6F) {
				float rl = 1.0F / len;
				poseQx[b] = qx * rl; poseQy[b] = qy * rl; poseQz[b] = qz * rl; poseQw[b] = qw * rl;
			}
		}
	}

	private void applyExtraLookRotation(float yawRad, float pitchRad) {
		// Neck takes 35% of gaze, Head takes 85% total gaze while shifting Head pivot along rotated Neck segment
		float[] qNeck = eulerYawPitchQuat(yawRad * 0.35F, pitchRad * 0.35F);
		float[] qHead = eulerYawPitchQuat(yawRad * 0.85F, pitchRad * 0.85F);

		float dx = poseHx[headIdx] - poseHx[neckIdx];
		float dy = poseHy[headIdx] - poseHy[neckIdx];
		float dz = poseHz[headIdx] - poseHz[neckIdx];
		float[] rotD = rotateVecByQuat(qNeck, dx, dy, dz);
		poseHx[headIdx] = poseHx[neckIdx] + rotD[0];
		poseHy[headIdx] = poseHy[neckIdx] + rotD[1];
		poseHz[headIdx] = poseHz[neckIdx] + rotD[2];

		mulQuatInPlace(neckIdx, qNeck);
		mulQuatInPlace(headIdx, qHead);
	}

	private static float[] eulerYawPitchQuat(float yawY, float pitchX) {
		float cy = Mth.cos(yawY * 0.5F), sy = Mth.sin(yawY * 0.5F);
		float cx = Mth.cos(pitchX * 0.5F), sx = Mth.sin(pitchX * 0.5F);
		// Q = Q_y(yaw) * Q_x(pitch)
		return new float[] {
				cy * sx,
				sy * cx,
				-sy * sx,
				cy * cx
		};
	}

	private static float[] rotateVecByQuat(float[] q, float vx, float vy, float vz) {
		float qx = q[0], qy = q[1], qz = q[2], qw = q[3];
		float tx = 2.0F * (qy * vz - qz * vy);
		float ty = 2.0F * (qz * vx - qx * vz);
		float tz = 2.0F * (qx * vy - qy * vx);
		return new float[] {
				vx + qw * tx + (qy * tz - qz * ty),
				vy + qw * ty + (qz * tx - qx * tz),
				vz + qw * tz + (qx * ty - qy * tx)
		};
	}

	private void mulQuatInPlace(int b, float[] leftQ) {
		float ax = leftQ[0], ay = leftQ[1], az = leftQ[2], aw = leftQ[3];
		float bx = poseQx[b], by = poseQy[b], bz = poseQz[b], bw = poseQw[b];
		poseQx[b] = aw * bx + ax * bw + ay * bz - az * by;
		poseQy[b] = aw * by - ax * bz + ay * bw + az * bx;
		poseQz[b] = aw * bz + ax * by - ay * bx + az * bw;
		poseQw[b] = aw * bw - ax * bx - ay * by - az * bz;
	}

	public void emitBody(PoseStack.Pose pose, VertexConsumer vc, int light) {
		emitTriangles(pose, vc, bodyTris, light);
	}

	public void emitEyes(PoseStack.Pose pose, VertexConsumer vc, int light) {
		emitTriangles(pose, vc, eyeTris, light);
	}

	private void emitTriangles(PoseStack.Pose pose, VertexConsumer vc, int[] tris, int light) {
		// Entity render types draw quads (4 corners per face); send each triangle with its 3rd corner repeated
		for (int i = 0; i < tris.length; i += 3) {
			int i0 = tris[i], i1 = tris[i + 1], i2 = tris[i + 2];
			emitCorner(pose, vc, i0, light);
			emitCorner(pose, vc, i1, light);
			emitCorner(pose, vc, i2, light);
			emitCorner(pose, vc, i2, light);
		}
	}

	private void emitCorner(PoseStack.Pose pose, VertexConsumer vc, int vi, int light) {
		vc.addVertex(pose, outPx[vi], outPy[vi], outPz[vi])
				.setColor(255, 255, 255, 255)
				.setUv(u[vi], v[vi])
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(light)
				.setNormal(pose, outNx[vi], outNy[vi], outNz[vi]);
	}

	private static final class Clip {
		final boolean loop;
		final float lengthSec;
		final float[] times;
		final float[][] hx, hy, hz;
		final float[][] qx, qy, qz, qw;

		Clip(JsonObject obj, int boneCount) {
			this.loop = obj.get("loop").getAsBoolean();
			this.lengthSec = Math.max(0.001F, obj.get("length").getAsFloat());
			JsonArray frames = obj.getAsJsonArray("frames");
			int n = frames.size();
			this.times = new float[n];
			this.hx = new float[n][boneCount]; this.hy = new float[n][boneCount]; this.hz = new float[n][boneCount];
			this.qx = new float[n][boneCount]; this.qy = new float[n][boneCount];
			this.qz = new float[n][boneCount]; this.qw = new float[n][boneCount];

			for (int f = 0; f < n; f++) {
				JsonObject fo = frames.get(f).getAsJsonObject();
				times[f] = fo.get("t").getAsFloat();
				JsonArray ha = fo.getAsJsonArray("h");
				JsonArray qa = fo.getAsJsonArray("q");
				for (int b = 0; b < boneCount; b++) {
					JsonArray hb = ha.get(b).getAsJsonArray();
					hx[f][b] = hb.get(0).getAsFloat();
					hy[f][b] = hb.get(1).getAsFloat();
					hz[f][b] = hb.get(2).getAsFloat();
					JsonArray qb = qa.get(b).getAsJsonArray();
					qx[f][b] = qb.get(0).getAsFloat();
					qy[f][b] = qb.get(1).getAsFloat();
					qz[f][b] = qb.get(2).getAsFloat();
					qw[f][b] = qb.get(3).getAsFloat();
				}
			}
		}

		void sample(float sec, float[] oHx, float[] oHy, float[] oHz,
				float[] oQx, float[] oQy, float[] oQz, float[] oQw) {
			float t = loop ? (sec % lengthSec + lengthSec) % lengthSec : Mth.clamp(sec, 0.0F, lengthSec);
			sampleClamped(t, oHx, oHy, oHz, oQx, oQy, oQz, oQw);
		}

		void sampleClamped(float t, float[] oHx, float[] oHy, float[] oHz,
				float[] oQx, float[] oQy, float[] oQz, float[] oQw) {
			int n = times.length;
			if (t <= times[0] || n == 1) {
				System.arraycopy(hx[0], 0, oHx, 0, oHx.length);
				System.arraycopy(hy[0], 0, oHy, 0, oHy.length);
				System.arraycopy(hz[0], 0, oHz, 0, oHz.length);
				System.arraycopy(qx[0], 0, oQx, 0, oQx.length);
				System.arraycopy(qy[0], 0, oQy, 0, oQy.length);
				System.arraycopy(qz[0], 0, oQz, 0, oQz.length);
				System.arraycopy(qw[0], 0, oQw, 0, oQw.length);
				return;
			}
			if (t >= times[n - 1]) {
				int last = n - 1;
				System.arraycopy(hx[last], 0, oHx, 0, oHx.length);
				System.arraycopy(hy[last], 0, oHy, 0, oHy.length);
				System.arraycopy(hz[last], 0, oHz, 0, oHz.length);
				System.arraycopy(qx[last], 0, oQx, 0, oQx.length);
				System.arraycopy(qy[last], 0, oQy, 0, oQy.length);
				System.arraycopy(qz[last], 0, oQz, 0, oQz.length);
				System.arraycopy(qw[last], 0, oQw, 0, oQw.length);
				return;
			}
			int k = 0;
			while (k + 1 < n && times[k + 1] < t) k++;
			float span = Math.max(1.0E-5F, times[k + 1] - times[k]);
			float a = (t - times[k]) / span;
			float ia = 1.0F - a;

			int bc = oHx.length;
			for (int b = 0; b < bc; b++) {
				oHx[b] = hx[k][b] * ia + hx[k + 1][b] * a;
				oHy[b] = hy[k][b] * ia + hy[k + 1][b] * a;
				oHz[b] = hz[k][b] * ia + hz[k + 1][b] * a;

				float bx = qx[k + 1][b], by = qy[k + 1][b], bz = qz[k + 1][b], bw = qw[k + 1][b];
				if (qx[k][b] * bx + qy[k][b] * by + qz[k][b] * bz + qw[k][b] * bw < 0.0F) {
					bx = -bx; by = -by; bz = -bz; bw = -bw;
				}
				float rx = qx[k][b] * ia + bx * a;
				float ry = qy[k][b] * ia + by * a;
				float rz = qz[k][b] * ia + bz * a;
				float rw = qw[k][b] * ia + bw * a;
				float len = Mth.sqrt(rx * rx + ry * ry + rz * rz + rw * rw);
				if (len > 1.0E-6F) {
					float rl = 1.0F / len;
					rx *= rl; ry *= rl; rz *= rl; rw *= rl;
				}
				oQx[b] = rx; oQy[b] = ry; oQz[b] = rz; oQw[b] = rw;
			}
		}
	}
}
