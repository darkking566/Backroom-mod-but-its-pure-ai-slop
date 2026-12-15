"""Build Lumen of Darkness (黯之流明) in Blender 5.3
and export BoxRig JSON + preview render.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_lumen_of_darkness_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "lumen_of_darkness"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "lumen_of_darkness.json"
BLEND_OUT = ART_DIR / "lumen_of_darkness.blend"
PREVIEW_OUT = ART_DIR / "lumen_of_darkness_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 190

world = bpy.data.worlds.new("NightwoodDark")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.04, 0.045, 0.06, 1.0)
bg.inputs[1].default_value = 1.0


def make_mat(name, rgba, roughness=0.95, emit=0.0):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = roughness
    if emit > 0.0:
        bsdf.inputs["Emission Color"].default_value = rgba
        bsdf.inputs["Emission Strength"].default_value = emit
    return mat


mat_void = make_mat("Lumen_Void", (0.015, 0.015, 0.025, 1.0), 0.98)
mat_mantle = make_mat("Lumen_Mantle", (0.035, 0.035, 0.055, 1.0), 0.92)
mat_eye = make_mat("Lumen_EyeGlow", (0.95, 0.86, 0.48, 1.0), 0.15, emit=2.6)
mat_claw = make_mat("Lumen_Claw", (0.14, 0.15, 0.20, 1.0), 0.55)

root = bpy.data.objects.new("LumenOfDarkness_Root", None)
scene.collection.objects.link(root)

UV_VOID = [0, 0]
UV_MANTLE = [64, 0]
UV_EYE = [128, 0]
UV_CLAW = [192, 0]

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


# --- Hunched ~2.3-block (37px) Light-Absorbing Void Stalker ---
# BodyRoot at y_mc = 4.0; Legs drop 20px to plant on y_mc = 24.0
BODY_Y = 4.0
body_root = add_joint("BodyRoot", "root", [0.0, BODY_Y, 0.0])
add_box(body_root, [-4.0, -4.0, -3.0], [8.0, 6.0, 6.0], UV_VOID, mat_void)

leg_l = add_joint("LegL", "BodyRoot", [-2.6, 2.0, 0.4], [0.06, 0.0, 0.0])
add_box(leg_l, [-1.2, 0.0, -1.2], [2.4, 18.0, 2.4], UV_VOID, mat_void)
add_box(leg_l, [-1.4, 16.5, -2.5], [2.8, 1.5, 3.6], UV_CLAW, mat_claw)

leg_r = add_joint("LegR", "BodyRoot", [2.6, 2.0, 0.4], [0.06, 0.0, 0.0])
add_box(leg_r, [-1.2, 0.0, -1.2], [2.4, 18.0, 2.4], UV_VOID, mat_void)
add_box(leg_r, [-1.4, 16.5, -2.5], [2.8, 1.5, 3.6], UV_CLAW, mat_claw)

torso = add_joint("Torso", "BodyRoot", [0.0, -3.5, 0.0], [0.16, 0.0, 0.0])
add_box(torso, [-4.5, -11.0, -3.2], [9.0, 12.0, 6.4], UV_VOID, mat_void)

shadow_mantle = add_joint("ShadowMantle", "Torso", [0.0, -10.5, 1.2], [0.12, 0.0, 0.0])
add_box(shadow_mantle, [-6.5, -2.0, -2.0], [13.0, 16.0, 4.5], UV_MANTLE, mat_mantle)
add_box(shadow_mantle, [-7.5, 3.0, -1.5], [3.0, 14.0, 3.5], UV_MANTLE, mat_mantle)
add_box(shadow_mantle, [4.5, 3.0, -1.5], [3.0, 14.0, 3.5], UV_MANTLE, mat_mantle)

# Elongated 2-joint clawed arms
arm_l = add_joint("ArmL", "Torso", [-5.4, -9.5, -0.5], [-0.25, 0.0, -0.14])
add_box(arm_l, [-1.3, 0.0, -1.3], [2.6, 12.0, 2.6], UV_VOID, mat_void)
forearm_l = add_joint("ForearmL", "ArmL", [0.0, 11.5, 0.0], [-0.45, 0.0, 0.0])
add_box(forearm_l, [-1.0, 0.0, -1.0], [2.0, 12.5, 2.0], UV_MANTLE, mat_mantle)
add_box(forearm_l, [-1.1, 11.5, -2.2], [0.7, 3.0, 2.6], UV_CLAW, mat_claw)
add_box(forearm_l, [0.4, 11.5, -2.2], [0.7, 3.0, 2.6], UV_CLAW, mat_claw)

arm_r = add_joint("ArmR", "Torso", [5.4, -9.5, -0.5], [-0.25, 0.0, 0.14])
add_box(arm_r, [-1.3, 0.0, -1.3], [2.6, 12.0, 2.6], UV_VOID, mat_void)
forearm_r = add_joint("ForearmR", "ArmR", [0.0, 11.5, 0.0], [-0.45, 0.0, 0.0])
add_box(forearm_r, [-1.0, 0.0, -1.0], [2.0, 12.5, 2.0], UV_MANTLE, mat_mantle)
add_box(forearm_r, [-1.1, 11.5, -2.2], [0.7, 3.0, 2.6], UV_CLAW, mat_claw)
add_box(forearm_r, [0.4, 11.5, -2.2], [0.7, 3.0, 2.6], UV_CLAW, mat_claw)

# HeadCluster + 7 distinct Eye Pods distributed across cranium & upper mantle
head = add_joint("HeadCluster", "Torso", [0.0, -11.5, -1.8], [-0.14, 0.0, 0.0])
add_box(head, [-4.2, -7.2, -4.0], [8.4, 7.6, 8.0], UV_VOID, mat_void)

EYE_POD_DEFS = [
    ("EyePod1", "HeadCluster", [-2.2, -4.4, -4.1], [1.4, 1.4, 0.9]),
    ("EyePod2", "HeadCluster", [2.0, -3.8, -4.1], [1.6, 1.4, 0.9]),
    ("EyePod3", "HeadCluster", [0.0, -6.0, -4.1], [1.3, 1.2, 0.9]),
    ("EyePod4", "HeadCluster", [-3.6, -2.5, -3.5], [1.1, 1.1, 1.0]),
    ("EyePod5", "HeadCluster", [3.6, -5.2, -3.4], [1.1, 1.2, 1.0]),
    ("EyePod6", "ShadowMantle", [-4.6, 1.2, -2.1], [1.3, 1.3, 0.9]),
    ("EyePod7", "ShadowMantle", [4.8, 0.5, -2.1], [1.2, 1.2, 0.9]),
]
for name, parent, piv, sz in EYE_POD_DEFS:
    pod = add_joint(name, parent, piv)
    add_box(pod, [-sz[0] * 0.5, -sz[1] * 0.5, -sz[2] * 0.5], sz, UV_EYE, mat_eye)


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
    if clip_name == "lurk_shimmer":
        j["BodyRoot"]["pos_mc"] = [0.0, round(BODY_Y + 0.6 * math.sin(a), 4), 0.0]
        j["Torso"]["rot_rad_mc"] = [round(0.16 + 0.06 * math.sin(a), 4), round(0.08 * math.sin(a * 0.5), 4), 0.0]
        j["HeadCluster"]["rot_rad_mc"] = [round(-0.14 + 0.08 * math.cos(a), 4), round(0.14 * math.sin(a * 0.5), 4), 0.0]
        j["ArmL"]["rot_rad_mc"] = [round(-0.25 + 0.08 * math.sin(a), 4), 0.0, round(-0.14 - 0.04 * math.cos(a), 4)]
        j["ArmR"]["rot_rad_mc"] = [round(-0.25 - 0.08 * math.sin(a), 4), 0.0, round(0.14 + 0.04 * math.cos(a), 4)]
        for i in range(1, 8):
            ph = a + i * 0.9
            j[f"EyePod{i}"]["rot_rad_mc"] = [round(0.08 * math.sin(ph), 4), round(0.14 * math.cos(ph), 4), 0.0]
    elif clip_name == "lure_beckon":
        wave = math.sin(a)
        j["BodyRoot"]["pos_mc"] = [0.0, round(BODY_Y + 0.8 * math.cos(a), 4), 0.0]
        j["Torso"]["rot_rad_mc"] = [round(0.10 + 0.08 * wave, 4), round(0.12 * math.sin(a * 0.5), 4), 0.0]
        j["HeadCluster"]["rot_rad_mc"] = [-0.08, round(0.18 * math.sin(a), 4), round(0.18 * math.cos(a), 4)]
        j["ArmR"]["rot_rad_mc"] = [round(-0.85 + 0.28 * wave, 4), 0.0, 0.22]
        j["ForearmR"]["rot_rad_mc"] = [round(-0.65 - 0.35 * math.cos(a), 4), 0.0, 0.0]
        j["ArmL"]["rot_rad_mc"] = [round(-0.35 - 0.12 * wave, 4), 0.0, -0.18]
        for i in range(1, 8):
            j[f"EyePod{i}"]["rot_rad_mc"] = [round(0.12 * math.sin(a * 2.0 + i), 4), round(0.18 * math.cos(a * 2.0 + i), 4), 0.0]
    elif clip_name == "pounce_rush":
        stride = math.sin(a)
        lunge = math.sin(smoothstep(p) * math.pi)
        j["BodyRoot"]["pos_mc"] = [0.0, round(BODY_Y + 1.5 * abs(stride), 4), round(-3.5 * lunge, 4)]
        j["Torso"]["rot_rad_mc"] = [0.42, round(0.12 * stride, 4), 0.0]
        j["HeadCluster"]["rot_rad_mc"] = [-0.36, 0.0, 0.0]
        j["LegL"]["rot_rad_mc"] = [round(0.55 * stride, 4), 0.0, 0.0]
        j["LegR"]["rot_rad_mc"] = [round(-0.55 * stride, 4), 0.0, 0.0]
        j["ArmL"]["rot_rad_mc"] = [round(-1.05 + 0.35 * lunge, 4), 0.0, -0.26]
        j["ArmR"]["rot_rad_mc"] = [round(-1.05 + 0.35 * lunge, 4), 0.0, 0.26]
        j["ForearmL"]["rot_rad_mc"] = [-0.30, 0.0, 0.0]
        j["ForearmR"]["rot_rad_mc"] = [-0.30, 0.0, 0.0]
    elif clip_name == "revealed_recoil":
        recoil = math.sin(smoothstep(p) * math.pi)
        j["BodyRoot"]["pos_mc"] = [0.0, round(BODY_Y + 1.4 * recoil, 4), round(3.0 * recoil, 4)]
        j["Torso"]["rot_rad_mc"] = [round(-0.22 * recoil, 4), round(0.18 * math.sin(a * 3.0), 4), 0.0]
        j["HeadCluster"]["rot_rad_mc"] = [round(-0.28 * recoil, 4), round(-0.25 * math.sin(a * 3.0), 4), 0.0]
        j["ArmL"]["rot_rad_mc"] = [round(-0.75 * recoil, 4), 0.0, -0.65]
        j["ArmR"]["rot_rad_mc"] = [round(-0.75 * recoil, 4), 0.0, 0.65]
    return j


CLIPS = [
    ("lurk_shimmer", True, 2.2, 15, 1),
    ("lure_beckon", True, 1.8, 15, 56),
    ("pounce_rush", True, 0.75, 15, 102),
    ("revealed_recoil", False, 1.0, 15, 124),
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

scene.frame_set(12)
bpy.context.view_layer.update()

spec_doc = {
    "entity_id": "noclip_backrooms:lumen_of_darkness",
    "display_name_zh_tw": "黯之流明",
    "display_name_en_us": "Lumen of Darkness",
    "texture_atlas": {
        "file": "lumen_of_darkness.png",
        "width": 256,
        "height": 256,
        "regions": {
            "void": {"u": 0, "v": 0, "w": 64, "h": 64},
            "mantle": {"u": 64, "v": 0, "w": 64, "h": 64},
            "eye": {"u": 128, "v": 0, "w": 64, "h": 64},
            "claw": {"u": 192, "v": 0, "w": 64, "h": 64},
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
cam.location = (3.4, -4.0, 2.0)
aim_target = bpy.data.objects["Torso"].matrix_world.translation
cam.rotation_euler = (aim_target - cam.location).to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("DarkKey", type="POINT")
key.energy = 260.0
key.color = (0.72, 0.80, 1.0)
key_obj = bpy.data.objects.new("DarkKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (2.8, -3.2, 3.6)

rim = bpy.data.lights.new("ForestRim", type="POINT")
rim.energy = 160.0
rim.color = (1.0, 0.78, 0.45)
rim_obj = bpy.data.objects.new("ForestRim", rim)
scene.collection.objects.link(rim_obj)
rim_obj.location = (-2.6, 2.5, 2.8)

bpy.ops.mesh.primitive_plane_add(size=6.0, location=(0, 0, 0))
floor = bpy.context.active_object
floor.name = "Preview_ForestSoil"
floor.data.materials.append(make_mat("ForestSoil", (0.08, 0.09, 0.08, 1.0), 0.9))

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
print("Rendered preview:", PREVIEW_OUT)
