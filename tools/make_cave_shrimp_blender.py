"""Build Blind Cave Shrimp (盲眼洞蝦, Level 8 stream) in Blender 5.3
and export BoxRig JSON + preview render.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_cave_shrimp_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "cave_shrimp"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "cave_shrimp.json"
BLEND_OUT = ART_DIR / "cave_shrimp.blend"
PREVIEW_OUT = ART_DIR / "cave_shrimp_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 130

world = bpy.data.worlds.new("StreamShrimp")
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


mat_shell = make_mat("Shrimp_MilkyShell", (0.94, 0.92, 0.89, 1.0), 0.30)
mat_append = make_mat("Shrimp_WhiteLimb", (0.86, 0.84, 0.80, 1.0), 0.45)

root = bpy.data.objects.new("CaveShrimp_Root", None)
scene.collection.objects.link(root)

UV_SHELL = [0, 0]
UV_APPEND = [64, 0]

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
    rest_poses[name] = list(rest_poses.get(name, rest_rot_mc))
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


BODY_Y = 22.0
body = add_joint("Body", "root", [0.0, BODY_Y, -0.8])
add_box(body, [-1.1, -1.0, -2.2], [2.2, 1.9, 3.6], UV_SHELL, mat_shell)
add_box(body, [-0.5, -0.6, -3.2], [1.0, 0.8, 1.2], UV_SHELL, mat_shell)

# Twin long probing antennae (blind cave sense!)
ant_l = add_joint("AntennaL", "Body", [-0.6, -0.2, -2.9], [-0.15, 0.35, 0.0])
add_box(ant_l, [-0.2, -0.2, -4.6], [0.4, 0.4, 4.6], UV_APPEND, mat_append)
ant_r = add_joint("AntennaR", "Body", [0.6, -0.2, -2.9], [-0.15, -0.35, 0.0])
add_box(ant_r, [-0.2, -0.2, -4.6], [0.4, 0.4, 4.6], UV_APPEND, mat_append)

# 3 pairs of delicate swimmeret/walking legs
LEG_NAMES = []
for idx, pz in enumerate([-1.4, -0.3, 0.8]):
    for side_name, s in [("L", -1.0), ("R", 1.0)]:
        lname = f"Leg{idx + 1}{side_name}"
        leg = add_joint(lname, "Body", [0.9 * s, 0.7, pz], [0.0, 0.0, 0.35 * s])
        ox = -0.35 if s < 0 else -0.05
        add_box(leg, [ox, 0.0, -0.2], [0.4, 1.3, 0.4], UV_APPEND, mat_append)
        LEG_NAMES.append((idx, s, lname))

# Curved 2-segment abdomen + fan tail
tail1 = add_joint("Tail1", "Body", [0.0, 0.1, 1.4], [0.22, 0.0, 0.0])
add_box(tail1, [-0.95, -0.85, 0.0], [1.9, 1.6, 2.2], UV_SHELL, mat_shell)

tail2 = add_joint("Tail2", "Tail1", [0.0, 0.1, 2.0], [0.24, 0.0, 0.0])
add_box(tail2, [-0.7, -0.65, 0.0], [1.4, 1.3, 1.8], UV_SHELL, mat_shell)
add_box(tail2, [-1.5, -0.2, 1.6], [3.0, 0.4, 1.3], UV_APPEND, mat_append)


def base_pose():
    out = {name: {"rot_rad_mc": list(rot)} for name, rot in rest_poses.items()}
    out["Body"]["pos_mc"] = [0.0, BODY_Y, -0.8]
    return out


def make_pose(p, clip_name):
    a = p * TAU
    j = base_pose()
    if clip_name == "idle":
        j["Body"]["pos_mc"] = [0.0, round(BODY_Y + 0.12 * math.sin(a), 4), -0.8]
        j["AntennaL"]["rot_rad_mc"] = [round(-0.15 + 0.12 * math.sin(a), 4), round(0.35 + 0.18 * math.cos(a), 4), 0.0]
        j["AntennaR"]["rot_rad_mc"] = [round(-0.15 + 0.12 * math.cos(a), 4), round(-0.35 - 0.18 * math.sin(a), 4), 0.0]
        for idx, s, lname in LEG_NAMES:
            j[lname]["rot_rad_mc"] = [round(0.28 * math.sin(a * 2.0 + idx), 4), 0.0, round(0.35 * s, 4)]
    elif clip_name == "swim":
        j["Body"]["pos_mc"] = [0.0, round(BODY_Y - 0.25 + 0.2 * math.sin(a * 2.0), 4), -0.8]
        j["Tail1"]["rot_rad_mc"] = [round(0.22 + 0.25 * math.sin(a), 4), 0.0, 0.0]
        j["Tail2"]["rot_rad_mc"] = [round(0.24 + 0.35 * math.sin(a - 0.8), 4), 0.0, 0.0]
        for idx, s, lname in LEG_NAMES:
            j[lname]["rot_rad_mc"] = [round(0.55 * math.sin(a * 2.0 + idx * 0.9), 4), 0.0, round(0.35 * s, 4)]
    elif clip_name == "nibble":
        dip = math.sin(p * math.pi)
        j["Body"]["pos_mc"] = [0.0, round(BODY_Y + 0.2 * dip, 4), round(-0.8 - 0.9 * dip, 4)]
        j["AntennaL"]["rot_rad_mc"] = [round(0.18 * dip, 4), 0.20, 0.0]
        j["AntennaR"]["rot_rad_mc"] = [round(0.18 * dip, 4), -0.20, 0.0]
    return j


CLIPS = [
    ("idle", True, 1.8, 9, 1),
    ("swim", True, 0.7, 9, 50),
    ("nibble", False, 0.6, 9, 80),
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
    "entity_id": "noclip_backrooms:cave_shrimp",
    "display_name_zh_tw": "盲眼洞蝦",
    "display_name_en_us": "Blind Cave Shrimp",
    "texture_atlas": {
        "file": "cave_shrimp.png",
        "width": 256,
        "height": 256,
        "regions": {
            "milky_shell": {"u": 0, "v": 0, "w": 64, "h": 64},
            "white_limb": {"u": 64, "v": 0, "w": 64, "h": 64},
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
cam.location = (0.65, -0.90, 0.50)
direction = bpy.data.objects["Body"].matrix_world.translation - cam.location
cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("StreamKey", type="POINT")
key.energy = 42.0
key_obj = bpy.data.objects.new("StreamKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (0.7, -0.8, 1.1)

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
