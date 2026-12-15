"""Build Eyeless Cave Fish (無眼洞魚, Level 8 Multidimensional Path stream) in Blender 5.3
and export BoxRig JSON + preview render.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_eyeless_fish_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "eyeless_fish"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "eyeless_fish.json"
BLEND_OUT = ART_DIR / "eyeless_fish.blend"
PREVIEW_OUT = ART_DIR / "eyeless_fish_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 130

world = bpy.data.worlds.new("StreamStudio")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.04, 0.08, 0.10, 1.0)
bg.inputs[1].default_value = 1.0


def make_mat(name, rgba, roughness=0.40):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = roughness
    return mat


mat_body = make_mat("Fish_PaleBody", (0.92, 0.80, 0.80, 1.0), 0.35)
mat_gill = make_mat("Fish_RosyGill", (0.88, 0.56, 0.60, 1.0), 0.45)
mat_fin = make_mat("Fish_PearlescentFin", (0.96, 0.94, 0.95, 1.0), 0.25)

root = bpy.data.objects.new("EyelessFish_Root", None)
scene.collection.objects.link(root)

UV_BODY = [0, 0]
UV_GILL = [64, 0]
UV_FIN = [128, 0]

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


# --- Sleek pale eyeless cavefish (~9 px long, ~3.4 px tall) ---
BODY_Y = 21.8
body = add_joint("Body", "root", [0.0, BODY_Y, -1.2])
add_box(body, [-1.4, -1.5, -2.5], [2.8, 3.0, 5.2], UV_BODY, mat_body)
# Smooth eyeless snout + faint rosy gill cover slits (explicitly NO eyes!)
add_box(body, [-1.2, -1.1, -4.0], [2.4, 2.2, 1.7], UV_BODY, mat_body)
add_box(body, [-1.55, -1.0, -1.7], [0.3, 2.0, 0.9], UV_GILL, mat_gill)
add_box(body, [1.25, -1.0, -1.7], [0.3, 2.0, 0.9], UV_GILL, mat_gill)

# Delicate translucent dorsal & pectoral fins
dorsal = add_joint("DorsalFin", "Body", [0.0, -1.5, 0.4])
add_box(dorsal, [-0.25, -1.4, -0.6], [0.5, 1.5, 2.2], UV_FIN, mat_fin)

fin_l = add_joint("FinL", "Body", [-1.4, 0.4, -1.0], [0.0, -0.35, -0.25])
add_box(fin_l, [-1.7, -0.3, 0.0], [1.7, 0.5, 1.5], UV_FIN, mat_fin)
fin_r = add_joint("FinR", "Body", [1.4, 0.4, -1.0], [0.0, 0.35, 0.25])
add_box(fin_r, [0.0, -0.3, 0.0], [1.7, 0.5, 1.5], UV_FIN, mat_fin)

# 2-segment caudal tail + forked tail fin
tail1 = add_joint("Tail1", "Body", [0.0, 0.0, 2.6])
add_box(tail1, [-1.0, -1.2, 0.0], [2.0, 2.4, 2.5], UV_BODY, mat_body)

tail2 = add_joint("Tail2", "Tail1", [0.0, 0.0, 2.4])
add_box(tail2, [-0.3, -1.6, 0.0], [0.6, 1.5, 2.2], UV_FIN, mat_fin)
add_box(tail2, [-0.3, 0.1, 0.0], [0.6, 1.5, 2.2], UV_FIN, mat_fin)


def base_pose():
    out = {name: {"rot_rad_mc": list(rot)} for name, rot in rest_poses.items()}
    out["Body"]["pos_mc"] = [0.0, BODY_Y, -1.2]
    return out


def make_pose(p, clip_name):
    a = p * TAU
    j = base_pose()
    if clip_name == "idle":
        j["Body"]["pos_mc"] = [0.0, round(BODY_Y + 0.25 * math.sin(a), 4), -1.2]
        j["Tail1"]["rot_rad_mc"] = [0.0, round(0.18 * math.sin(a), 4), 0.0]
        j["Tail2"]["rot_rad_mc"] = [0.0, round(0.24 * math.sin(a - 0.7), 4), 0.0]
        j["FinL"]["rot_rad_mc"] = [0.0, round(-0.35 + 0.18 * math.sin(a * 2.0), 4), -0.25]
        j["FinR"]["rot_rad_mc"] = [0.0, round(0.35 - 0.18 * math.sin(a * 2.0), 4), 0.25]
    elif clip_name == "swim":
        j["Body"]["pos_mc"] = [0.0, round(BODY_Y + 0.18 * math.sin(a * 2.0), 4), -1.2]
        j["Body"]["rot_rad_mc"] = [0.0, round(0.14 * math.sin(a), 4), 0.0]
        j["Tail1"]["rot_rad_mc"] = [0.0, round(0.38 * math.sin(a - 0.8), 4), 0.0]
        j["Tail2"]["rot_rad_mc"] = [0.0, round(0.52 * math.sin(a - 1.5), 4), 0.0]
        j["FinL"]["rot_rad_mc"] = [0.0, round(-0.42 + 0.28 * math.sin(a * 2.0), 4), -0.22]
        j["FinR"]["rot_rad_mc"] = [0.0, round(0.42 - 0.28 * math.sin(a * 2.0), 4), 0.22]
    elif clip_name == "nibble":
        dart = math.sin(p * math.pi)
        j["Body"]["pos_mc"] = [0.0, round(BODY_Y - 0.3 * dart, 4), round(-1.2 - 1.4 * dart, 4)]
        j["Body"]["rot_rad_mc"] = [round(0.28 * math.sin(p * TAU), 4), 0.0, 0.0]
        j["Tail1"]["rot_rad_mc"] = [0.0, round(0.42 * math.sin(p * TAU * 2.0), 4), 0.0]
        j["Tail2"]["rot_rad_mc"] = [0.0, round(0.55 * math.cos(p * TAU * 2.0), 4), 0.0]
    return j


CLIPS = [
    ("idle", True, 2.0, 9, 1),
    ("swim", True, 0.75, 9, 55),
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
    "entity_id": "noclip_backrooms:eyeless_fish",
    "display_name_zh_tw": "無眼洞魚",
    "display_name_en_us": "Eyeless Cave Fish",
    "texture_atlas": {
        "file": "eyeless_fish.png",
        "width": 256,
        "height": 256,
        "regions": {
            "pale_body": {"u": 0, "v": 0, "w": 64, "h": 64},
            "rosy_gill": {"u": 64, "v": 0, "w": 64, "h": 64},
            "pearlescent_fin": {"u": 128, "v": 0, "w": 64, "h": 64},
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
cam.location = (0.75, -0.95, 0.55)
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
