package dev.noclip.backrooms.monsters.thingoflevel7;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.noclip.backrooms.BackroomsMod;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/**
 * Loads and skins the 116-block-long Meshy-sculpted Thing of Level 7 mesh ({@code thing_of_level7_mesh.bin})
 * with a 26-bone hierarchical rig (Head, Jaw, Lure, and 23 path-following spine segments {@code Seg_0..Seg_22}).
 *
 * <p>Uses a twist-free parallel-transport frame along the entity's 3D swim trail so turns and dives travel
 * smoothly down the 116-block body without tail-whipping, layered with turn banking and five dedicated
 * behavior animations (patrol, circle, roar, charge/lured, and recoil-lunge bite).
 */
public final class ThingOfLevel7Mesh {
	private static final String MESH_RES = "/assets/" + BackroomsMod.MOD_ID + "/monsters/thing_of_level7_mesh.bin";
	private static final float BITE_LEN_SEC = 0.85F;

	private static ThingOfLevel7Mesh instance;

	public final int boneCount;
	public final String[] boneNames;
	private final int[] boneParent;
	private final float[] restHx, restHy, restHz;

	public final int vertCount;
	private final float[] px, py, pz;
	private final float[] nx, ny, nz;
	private final float[] u, v;
	private final int[] b0, b1, b2, b3;
	private final float[] w0, w1, w2, w3;

	public final int[] bodyTris;
	public final int[] glowTris;

	// Render-thread scratch buffers (zero per-frame heap allocation)
	private final float[] worldR;  // 9 floats per bone (3x3 row-major)
	private final float[] worldPx, worldPy, worldPz;
	private final float[] mat12;   // 12 floats per bone (3x4 affine skinning matrix)
	private final float[] outPx, outPy, outPz;
	private final float[] outNx, outNy, outNz;

	private Object lastEvaluatedState;

	private ThingOfLevel7Mesh(int boneCount, String[] boneNames, int[] boneParent,
			float[] restHx, float[] restHy, float[] restHz,
			int vertCount, float[] px, float[] py, float[] pz,
			float[] nx, float[] ny, float[] nz, float[] u, float[] v,
			int[] b0, int[] b1, int[] b2, int[] b3,
			float[] w0, float[] w1, float[] w2, float[] w3,
			int[] bodyTris, int[] glowTris) {
		this.boneCount = boneCount;
		this.boneNames = boneNames;
		this.boneParent = boneParent;
		this.restHx = restHx;
		this.restHy = restHy;
		this.restHz = restHz;

		this.vertCount = vertCount;
		this.px = px; this.py = py; this.pz = pz;
		this.nx = nx; this.ny = ny; this.nz = nz;
		this.u = u; this.v = v;
		this.b0 = b0; this.b1 = b1; this.b2 = b2; this.b3 = b3;
		this.w0 = w0; this.w1 = w1; this.w2 = w2; this.w3 = w3;
		this.bodyTris = bodyTris;
		this.glowTris = glowTris;

		this.worldR = new float[boneCount * 9];
		this.worldPx = new float[boneCount];
		this.worldPy = new float[boneCount];
		this.worldPz = new float[boneCount];
		this.mat12 = new float[boneCount * 12];
		this.outPx = new float[vertCount];
		this.outPy = new float[vertCount];
		this.outPz = new float[vertCount];
		this.outNx = new float[vertCount];
		this.outNy = new float[vertCount];
		this.outNz = new float[vertCount];
	}

	public static synchronized ThingOfLevel7Mesh get() {
		if (instance == null) {
			instance = loadFromResources();
		}
		return instance;
	}

	public static ThingOfLevel7Mesh loadFromResources() {
		try (InputStream mStream = ThingOfLevel7Mesh.class.getResourceAsStream(MESH_RES)) {
			if (mStream == null) {
				throw new IllegalStateException("Missing Thing of Level 7 mesh resource: " + MESH_RES);
			}
			DataInputStream in = new DataInputStream(new BufferedInputStream(mStream));
			byte[] magic = new byte[4];
			in.readFully(magic);
			if (magic[0] != 'T' || magic[1] != 'L' || magic[2] != '7' || magic[3] != 'M') {
				throw new IllegalStateException("Invalid magic in " + MESH_RES);
			}
			int version = in.readInt();
			if (version != 1) throw new IllegalStateException("Unsupported TL7M version: " + version);

			int boneCount = in.readInt();
			String[] boneNames = new String[boneCount];
			int[] boneParent = new int[boneCount];
			float[] restHx = new float[boneCount], restHy = new float[boneCount], restHz = new float[boneCount];
			for (int i = 0; i < boneCount; i++) {
				int nameLen = in.readUnsignedShort();
				byte[] nb = new byte[nameLen];
				in.readFully(nb);
				boneNames[i] = new String(nb, StandardCharsets.UTF_8);
				boneParent[i] = in.readShort();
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

			int glowIdxCount = in.readInt();
			int[] glowTris = new int[glowIdxCount];
			for (int i = 0; i < glowIdxCount; i++) glowTris[i] = in.readUnsignedShort();

			return new ThingOfLevel7Mesh(boneCount, boneNames, boneParent, restHx, restHy, restHz,
					vertCount, px, py, pz, nx, ny, nz, u, v, b0, b1, b2, b3, w0, w1, w2, w3, bodyTris, glowTris);
		} catch (IOException e) {
			throw new IllegalStateException("Failed to read Thing of Level 7 mesh", e);
		}
	}

	public void invalidateFrameCache() {
		lastEvaluatedState = null;
	}

	public void ensureEvaluated(ThingOfLevel7Renderer.State state) {
		if (lastEvaluatedState != state) {
			evaluateAndSkin(state);
			lastEvaluatedState = state;
		}
	}

	private void evaluateAndSkin(ThingOfLevel7Renderer.State state) {
		float timeSec = state.ageInTicks / 20.0F;

		// 1. Dedicated behavior animation parameters (5 modes + recoil-lunge bite)
		float freq, swayAmp, yawAmp, phaseStep, jawPitch, headPitch = 0.0F, headYawAnim = 0.0F;
		float roarTremor = 0.0F, lungeZ = 0.0F;
		switch (state.mode) {
			case CHARGE, LURED -> {
				freq = 3.8F;
				swayAmp = 3.30F;
				yawAmp = 0.14F;
				phaseStep = 0.50F;
				jawPitch = 0.38F + 0.06F * Mth.sin(timeSec * 9.0F);
				headYawAnim = 0.06F * Mth.sin(timeSec * freq);
			}
			case ROAR -> {
				freq = 2.6F;
				swayAmp = 1.90F;
				yawAmp = 0.09F;
				phaseStep = 0.44F;
				jawPitch = 0.48F + 0.05F * Mth.sin(timeSec * 22.0F);
				headPitch = -0.20F + 0.03F * Mth.sin(timeSec * 18.0F);
				roarTremor = 0.32F;
			}
			case CIRCLE -> {
				freq = 2.2F;
				swayAmp = 2.90F;
				yawAmp = 0.11F;
				phaseStep = 0.42F;
				jawPitch = 0.14F + 0.05F * Mth.sin(timeSec * 2.8F);
				headYawAnim = 0.05F * Mth.sin(timeSec * freq);
			}
			default -> {
				// PATROL: slow hypnotic deep-sea undulation + gentle breathing jaw
				freq = 1.25F;
				swayAmp = 2.50F;
				yawAmp = 0.08F;
				phaseStep = 0.36F;
				jawPitch = -0.06F + 0.05F * Mth.sin(timeSec * 1.1F);
				headYawAnim = 0.04F * Mth.sin(timeSec * freq);
			}
		}

		// Overlay one-shot bite: coil-back windup -> explosive lunge + jaw snap -> settle
		if (state.bite.isStarted()) {
			float sec = state.bite.getTimeInMillis(state.ageInTicks) / 1000.0F;
			if (sec >= 0.0F && sec < BITE_LEN_SEC) {
				float p = sec / BITE_LEN_SEC;
				if (p < 0.26F) {
					float k = p / 0.26F;
					float ease = k * k * (3.0F - 2.0F * k);
					jawPitch = Mth.lerp(ease, jawPitch, 0.54F);
					headPitch -= 0.18F * ease;
					lungeZ = -3.2F * ease;
				} else if (p < 0.52F) {
					float k = (p - 0.26F) / 0.26F;
					float snap = k * k;
					jawPitch = Mth.lerp(snap, 0.54F, -0.24F);
					headPitch += Mth.lerp(snap, -0.18F, 0.14F);
					lungeZ = Mth.lerp(snap, -3.2F, 4.8F);
				} else {
					float k = (p - 0.52F) / 0.48F;
					float ease = k * k * (3.0F - 2.0F * k);
					jawPitch = Mth.lerp(ease, -0.24F, jawPitch);
					headPitch = Mth.lerp(ease, 0.14F, headPitch);
					lungeZ = Mth.lerp(ease, 4.8F, 0.0F);
				}
			}
		}

		// 2. Head world frame from entity yaw/pitch + animation offsets
		float bodyYawRad = -state.bodyRot * Mth.DEG_TO_RAD + headYawAnim;
		float bodyPitchRad = state.pitch * Mth.DEG_TO_RAD + headPitch;

		// Estimate head turn curvature from first spine segment for natural head banking
		float hFx = Mth.sin(bodyYawRad) * Mth.cos(bodyPitchRad);
		float hFy = -Mth.sin(bodyPitchRad);
		float hFz = Mth.cos(bodyYawRad) * Mth.cos(bodyPitchRad);
		float seg0DirX = -state.spineX[0], seg0DirZ = -state.spineZ[0];
		float seg0Horiz = Mth.sqrt(seg0DirX * seg0DirX + seg0DirZ * seg0DirZ);
		float headBank = 0.0F;
		if (seg0Horiz > 1.0E-3F) {
			float crossY = (hFx * seg0DirZ - hFz * seg0DirX) / seg0Horiz;
			headBank = Mth.clamp(crossY * 0.55F, -0.35F, 0.35F);
		}

		// Build Head rotation matrix R_head = Ry(bodyYawRad) * Rx(bodyPitchRad) * Rz(headBank)
		setBasisFromEuler(0, bodyYawRad, bodyPitchRad, headBank);
		worldPx[0] = restHx[0] + hFx * lungeZ;
		worldPy[0] = restHy[0] + hFy * lungeZ;
		worldPz[0] = restHz[0] + hFz * lungeZ;
		writeSkinMatrix(0);

		// 3. Jaw (Bone 1) and Lure (Bone 2) inherit Head via hierarchical FK
		applyChildBone(1, 0, 0.0F, jawPitch, 0.0F);
		float lureYaw = 0.22F * Mth.sin(timeSec * freq * 1.15F + 0.8F) + roarTremor * Mth.sin(timeSec * 24.0F);
		float lurePitch = 0.12F * Mth.cos(timeSec * freq * 0.9F) - 0.10F * Mth.clamp(lungeZ * 0.3F, -0.4F, 0.4F);
		applyChildBone(2, 0, lureYaw, lurePitch, 0.0F);

		// 4. Path-following spine (Bones 3..25 = Seg_0..Seg_22) using twist-free parallel transport + banking + S-wave
		int spineCount = Math.min(ThingOfLevel7.SPINE_COUNT, boneCount - 3);
		// Initial parallel-transport frame from Head
		float prevFx = worldR[2], prevFy = worldR[5], prevFz = worldR[8];
		float prevUx = worldR[1], prevUy = worldR[4], prevUz = worldR[7];
		float prevJointX = worldPx[0], prevJointY = worldPy[0], prevJointZ = worldPz[0];

		for (int s = 0; s < spineCount; s++) {
			int b = 3 + s;
			float t = (float) (s + 1) / spineCount;

			// Target position along the real 3D world trail (aligned to head height restHy[b])
			float cx = state.spineX[s];
			float cy = state.spineY[s] + restHy[b];
			float cz = state.spineZ[s];

			// Forward axis points from this segment toward the previous joint (along the path toward the head)
			float fx = prevJointX - cx;
			float fy = prevJointY - cy;
			float fz = prevJointZ - cz;
			float flen = Mth.sqrt(fx * fx + fy * fy + fz * fz);
			if (flen > 1.0E-4F) {
				fx /= flen; fy /= flen; fz /= flen;
			} else {
				fx = prevFx; fy = prevFy; fz = prevFz;
			}

			// Parallel-transport Up vector perpendicular to F (zero gimbal flip on vertical dives)
			float dotUF = prevUx * fx + prevUy * fy + prevUz * fz;
			float ux = prevUx - dotUF * fx;
			float uy = prevUy - dotUF * fy;
			float uz = prevUz - dotUF * fz;
			// Gently bias upright toward world +Y when not diving vertically so belly stays down
			float uprightBias = 0.08F * (1.0F - Math.abs(fy));
			uy += uprightBias;
			float ulen = Mth.sqrt(ux * ux + uy * uy + uz * uz);
			if (ulen > 1.0E-4F) {
				ux /= ulen; uy /= ulen; uz /= ulen;
			} else {
				ux = 0.0F; uy = 1.0F; uz = 0.0F;
			}

			// Right axis X = U x F (matches rest pose: +Y x +Z = +X)
			float xx = uy * fz - uz * fy;
			float xy = uz * fx - ux * fz;
			float xz = ux * fy - uy * fx;
			float xlen = Mth.sqrt(xx * xx + xy * xy + xz * xz);
			if (xlen > 1.0E-4F) {
				xx /= xlen; xy /= xlen; xz /= xlen;
			} else {
				xx = 1.0F; xy = 0.0F; xz = 0.0F;
			}
			// Re-orthogonalize U = F x X
			ux = fy * xz - fz * xy;
			uy = fz * xx - fx * xz;
			uz = fx * xy - fy * xx;

			// Turn banking: lean the colossal body naturally into horizontal turns
			float turnCross = prevFx * fz - prevFz * fx;
			float bank = Mth.clamp(turnCross * 1.4F, -0.45F, 0.45F);

			// Layer mode-specific travelling serpentine wave (grows smoothly from neck to whip tail)
			float waveEnv = 0.18F + 1.15F * t * t;
			float phase = timeSec * freq - (s + 1) * phaseStep;
			float sinW = Mth.sin(phase);
			float cosW = Mth.cos(phase);
			float lateralOff = swayAmp * waveEnv * sinW;
			float verticalOff = (0.28F * swayAmp) * waveEnv * Mth.cos(phase * 0.7F);
			if (roarTremor > 0.0F) {
				lateralOff += roarTremor * (1.0F - 0.5F * t) * Mth.sin(timeSec * 26.0F - s * 0.7F);
			}

			// Apply subtle local yaw/roll modulation around the parallel-transport frame
			float localYaw = yawAmp * waveEnv * cosW;
			float cR = Mth.cos(bank), sR = Mth.sin(bank);
			// Roll X and U around F
			float rx = xx * cR + ux * sR, ry = xy * cR + uy * sR, rz = xz * cR + uz * sR;
			float rux = -xx * sR + ux * cR, ruy = -xy * sR + uy * cR, ruz = -xz * sR + uz * cR;
			// Yaw X and F around rolled U
			float cY = Mth.cos(localYaw), sY = Mth.sin(localYaw);
			float fx2 = fx * cY + rx * sY, fy2 = fy * cY + ry * sY, fz2 = fz * cY + rz * sY;
			float rx2 = rx * cY - fx * sY, ry2 = ry * cY - fy * sY, rz2 = rz * cY - fz * sY;

			int ro = b * 9;
			// Columns of worldR are (X, U, F)
			worldR[ro]     = rx2; worldR[ro + 1] = rux; worldR[ro + 2] = fx2;
			worldR[ro + 3] = ry2; worldR[ro + 4] = ruy; worldR[ro + 5] = fy2;
			worldR[ro + 6] = rz2; worldR[ro + 7] = ruz; worldR[ro + 8] = fz2;

			worldPx[b] = cx + xx * lateralOff + ux * verticalOff;
			worldPy[b] = cy + xy * lateralOff + uy * verticalOff;
			worldPz[b] = cz + xz * lateralOff + uz * verticalOff;
			writeSkinMatrix(b);

			prevFx = fx; prevFy = fy; prevFz = fz;
			prevUx = ux; prevUy = uy; prevUz = uz;
			prevJointX = cx; prevJointY = cy; prevJointZ = cz;
		}

		// 5. Linear blend skinning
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

	private void setBasisFromEuler(int b, float yaw, float pitch, float roll) {
		float cy = Mth.cos(yaw), sy = Mth.sin(yaw);
		float cx = Mth.cos(pitch), sx = Mth.sin(pitch);
		float cz = Mth.cos(roll), sz = Mth.sin(roll);
		// R = Ry(yaw) * Rx(pitch) * Rz(roll)
		float m00 = cy * cz + sy * sx * sz,  m01 = -cy * sz + sy * sx * cz, m02 = sy * cx;
		float m10 = cx * sz,                 m11 = cx * cz,                 m12 = -sx;
		float m20 = -sy * cz + cy * sx * sz, m21 = sy * sz + cy * sx * cz,  m22 = cy * cx;
		int ro = b * 9;
		worldR[ro]     = m00; worldR[ro + 1] = m01; worldR[ro + 2] = m02;
		worldR[ro + 3] = m10; worldR[ro + 4] = m11; worldR[ro + 5] = m12;
		worldR[ro + 6] = m20; worldR[ro + 7] = m21; worldR[ro + 8] = m22;
	}

	private void applyChildBone(int b, int par, float locYaw, float locPitch, float locRoll) {
		float cy = Mth.cos(locYaw), sy = Mth.sin(locYaw);
		float cx = Mth.cos(locPitch), sx = Mth.sin(locPitch);
		float cz = Mth.cos(locRoll), sz = Mth.sin(locRoll);
		float l00 = cy * cz + sy * sx * sz,  l01 = -cy * sz + sy * sx * cz, l02 = sy * cx;
		float l10 = cx * sz,                 l11 = cx * cz,                 l12 = -sx;
		float l20 = -sy * cz + cy * sx * sz, l21 = sy * sz + cy * sx * cz,  l22 = cy * cx;

		int po = par * 9;
		float p00 = worldR[po],     p01 = worldR[po + 1], p02 = worldR[po + 2];
		float p10 = worldR[po + 3], p11 = worldR[po + 4], p12 = worldR[po + 5];
		float p20 = worldR[po + 6], p21 = worldR[po + 7], p22 = worldR[po + 8];

		int ro = b * 9;
		worldR[ro]     = p00 * l00 + p01 * l10 + p02 * l20;
		worldR[ro + 1] = p00 * l01 + p01 * l11 + p02 * l21;
		worldR[ro + 2] = p00 * l02 + p01 * l12 + p02 * l22;
		worldR[ro + 3] = p10 * l00 + p11 * l10 + p12 * l20;
		worldR[ro + 4] = p10 * l01 + p11 * l11 + p12 * l21;
		worldR[ro + 5] = p10 * l02 + p11 * l12 + p12 * l22;
		worldR[ro + 6] = p20 * l00 + p21 * l10 + p22 * l20;
		worldR[ro + 7] = p20 * l01 + p21 * l11 + p22 * l21;
		worldR[ro + 8] = p20 * l02 + p21 * l12 + p22 * l22;

		float dx = restHx[b] - restHx[par];
		float dy = restHy[b] - restHy[par];
		float dz = restHz[b] - restHz[par];
		worldPx[b] = worldPx[par] + p00 * dx + p01 * dy + p02 * dz;
		worldPy[b] = worldPy[par] + p10 * dx + p11 * dy + p12 * dz;
		worldPz[b] = worldPz[par] + p20 * dx + p21 * dy + p22 * dz;
		writeSkinMatrix(b);
	}

	private void writeSkinMatrix(int b) {
		int ro = b * 9;
		float r00 = worldR[ro],     r01 = worldR[ro + 1], r02 = worldR[ro + 2];
		float r10 = worldR[ro + 3], r11 = worldR[ro + 4], r12 = worldR[ro + 5];
		float r20 = worldR[ro + 6], r21 = worldR[ro + 7], r22 = worldR[ro + 8];
		float rhx = restHx[b], rhy = restHy[b], rhz = restHz[b];
		int mo = b * 12;
		mat12[mo]     = r00; mat12[mo + 1] = r01; mat12[mo + 2]  = r02;
		mat12[mo + 3] = worldPx[b] - (r00 * rhx + r01 * rhy + r02 * rhz);
		mat12[mo + 4] = r10; mat12[mo + 5] = r11; mat12[mo + 6]  = r12;
		mat12[mo + 7] = worldPy[b] - (r10 * rhx + r11 * rhy + r12 * rhz);
		mat12[mo + 8] = r20; mat12[mo + 9] = r21; mat12[mo + 10] = r22;
		mat12[mo + 11] = worldPz[b] - (r20 * rhx + r21 * rhy + r22 * rhz);
	}

	public void emitBody(PoseStack.Pose pose, VertexConsumer vc, int light) {
		emitTriangles(pose, vc, bodyTris, light);
	}

	public void emitGlow(PoseStack.Pose pose, VertexConsumer vc, int light) {
		emitTriangles(pose, vc, glowTris, light);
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
}
