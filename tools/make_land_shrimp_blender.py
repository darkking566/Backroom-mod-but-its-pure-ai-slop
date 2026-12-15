"""Build Land Shrimp (旱蝦, Entity 20 - harmless amphibious Anomalocaris creature) in Blender 5.3
and export BoxRig JSON + preview render.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_land_shrimp_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "land_shrimp"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "land_shrimp.json"
BLEND_OUT = ART_DIR / "land_shrimp.blend"
PREVIEW_OUT = ART_DIR / "land_shrimp_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 150

world = bpy.data.worlds.new("LandShrimpStudio")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.06, 0.04, 0.05, 1.0)
bg.inputs[1].default_value = 1.0


def make_mat(name, rgba, roughness=0.55):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = roughness
    return mat


mat_shell = make_mat("Shrimp_Shell", (0.64, 0.34, 0.22, 1.0), 0.45)
mat_flap = make_mat("Shrimp_Flap", (0.82, 0.66, 0.50, 1.0), 0.65)
mat_eye = make_mat("Shrimp_Eye", (0.08, 0.12, 0.14, 1.0), 0.25)
mat_under = make_mat("Shrimp_Under", (0.50, 0.26, 0.18, 1.0), 0.60)

root = bpy.data.objects.new("LandShrimp_Root", None)
scene.collection.objects.link(root)

UV_SHELL = [0, 0]
UV_FLAP = [64, 0]
UV_EYE = [128, 0]
UV_UNDER = [192, 0]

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
    empty.empty_display_size = 0.04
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


# --- Head carapace (Anomalocaris cephalon) ---
BODY_Y = 22.0
body = add_joint("Body", "root", [0.0, BODY_Y, -1.8])
add_box(body, [-2.5, -1.5, -3.5], [5.0, 2.3, 4.2], UV_SHELL, mat_shell)
add_box(body, [-1.9, -1.9, -2.9], [3.8, 0.7, 3.0], UV_UNDER, mat_under)

# Stalked compound eyes
for side_name, s in [("L", -1.0), ("R", 1.0)]:
    eye = add_joint(f"Eye{side_name}", "Body", [2.2 * s, -0.7, -2.5], [0.0, -0.25 * s, -0.22 * s])
    ox = -1.6 if s < 0 else 0.0
    add_box(eye, [ox, -0.35, -0.35], [1.6, 0.7, 0.7], UV_UNDER, mat_under)
    add_box(eye, [ox + (0.0 if s < 0 else 1.2), -0.65, -0.65], [1.2, 1.2, 1.2], UV_EYE, mat_eye)

# Classic curved frontal appendages
APP_REST = [0.16, 0.0, 0.0]
for side_name, s in [("L", -1.0), ("R", 1.0)]:
    app = add_joint(f"Appendage{side_name}", "Body", [1.3 * s, 0.4, -3.4], [APP_REST[0], 0.14 * s, 0.0])
    add_box(app, [-0.45, -0.45, -2.2], [0.9, 0.9, 2.4], UV_UNDER, mat_under)
    add_box(app, [-0.35, 0.25, -3.5], [0.7, 0.9, 1.6], UV_SHELL, mat_shell)
    add_box(app, [-0.25, 0.85, -4.1], [0.5, 0.7, 0.9], UV_FLAP, mat_flap)

# --- 4 segmented tapering trunk plates + 4 pairs of undulating lateral swimming flaps ---
SEG_PARAMS = [
    ("Seg1", "Body", 0.6, 4.8, 2.6, 2.8),
    ("Seg2", "Seg1", 2.4, 4.2, 2.5, 2.7),
    ("Seg3", "Seg2", 2.3, 3.5, 2.4, 2.5),
    ("Seg4", "Seg3", 2.2, 2.7, 2.3, 2.2),
]
FLAP_LIST = []
for idx, (seg_n, parent_n, pz, width, length, flap_len) in enumerate(SEG_PARAMS):
    seg = add_joint(seg_n, parent_n, [0.0, 0.0, pz])
    add_box(seg, [-width * 0.5, -1.2, 0.0], [width, 1.9, length], UV_SHELL, mat_shell)
    for side_name, s in [("L", -1.0), ("R", 1.0)]:
        flap_n = f"Flap{idx + 1}{side_name}"
        flap = add_joint(flap_n, seg_n, [width * 0.48 * s, 0.2, length * 0.5], [0.0, 0.0, -0.06 * s])
        ox = -flap_len if s < 0 else 0.0
        add_box(flap, [ox, -0.25, -length * 0.44], [flap_len, 0.5, length * 0.88], UV_FLAP, mat_flap)
        FLAP_LIST.append((idx, side_name, s, flap_n))

# Wide 3-lobed Cambrian tail fan
tail_fan = add_joint("TailFan", "Seg4", [0.0, -0.1, 2.1], [0.08, 0.0, 0.0])
add_box(tail_fan, [-1.4, -0.3, 0.0], [2.8, 0.6, 2.2], UV_FLAP, mat_flap)
add_box(tail_fan, [-2.5, -0.25, 0.6], [1.4, 0.5, 1.8], UV_SHELL, mat_shell)
add_box(tail_fan, [1.1, -0.25, 0.6], [1.4, 0.5, 1.8], UV_SHELL, mat_shell)


def base_pose():
    out = {name: {"rot_rad_mc": list(rot)} for name, rot in rest_poses.items()}
    out["Body"]["pos_mc"] = [0.0, BODY_Y, -1.8]
    return out


def make_pose(p, clip_name):
    a = p * TAU
    j = base_pose()
    if clip_name == "idle":
        j["Body"]["pos_mc"] = [0.0, round(BODY_Y - 0.1 * math.sin(a), 4), -1.8]
        for idx, side_name, s, flap_n in FLAP_LIST:
            ph = a - idx * 0.7
            j[flap_n]["rot_rad_mc"] = [0.0, 0.0, round((-0.06 + 0.16 * math.sin(ph)) * s, 4)]
        j["AppendageL"]["rot_rad_mc"] = [round(APP_REST[0] + 0.14 * math.sin(a), 4), -0.14, 0.0]
        j["AppendageR"]["rot_rad_mc"] = [round(APP_REST[0] + 0.14 * math.cos(a), 4), 0.14, 0.0]
    elif clip_name == "walk":
        j["Body"]["pos_mc"] = [0.0, round(BODY_Y - 0.25 * abs(math.sin(a)), 4), -1.8]
        j["Body"]["rot_rad_mc"] = [0.0, round(0.08 * math.sin(a), 4), 0.0]
        for sidx, seg_n in enumerate(["Seg1", "Seg2", "Seg3", "Seg4"]):
            ph = a - sidx * 0.8
            j[seg_n]["rot_rad_mc"] = [round(0.06 * math.cos(ph), 4), round(0.10 * math.sin(ph), 4), 0.0]
        for idx, side_name, s, flap_n in FLAP_LIST:
            ph = a - idx * 0.85
            j[flap_n]["rot_rad_mc"] = [0.0, 0.0, round((-0.05 + 0.36 * math.sin(ph)) * s, 4)]
        j["TailFan"]["rot_rad_mc"] = [round(0.14 * math.cos(a - 2.4), 4), round(0.16 * math.sin(a - 2.4), 4), 0.0]
    elif clip_name == "split":
        # Mitosis quiver pulse
        pulse = math.sin(p * math.pi)
        j["Body"]["pos_mc"] = [round(0.7 * math.sin(p * TAU * 2.0) * pulse, 4), round(BODY_Y - 0.6 * pulse, 4), -1.8]
        for idx, side_name, s, flap_n in FLAP_LIST:
            j[flap_n]["rot_rad_mc"] = [0.0, 0.0, round(0.42 * pulse * s, 4)]
    return j


CLIPS = [
    ("idle", True, 2.0, 9, 1),
    ("walk", True, 0.8, 9, 55),
    ("split", False, 0.9, 9, 90),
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

spec_doc = {
    "entity_id": "noclip_backrooms:land_shrimp",
    "display_name_zh_tw": "旱蝦",
    "display_name_en_us": "Land Shrimp",
    "texture_atlas": {
        "file": "land_shrimp.png",
        "width": 256,
        "height": 256,
        "regions": {
            "carapace": {"u": 0, "v": 0, "w": 64, "h": 64},
            "swimming_flaps": {"u": 64, "v": 0, "w": 64, "h": 64},
            "compound_eyes": {"u": 128, "v": 0, "w": 64, "h": 64},
            "underside": {"u": 192, "v": 0, "w": 64, "h": 64},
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
cam.location = (0.95, -1.15, 0.72)
direction = (root.location + bpy.data.objects["Body"].location) - cam.location
cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("ShrimpKey", type="POINT")
key.energy = 60.0
key_obj = bpy.data.objects.new("ShrimpKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (0.9, -1.0, 1.5)

bpy.ops.mesh.primitive_plane_add(size=3.0, location=(0, 0, 0))
floor = bpy.context.active_object
floor.name = "Preview_WoodlandFloor"
floor.data.materials.append(make_mat("WoodlandMoss", (0.28, 0.08, 0.08, 1.0), 0.9))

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
