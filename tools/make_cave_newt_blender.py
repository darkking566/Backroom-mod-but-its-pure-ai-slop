"""Build Blind Cave Newt / Olm (洞穴盲蠑螈, Level 8 stream amphibious newt) in Blender 5.3
and export BoxRig JSON + preview render.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_cave_newt_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "cave_newt"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "cave_newt.json"
BLEND_OUT = ART_DIR / "cave_newt.blend"
PREVIEW_OUT = ART_DIR / "cave_newt_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 130

world = bpy.data.worlds.new("StreamNewt")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.04, 0.08, 0.10, 1.0)
bg.inputs[1].default_value = 1.0


def make_mat(name, rgba, roughness=0.45):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = roughness
    return mat


mat_skin = make_mat("Newt_OlmSkin", (0.95, 0.85, 0.84, 1.0), 0.35)
mat_gill = make_mat("Newt_CoralGill", (0.90, 0.36, 0.46, 1.0), 0.45)

root = bpy.data.objects.new("CaveNewt_Root", None)
scene.collection.objects.link(root)

UV_SKIN = [0, 0]
UV_GILL = [64, 0]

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
    empty.empty_display_size = 0.035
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


BODY_Y = 22.2
body = add_joint("Body", "root", [0.0, BODY_Y, -1.0])
add_box(body, [-1.3, -1.1, -2.5], [2.6, 2.0, 5.8], UV_SKIN, mat_skin)

# Smooth eyeless cave olm head + coral-pink feathery external gill tufts!
head = add_joint("Head", "Body", [0.0, -0.1, -2.4])
add_box(head, [-1.4, -1.0, -3.2], [2.8, 1.9, 3.4], UV_SKIN, mat_skin)
add_box(head, [-1.1, -0.7, -4.3], [2.2, 1.3, 1.3], UV_SKIN, mat_skin)

GILL_SPECS = []
for side_name, s in [("L", -1.0), ("R", 1.0)]:
    grot = [0.0, -0.35 * s, -0.12 * s]
    gill = add_joint(f"Gill{side_name}", "Head", [1.3 * s, -0.2, -0.6], grot)
    for dy, dz, len_g in [(-0.85, -0.2, 1.9), (-0.15, 0.2, 2.2), (0.55, 0.0, 1.8)]:
        ox = -len_g if s < 0 else 0.0
        add_box(gill, [ox, dy - 0.2, dz - 0.25], [len_g, 0.45, 0.5], UV_GILL, mat_gill)
    GILL_SPECS.append((side_name, s, grot))

# 4 stubby legs reaching y_mc=24.0
for lname, px, pz, s in [
    ("LegFL", -1.2, -1.7, -1.0),
    ("LegFR", 1.2, -1.7, 1.0),
    ("LegBL", -1.2, 2.4, -1.0),
    ("LegBR", 1.2, 2.4, 1.0),
]:
    leg = add_joint(lname, "Body", [px, 0.4, pz], [0.0, 0.0, -0.15 * s])
    ox = -0.9 if s < 0 else 0.0
    add_box(leg, [ox, 0.0, -0.45], [0.9, 1.5, 0.9], UV_SKIN, mat_skin)

# Long laterally flattened swimming tail
tail1 = add_joint("Tail1", "Body", [0.0, 0.0, 3.1])
add_box(tail1, [-0.9, -0.9, 0.0], [1.8, 1.8, 3.0], UV_SKIN, mat_skin)

tail2 = add_joint("Tail2", "Tail1", [0.0, 0.0, 2.8])
add_box(tail2, [-0.45, -1.0, 0.0], [0.9, 1.8, 3.0], UV_SKIN, mat_skin)


def base_pose():
    out = {name: {"rot_rad_mc": list(rot)} for name, rot in rest_poses.items()}
    out["Body"]["pos_mc"] = [0.0, BODY_Y, -1.0]
    return out


def make_pose(p, clip_name):
    a = p * TAU
    j = base_pose()
    if clip_name == "idle":
        j["Head"]["rot_rad_mc"] = [0.0, round(0.10 * math.sin(a), 4), 0.0]
        j["Tail1"]["rot_rad_mc"] = [0.0, round(0.16 * math.sin(a), 4), 0.0]
        j["Tail2"]["rot_rad_mc"] = [0.0, round(0.24 * math.sin(a - 0.6), 4), 0.0]
        for side_name, s, grot in GILL_SPECS:
            j[f"Gill{side_name}"]["rot_rad_mc"] = [0.0, round(grot[1] + 0.18 * math.sin(a * 2.0) * s, 4), grot[2]]
    elif clip_name == "walk":
        j["Body"]["pos_mc"] = [0.0, round(BODY_Y - 0.15 * abs(math.sin(a)), 4), -1.0]
        j["Body"]["rot_rad_mc"] = [0.0, round(0.10 * math.sin(a), 4), 0.0]
        j["Head"]["rot_rad_mc"] = [0.0, round(-0.14 * math.sin(a), 4), 0.0]
        j["Tail1"]["rot_rad_mc"] = [0.0, round(0.32 * math.sin(a - 0.8), 4), 0.0]
        j["Tail2"]["rot_rad_mc"] = [0.0, round(0.45 * math.sin(a - 1.5), 4), 0.0]
        j["LegFL"]["rot_rad_mc"] = [round(0.42 * math.sin(a), 4), 0.0, 0.15]
        j["LegBR"]["rot_rad_mc"] = [round(0.42 * math.sin(a), 4), 0.0, -0.15]
        j["LegFR"]["rot_rad_mc"] = [round(-0.42 * math.sin(a), 4), 0.0, -0.15]
        j["LegBL"]["rot_rad_mc"] = [round(-0.42 * math.sin(a), 4), 0.0, 0.15]
    elif clip_name == "nibble":
        dip = math.sin(p * math.pi)
        j["Body"]["pos_mc"] = [0.0, round(BODY_Y - 0.2 * dip, 4), round(-1.0 - 0.9 * dip, 4)]
        j["Head"]["rot_rad_mc"] = [round(0.32 * dip, 4), 0.0, 0.0]
        for side_name, s, grot in GILL_SPECS:
            j[f"Gill{side_name}"]["rot_rad_mc"] = [0.0, round(grot[1] - 0.35 * dip * s, 4), grot[2]]
    return j


CLIPS = [
    ("idle", True, 2.0, 9, 1),
    ("walk", True, 0.8, 9, 55),
    ("nibble", False, 0.65, 9, 85),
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
                obj.location = mc_pos_to_bl(j_val["pos_mc"], is_root_child=(j_name == "Body"))
                obj.keyframe_insert(data_path="location", frame=frame)
    animations_spec[clip_name] = {"loop": loop, "keyframes": keyframes}

scene.frame_set(4)
bpy.context.view_layer.update()

spec_doc = {
    "entity_id": "noclip_backrooms:cave_newt",
    "display_name_zh_tw": "洞穴盲蠑螈",
    "display_name_en_us": "Cave Newt",
    "texture_atlas": {
        "file": "cave_newt.png",
        "width": 256,
        "height": 256,
        "regions": {
            "olm_skin": {"u": 0, "v": 0, "w": 64, "h": 64},
            "coral_gill": {"u": 64, "v": 0, "w": 64, "h": 64},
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
cam.location = (0.78, -1.05, 0.55)
direction = bpy.data.objects["Body"].matrix_world.translation - cam.location
cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("StreamKey", type="POINT")
key.energy = 45.0
key_obj = bpy.data.objects.new("StreamKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (0.8, -0.9, 1.2)

bpy.ops.mesh.primitive_plane_add(size=2.5, location=(0, 0, 0))
floor = bpy.context.active_object
floor.name = "Preview_StreamBed"
floor.data.materials.append(make_mat("CaveBed", (0.16, 0.17, 0.18, 1.0), 0.9))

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
