"""Build The Bystander (旁觀者, Entity 161) in Blender 5.3
and export BoxRig JSON + preview render.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_the_bystander_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "the_bystander"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "the_bystander.json"
BLEND_OUT = ART_DIR / "the_bystander.blend"
PREVIEW_OUT = ART_DIR / "the_bystander_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 150

world = bpy.data.worlds.new("DimStreet")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.045, 0.05, 0.06, 1.0)
bg.inputs[1].default_value = 1.0


def make_mat(name, rgba, roughness=0.82):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = roughness
    return mat


mat_coat = make_mat("Bystander_Coat", (0.10, 0.11, 0.13, 1.0), 0.85)
mat_shadow = make_mat("Bystander_Shadow", (0.04, 0.045, 0.055, 1.0), 0.92)
mat_hem = make_mat("Bystander_Hem", (0.14, 0.15, 0.17, 1.0), 0.88)

root = bpy.data.objects.new("TheBystander_Root", None)
scene.collection.objects.link(root)

UV_COAT = [0, 0]
UV_SHADOW = [64, 0]
UV_HEM = [128, 0]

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


# --- Eerie ~2.15-block (34px) Tall Trench-Coat Peripheral Silhouette ---
# Root at y_mc = 4.0; Legs & CoatHem touch y_mc = 24.0
ROOT_Y = 4.0
bystander_root = add_joint("Root", "root", [0.0, ROOT_Y, 0.0])

leg_l = add_joint("LegL", "Root", [-1.6, 5.0, 0.0])
add_box(leg_l, [-1.1, 0.0, -1.1], [2.2, 15.0, 2.2], UV_SHADOW, mat_shadow)

leg_r = add_joint("LegR", "Root", [1.6, 5.0, 0.0])
add_box(leg_r, [-1.1, 0.0, -1.1], [2.2, 15.0, 2.2], UV_SHADOW, mat_shadow)

coat_hem = add_joint("CoatHem", "Root", [0.0, 2.0, 0.0])
add_box(coat_hem, [-4.2, 0.0, -2.6], [8.4, 14.5, 5.2], UV_HEM, mat_hem)
add_box(coat_hem, [-4.6, 8.0, -2.8], [9.2, 6.5, 5.6], UV_HEM, mat_hem)

torso = add_joint("Torso", "Root", [0.0, 2.0, 0.0])
add_box(torso, [-3.6, -12.0, -2.1], [7.2, 14.0, 4.2], UV_COAT, mat_coat)

collar = add_joint("Collar", "Torso", [0.0, -12.0, 0.2], [-0.08, 0.0, 0.0])
add_box(collar, [-4.0, -3.2, 0.6], [8.0, 3.6, 1.8], UV_COAT, mat_coat)
add_box(collar, [-4.0, -2.8, -2.4], [1.4, 3.0, 3.4], UV_COAT, mat_coat)
add_box(collar, [2.6, -2.8, -2.4], [1.4, 3.0, 3.4], UV_COAT, mat_coat)

# Slightly tilted featureless dark oval Head
head = add_joint("Head", "Torso", [0.0, -12.5, 0.0], [0.04, 0.0, 0.14])
add_box(head, [-2.7, -8.5, -2.8], [5.4, 8.5, 5.6], UV_SHADOW, mat_shadow)

# Motionless elongated arms hanging flush by the coat
arm_l = add_joint("ArmL", "Torso", [-4.2, -11.0, 0.0], [0.0, 0.0, -0.05])
add_box(arm_l, [-1.0, 0.0, -1.1], [2.0, 16.5, 2.2], UV_COAT, mat_coat)

arm_r = add_joint("ArmR", "Torso", [4.2, -11.0, 0.0], [0.0, 0.0, 0.05])
add_box(arm_r, [-1.0, 0.0, -1.1], [2.0, 16.5, 2.2], UV_COAT, mat_coat)


def smoothstep(x):
    x = max(0.0, min(1.0, x))
    return x * x * (3.0 - 2.0 * x)


def base_pose():
    out = {name: {"rot_rad_mc": list(rot)} for name, rot in rest_poses.items()}
    out["Root"]["pos_mc"] = [0.0, ROOT_Y, 0.0]
    return out


def make_pose(p, clip_name):
    a = p * TAU
    j = base_pose()
    if clip_name == "watch_still":
        j["Torso"]["rot_rad_mc"] = [round(0.02 * math.sin(a), 4), 0.0, 0.0]
        j["Head"]["rot_rad_mc"] = [round(0.04 + 0.03 * math.sin(a), 4), round(0.04 * math.sin(a * 0.5), 4), round(0.14 + 0.04 * math.cos(a), 4)]
        j["CoatHem"]["rot_rad_mc"] = [round(0.03 * math.sin(a), 4), 0.0, round(0.02 * math.cos(a), 4)]
    elif clip_name == "lean_peek":
        lean = math.sin(a)
        j["Torso"]["rot_rad_mc"] = [0.08, 0.0, round(0.14 * lean, 4)]
        j["Head"]["rot_rad_mc"] = [0.06, round(-0.10 * lean, 4), round(0.18 + 0.08 * lean, 4)]
        j["ArmL"]["rot_rad_mc"] = [0.0, 0.0, round(-0.05 - 0.06 * lean, 4)]
        j["ArmR"]["rot_rad_mc"] = [0.0, 0.0, round(0.05 + 0.06 * lean, 4)]
    elif clip_name == "vanish_dissolve":
        diss = smoothstep(p)
        j["Root"]["pos_mc"] = [0.0, round(ROOT_Y - 1.8 * diss, 4), round(2.5 * diss, 4)]
        j["Torso"]["rot_rad_mc"] = [round(-0.18 * diss, 4), round(0.35 * diss, 4), 0.0]
        j["CoatHem"]["rot_rad_mc"] = [round(-0.22 * diss, 4), round(-0.25 * diss, 4), 0.0]
        j["Head"]["rot_rad_mc"] = [round(-0.20 * diss, 4), 0.0, round(0.28 * diss, 4)]
    return j


CLIPS = [
    ("watch_still", True, 3.0, 15, 1),
    ("lean_peek", True, 2.2, 15, 76),
    ("vanish_dissolve", False, 0.45, 15, 132),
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
                obj.location = mc_pos_to_bl(j_val["pos_mc"], is_root_child=(j_name == "Root"))
                obj.keyframe_insert(data_path="location", frame=frame)
    animations_spec[clip_name] = {"loop": loop, "keyframes": keyframes}

scene.frame_set(10)
bpy.context.view_layer.update()

spec_doc = {
    "entity_id": "noclip_backrooms:the_bystander",
    "display_name_zh_tw": "旁觀者",
    "display_name_en_us": "The Bystander",
    "texture_atlas": {
        "file": "the_bystander.png",
        "width": 256,
        "height": 256,
        "regions": {
            "coat": {"u": 0, "v": 0, "w": 64, "h": 64},
            "shadow": {"u": 64, "v": 0, "w": 64, "h": 64},
            "hem": {"u": 128, "v": 0, "w": 64, "h": 64},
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
cam.location = (3.0, -3.6, 1.7)
aim_target = bpy.data.objects["Torso"].matrix_world.translation
cam.rotation_euler = (aim_target - cam.location).to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("SodiumKey", type="POINT")
key.energy = 240.0
key.color = (1.0, 0.80, 0.55)
key_obj = bpy.data.objects.new("SodiumKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (2.6, -2.8, 3.4)

rim = bpy.data.lights.new("StreetRim", type="POINT")
rim.energy = 150.0
rim.color = (0.55, 0.68, 0.90)
rim_obj = bpy.data.objects.new("StreetRim", rim)
scene.collection.objects.link(rim_obj)
rim_obj.location = (-2.4, 2.4, 2.8)

bpy.ops.mesh.primitive_plane_add(size=6.0, location=(0, 0, 0))
floor = bpy.context.active_object
floor.name = "Preview_Sidewalk"
floor.data.materials.append(make_mat("Sidewalk", (0.14, 0.14, 0.15, 1.0), 0.9))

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
