"""Rebuild the Thing of Level 7 (Entity 20) from the user's Meshy AI GLB into a 108+ block abyssal serpent.

Reads:
  art/monsters/thing_of_level7/Meshy_AI_Abyssal_Lanternjaw.glb

What it does:
  1. Keeps the sculpted Meshy head, hinged lower jaw, angler lure, pectoral fins, and upper neck,
     unbending the coiled neck smoothly into a horizontal swimming posture facing +Z.
  2. Scales the creature up (~11x) and seamlessly extends the scaly, barnacled serpent body and
     tattered dorsal/caudal fins back along -Z to a total length of ~110 blocks (> 100 blocks).
  3. Re-rigs the entire mesh from scratch with a clean 26-bone hierarchical skeleton:
       0: Head (root)
       1: Jaw (hinged lower jaw under Head)
       2: Lure (anglerfish stalk & glowing bulb under Head)
       3..25: Seg_0 .. Seg_22 (23 spine segments spaced along the 100-block body)
  4. Extracts the Meshy baseColor texture (1024x1024 PNG) and builds a bioluminescent glow map
     for the pale eyes and angler lure bulb.
  5. Writes:
       src/main/resources/assets/noclip_backrooms/monsters/thing_of_level7_mesh.bin
       src/main/resources/assets/noclip_backrooms/textures/entity/thing_of_level7.png
       src/main/resources/assets/noclip_backrooms/textures/entity/thing_of_level7_glow.png

Run from repo root (rerunnable):
  ~/miniconda3/python tools/make_thing_of_level7_mesh.py
"""

import io
import json
import math
import struct
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
GLB_PATH = ROOT / "art/monsters/thing_of_level7/Meshy_AI_Abyssal_Lanternjaw.glb"
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
OUT_MESH = ASSETS / "monsters/thing_of_level7_mesh.bin"
OUT_TEX = ASSETS / "textures/entity/thing_of_level7.png"
OUT_GLOW = ASSETS / "textures/entity/thing_of_level7_glow.png"

# Scale from Meshy statue units (~1.7m coiled) to colossal 230+ block Minecraft abyssal leviathan (2x).
# Head becomes ~12 blocks wide (~23 across fins), ~15 blocks tall; body extends to z = -210 -> ~233 blocks total.
SCALE = 22.0
CENTER_X = 0.024
CENTER_Y = 1.28
NECK_ARC_Z = 0.05
NECK_ARC_Y = 0.92
NECK_ARC_R = 0.36
NECK_MAX_THETA = 1.62  # cut cleanly above the fused bottom coil (~93 deg)

# Final model Y offset so the head is vertically centered around the entity's eye/body height
MODEL_Y_OFFSET = 2.8
BODY_START_Z = -9.6
BODY_END_Z = -204.0
TAIL_TIP_Z = -210.0
NUM_SPINE = 23  # Seg_0 .. Seg_22


def load_glb(path: Path):
    with open(path, "rb") as f:
        magic, ver, _ = struct.unpack("<4sII", f.read(12))
        assert magic == b"glTF" and ver == 2, f"Not a glTF 2.0 GLB: {path}"
        clen, ctype = struct.unpack("<I4s", f.read(8))
        assert ctype == b"JSON"
        gltf = json.loads(f.read(clen))
        blen, btype = struct.unpack("<I4s", f.read(8))
        assert btype == b"BIN\x00"
        bin_data = f.read(blen)

    def read_acc(idx: int) -> np.ndarray:
        acc = gltf["accessors"][idx]
        bv = gltf["bufferViews"][acc["bufferView"]]
        off = bv.get("byteOffset", 0) + acc.get("byteOffset", 0)
        ctype = {
            5120: np.int8,
            5121: np.uint8,
            5122: np.int16,
            5123: np.uint16,
            5125: np.uint32,
            5126: np.float32,
        }[acc["componentType"]]
        ncomp = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4, "MAT4": 16}[acc["type"]]
        arr = np.frombuffer(bin_data, dtype=ctype, count=acc["count"] * ncomp, offset=off)
        return arr.reshape(acc["count"], ncomp).copy() if ncomp > 1 else arr.copy()

    prim = gltf["meshes"][0]["primitives"][0]
    pos = read_acc(prim["attributes"]["POSITION"]).astype(np.float32)
    norm = read_acc(prim["attributes"]["NORMAL"]).astype(np.float32)
    uv = read_acc(prim["attributes"]["TEXCOORD_0"]).astype(np.float32)
    joints = read_acc(prim["attributes"]["JOINTS_0"]).astype(np.int32)
    weights = read_acc(prim["attributes"]["WEIGHTS_0"]).astype(np.float32)
    indices = read_acc(prim["indices"]).astype(np.int32).reshape(-1, 3)

    # Extract baseColor image (material 0)
    mat = gltf["materials"][0]
    tex_idx = mat["pbrMetallicRoughness"]["baseColorTexture"]["index"]
    img_idx = gltf["textures"][tex_idx]["source"]
    img_info = gltf["images"][img_idx]
    bv = gltf["bufferViews"][img_info["bufferView"]]
    off = bv.get("byteOffset", 0)
    raw_img = bin_data[off : off + bv["byteLength"]]
    base_img = Image.open(io.BytesIO(raw_img)).convert("RGBA")
    return pos, norm, uv, joints, weights, indices, base_img


def smoothstep(edge0: float, edge1: float, x: np.ndarray) -> np.ndarray:
    t = np.clip((x - edge0) / (edge1 - edge0), 0.0, 1.0)
    return t * t * (3.0 - 2.0 * t)


def extract_and_unbend_head(pos, norm, uv, joints, weights, indices, base_img):
    """Keep the sculpted Meshy head + upper neck and unbend the neck curve horizontally along -Z."""
    # Compute jaw weight from original Meshy SmartRig lower-jaw joints (J04, J05, J06)
    jaw_w = np.zeros(len(pos), dtype=np.float32)
    for k in range(4):
        is_jaw = (joints[:, k] == 4) | (joints[:, k] == 5) | (joints[:, k] == 6)
        jaw_w += np.where(is_jaw, weights[:, k], 0.0)
    jaw_w = np.clip(jaw_w, 0.0, 1.0)

    # Compute lure weight (the anglerfish stalk & lantern arching forward above the snout)
    lure_mask = ((pos[:, 2] > 0.56) & (pos[:, 1] > 1.38) & (np.abs(pos[:, 0] - CENTER_X) < 0.08)) | (
        (pos[:, 2] > 0.42) & (pos[:, 1] > 1.57) & (np.abs(pos[:, 0] - CENTER_X) < 0.07)
    )
    lure_w = np.where(lure_mask, smoothstep(0.42, 0.62, pos[:, 2]), 0.0).astype(np.float32)

    # Detect glowing eye & lure-bulb vertices from position + baseColor brightness
    tex_arr = np.array(base_img.convert("RGB"))
    th, tw = tex_arr.shape[:2]
    u_px = np.clip((uv[:, 0] % 1.0) * (tw - 1), 0, tw - 1).astype(int)
    v_px = np.clip((uv[:, 1] % 1.0) * (th - 1), 0, th - 1).astype(int)
    vcol = tex_arr[v_px, u_px]
    eye_vert = (
        (pos[:, 1] > 1.35)
        & (pos[:, 1] < 1.62)
        & (pos[:, 2] > 0.20)
        & (pos[:, 2] < 0.60)
        & (np.abs(pos[:, 0] - CENTER_X) > 0.11)
        & (vcol[:, 2] > 115)
        & (vcol[:, 0] > 95)
    )
    lure_bulb_vert = (pos[:, 2] > 0.72) & (pos[:, 1] > 1.35) & (np.abs(pos[:, 0] - CENTER_X) < 0.08)
    glow_vert = eye_vert | lure_bulb_vert

    # Unbend vertices behind NECK_ARC_Z into a straight horizontal cylinder along -Z
    dz = NECK_ARC_Z - pos[:, 2]  # positive behind NECK_ARC_Z
    dy = pos[:, 1] - NECK_ARC_Y
    theta = np.arctan2(dz, dy)  # 0 at top (z=0.05, y>0.92), pi/2 at back (z<0.05, y=0.92)
    r = np.hypot(dz, dy)

    in_head_region = (pos[:, 2] >= NECK_ARC_Z) & (pos[:, 1] > 0.90)
    in_neck_arc = (pos[:, 2] < NECK_ARC_Z) & (theta >= 0.0) & (theta <= NECK_MAX_THETA) & (r > 0.08)
    keep_vert = in_head_region | in_neck_arc

    # Filter triangles whose all 3 vertices are in the clean head+neck region
    keep_tri = keep_vert[indices[:, 0]] & keep_vert[indices[:, 1]] & keep_vert[indices[:, 2]]
    kept_tris = indices[keep_tri]

    # Compact vertex array
    used_verts = np.unique(kept_tris)
    remap = np.full(len(pos), -1, dtype=np.int32)
    remap[used_verts] = np.arange(len(used_verts), dtype=np.int32)

    p = pos[used_verts].copy()
    n = norm[used_verts].copy()
    t = uv[used_verts].copy()
    jw = jaw_w[used_verts].copy()
    lw = lure_w[used_verts].copy()
    gv = glow_vert[used_verts].copy()
    tris = remap[kept_tris]

    # Apply unbend transform to neck vertices (z < NECK_ARC_Z)
    is_neck = p[:, 2] < NECK_ARC_Z
    dz_n = NECK_ARC_Z - p[is_neck, 2]
    dy_n = p[is_neck, 1] - NECK_ARC_Y
    th_n = np.arctan2(dz_n, dy_n)
    r_n = np.hypot(dz_n, dy_n)

    p[is_neck, 2] = NECK_ARC_Z - NECK_ARC_R * th_n
    p[is_neck, 1] = (NECK_ARC_Y + NECK_ARC_R) + (r_n - NECK_ARC_R)

    # Rotate normals around X by -theta (in YZ plane: y' = y cos(th) - z sin(th), z' = y sin(th) + z cos(th))
    # Verify: at theta = pi/2, radial outward is -Z (0, 0, -1). After unbending, outward is +Y (0, 1, 0).
    # With ny' = ny*cos(th) - nz*sin(th) = 0 - (-1)*1 = +1, nz' = ny*sin(th) + nz*cos(th) = 0. Exact!
    c_th = np.cos(th_n)
    s_th = np.sin(th_n)
    ny_old = n[is_neck, 1].copy()
    nz_old = n[is_neck, 2].copy()
    n[is_neck, 1] = ny_old * c_th - nz_old * s_th
    n[is_neck, 2] = ny_old * s_th + nz_old * c_th
    n_len = np.maximum(1e-6, np.linalg.norm(n, axis=1, keepdims=True))
    n /= n_len

    # Transform to Minecraft model space (blocks): center X, center Y around MODEL_Y_OFFSET, scale by SCALE
    p[:, 0] = (p[:, 0] - CENTER_X) * SCALE
    p[:, 1] = (p[:, 1] - CENTER_Y) * SCALE + MODEL_Y_OFFSET
    p[:, 2] = p[:, 2] * SCALE

    # Gently taper the very back edge of the cut neck (last 1.0 block) inward by 3% so it nests smoothly
    # into the extended serpent body collar.
    min_z = float(p[:, 2].min())
    neck_slice = p[:, 2] < (min_z + 1.5)
    neck_rx = float(np.percentile(np.abs(p[neck_slice, 0]), 85))
    neck_ry = float(np.percentile(np.abs(p[neck_slice, 1] - MODEL_Y_OFFSET), 85))
    neck_cy = float(np.median(p[neck_slice, 1]))

    # Split head glow triangles (eyes + lure bulb)
    tri_glow = gv[tris[:, 0]] & gv[tris[:, 1]] & gv[tris[:, 2]]
    head_glow_tris = tris[tri_glow]
    head_body_tris = tris

    print(
        f"Head+neck kept: {len(p)} verts, {len(tris)} tris (glow tris: {len(head_glow_tris)}), "
        f"z=[{p[:,2].min():.2f}, {p[:,2].max():.2f}], neck rx={neck_rx:.2f} ry={neck_ry:.2f} cy={neck_cy:.2f}"
    )
    return p, n, t, jw, lw, head_body_tris, head_glow_tris, neck_rx, neck_ry, neck_cy, min_z


def build_serpent_body(start_z: float, end_z: float, tip_z: float, rx0: float, ry0: float, cy: float):
    """Generate a ~100-block sculpted abyssal serpent body with dorsal barnacle ridges,
    tattered lateral fins, and a long vertical eel caudal fin, UV-mapped to the Meshy texture."""
    verts_p = []
    verts_n = []
    verts_uv = []
    tris = []

    # UV patches sampled from the dark scaly skin and pale bone-barnacle / fin regions of the Meshy texture
    # Looking at glb_img_1.jpg:
    #   - Dark scaly eel skin patch: u in [0.06, 0.36], v in [0.58, 0.88]
    #   - Pale bone/barnacle ridge patch: u in [0.80, 0.92], v in [0.48, 0.62]
    #   - Tattered dark fin patch: u in [0.42, 0.56], v in [0.08, 0.24]
    rng = np.random.default_rng(7020)

    # 1. Main organic scaly body tube (64 rings x 18 radial segments)
    n_rings = 64
    n_seg = 18
    ring_zs = np.linspace(start_z, end_z, n_rings)
    # Add 2 final tapering rings to the tip
    ring_zs = np.concatenate([ring_zs, [end_z - 1.5, tip_z]])
    n_rings_total = len(ring_zs)

    base_v = 0
    for ri, z in enumerate(ring_zs):
        t = (start_z - z) / (start_z - tip_z)  # 0 at neck collar, 1 at tail tip
        # Organic taper: thick muscular torso for the first 45%, then long sinuous taper to whip tail
        if t < 0.04:
            # Slight flare at collar to seat seamlessly into Meshy neck
            taper = 0.96 + 0.06 * (t / 0.04)
        else:
            taper = (1.0 - t) ** 0.72
            taper = max(0.03, taper)

        # Subtle organic muscular ribbing along length
        rib = 1.0 + 0.045 * math.sin(t * 48.0) + 0.025 * math.sin(t * 113.0)
        rx = rx0 * taper * rib * (1.0 - 0.18 * t)  # slightly laterally compressed toward tail (eel-like)
        ry = ry0 * taper * rib * (1.0 + 0.08 * math.sin(t * math.pi))

        # Slight vertical drop from head height to neutral center
        y_center = cy * (1.0 - 0.15 * t)

        for si in range(n_seg + 1):  # +1 for UV seam wrap
            ang = (si / n_seg) * 2.0 * math.pi
            ca, sa = math.cos(ang), math.sin(ang)
            # Subtle angular organic irregularity (ridge along dorsal top ang=pi/2)
            dorsal_bump = 1.0 + (0.10 * max(0.0, sa) ** 3) * (1.0 - 0.5 * t)
            bump = 1.0 + 0.035 * math.sin(ang * 5.0 + ri * 0.7) * (1.0 - 0.6 * t)
            x = rx * ca * bump
            y = y_center + ry * sa * dorsal_bump * bump

            # Approximate smooth outward normal
            nx = ca / max(0.05, rx)
            ny = sa / max(0.05, ry)
            nz = 0.04 * (1.0 - t)
            nl = math.hypot(nx, ny, nz)
            nx, ny, nz = nx / nl, ny / nl, nz / nl

            # Tile cleanly inside the dark scaly patch u=[0.06, 0.36], v=[0.58, 0.88]
            u_local = 0.06 + 0.30 * (si / n_seg)
            # Ping-pong v along length so there is zero UV seam jump!
            v_cycle = (t * 14.0) % 2.0
            v_ping = v_cycle if v_cycle <= 1.0 else (2.0 - v_cycle)
            v_local = 0.58 + 0.30 * v_ping

            verts_p.append((x, y, z))
            verts_n.append((nx, ny, nz))
            verts_uv.append((u_local, v_local))

    stride = n_seg + 1
    for ri in range(n_rings_total - 1):
        for si in range(n_seg):
            a = base_v + ri * stride + si
            b = base_v + ri * stride + (si + 1)
            c = base_v + (ri + 1) * stride + si
            d = base_v + (ri + 1) * stride + (si + 1)
            # Outward winding (counter-clockwise when viewed from outside)
            tris.append((a, c, b))
            tris.append((b, c, d))

    # Close tail tip
    tip_center_idx = len(verts_p)
    verts_p.append((0.0, cy * 0.85, tip_z - 0.4))
    verts_n.append((0.0, 0.0, -1.0))
    verts_uv.append((0.20, 0.72))
    last_ring = base_v + (n_rings_total - 1) * stride
    for si in range(n_seg):
        tris.append((last_ring + si, tip_center_idx, last_ring + si + 1))

    # 2. Dorsal barnacle / bone-spine plates & ridges (signature look of the Meshy model!)
    # Place jagged double-sided dorsal spine clusters along the back from z=-12 to z=-184
    for z in np.arange(start_z - 3.0, end_z + 16.0, -5.2):
        t = (start_z - z) / (start_z - tip_z)
        taper = max(0.08, (1.0 - t) ** 0.72)
        y_top = cy * (1.0 - 0.15 * t) + ry0 * taper * 1.02
        h = (2.70 + float(rng.uniform(-0.50, 0.90))) * taper
        w = (0.90 + float(rng.uniform(-0.16, 0.24))) * taper
        l = (2.80 + float(rng.uniform(-0.40, 0.60))) * taper
        lean_z = -0.65 * h  # swept backward like deep-sea dorsal spines
        x_off = float(rng.uniform(-0.36, 0.36)) * taper

        # 3D tetrahedral/pyramidal dorsal spine (4 base verts + 1 sharp apex)
        bi = len(verts_p)
        apex = (x_off, y_top + h, z + lean_z)
        b0 = (x_off, y_top - 0.15 * taper, z + l * 0.55)
        b1 = (x_off - w, y_top - 0.15 * taper, z - l * 0.25)
        b2 = (x_off + w, y_top - 0.15 * taper, z - l * 0.25)
        b3 = (x_off, y_top - 0.15 * taper, z - l * 0.65)
        # Alternate between pale barnacle-bone UV and dark spine UV
        use_bone = rng.random() < 0.58
        if use_bone:
            u0, v0, u1, v1 = 0.80, 0.50, 0.90, 0.60
        else:
            u0, v0, u1, v1 = 0.12, 0.62, 0.24, 0.74
        pts = [apex, b0, b1, b2, b3]
        nrms = [(0, 1, 0), (0, 0.5, 0.86), (-0.86, 0.5, 0), (0.86, 0.5, 0), (0, 0.5, -0.86)]
        uvs = [(0.5 * (u0 + u1), v0), (u0, v1), (u0, 0.5 * (v0 + v1)), (u1, 0.5 * (v0 + v1)), (u1, v1)]
        for pt, nm, uvc in zip(pts, nrms, uvs):
            verts_p.append(pt)
            verts_n.append(nm)
            verts_uv.append(uvc)
        tris.extend([
            (bi, bi + 1, bi + 2),
            (bi, bi + 2, bi + 4),
            (bi, bi + 4, bi + 3),
            (bi, bi + 3, bi + 1),
        ])

    # 3. Continuous tattered abyssal dorsal & ventral eel fin ribbon along the rear half
    fin_zs = np.linspace(-84.0, tip_z - 3.6, 36)
    for side_sign in (+1.0, -1.0):  # +1 dorsal fin, -1 ventral keel fin
        f_base = len(verts_p)
        for fi, z in enumerate(fin_zs):
            t = min(1.0, max(0.0, (start_z - z) / (start_z - tip_z)))
            taper = max(0.04, (1.0 - t) ** 0.72)
            y_center = cy * (1.0 - 0.15 * t)
            y_root = y_center + side_sign * ry0 * taper * 0.82
            # Fin flares wider near the tail, tattered jagged outer edge
            fin_env = math.sin(min(1.0, (fi / (len(fin_zs) - 1))) * math.pi) ** 0.6
            tatter = 0.72 + 0.42 * abs(math.sin(fi * 1.9 + (0.0 if side_sign > 0 else 1.1)))
            fin_h = (5.2 if side_sign > 0 else 3.6) * fin_env * tatter + 0.30
            y_tip = y_root + side_sign * fin_h
            u_f = 0.42 + 0.14 * ((fi % 4) / 3.0)
            verts_p.append((0.0, y_root, z))
            verts_n.append((1.0, 0.0, 0.0))
            verts_uv.append((u_f, 0.10))
            verts_p.append((0.0, y_tip, z - 0.70))
            verts_n.append((1.0, 0.0, 0.0))
            verts_uv.append((u_f, 0.24))
        for fi in range(len(fin_zs) - 1):
            r0 = f_base + fi * 2
            t0 = r0 + 1
            r1 = r0 + 2
            t1 = r0 + 3
            tris.append((r0, r1, t0))
            tris.append((t0, r1, t1))
            # Back-face so thin tattered eel fins stay visible from both sides under backface culling
            tris.append((r0, t0, r1))
            tris.append((t0, t1, r1))

    # 4. Periodic tattered lateral fins along the mid-body (matching the Meshy pectoral fins)
    for z in (-28.0, -56.0, -88.0, -124.0):
        t = (start_z - z) / (start_z - tip_z)
        taper = max(0.15, (1.0 - t) ** 0.72)
        y_center = cy * (1.0 - 0.15 * t)
        for sx in (-1.0, 1.0):
            fb = len(verts_p)
            x_in = sx * rx0 * taper * 0.85
            span = (6.8 * taper)
            # 4-vertex swept tattered fin blade
            verts_p.extend([
                (x_in, y_center - 0.4 * taper, z + 2.4 * taper),
                (x_in, y_center - 0.8 * taper, z - 3.2 * taper),
                (x_in + sx * span, y_center - 1.6 * taper, z - 6.0 * taper),
                (x_in + sx * span * 0.75, y_center - 1.0 * taper, z - 0.8 * taper),
            ])
            verts_n.extend([(0, 1, 0)] * 4)
            verts_uv.extend([(0.42, 0.10), (0.54, 0.10), (0.54, 0.24), (0.42, 0.24)])
            tris.append((fb, fb + 1, fb + 2))
            tris.append((fb, fb + 2, fb + 3))
            tris.append((fb, fb + 2, fb + 1))
            tris.append((fb, fb + 3, fb + 2))

    return (
        np.array(verts_p, dtype=np.float32),
        np.array(verts_n, dtype=np.float32),
        np.array(verts_uv, dtype=np.float32),
        np.array(tris, dtype=np.int32),
    )


def build_skeleton_and_weights(all_p: np.ndarray, head_n: int, jaw_w_head: np.ndarray, lure_w_head: np.ndarray):
    """Build a brand new 26-bone hierarchical skeleton and smooth skinning weights."""
    # Bones:
    #   0: Head   (parent -1) at (0, MODEL_Y_OFFSET, 0.0)
    #   1: Jaw    (parent  0) at (0, MODEL_Y_OFFSET - 0.45, 2.75)
    #   2: Lure   (parent  0) at (0, MODEL_Y_OFFSET + 3.0, 5.2)
    #   3..25: Seg_0 .. Seg_22 (parent = i-1, with Seg_0 parent = 0)
    bone_names = ["Head", "Jaw", "Lure"] + [f"Seg_{i}" for i in range(NUM_SPINE)]
    bone_parents = [-1, 0, 0] + [0] + list(range(3, 3 + NUM_SPINE - 1))

    seg_zs = np.linspace(-4.0, BODY_END_Z + 2.0, NUM_SPINE)
    rest_pos = [
        (0.0, MODEL_Y_OFFSET, 0.0),
        (0.0, MODEL_Y_OFFSET - 0.90, 5.50),
        (0.0, MODEL_Y_OFFSET + 6.0, 10.4),
    ] + [(0.0, MODEL_Y_OFFSET, float(z)) for z in seg_zs]

    n_v = len(all_p)
    b_idx = np.zeros((n_v, 4), dtype=np.uint8)
    b_w = np.zeros((n_v, 4), dtype=np.float32)

    seg_spacing = float(seg_zs[0] - seg_zs[1])  # positive (~4.5 blocks)

    for i in range(n_v):
        z = float(all_p[i, 2])
        if i < head_n:
            jw = float(jaw_w_head[i])
            lw = float(lure_w_head[i])
            if jw > 0.02:
                b_idx[i, 0], b_w[i, 0] = 1, jw
                b_idx[i, 1], b_w[i, 1] = 0, 1.0 - jw
                continue
            if lw > 0.02:
                b_idx[i, 0], b_w[i, 0] = 2, lw
                b_idx[i, 1], b_w[i, 1] = 0, 1.0 - lw
                continue

        # Ahead of Seg_0 pivot -> blend smoothly from Head (z >= 1.0) to Seg_0 (z <= -4.0)
        if z >= 1.0:
            b_idx[i, 0], b_w[i, 0] = 0, 1.0
        elif z >= seg_zs[0]:
            t = (1.0 - z) / (1.0 - seg_zs[0])
            t = t * t * (3.0 - 2.0 * t)
            b_idx[i, 0], b_w[i, 0] = 0, 1.0 - t
            b_idx[i, 1], b_w[i, 1] = 3, t
        else:
            # Smoothly blend between adjacent spine segments along -Z
            s = (seg_zs[0] - z) / seg_spacing
            k0 = int(math.floor(s))
            if k0 < 0:
                b_idx[i, 0], b_w[i, 0] = 3, 1.0
            elif k0 >= NUM_SPINE - 1:
                b_idx[i, 0], b_w[i, 0] = 3 + NUM_SPINE - 1, 1.0
            else:
                frac = s - k0
                frac = frac * frac * (3.0 - 2.0 * frac)
                b_idx[i, 0], b_w[i, 0] = 3 + k0, 1.0 - frac
                b_idx[i, 1], b_w[i, 1] = 3 + k0 + 1, frac

    # Normalize weights cleanly
    ws = np.maximum(1e-6, b_w.sum(axis=1, keepdims=True))
    b_w /= ws
    return bone_names, bone_parents, rest_pos, b_idx, b_w


def build_glow_texture(base_img: Image.Image) -> Image.Image:
    """Create an emissive glow texture for the pale eyes & abyssal angler lantern."""
    # RenderTypes.eyes uses additive blending: black = no glow, bright cyan-white = eerie deep-sea glow
    rgb = np.array(base_img.resize((1024, 1024), Image.LANCZOS).convert("RGB"), dtype=np.float32)
    lum = rgb[:, :, 0] * 0.299 + rgb[:, :, 1] * 0.587 + rgb[:, :, 2] * 0.114
    # Boost pale/light pixels into an eerie cold abyssal cyan-white glow
    glow = np.clip((lum - 70.0) / 110.0, 0.0, 1.0)
    out = np.zeros((1024, 1024, 4), dtype=np.uint8)
    out[:, :, 0] = np.clip(175.0 * glow + 50.0, 0, 255).astype(np.uint8)
    out[:, :, 1] = np.clip(235.0 * glow + 80.0, 0, 255).astype(np.uint8)
    out[:, :, 2] = np.clip(255.0 * glow + 95.0, 0, 255).astype(np.uint8)
    out[:, :, 3] = 255
    return Image.fromarray(out, "RGBA")


def write_binary_mesh(
    out_path: Path,
    bone_names,
    bone_parents,
    rest_pos,
    all_p,
    all_n,
    all_uv,
    b_idx,
    b_w,
    body_tris,
    glow_tris,
):
    assert len(all_p) < 65535, f"Vertex count {len(all_p)} exceeds uint16 limit"
    out_path.parent.mkdir(parents=True, exist_ok=True)
    with open(out_path, "wb") as f:
        f.write(b"TL7M")
        f.write(struct.pack(">I", 1))  # version 1
        f.write(struct.pack(">I", len(bone_names)))
        for name, par, (rx, ry, rz) in zip(bone_names, bone_parents, rest_pos):
            nb = name.encode("utf-8")
            f.write(struct.pack(">H", len(nb)))
            f.write(nb)
            f.write(struct.pack(">hfff", par, rx, ry, rz))

        f.write(struct.pack(">I", len(all_p)))
        for i in range(len(all_p)):
            f.write(
                struct.pack(
                    ">ffffffffBBBBffff",
                    float(all_p[i, 0]),
                    float(all_p[i, 1]),
                    float(all_p[i, 2]),
                    float(all_n[i, 0]),
                    float(all_n[i, 1]),
                    float(all_n[i, 2]),
                    float(all_uv[i, 0]),
                    float(all_uv[i, 1]),
                    int(b_idx[i, 0]),
                    int(b_idx[i, 1]),
                    int(b_idx[i, 2]),
                    int(b_idx[i, 3]),
                    float(b_w[i, 0]),
                    float(b_w[i, 1]),
                    float(b_w[i, 2]),
                    float(b_w[i, 3]),
                )
            )

        flat_body = body_tris.reshape(-1)
        f.write(struct.pack(">I", len(flat_body)))
        for idx in flat_body:
            f.write(struct.pack(">H", int(idx)))

        flat_glow = glow_tris.reshape(-1)
        f.write(struct.pack(">I", len(flat_glow)))
        for idx in flat_glow:
            f.write(struct.pack(">H", int(idx)))


def main():
    pos, norm, uv, joints, weights, indices, base_img = load_glb(GLB_PATH)
    hp, hn, huv, jw, lw, h_body_tris, h_glow_tris, neck_rx, neck_ry, neck_cy, neck_min_z = extract_and_unbend_head(
        pos, norm, uv, joints, weights, indices, base_img
    )

    # Start extended body 2.8 blocks inside the unbent neck collar for a completely seamless join
    bp, bn, buv, b_tris = build_serpent_body(
        start_z=neck_min_z + 2.8,
        end_z=BODY_END_Z,
        tip_z=TAIL_TIP_Z,
        rx0=neck_rx * 1.01,
        ry0=neck_ry * 1.03,
        cy=neck_cy - 0.30,
    )

    head_n = len(hp)
    all_p = np.vstack([hp, bp])
    all_n = np.vstack([hn, bn])
    all_uv = np.vstack([huv, buv])
    body_tris = np.vstack([h_body_tris, b_tris + head_n])
    glow_tris = h_glow_tris

    bone_names, bone_parents, rest_pos, b_idx, b_w = build_skeleton_and_weights(all_p, head_n, jw, lw)

    write_binary_mesh(
        OUT_MESH, bone_names, bone_parents, rest_pos, all_p, all_n, all_uv, b_idx, b_w, body_tris, glow_tris
    )

    # Save 1024x1024 PNG texture and glow map
    OUT_TEX.parent.mkdir(parents=True, exist_ok=True)
    base_img.resize((1024, 1024), Image.LANCZOS).save(OUT_TEX, optimize=True)
    build_glow_texture(base_img).save(OUT_GLOW, optimize=True)

    total_len = float(all_p[:, 2].max() - all_p[:, 2].min())
    print(f"Wrote {OUT_MESH} ({OUT_MESH.stat().st_size // 1024} KB)")
    print(f"Wrote {OUT_TEX} ({OUT_TEX.stat().st_size // 1024} KB) and {OUT_GLOW}")
    print(
        f"Summary: {len(bone_names)} bones, {len(all_p)} verts, {len(body_tris)} body tris, {len(glow_tris)} glow tris"
    )
    print(
        f"Bounds (blocks): X=[{all_p[:,0].min():.2f}, {all_p[:,0].max():.2f}], "
        f"Y=[{all_p[:,1].min():.2f}, {all_p[:,1].max():.2f}], "
        f"Z=[{all_p[:,2].min():.2f}, {all_p[:,2].max():.2f}] -> TOTAL LENGTH = {total_len:.1f} blocks!"
    )


if __name__ == "__main__":
    main()
