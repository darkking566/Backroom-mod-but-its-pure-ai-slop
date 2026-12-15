"""Build Troglosidae ("Crablike Arachnid" / 菌蛛) in Blender 5.3 and export BoxRig JSON + preview.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_troglosidae_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "troglosidae"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "troglosidae.json"
BLEND_OUT = ART_DIR / "troglosidae.blend"
PREVIEW_OUT = ART_DIR / "troglosidae_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 180

world = bpy.data.worlds.new("NestCave")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.04, 0.045, 0.05, 1.0)
bg.inputs[1].default_value = 1.0


def make_mat(name, rgba, roughness=0.55, emit=0.0):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    nt = mat.node_tree
    bsdf = next(n for n in nt.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = roughness
    if emit > 0.0:
        bsdf.inputs["Emission Color"].default_value = rgba
        bsdf.inputs["Emission Strength"].default_value = emit
    return mat


mat_carapace = make_mat("Trog_Carapace", (0.20, 0.19, 0.17, 1.0), 0.78)
mat_chitin = make_mat("Trog_Chitin", (0.05, 0.05, 0.06, 1.0), 0.25)
mat_leg = make_mat("Trog_Leg", (0.14, 0.12, 0.11, 1.0), 0.62)
mat_whip = make_mat("Trog_Whip", (0.38, 0.33, 0.28, 1.0), 0.45)
mat_eye = make_mat("Trog_Eyes", (0.85, 0.18, 0.12, 1.0), 0.2, emit=3.0)
mat_under = make_mat("Trog_Under", (0.10, 0.08, 0.08, 1.0), 0.70)

root = bpy.data.objects.new("Troglosidae_Root", None)
scene.collection.objects.link(root)

# 256x256 texture atlas in 64x64 patches
UV_CARAPACE = [0, 0]
UV_CHITIN = [64, 0]
UV_LEG = [128, 0]
UV_WHIP = [192, 0]
UV_EYE = [0, 64]
UV_UNDER = [64, 64]

parts_spec = []
joints_bl = {}
rest_poses = {}


# Exact pure-rotation basis change from Minecraft EntityModel (+X left, +Y down, +Z back)
# to Blender (+X left, +Y back, +Z up): 90 deg rotation around +X, det(M) = +1 (NO mirror!).
M_MC_TO_BL = Matrix(((1.0, 0.0, 0.0), (0.0, 0.0, 1.0), (0.0, -1.0, 0.0)))


def mc_pos_to_bl(p_mc, is_root_child=False):
    if is_root_child:
        return (p_mc[0] * PX, p_mc[2] * PX, (24.0 - p_mc[1]) * PX)
    return (p_mc[0] * PX, p_mc[2] * PX, -p_mc[1] * PX)


def mc_rot_to_bl_euler(rot_mc):
    # MC ModelPart applies Z then Y then X: R_mc = Rz(rz) @ Ry(ry) @ Rx(rx) (intrinsic ZYX)
    r_mc = Euler((rot_mc[0], rot_mc[1], rot_mc[2]), "ZYX").to_matrix()
    r_bl = M_MC_TO_BL @ r_mc @ M_MC_TO_BL.transposed()
    return r_bl.to_euler("XYZ")


def add_joint(name, parent_name, pivot_mc, rest_rot_mc=(0.0, 0.0, 0.0)):
    empty = bpy.data.objects.new(name, None)
    empty.empty_display_type = "PLAIN_AXES"
    empty.empty_display_size = 0.06
    scene.collection.objects.link(empty)
    if parent_name == "root":
        empty.parent = root
        empty.location = mc_pos_to_bl(pivot_mc, is_root_child=True)
    else:
        empty.parent = joints_bl[parent_name]
        empty.location = mc_pos_to_bl(pivot_mc, is_root_child=False)
    empty.rotation_mode = "XYZ"
    empty.rotation_euler = mc_rot_to_bl_euler(rest_rot_mc)
    joints_bl[name] = empty
    rest_poses[name] = list(rest_rot_mc)
    spec = {
        "name": name,
        "parent": parent_name,
        "pivot_mc": [round(v, 4) for v in pivot_mc],
        "rest_rot_rad_mc": [round(v, 4) for v in rest_rot_mc],
        "cubes": [],
    }
    parts_spec.append(spec)
    return spec


def add_box(part_spec, origin_mc, size_mc, uv_region, mat_bl, subpart_rot_mc=None, subpart_offset_mc=(0.0, 0.0, 0.0)):
    cube_spec = {
        "origin_mc": [round(v, 4) for v in origin_mc],
        "size_mc": [round(v, 4) for v in size_mc],
        "uv_region": list(uv_region),
    }
    if subpart_rot_mc is not None:
        cube_spec["needs_subpart"] = True
        cube_spec["subpart_offset_mc"] = [round(v, 4) for v in subpart_offset_mc]
        cube_spec["subpart_rot_rad_mc"] = [round(v, 4) for v in subpart_rot_mc]
    part_spec["cubes"].append(cube_spec)

    cx_mc = origin_mc[0] + size_mc[0] * 0.5
    cy_mc = origin_mc[1] + size_mc[1] * 0.5
    cz_mc = origin_mc[2] + size_mc[2] * 0.5
    bpy.ops.mesh.primitive_cube_add(size=1.0)
    obj = bpy.context.active_object
    obj.name = f"{part_spec['name']}_box_{len(part_spec['cubes'])}"
    obj.scale = (size_mc[0] * PX, size_mc[2] * PX, size_mc[1] * PX)
    bpy.ops.object.transform_apply(scale=True)
    obj.parent = joints_bl[part_spec["name"]]
    if subpart_rot_mc is not None:
        obj.location = mc_pos_to_bl(
            (subpart_offset_mc[0] + cx_mc, subpart_offset_mc[1] + cy_mc, subpart_offset_mc[2] + cz_mc),
            is_root_child=False,
        )
        obj.rotation_mode = "XYZ"
        obj.rotation_euler = mc_rot_to_bl_euler(subpart_rot_mc)
    else:
        obj.location = mc_pos_to_bl((cx_mc, cy_mc, cz_mc), is_root_child=False)
    obj.data.materials.append(mat_bl)


# --- Broad crab-like cephalothorax (stone-camouflaged, lined with minuscule eyespots) ---
body = add_joint("Body", "root", [0.0, 16.5, -1.0])
add_box(body, [-6.5, -2.0, -4.5], [13.0, 3.8, 9.0], UV_CARAPACE, mat_carapace)
add_box(body, [-5.0, -3.2, -3.5], [10.0, 1.4, 7.0], UV_CARAPACE, mat_carapace)
add_box(body, [-5.5, 1.6, -3.8], [11.0, 1.4, 7.6], UV_UNDER, mat_under)
# Stone-ridge armor plates on dorsal shell
add_box(body, [-3.0, -3.8, -4.0], [6.0, 1.0, 8.0], UV_CARAPACE, mat_carapace)
add_box(body, [-7.2, -1.4, -2.5], [1.4, 2.2, 5.0], UV_CARAPACE, mat_carapace)
add_box(body, [5.8, -1.4, -2.5], [1.4, 2.2, 5.0], UV_CARAPACE, mat_carapace)
# Scattered minuscule eyespots across the front & lateral cephalothorax margin
EYESPOTS = [
    [-4.8, -1.5, -4.9], [-2.8, -2.2, -4.9], [-1.1, -1.6, -5.0], [1.1, -1.6, -5.0],
    [2.8, -2.2, -4.9], [4.8, -1.5, -4.9], [-6.8, -1.5, -2.6], [6.0, -1.5, -2.6],
    [-6.6, -1.7, 0.4], [5.8, -1.7, 0.4],
]
for ex, ey, ez in EYESPOTS:
    add_box(body, [ex, ey, ez], [0.8, 0.8, 0.8], UV_EYE, mat_eye)

# --- Short, segmented glossy pitch-black chitin abdomen ---
abd1 = add_joint("Abdomen1", "Body", [0.0, 0.0, 4.4], [-0.08, 0.0, 0.0])
add_box(abd1, [-4.5, -2.1, 0.0], [9.0, 4.2, 3.2], UV_CHITIN, mat_chitin)
add_box(abd1, [-3.8, -2.5, 0.4], [7.6, 0.6, 2.4], UV_CHITIN, mat_chitin)

abd2 = add_joint("Abdomen2", "Abdomen1", [0.0, 0.1, 3.0], [-0.10, 0.0, 0.0])
add_box(abd2, [-3.6, -1.8, 0.0], [7.2, 3.6, 2.8], UV_CHITIN, mat_chitin)

abd3 = add_joint("Abdomen3", "Abdomen2", [0.0, 0.2, 2.6], [-0.12, 0.0, 0.0])
add_box(abd3, [-2.4, -1.4, 0.0], [4.8, 2.8, 2.2], UV_CHITIN, mat_chitin)
# Twin spinnerets at abdominal tip
add_box(abd3, [-1.4, -0.3, 2.1], [0.8, 0.9, 1.3], UV_UNDER, mat_under)
add_box(abd3, [0.6, -0.3, 2.1], [0.8, 0.9, 1.3], UV_UNDER, mat_under)

# --- Short whip-like piercing mandibles & sensory feelers ---
for side_name, s in [("L", 1.0), ("R", -1.0)]:
    w1 = add_joint(f"Whip{side_name}1", "Body", [2.1 * s, 0.8, -4.4], [0.18, -0.22 * s, 0.0])
    add_box(w1, [-0.55, -0.55, -2.6], [1.1, 1.1, 2.6], UV_CHITIN, mat_chitin)
    w2 = add_joint(f"Whip{side_name}2", f"Whip{side_name}1", [0.0, 0.0, -2.5], [0.42, 0.38 * s, 0.0])
    add_box(w2, [-0.35, -0.35, -2.5], [0.7, 0.7, 2.5], UV_WHIP, mat_whip)

    feeler = add_joint(f"Feeler{side_name}", "Body", [3.6 * s, -0.2, -4.3], [-0.15, -0.35 * s, 0.0])
    add_box(feeler, [-0.3, -0.3, -2.8], [0.6, 0.6, 2.8], UV_WHIP, mat_whip)

# --- Four pairs of disproportionately long crab-like web-spinning legs ---
# Pair 1 is armored in pitch-black chitin (Chinese Fandom); Pairs 2-4 are ultra-long spindly cave legs.
# Each leg has Hip (Body child) -> Knee (Hip child) reaching down toward y_mc=24.0.
LEG_SPECS = [
    # idx, pivot_z, yaw_spread_rad, femur_len, tibia_len, thick, uv, mat
    (1, -2.6,  0.72, 10.5, 13.5, 1.5, UV_CHITIN, mat_chitin),
    (2, -0.6,  0.22, 12.0, 15.0, 1.1, UV_LEG,    mat_leg),
    (3,  1.5, -0.25, 12.5, 15.5, 1.1, UV_LEG,    mat_leg),
    (4,  3.4, -0.74, 11.5, 14.5, 1.0, UV_LEG,    mat_leg),
]

LEG_JOINTS = []
for idx, pz, yaw_s, flen, tlen, thick, uv, mat_b in LEG_SPECS:
    for side_name, s in [("L", 1.0), ("R", -1.0)]:
        hip_name = f"Leg{idx}{side_name}_Hip"
        knee_name = f"Leg{idx}{side_name}_Knee"
        # Hip pitches femur up by ~36 deg outward
        hip_rot = [0.0, yaw_s * s, -0.58 * s]
        hip = add_joint(hip_name, "Body", [5.6 * s, 0.6, pz], hip_rot)
        if s > 0:
            add_box(hip, [0.0, -thick * 0.5, -thick * 0.5], [flen, thick, thick], uv, mat_b)
        else:
            add_box(hip, [-flen, -thick * 0.5, -thick * 0.5], [flen, thick, thick], uv, mat_b)

        # Knee pitches tibia steeply down (~1.72 rad relative to femur, reaching y_mc=24 ground)
        knee_rot = [0.0, 0.0, 1.72 * s]
        knee = add_joint(knee_name, hip_name, [flen * s, 0.0, 0.0], knee_rot)
        t_thick = max(0.75, thick * 0.72)
        if s > 0:
            add_box(knee, [0.0, -t_thick * 0.5, -t_thick * 0.5], [tlen, t_thick, t_thick], uv, mat_b)
        else:
            add_box(knee, [-tlen, -t_thick * 0.5, -t_thick * 0.5], [tlen, t_thick, t_thick], uv, mat_b)
        LEG_JOINTS.append((idx, side_name, s, hip_name, knee_name, hip_rot, knee_rot))


def base_pose():
    return {name: {"rot_rad_mc": list(rot)} for name, rot in rest_poses.items()}


def make_pose(p, clip_name):
    a = p * TAU
    j = base_pose()
    if clip_name == "idle":
        j["Body"]["pos_mc"] = [0.0, round(16.5 + 0.35 * math.sin(a), 4), -1.0]
        j["Body"]["rot_rad_mc"] = [round(0.03 * math.sin(a), 4), 0.0, round(0.02 * math.cos(a), 4)]
        j["Abdomen1"]["rot_rad_mc"] = [round(-0.08 + 0.08 * math.sin(a), 4), 0.0, 0.0]
        j["Abdomen2"]["rot_rad_mc"] = [round(-0.10 + 0.08 * math.sin(a - 0.5), 4), 0.0, 0.0]
        j["WhipL2"]["rot_rad_mc"] = [round(0.42 + 0.16 * math.sin(a * 2.0), 4), 0.38, 0.0]
        j["WhipR2"]["rot_rad_mc"] = [round(0.42 + 0.16 * math.cos(a * 2.0), 4), -0.38, 0.0]
        j["FeelerL"]["rot_rad_mc"] = [round(-0.15 + 0.18 * math.sin(a * 2.0), 4), -0.35, 0.0]
        j["FeelerR"]["rot_rad_mc"] = [round(-0.15 - 0.18 * math.sin(a * 2.0), 4), 0.35, 0.0]
    elif clip_name == "walk":
        j["Body"]["pos_mc"] = [0.0, round(16.2 + 0.45 * abs(math.sin(a * 2.0)), 4), -1.0]
        j["Body"]["rot_rad_mc"] = [0.04, round(0.06 * math.sin(a), 4), round(0.05 * math.cos(a), 4)]
        for idx, side_name, s, hip_n, knee_n, hrot, krot in LEG_JOINTS:
            # Alternating tetrapod crab gait
            phase = a + ((idx + (0 if side_name == "L" else 1)) % 2) * math.pi
            swing = math.sin(phase) * 0.24
            lift = max(0.0, math.cos(phase)) * 0.26
            j[hip_n]["rot_rad_mc"] = [
                hrot[0],
                round(hrot[1] + swing, 4),
                round(hrot[2] - lift * s, 4),
            ]
            j[knee_n]["rot_rad_mc"] = [
                krot[0],
                krot[1],
                round(krot[2] + lift * 0.45 * s, 4),
            ]
    elif clip_name == "whip_strike":
        lunge = math.sin(p * math.pi)
        snap = math.sin(min(1.0, p * 1.4) * math.pi)
        j["Body"]["pos_mc"] = [0.0, round(16.5 - 1.5 * lunge, 4), round(-1.0 - 2.4 * lunge, 4)]
        j["Body"]["rot_rad_mc"] = [round(-0.22 * lunge, 4), 0.0, 0.0]
        j["WhipL1"]["rot_rad_mc"] = [round(0.18 - 0.55 * snap, 4), round(-0.22 + 0.25 * snap, 4), 0.0]
        j["WhipL2"]["rot_rad_mc"] = [round(0.42 - 0.85 * snap, 4), round(0.38 - 0.35 * snap, 4), 0.0]
        j["WhipR1"]["rot_rad_mc"] = [round(0.18 - 0.55 * snap, 4), round(0.22 - 0.25 * snap, 4), 0.0]
        j["WhipR2"]["rot_rad_mc"] = [round(0.42 - 0.85 * snap, 4), round(-0.38 + 0.35 * snap, 4), 0.0]
        # Black-chitin forelegs clamp forward
        for s_name, s in [("L", 1.0), ("R", -1.0)]:
            j[f"Leg1{s_name}_Hip"]["rot_rad_mc"] = [0.0, round((0.72 + 0.42 * lunge) * s, 4), round(-0.95 * s, 4)]
            j[f"Leg1{s_name}_Knee"]["rot_rad_mc"] = [0.0, 0.0, round((1.62 - 0.35 * lunge) * s, 4)]
    elif clip_name == "web_spin":
        weave = math.sin(p * TAU)
        arch = math.sin(p * math.pi)
        j["Body"]["pos_mc"] = [0.0, round(16.0 - 0.8 * arch, 4), -1.0]
        j["Body"]["rot_rad_mc"] = [round(0.22 * arch, 4), round(0.25 * weave, 4), 0.0]
        j["Abdomen1"]["rot_rad_mc"] = [round(-0.08 - 0.32 * arch, 4), round(0.2 * weave, 4), 0.0]
        j["Abdomen2"]["rot_rad_mc"] = [round(-0.10 - 0.25 * arch, 4), round(0.2 * weave, 4), 0.0]
        for idx in (3, 4):
            for s_name, s in [("L", 1.0), ("R", -1.0)]:
                hrot = rest_poses[f"Leg{idx}{s_name}_Hip"]
                j[f"Leg{idx}{s_name}_Hip"]["rot_rad_mc"] = [
                    0.0,
                    round(hrot[1] + 0.35 * weave, 4),
                    round(hrot[2] - 0.42 * arch * s, 4),
                ]
    elif clip_name == "water_recoil":
        recoil = math.sin(p * math.pi)
        shake = math.sin(p * TAU * 3.0) * recoil
        j["Body"]["pos_mc"] = [round(0.5 * shake, 4), round(16.5 - 1.2 * recoil, 4), round(-1.0 + 2.8 * recoil, 4)]
        j["Body"]["rot_rad_mc"] = [round(0.32 * recoil, 4), round(0.18 * shake, 4), 0.0]
        for idx in (1, 2):
            for s_name, s in [("L", 1.0), ("R", -1.0)]:
                hrot = rest_poses[f"Leg{idx}{s_name}_Hip"]
                j[f"Leg{idx}{s_name}_Hip"]["rot_rad_mc"] = [
                    0.0,
                    hrot[1],
                    round((hrot[2] - 0.65 * recoil + 0.15 * shake) * (1 if s > 0 else 1), 4),
                ]
    return j


CLIPS = [
    ("idle", True, 2.0, 9, 1),
    ("walk", True, 0.9, 9, 60),
    ("whip_strike", False, 0.65, 9, 95),
    ("web_spin", False, 1.2, 9, 125),
    ("water_recoil", False, 0.75, 9, 160),
]

animations_spec = {}
for clip_name, loop, dur, n_keys, start_frame in CLIPS:
    keyframes = []
    for k in range(n_keys):
        p = k / (n_keys - 1)
        t_sec = round(p * dur, 4)
        pose = make_pose(p, clip_name)
        keyframes.append({"time_sec": t_sec, "joints": pose})

        frame = start_frame + round(p * dur * 24)
        for j_name, j_val in pose.items():
            obj = joints_bl[j_name]
            rot = j_val["rot_rad_mc"]
            obj.rotation_euler = mc_rot_to_bl_euler(rot)
            obj.keyframe_insert(data_path="rotation_euler", frame=frame)
            if "pos_mc" in j_val:
                pmc = j_val["pos_mc"]
                obj.location = mc_pos_to_bl(pmc, is_root_child=(j_name == "Body"))
                obj.keyframe_insert(data_path="location", frame=frame)
    animations_spec[clip_name] = {"loop": loop, "keyframes": keyframes}

scene.frame_set(6)

spec_doc = {
    "entity_id": "noclip_backrooms:troglosidae",
    "display_name_zh_tw": "菌蛛",
    "display_name_en_us": "Troglosidae",
    "texture_atlas": {
        "file": "troglosidae.png",
        "width": 256,
        "height": 256,
        "regions": {
            "carapace": {"u": 0, "v": 0, "w": 64, "h": 64},
            "chitin": {"u": 64, "v": 0, "w": 64, "h": 64},
            "leg": {"u": 128, "v": 0, "w": 64, "h": 64},
            "whip": {"u": 192, "v": 0, "w": 64, "h": 64},
            "eyespots": {"u": 0, "v": 64, "w": 64, "h": 64},
            "underside": {"u": 64, "v": 64, "w": 64, "h": 64},
        },
    },
    "parts": parts_spec,
    "animations": animations_spec,
}
SPEC_OUT.parent.mkdir(parents=True, exist_ok=True)
SPEC_OUT.write_text(json.dumps(spec_doc, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

# Camera + subtle cave key light for preview
cam_data = bpy.data.cameras.new("PreviewCam")
cam = bpy.data.objects.new("PreviewCam", cam_data)
scene.collection.objects.link(cam)
cam.location = (2.15, -2.45, 1.35)
direction = (root.location + bpy.data.objects["Body"].location) - cam.location
cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("CaveKey", type="POINT")
key.energy = 85.0
key.color = (0.85, 0.88, 0.92)
key_obj = bpy.data.objects.new("CaveKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (1.8, -2.0, 2.5)

bpy.ops.mesh.primitive_plane_add(size=4.5, location=(0, 0, 0))
floor = bpy.context.active_object
floor.name = "Preview_CaveFloor"
floor.data.materials.append(make_mat("CaveRock", (0.14, 0.14, 0.13, 1.0), 0.9))

bpy.ops.wm.save_as_mainfile(filepath=str(BLEND_OUT))

for engine in ("BLENDER_EEVEE_NEXT", "BLENDER_EEVEE", "CYCLES", "BLENDER_WORKBENCH"):
    try:
        scene.render.engine = engine
        break
    except TypeError:
        continue

scene.render.resolution_x = 512
scene.render.resolution_y = 512
scene.render.filepath = str(PREVIEW_OUT)
bpy.ops.render.render(write_still=True)
print("Exported:", SPEC_OUT)
print("Saved blend:", BLEND_OUT)
print("Rendered preview:", PREVIEW_OUT, "using", scene.render.engine)
