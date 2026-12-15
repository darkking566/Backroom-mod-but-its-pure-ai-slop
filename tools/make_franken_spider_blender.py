"""Build Franken-Spider (弗蘭肯蜘蛛, Entity 39) in Blender 5.3
and export BoxRig JSON + preview render.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_franken_spider_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "franken_spider"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "franken_spider.json"
BLEND_OUT = ART_DIR / "franken_spider.blend"
PREVIEW_OUT = ART_DIR / "franken_spider_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 180

world = bpy.data.worlds.new("CaveMouthDark")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.04, 0.045, 0.055, 1.0)
bg.inputs[1].default_value = 1.0


def make_mat(name, rgba, roughness=0.68, emit=0.0):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = roughness
    if emit > 0.0:
        bsdf.inputs["Emission Color"].default_value = rgba
        bsdf.inputs["Emission Strength"].default_value = emit
    return mat


mat_chitin = make_mat("Franken_Chitin", (0.16, 0.14, 0.16, 1.0), 0.55)
mat_suture = make_mat("Franken_Suture", (0.42, 0.24, 0.24, 1.0), 0.72)
mat_gland = make_mat("Franken_RegenGland", (0.34, 0.86, 0.42, 1.0), 0.25, emit=1.6)
mat_eye = make_mat("Franken_Eye", (0.90, 0.28, 0.24, 1.0), 0.2, emit=1.2)

root = bpy.data.objects.new("FrankenSpider_Root", None)
scene.collection.objects.link(root)

UV_CHITIN = [0, 0]
UV_SUTURE = [64, 0]
UV_GLAND = [128, 0]
UV_EYE = [192, 0]

parts_spec = []
joints_bl = {}
rest_poses = {}

M_MC_TO_BL = Matrix(((1.0, 0.0, 0.0), (0.0, 0.0, 1.0), (0.0, -1.0, 0.0)))


def mc_pos_to_bl(p_mc, is_root_child=False):
    if is_root_child:
        return (p_mc[0] * PX, p_mc[2] * PX, (24.0 - p_mc[1]) * PX)
    return (p_mc[0] * PX, p_mc[2] * PX, -p_mc[1] * PX)


def mc_rot_to_bl_euler(rot_mc):
    r_mc = Euler((rot_mc[0], rot_mc[1], rot_mc[2]), "ZYX").to_matrix()
    r_bl = M_MC_TO_BL @ r_mc @ M_MC_TO_BL.transposed()
    return r_bl.to_euler("XYZ")


def add_joint(name, parent_name, pivot_mc, rest_rot_mc=(0.0, 0.0, 0.0)):
    empty = bpy.data.objects.new(name, None)
    empty.empty_display_type = "PLAIN_AXES"
    empty.empty_display_size = 0.05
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


def add_box(part_spec, origin_mc, size_mc, uv_region, mat_bl):
    part_spec["cubes"].append({
        "origin_mc": [round(v, 4) for v in origin_mc],
        "size_mc": [round(v, 4) for v in size_mc],
        "uv_region": list(uv_region),
    })
    cx_mc = origin_mc[0] + size_mc[0] * 0.5
    cy_mc = origin_mc[1] + size_mc[1] * 0.5
    cz_mc = origin_mc[2] + size_mc[2] * 0.5
    bpy.ops.mesh.primitive_cube_add(size=1.0)
    obj = bpy.context.active_object
    obj.name = f"{part_spec['name']}_box_{len(part_spec['cubes'])}"
    obj.scale = (size_mc[0] * PX, size_mc[2] * PX, size_mc[1] * PX)
    bpy.ops.object.transform_apply(scale=True)
    obj.parent = joints_bl[part_spec["name"]]
    obj.location = mc_pos_to_bl((cx_mc, cy_mc, cz_mc), is_root_child=False)
    obj.data.materials.append(mat_bl)


# --- Stitched-Chitin Spider (~1.25 blocks tall, 8 articulated 2-joint legs planted on y_mc = 24.0) ---
BODY_Y = 13.0
body = add_joint("BodyRoot", "root", [0.0, BODY_Y, 0.0])
add_box(body, [-5.0, -3.5, -5.5], [10.0, 6.0, 10.0], UV_CHITIN, mat_chitin)
add_box(body, [-5.4, -2.5, -2.0], [1.0, 4.0, 5.5], UV_SUTURE, mat_suture)
add_box(body, [4.4, -2.5, -2.0], [1.0, 4.0, 5.5], UV_SUTURE, mat_suture)

# Pulsing dorsal regeneration gland
regen_gland = add_joint("RegenGland", "BodyRoot", [0.0, -3.5, -0.5])
add_box(regen_gland, [-3.0, -2.5, -2.8], [6.0, 3.0, 5.6], UV_GLAND, mat_gland)
add_box(regen_gland, [-3.6, -1.6, -0.6], [7.2, 1.4, 1.2], UV_SUTURE, mat_suture)

# 6 Glowing Eyes + Serrated Mandibles
add_box(body, [-3.2, -2.5, -5.9], [1.4, 1.2, 0.6], UV_EYE, mat_eye)
add_box(body, [-1.0, -2.8, -5.9], [2.0, 1.4, 0.6], UV_EYE, mat_eye)
add_box(body, [1.8, -2.5, -5.9], [1.4, 1.2, 0.6], UV_EYE, mat_eye)
add_box(body, [-3.6, -0.8, -5.9], [1.0, 1.0, 0.6], UV_EYE, mat_eye)
add_box(body, [2.6, -0.8, -5.9], [1.0, 1.0, 0.6], UV_EYE, mat_eye)

mand_l = add_joint("MandibleL", "BodyRoot", [-2.2, 0.8, -5.2], [0.15, 0.15, 0.0])
add_box(mand_l, [-1.0, -0.8, -3.8], [2.0, 2.0, 4.0], UV_SUTURE, mat_suture)
mand_r = add_joint("MandibleR", "BodyRoot", [2.2, 0.8, -5.2], [0.15, -0.15, 0.0])
add_box(mand_r, [-1.0, -0.8, -3.8], [2.0, 2.0, 4.0], UV_SUTURE, mat_suture)

# Stitched swollen abdomen
abdomen = add_joint("Abdomen", "BodyRoot", [0.0, -1.0, 4.5], [0.10, 0.0, 0.0])
add_box(abdomen, [-6.5, -5.5, 0.0], [13.0, 9.5, 12.5], UV_CHITIN, mat_chitin)
add_box(abdomen, [-4.0, -5.9, 3.0], [8.0, 1.0, 7.0], UV_SUTURE, mat_suture)
add_box(abdomen, [-2.5, -3.5, 11.8], [5.0, 4.5, 1.4], UV_GLAND, mat_gland)

# 8 Articulated Legs planted accurately on y_mc = 24.0
LEG_DEFS = [
    (0, 0.55, [-4.8, 1.0, -3.8]),
    (1, -0.55, [4.8, 1.0, -3.8]),
    (2, 1.25, [-5.0, 1.0, -1.2]),
    (3, -1.25, [5.0, 1.0, -1.2]),
    (4, 1.88, [-5.0, 1.0, 1.4]),
    (5, -1.88, [5.0, 1.0, 1.4]),
    (6, 2.48, [-4.5, 1.0, 3.8]),
    (7, -2.48, [4.5, 1.0, 3.8]),
]
HIP_X = -0.50
KNEE_X = 1.58
UP_LEN = 7.5
LO_LEN = 15.4
for idx, yaw, piv in LEG_DEFS:
    up = add_joint(f"Leg{idx}_Upper", "BodyRoot", piv, [HIP_X, yaw, 0.0])
    add_box(up, [-0.95, -0.95, -UP_LEN], [1.9, 1.9, UP_LEN + 0.5], UV_CHITIN, mat_chitin)
    lo = add_joint(f"Leg{idx}_Lower", f"Leg{idx}_Upper", [0.0, 0.0, -UP_LEN], [KNEE_X, 0.0, 0.0])
    add_box(lo, [-0.75, -0.75, -LO_LEN], [1.5, 1.5, LO_LEN + 0.4], UV_SUTURE, mat_suture)


def smoothstep(x):
    x = max(0.0, min(1.0, x))
    return x * x * (3.0 - 2.0 * x)


def base_pose():
    out = {name: {"rot_rad_mc": list(rot)} for name, rot in rest_poses.items()}
    out["BodyRoot"]["pos_mc"] = [0.0, BODY_Y, 0.0]
    return out


def make_pose(p, clip_name):
    a = p * TAU
    j = base_pose()
    if clip_name == "idle_pulse":
        pulse = math.sin(a * 2.0)
        j["BodyRoot"]["pos_mc"] = [0.0, round(BODY_Y + 0.6 * math.sin(a), 4), 0.0]
        j["RegenGland"]["rot_rad_mc"] = [round(0.08 * pulse, 4), 0.0, round(0.06 * math.cos(a), 4)]
        j["Abdomen"]["rot_rad_mc"] = [round(0.10 + 0.08 * pulse, 4), 0.0, 0.0]
        j["MandibleL"]["rot_rad_mc"] = [0.15, round(0.15 + 0.12 * pulse, 4), 0.0]
        j["MandibleR"]["rot_rad_mc"] = [0.15, round(-0.15 - 0.12 * pulse, 4), 0.0]
    elif clip_name == "scuttle_run":
        j["BodyRoot"]["pos_mc"] = [0.0, round(BODY_Y - 0.8 * abs(math.sin(a * 2.0)), 4), 0.0]
        j["Abdomen"]["rot_rad_mc"] = [0.12, round(0.10 * math.sin(a), 4), 0.0]
        for idx, yaw, piv in LEG_DEFS:
            tripod = 0.0 if (idx % 2 == 0) ^ (idx in (2, 3, 6, 7)) else math.pi
            ph = a * 2.0 + tripod
            j[f"Leg{idx}_Upper"]["rot_rad_mc"] = [round(HIP_X - 0.28 * max(0.0, math.sin(ph)), 4), round(yaw + 0.25 * math.cos(ph), 4), 0.0]
            j[f"Leg{idx}_Lower"]["rot_rad_mc"] = [round(KNEE_X + 0.32 * max(0.0, math.sin(ph)), 4), 0.0, 0.0]
    elif clip_name == "venom_lunge":
        snap = math.sin(smoothstep(p) * math.pi)
        j["BodyRoot"]["pos_mc"] = [0.0, round(BODY_Y - 2.0 * snap, 4), round(-4.0 * snap, 4)]
        j["BodyRoot"]["rot_rad_mc"] = [round(-0.22 * snap, 4), 0.0, 0.0]
        j["MandibleL"]["rot_rad_mc"] = [0.1, round(0.45 * snap, 4), 0.0]
        j["MandibleR"]["rot_rad_mc"] = [0.1, round(-0.45 * snap, 4), 0.0]
        for idx in (0, 1):
            j[f"Leg{idx}_Upper"]["rot_rad_mc"] = [round(HIP_X - 0.55 * snap, 4), LEG_DEFS[idx][1] * 0.6, 0.0]
            j[f"Leg{idx}_Lower"]["rot_rad_mc"] = [round(KNEE_X - 0.65 * snap, 4), 0.0, 0.0]
    elif clip_name == "gland_cauterized":
        twitch = 0.14 * math.sin(a * 4.0)
        j["BodyRoot"]["pos_mc"] = [0.0, round(BODY_Y + 3.2, 4), 0.0]
        j["BodyRoot"]["rot_rad_mc"] = [0.16, round(twitch, 4), round(0.14 * math.cos(a * 3.0), 4)]
        j["RegenGland"]["rot_rad_mc"] = [round(-0.25 + twitch, 4), 0.0, 0.0]
    return j


CLIPS = [
    ("idle_pulse", True, 2.0, 15, 1),
    ("scuttle_run", True, 0.7, 15, 52),
    ("venom_lunge", False, 0.7, 15, 76),
    ("gland_cauterized", True, 1.2, 15, 100),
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
            obj.rotation_euler = mc_rot_to_bl_euler(j_val["rot_rad_mc"])
            obj.keyframe_insert(data_path="rotation_euler", frame=frame)
            if "pos_mc" in j_val:
                obj.location = mc_pos_to_bl(j_val["pos_mc"], is_root_child=(j_name == "BodyRoot"))
                obj.keyframe_insert(data_path="location", frame=frame)
    animations_spec[clip_name] = {"loop": loop, "keyframes": keyframes}

scene.frame_set(10)
bpy.context.view_layer.update()

spec_doc = {
    "entity_id": "noclip_backrooms:franken_spider",
    "display_name_zh_tw": "弗蘭肯蜘蛛",
    "display_name_en_us": "Franken-Spider",
    "texture_atlas": {
        "file": "franken_spider.png",
        "width": 256,
        "height": 256,
        "regions": {
            "chitin": {"u": 0, "v": 0, "w": 64, "h": 64},
            "suture": {"u": 64, "v": 0, "w": 64, "h": 64},
            "gland": {"u": 128, "v": 0, "w": 64, "h": 64},
            "eye": {"u": 192, "v": 0, "w": 64, "h": 64},
        },
    },
    "parts": parts_spec,
    "animations": animations_spec,
}
SPEC_OUT.parent.mkdir(parents=True, exist_ok=True)
SPEC_OUT.write_text(json.dumps(spec_doc, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

cam_data = bpy.data.cameras.new("PreviewCam")
cam = bpy.data.objects.new("PreviewCam", cam_data)
scene.collection.objects.link(cam)
cam.location = (2.8, -3.2, 1.8)
aim_target = bpy.data.objects["BodyRoot"].matrix_world.translation
cam.rotation_euler = (aim_target - cam.location).to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("TorchKey", type="POINT")
key.energy = 260.0
key.color = (1.0, 0.85, 0.70)
key_obj = bpy.data.objects.new("TorchKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (2.5, -2.8, 3.0)

bpy.ops.mesh.primitive_plane_add(size=6.0, location=(0, 0, 0))
floor = bpy.context.active_object
floor.name = "Preview_Stone"
floor.data.materials.append(make_mat("CaveFloor", (0.12, 0.12, 0.14, 1.0), 0.9))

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
