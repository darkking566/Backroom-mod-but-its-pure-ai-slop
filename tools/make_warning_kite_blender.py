"""Build Warning Kite (警告風箏, Entity 22) in Blender 5.3
and export BoxRig JSON + preview render.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_warning_kite_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "warning_kite"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "warning_kite.json"
BLEND_OUT = ART_DIR / "warning_kite.blend"
PREVIEW_OUT = ART_DIR / "warning_kite_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 150

world = bpy.data.worlds.new("KiteSky")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.06, 0.08, 0.11, 1.0)
bg.inputs[1].default_value = 1.0


def make_mat(name, rgba, roughness=0.45):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = roughness
    return mat


mat_red = make_mat("Kite_Red", (0.86, 0.22, 0.22, 1.0))
mat_yellow = make_mat("Kite_Yellow", (0.94, 0.78, 0.20, 1.0))
mat_blue = make_mat("Kite_Blue", (0.24, 0.56, 0.88, 1.0))
mat_white = make_mat("Kite_White", (0.92, 0.92, 0.94, 1.0))
mat_wire = make_mat("Kite_Wire", (0.55, 0.58, 0.62, 1.0), 0.35)

root = bpy.data.objects.new("WarningKite_Root", None)
scene.collection.objects.link(root)

UV_RED = [0, 0]
UV_YELLOW = [64, 0]
UV_BLUE = [128, 0]
UV_WHITE = [192, 0]
UV_WIRE = [0, 64]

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


# --- Retro Diamond Cartoon Nylon Kite + Flowing Ribbon Tail (Horizontal Wind Flight) ---
# Positive rx (+1.18 rad ~ 68 deg) pitches top vertex forward (-Z) & slightly up, laying the kite horizontally on wind
ROOT_Y = 4.0
kite = add_joint("KiteRoot", "root", [0.0, ROOT_Y, 0.0], [1.18, 0.0, 0.0])

# Diamond tilted sail hub (rotated 45 deg around Z inside kite local plane)
frame = add_joint("Frame", "KiteRoot", [0.0, 0.0, 0.0], [0.0, 0.0, math.pi * 0.25])
# Wire crossbars extending across the diamond diagonals
add_box(frame, [-0.5, -7.2, -0.5], [1.0, 14.4, 1.0], UV_WIRE, mat_wire)
add_box(frame, [-7.2, -0.5, -0.5], [14.4, 1.0, 1.0], UV_WIRE, mat_wire)

# 4 Bright Nylon Sail Quadrants
sail_tl = add_joint("SailTL", "Frame", [0.0, 0.0, 0.2])
add_box(sail_tl, [-6.5, -6.5, -0.35], [6.5, 6.5, 0.7], UV_RED, mat_red)

sail_tr = add_joint("SailTR", "Frame", [0.0, 0.0, 0.2])
add_box(sail_tr, [0.0, -6.5, -0.35], [6.5, 6.5, 0.7], UV_YELLOW, mat_yellow)

sail_bl = add_joint("SailBL", "Frame", [0.0, 0.0, 0.2])
add_box(sail_bl, [-6.5, 0.0, -0.35], [6.5, 6.5, 0.7], UV_BLUE, mat_blue)

sail_br = add_joint("SailBR", "Frame", [0.0, 0.0, 0.2])
add_box(sail_br, [0.0, 0.0, -0.35], [6.5, 6.5, 0.7], UV_WHITE, mat_white)

# 4-Segment Articulated Ribbon Tail streaming horizontally backward (+Z) behind the tail vertex
TAIL_SPECS = [
    ("Tail1", "KiteRoot", [0.0, 9.2, 0.0], 0.24, UV_RED, mat_red),
    ("Tail2", "Tail1", [0.0, 5.2, 0.0], 0.08, UV_YELLOW, mat_yellow),
    ("Tail3", "Tail2", [0.0, 5.2, 0.0], 0.05, UV_BLUE, mat_blue),
    ("Tail4", "Tail3", [0.0, 5.2, 0.0], 0.03, UV_WHITE, mat_white),
]
for name, parent, piv, rx_rest, uv, mat in TAIL_SPECS:
    t = add_joint(name, parent, piv, [rx_rest, 0.0, 0.0])
    add_box(t, [-0.35, 0.0, -0.35], [0.7, 5.5, 0.7], UV_WIRE, mat_wire)
    add_box(t, [-2.2, 2.0, -0.25], [4.4, 1.6, 0.5], uv, mat)

# Hanging mystery tether cord anchored beneath bridle belly (+Z local = down in world) sloping downward & back
tether = add_joint("TetherCord", "KiteRoot", [0.0, 1.5, 0.6], [-0.90, 0.0, 0.0])
add_box(tether, [-0.25, 0.0, -0.25], [0.5, 14.0, 0.5], UV_WIRE, mat_wire)


def smoothstep(x):
    x = max(0.0, min(1.0, x))
    return x * x * (3.0 - 2.0 * x)


def base_pose():
    out = {name: {"rot_rad_mc": list(rot)} for name, rot in rest_poses.items()}
    out["KiteRoot"]["pos_mc"] = [0.0, ROOT_Y, 0.0]
    return out


def make_pose(p, clip_name):
    a = p * TAU
    j = base_pose()
    if clip_name == "soar_glide":
        j["KiteRoot"]["pos_mc"] = [round(1.6 * math.sin(a), 4), round(ROOT_Y + 1.4 * math.sin(a * 2.0), 4), 0.0]
        pitch = 1.18 + 0.09 * math.sin(a * 2.0)
        j["KiteRoot"]["rot_rad_mc"] = [round(pitch, 4), round(0.12 * math.sin(a), 4), round(0.22 * math.cos(a), 4)]
        j["TetherCord"]["rot_rad_mc"] = [round(-(pitch - 0.28), 4), 0.0, round(-0.14 * math.cos(a), 4)]
        for i in range(1, 5):
            ph = a * 2.0 - i * 0.75
            rx_b = TAIL_SPECS[i - 1][3]
            j[f"Tail{i}"]["rot_rad_mc"] = [round(rx_b + 0.14 * math.sin(ph), 4), round(0.26 * math.cos(ph), 4), 0.0]
    elif clip_name == "urgent_flutter":
        j["KiteRoot"]["pos_mc"] = [round(2.4 * math.sin(a * 2.0), 4), round(ROOT_Y + 1.8 * math.cos(a * 2.0), 4), 0.0]
        pitch = 1.12 + 0.15 * math.sin(a * 3.0)
        j["KiteRoot"]["rot_rad_mc"] = [round(pitch, 4), round(0.22 * math.sin(a * 2.0), 4), round(0.30 * math.cos(a * 2.0), 4)]
        j["TetherCord"]["rot_rad_mc"] = [round(-(pitch - 0.32), 4), 0.0, round(-0.20 * math.cos(a * 2.0), 4)]
        for i in range(1, 5):
            ph = a * 3.0 - i * 0.9
            rx_b = TAIL_SPECS[i - 1][3]
            j[f"Tail{i}"]["rot_rad_mc"] = [round(rx_b + 0.22 * math.sin(ph), 4), round(0.38 * math.cos(ph), 4), 0.0]
    elif clip_name == "burst_pop":
        s = smoothstep(p)
        j["KiteRoot"]["pos_mc"] = [0.0, round(ROOT_Y - 3.0 * s, 4), 0.0]
        j["KiteRoot"]["rot_rad_mc"] = [round(1.18 - 0.8 * s, 4), round(1.8 * s, 4), 0.0]
        for corner in ("SailTL", "SailTR", "SailBL", "SailBR"):
            j[corner]["rot_rad_mc"] = [round(0.7 * s, 4), round(0.7 * s, 4), 0.0]
    return j


CLIPS = [
    ("soar_glide", True, 2.2, 15, 1),
    ("urgent_flutter", True, 1.0, 15, 58),
    ("burst_pop", False, 0.5, 15, 88),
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
                obj.location = mc_pos_to_bl(j_val["pos_mc"], is_root_child=(j_name == "KiteRoot"))
                obj.keyframe_insert(data_path="location", frame=frame)
    animations_spec[clip_name] = {"loop": loop, "keyframes": keyframes}

scene.frame_set(10)
bpy.context.view_layer.update()

spec_doc = {
    "entity_id": "noclip_backrooms:warning_kite",
    "display_name_zh_tw": "警告風箏",
    "display_name_en_us": "Warning Kite",
    "texture_atlas": {
        "file": "warning_kite.png",
        "width": 256,
        "height": 256,
        "regions": {
            "red": {"u": 0, "v": 0, "w": 64, "h": 64},
            "yellow": {"u": 64, "v": 0, "w": 64, "h": 64},
            "blue": {"u": 128, "v": 0, "w": 64, "h": 64},
            "white": {"u": 192, "v": 0, "w": 64, "h": 64},
            "wire": {"u": 0, "v": 64, "w": 64, "h": 64},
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
cam.location = (3.4, -2.2, 2.0)
aim_target = bpy.data.objects["KiteRoot"].matrix_world.translation
cam.rotation_euler = (aim_target - cam.location).to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("SkyKey", type="POINT")
key.energy = 260.0
key.color = (1.0, 0.92, 0.78)
key_obj = bpy.data.objects.new("SkyKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (2.5, -3.0, 3.8)

rim = bpy.data.lights.new("BackRim", type="POINT")
rim.energy = 140.0
rim.color = (0.65, 0.80, 1.0)
rim_obj = bpy.data.objects.new("BackRim", rim)
scene.collection.objects.link(rim_obj)
rim_obj.location = (-2.4, 2.4, 2.8)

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
