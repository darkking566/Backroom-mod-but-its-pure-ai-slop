"""Build Predatory Door (捕食性門) in Blender 5.3
and export BoxRig JSON + preview render.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_predatory_door_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "predatory_door"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "predatory_door.json"
BLEND_OUT = ART_DIR / "predatory_door.blend"
PREVIEW_OUT = ART_DIR / "predatory_door_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 180

world = bpy.data.worlds.new("PorchNight")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.04, 0.045, 0.055, 1.0)
bg.inputs[1].default_value = 1.0


def make_mat(name, rgba, roughness=0.72):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = roughness
    return mat


mat_wood = make_mat("Door_Wood", (0.28, 0.34, 0.31, 1.0), 0.80)
mat_frame = make_mat("Door_Frame", (0.19, 0.22, 0.21, 1.0), 0.85)
mat_brass = make_mat("Door_Brass", (0.64, 0.51, 0.22, 1.0), 0.35)
mat_flesh = make_mat("Door_Flesh", (0.14, 0.04, 0.05, 1.0), 0.65)
mat_fang = make_mat("Door_Fang", (0.76, 0.70, 0.62, 1.0), 0.45)

root = bpy.data.objects.new("PredatoryDoor_Root", None)
scene.collection.objects.link(root)

# 64x64 logical BoxRig UV atlas (8x texture resolution -> 512x512 atlas from l9_front_door_top/bottom.png)
UV_DOOR_TOP = [0, 0]
UV_DOOR_BOTTOM = [0, 20]
UV_FLESH = [40, 0]
UV_FANG = [40, 24]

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


# --- Exact Vanilla / Level 9 Front Door Disguise (16 x 32 x 3 px slab at wall-flush z_mc = +5..+8, bottom y_mc = 24.0) ---
FRAME_Y = 8.0
FRAME_Z = 6.5
frame = add_joint("DoorFrame", "root", [0.0, FRAME_Y, FRAME_Z])
# Concealed thin inner maw shadow slab tucked cleanly inside the 3px door thickness
add_box(frame, [-7.2, -15.2, -0.4], [14.4, 30.4, 0.8], UV_FLESH, mat_flesh)

# Hinged Wooden DoorLeaf matching vanilla Minecraft 16x32x3 door dimensions + l9_front_door textures
leaf = add_joint("DoorLeaf", "DoorFrame", [-8.0, 0.0, 0.0])
add_box(leaf, [0.0, -16.0, -1.5], [16.0, 16.0, 3.0], UV_DOOR_TOP, mat_wood)
add_box(leaf, [0.0, 0.0, -1.5], [16.0, 16.0, 3.0], UV_DOOR_BOTTOM, mat_frame)

# Concealed splintered jaws tucked completely inside z in [-0.5, +0.5] until door opens
upper_jaw = add_joint("UpperJaw", "DoorFrame", [0.0, -14.8, 0.0])
for tx in (-4.8, -1.8, 1.2, 4.2):
    add_box(upper_jaw, [tx, 0.0, -0.5], [1.2, 3.8, 1.0], UV_FANG, mat_fang)

lower_jaw = add_joint("LowerJaw", "DoorFrame", [0.0, 14.8, 0.0])
for tx in (-3.8, -0.6, 2.6):
    add_box(lower_jaw, [tx, -3.8, -0.5], [1.3, 3.8, 1.0], UV_FANG, mat_fang)

# Two dark-flesh grasping tendrils lying flat vertically inside z in [-0.65, +0.65] when dormant
tendril_l = add_joint("TendrilL", "DoorFrame", [-2.8, -1.0, 0.0], [-math.pi * 0.5, 0.0, 0.0])
add_box(tendril_l, [-0.65, -0.65, -8.5], [1.3, 1.3, 8.5], UV_FLESH, mat_flesh)

tendril_r = add_joint("TendrilR", "DoorFrame", [2.8, 1.0, 0.0], [math.pi * 0.5, 0.0, 0.0])
add_box(tendril_r, [-0.65, -0.65, -8.5], [1.3, 1.3, 8.5], UV_FLESH, mat_flesh)


def smoothstep(x):
    x = max(0.0, min(1.0, x))
    return x * x * (3.0 - 2.0 * x)


def base_pose():
    out = {name: {"rot_rad_mc": list(rot)} for name, rot in rest_poses.items()}
    out["DoorFrame"]["pos_mc"] = [0.0, FRAME_Y, FRAME_Z]
    out["UpperJaw"]["pos_mc"] = [0.0, -14.8, 0.0]
    out["LowerJaw"]["pos_mc"] = [0.0, 14.8, 0.0]
    return out


def make_pose(p, clip_name):
    a = p * TAU
    j = base_pose()
    if clip_name == "dormant_still":
        j["DoorLeaf"]["rot_rad_mc"] = [0.0, 0.0, 0.0]
    elif clip_name == "ajar_creak":
        creak = 0.34 + 0.12 * math.sin(a)
        j["DoorLeaf"]["rot_rad_mc"] = [0.0, round(creak, 4), 0.0]
        j["TendrilL"]["rot_rad_mc"] = [round(-1.32 + 0.14 * math.sin(a), 4), -0.18, 0.0]
        j["TendrilR"]["rot_rad_mc"] = [round(1.32 + 0.14 * math.cos(a), 4), -0.18, 0.0]
    elif clip_name == "maw_ambush":
        open_s = smoothstep(p)
        j["DoorLeaf"]["rot_rad_mc"] = [0.0, round(1.48 * open_s, 4), 0.0]
        j["UpperJaw"]["pos_mc"] = [0.0, -14.8, round(-2.2 * open_s, 4)]
        j["LowerJaw"]["pos_mc"] = [0.0, 14.8, round(-2.2 * open_s, 4)]
        j["UpperJaw"]["rot_rad_mc"] = [round(-0.34 * open_s, 4), 0.0, 0.0]
        j["LowerJaw"]["rot_rad_mc"] = [round(0.34 * open_s, 4), 0.0, 0.0]
        j["TendrilL"]["rot_rad_mc"] = [round(-math.pi * 0.5 * (1.0 - open_s) - 0.14 * open_s, 4), round(-0.22 * open_s, 4), 0.0]
        j["TendrilR"]["rot_rad_mc"] = [round(math.pi * 0.5 * (1.0 - open_s) + 0.14 * open_s, 4), round(0.22 * open_s, 4), 0.0]
    elif clip_name == "slam_bite":
        snap = math.sin(smoothstep(p) * math.pi)
        j["DoorFrame"]["pos_mc"] = [0.0, FRAME_Y, round(FRAME_Z - 2.5 * snap, 4)]
        j["DoorLeaf"]["rot_rad_mc"] = [0.0, round(1.42 * (1.0 - snap) + 0.08, 4), 0.0]
        j["UpperJaw"]["pos_mc"] = [0.0, -14.8, round(-2.6 * snap, 4)]
        j["LowerJaw"]["pos_mc"] = [0.0, 14.8, round(-2.6 * snap, 4)]
        j["UpperJaw"]["rot_rad_mc"] = [round(0.45 * snap, 4), 0.0, 0.0]
        j["LowerJaw"]["rot_rad_mc"] = [round(-0.45 * snap, 4), 0.0, 0.0]
        j["TendrilL"]["rot_rad_mc"] = [round(-0.22 - 0.75 * snap, 4), -0.22, 0.0]
        j["TendrilR"]["rot_rad_mc"] = [round(0.22 + 0.75 * snap, 4), 0.22, 0.0]
    return j


CLIPS = [
    ("dormant_still", True, 2.0, 15, 1),
    ("ajar_creak", True, 1.8, 15, 52),
    ("maw_ambush", False, 0.6, 15, 98),
    ("slam_bite", False, 0.55, 15, 120),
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
                if j_name == "DoorFrame":
                    obj.location = mc_pos_to_bl(j_val["pos_mc"], is_root_child=True)
                else:
                    obj.location = mc_pos_to_bl(j_val["pos_mc"], is_root_child=False)
                obj.keyframe_insert(data_path="location", frame=frame)
    animations_spec[clip_name] = {"loop": loop, "keyframes": keyframes}

spec_doc = {
    "entity_id": "noclip_backrooms:predatory_door",
    "display_name_zh_tw": "捕食性門",
    "display_name_en_us": "Predatory Door",
    "texture_atlas": {
        "file": "predatory_door.png",
        "width": 64,
        "height": 64,
        "regions": {
            "door_top": {"u": 0, "v": 0, "w": 38, "h": 19},
            "door_bottom": {"u": 0, "v": 20, "w": 38, "h": 19},
            "flesh": {"u": 40, "v": 0, "w": 24, "h": 24},
            "fang": {"u": 40, "v": 24, "w": 24, "h": 24},
        },
    },
    "parts": parts_spec,
    "animations": animations_spec,
}
SPEC_OUT.parent.mkdir(parents=True, exist_ok=True)
SPEC_OUT.write_text(json.dumps(spec_doc, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

# Render dormant closed view at frame 1 first, then ambush ajar view at frame 108
scene.frame_set(1)
bpy.context.view_layer.update()

cam_data = bpy.data.cameras.new("PreviewCam")
cam = bpy.data.objects.new("PreviewCam", cam_data)
scene.collection.objects.link(cam)
cam.location = (2.8, -3.5, 1.7)
aim_target = bpy.data.objects["DoorFrame"].matrix_world.translation
cam.rotation_euler = (aim_target - cam.location).to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("PorchKey", type="POINT")
key.energy = 260.0
key.color = (1.0, 0.80, 0.50)
key_obj = bpy.data.objects.new("PorchKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (2.4, -3.0, 3.0)

rim = bpy.data.lights.new("HallRim", type="POINT")
rim.energy = 140.0
rim.color = (0.60, 0.72, 0.92)
rim_obj = bpy.data.objects.new("HallRim", rim)
scene.collection.objects.link(rim_obj)
rim_obj.location = (-2.2, 2.2, 2.5)

bpy.ops.mesh.primitive_plane_add(size=6.0, location=(0, 0, 0))
floor = bpy.context.active_object
floor.name = "Preview_Porch"
floor.data.materials.append(make_mat("PorchPlanks", (0.14, 0.12, 0.11, 1.0), 0.85))

bpy.ops.wm.save_as_mainfile(filepath=str(BLEND_OUT))
for engine in ("BLENDER_EEVEE_NEXT", "BLENDER_EEVEE", "CYCLES", "BLENDER_WORKBENCH"):
    try:
        scene.render.engine = engine
        break
    except TypeError:
        continue

scene.render.resolution_x = 512
scene.render.resolution_y = 512
scene.render.filepath = str(ART_DIR / "predatory_door_dormant_preview.png")
bpy.ops.render.render(write_still=True)

scene.frame_set(108)
bpy.context.view_layer.update()
scene.render.filepath = str(PREVIEW_OUT)
bpy.ops.render.render(write_still=True)
print("Exported:", SPEC_OUT)
print("Rendered previews:", PREVIEW_OUT)
