"""Build Jovial (歡愉者, Phenomenon 35-A / Entity 67-A) in Blender 5.3
and export BoxRig JSON + preview render.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_jovial_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "jovial"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "jovial.json"
BLEND_OUT = ART_DIR / "jovial.blend"
PREVIEW_OUT = ART_DIR / "jovial_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 180

world = bpy.data.worlds.new("DemonsDawnPerimeter")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.045, 0.04, 0.055, 1.0)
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


mat_coat = make_mat("Jovial_Coat", (0.76, 0.62, 0.18, 1.0), 0.72)
mat_trim = make_mat("Jovial_Trim", (0.64, 0.16, 0.22, 1.0), 0.65)
mat_mask = make_mat("Jovial_Mask", (0.90, 0.88, 0.84, 1.0), 0.35)
mat_glow = make_mat("Jovial_SmileGlow", (0.15, 0.06, 0.06, 1.0), 0.25, emit=1.1)

root = bpy.data.objects.new("Jovial_Root", None)
scene.collection.objects.link(root)

UV_COAT = [0, 0]
UV_TRIM = [64, 0]
UV_MASK = [128, 0]
UV_GLOW = [192, 0]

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


# --- Jaunty Masked Jovial (~2.05 blocks tall, grounded on y_mc = 24.0) ---
ROOT_Y = 4.5
body = add_joint("BodyRoot", "root", [0.0, ROOT_Y, 0.0])

torso = add_joint("Torso", "BodyRoot", [0.0, 0.0, 0.0])
add_box(torso, [-4.0, -9.5, -2.4], [8.0, 13.0, 4.8], UV_COAT, mat_coat)

collar = add_joint("RuffleCollar", "Torso", [0.0, -9.5, 0.0])
add_box(collar, [-5.0, -1.2, -3.2], [10.0, 1.8, 6.4], UV_TRIM, mat_trim)

leg_l = add_joint("LegL", "BodyRoot", [-2.0, 3.5, 0.0])
add_box(leg_l, [-1.4, 0.0, -1.4], [2.8, 16.0, 2.8], UV_COAT, mat_coat)

leg_r = add_joint("LegR", "BodyRoot", [2.0, 3.5, 0.0])
add_box(leg_r, [-1.4, 0.0, -1.4], [2.8, 16.0, 2.8], UV_COAT, mat_coat)

# Oversized smiling porcelain mask + tilted party hat
head = add_joint("MaskHead", "Torso", [0.0, -10.5, 0.0], [0.0, 0.0, 0.10])
add_box(head, [-4.2, -8.5, -4.2], [8.4, 8.5, 8.4], UV_MASK, mat_mask)
add_box(head, [-2.8, -6.0, -4.5], [1.8, 1.8, 0.5], UV_GLOW, mat_glow)
add_box(head, [1.0, -6.0, -4.5], [1.8, 1.8, 0.5], UV_GLOW, mat_glow)
add_box(head, [-3.0, -2.8, -4.5], [6.0, 1.8, 0.5], UV_GLOW, mat_glow)

hat = add_joint("PartyHat", "MaskHead", [1.6, -8.3, 0.0], [0.05, 0.0, 0.25])
add_box(hat, [-2.2, -2.5, -2.2], [4.4, 2.5, 4.4], UV_TRIM, mat_trim)
add_box(hat, [-1.3, -5.0, -1.3], [2.6, 2.5, 2.6], UV_COAT, mat_coat)
add_box(hat, [-0.8, -6.2, -0.8], [1.6, 1.2, 1.6], UV_MASK, mat_mask)

# Expressive 2-joint arms
arm_l = add_joint("ArmL", "Torso", [-4.8, -8.5, 0.0], [-0.15, 0.0, -0.18])
add_box(arm_l, [-1.2, 0.0, -1.2], [2.4, 7.5, 2.4], UV_COAT, mat_coat)
fore_l = add_joint("ForearmL", "ArmL", [0.0, 7.2, 0.0], [-0.45, 0.0, 0.0])
add_box(fore_l, [-1.1, 0.0, -1.1], [2.2, 6.8, 2.2], UV_TRIM, mat_trim)

arm_r = add_joint("ArmR", "Torso", [4.8, -8.5, 0.0], [-0.15, 0.0, 0.18])
add_box(arm_r, [-1.2, 0.0, -1.2], [2.4, 7.5, 2.4], UV_COAT, mat_coat)
fore_r = add_joint("ForearmR", "ArmR", [0.0, 7.2, 0.0], [-0.45, 0.0, 0.0])
add_box(fore_r, [-1.1, 0.0, -1.1], [2.2, 6.8, 2.2], UV_TRIM, mat_trim)


def smoothstep(x):
    x = max(0.0, min(1.0, x))
    return x * x * (3.0 - 2.0 * x)


def base_pose():
    out = {name: {"rot_rad_mc": list(rot)} for name, rot in rest_poses.items()}
    out["BodyRoot"]["pos_mc"] = [0.0, ROOT_Y, 0.0]
    return out


def make_pose(p, clip_name):
    a = p * TAU
    j = base_pose()
    if clip_name == "manic_idle":
        j["BodyRoot"]["pos_mc"] = [0.0, round(ROOT_Y + 0.6 * math.sin(a * 2.0), 4), 0.0]
        j["MaskHead"]["rot_rad_mc"] = [round(0.08 * math.sin(a * 2.0), 4), round(0.18 * math.sin(a), 4), round(0.12 + 0.15 * math.cos(a), 4)]
        j["ArmL"]["rot_rad_mc"] = [-0.25, 0.0, round(-0.22 - 0.12 * math.sin(a * 2.0), 4)]
        j["ArmR"]["rot_rad_mc"] = [-0.25, 0.0, round(0.22 + 0.12 * math.sin(a * 2.0), 4)]
    elif clip_name == "skip_chase":
        hop = abs(math.sin(a * 2.0))
        s = math.sin(a)
        j["BodyRoot"]["pos_mc"] = [0.0, round(ROOT_Y - 1.8 * hop, 4), 0.0]
        j["Torso"]["rot_rad_mc"] = [0.16, round(0.14 * s, 4), round(0.10 * s, 4)]
        j["MaskHead"]["rot_rad_mc"] = [-0.1, round(-0.18 * s, 4), round(0.18 * math.cos(a), 4)]
        j["LegL"]["rot_rad_mc"] = [round(0.65 * s, 4), 0.0, 0.0]
        j["LegR"]["rot_rad_mc"] = [round(-0.65 * s, 4), 0.0, 0.0]
        j["ArmL"]["rot_rad_mc"] = [round(-0.55 - 0.55 * s, 4), 0.0, -0.28]
        j["ArmR"]["rot_rad_mc"] = [round(-0.55 + 0.55 * s, 4), 0.0, 0.28]
    elif clip_name == "confetti_rush":
        s = math.sin(smoothstep(p) * math.pi)
        j["Torso"]["rot_rad_mc"] = [round(0.22 * s, 4), 0.0, 0.0]
        j["ArmL"]["rot_rad_mc"] = [round(-1.6 * s, 4), 0.0, -0.42]
        j["ArmR"]["rot_rad_mc"] = [round(-1.6 * s, 4), 0.0, 0.42]
    elif clip_name == "giggle_stun":
        rock = math.sin(a * 3.0)
        j["Torso"]["rot_rad_mc"] = [round(-0.18 + 0.12 * rock, 4), 0.0, round(0.16 * rock, 4)]
        j["MaskHead"]["rot_rad_mc"] = [round(-0.28 + 0.14 * rock, 4), 0.0, round(-0.24 * rock, 4)]
    return j


CLIPS = [
    ("manic_idle", True, 1.8, 15, 1),
    ("skip_chase", True, 0.85, 15, 48),
    ("confetti_rush", False, 0.75, 15, 72),
    ("giggle_stun", True, 1.2, 15, 96),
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
    "entity_id": "noclip_backrooms:jovial",
    "display_name_zh_tw": "歡愉者",
    "display_name_en_us": "Jovial",
    "texture_atlas": {
        "file": "jovial.png",
        "width": 256,
        "height": 256,
        "regions": {
            "coat": {"u": 0, "v": 0, "w": 64, "h": 64},
            "trim": {"u": 64, "v": 0, "w": 64, "h": 64},
            "mask": {"u": 128, "v": 0, "w": 64, "h": 64},
            "glow": {"u": 192, "v": 0, "w": 64, "h": 64},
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
cam.location = (2.8, -3.4, 1.8)
aim_target = bpy.data.objects["Torso"].matrix_world.translation
cam.rotation_euler = (aim_target - cam.location).to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("PartyKey", type="POINT")
key.energy = 240.0
key.color = (1.0, 0.78, 0.85)
key_obj = bpy.data.objects.new("PartyKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (2.5, -2.8, 3.0)

bpy.ops.mesh.primitive_plane_add(size=6.0, location=(0, 0, 0))
floor = bpy.context.active_object
floor.name = "Preview_DawnBrick"
floor.data.materials.append(make_mat("DawnBrick", (0.12, 0.11, 0.13, 1.0), 0.9))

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
