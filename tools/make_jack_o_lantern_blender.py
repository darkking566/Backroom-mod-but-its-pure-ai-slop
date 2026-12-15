"""Build Jack-O-Lantern (傑克燈籠) in Blender 5.3
and export BoxRig JSON + preview render.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_jack_o_lantern_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "jack_o_lantern"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "jack_o_lantern.json"
BLEND_OUT = ART_DIR / "jack_o_lantern.blend"
PREVIEW_OUT = ART_DIR / "jack_o_lantern_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 180

world = bpy.data.worlds.new("HalloweenNight")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.04, 0.04, 0.05, 1.0)
bg.inputs[1].default_value = 1.0


def make_mat(name, rgba, roughness=0.72, emit=0.0):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = roughness
    if emit > 0.0:
        bsdf.inputs["Emission Color"].default_value = rgba
        bsdf.inputs["Emission Strength"].default_value = emit
    return mat


mat_cloak = make_mat("Jack_Cloak", (0.14, 0.11, 0.10, 1.0), 0.90)
mat_pumpkin = make_mat("Jack_Pumpkin", (0.82, 0.40, 0.09, 1.0), 0.58)
mat_vine = make_mat("Jack_Vine", (0.18, 0.24, 0.13, 1.0), 0.78)
mat_glow = make_mat("Jack_Glow", (1.0, 0.76, 0.18, 1.0), 0.20, emit=2.8)

root = bpy.data.objects.new("JackOLantern_Root", None)
scene.collection.objects.link(root)

UV_CLOAK = [0, 0]
UV_PUMPKIN = [64, 0]
UV_VINE = [128, 0]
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


# --- Gaunt Scarecrow-Cloak Jack-O-Lantern (~2.1 blocks tall, legs on y_mc = 24.0) ---
ROOT_Y = 4.0
body = add_joint("BodyRoot", "root", [0.0, ROOT_Y, 0.0])

cloak_torso = add_joint("CloakTorso", "BodyRoot", [0.0, 0.0, 0.0])
add_box(cloak_torso, [-4.0, -10.5, -2.5], [8.0, 14.0, 5.0], UV_CLOAK, mat_cloak)
add_box(cloak_torso, [-5.2, -10.5, -1.8], [2.0, 4.0, 4.0], UV_VINE, mat_vine)
add_box(cloak_torso, [3.2, -10.5, -1.8], [2.0, 4.0, 4.0], UV_VINE, mat_vine)

cloak_hem = add_joint("CloakHem", "CloakTorso", [0.0, 3.0, 0.0])
add_box(cloak_hem, [-4.4, 0.0, -2.8], [8.8, 10.5, 5.6], UV_CLOAK, mat_cloak)

leg_l = add_joint("LegL", "BodyRoot", [-2.0, 4.0, 0.0])
add_box(leg_l, [-1.2, 0.0, -1.2], [2.4, 16.0, 2.4], UV_VINE, mat_vine)

leg_r = add_joint("LegR", "BodyRoot", [2.0, 4.0, 0.0])
add_box(leg_r, [-1.2, 0.0, -1.2], [2.4, 16.0, 2.4], UV_VINE, mat_vine)

# Ribbed Carved Pumpkin Head + Crooked Stem + Glowing Face
head = add_joint("PumpkinHead", "CloakTorso", [0.0, -11.0, 0.0], [0.04, 0.0, -0.06])
add_box(head, [-5.0, -9.5, -5.0], [10.0, 9.5, 10.0], UV_PUMPKIN, mat_pumpkin)
add_box(head, [-3.0, -9.8, -5.3], [6.0, 9.8, 10.6], UV_PUMPKIN, mat_pumpkin)
stem = add_joint("Stem", "PumpkinHead", [0.0, -9.6, 0.0], [-0.25, 0.0, 0.18])
add_box(stem, [-1.1, -3.2, -1.1], [2.2, 3.5, 2.2], UV_VINE, mat_vine)

face = add_joint("FaceGlow", "PumpkinHead", [0.0, -4.5, -5.1])
add_box(face, [-3.2, -2.2, -0.45], [2.0, 1.8, 0.5], UV_GLOW, mat_glow)
add_box(face, [1.2, -2.2, -0.45], [2.0, 1.8, 0.5], UV_GLOW, mat_glow)
add_box(face, [-3.2, 1.0, -0.45], [6.4, 1.6, 0.5], UV_GLOW, mat_glow)

# Vine Arms & Claws
arm_l = add_joint("ArmL", "CloakTorso", [-5.0, -9.5, 0.0], [-0.22, 0.0, -0.14])
add_box(arm_l, [-1.1, 0.0, -1.1], [2.2, 9.5, 2.2], UV_VINE, mat_vine)
hand_l = add_joint("HandL", "ArmL", [0.0, 9.0, 0.0], [-0.35, 0.0, 0.0])
add_box(hand_l, [-1.0, 0.0, -1.0], [2.0, 8.0, 2.0], UV_CLOAK, mat_cloak)

arm_r = add_joint("ArmR", "CloakTorso", [5.0, -9.5, 0.0], [-0.22, 0.0, 0.14])
add_box(arm_r, [-1.1, 0.0, -1.1], [2.2, 9.5, 2.2], UV_VINE, mat_vine)
hand_r = add_joint("HandR", "ArmR", [0.0, 9.0, 0.0], [-0.35, 0.0, 0.0])
add_box(hand_r, [-1.0, 0.0, -1.0], [2.0, 8.0, 2.0], UV_CLOAK, mat_cloak)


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
    if clip_name == "lurk_sway":
        j["CloakTorso"]["rot_rad_mc"] = [round(0.05 * math.sin(a), 4), 0.0, round(0.04 * math.cos(a), 4)]
        j["PumpkinHead"]["rot_rad_mc"] = [round(0.04 + 0.06 * math.sin(a), 4), round(0.14 * math.sin(a * 0.5), 4), round(-0.06 + 0.05 * math.cos(a), 4)]
    elif clip_name == "stalk_walk":
        s = math.sin(a)
        j["BodyRoot"]["pos_mc"] = [0.0, round(ROOT_Y - 0.8 * abs(s), 4), 0.0]
        j["LegL"]["rot_rad_mc"] = [round(0.48 * s, 4), 0.0, 0.0]
        j["LegR"]["rot_rad_mc"] = [round(-0.48 * s, 4), 0.0, 0.0]
        j["ArmL"]["rot_rad_mc"] = [round(-0.22 - 0.35 * s, 4), 0.0, -0.14]
        j["ArmR"]["rot_rad_mc"] = [round(-0.22 + 0.35 * s, 4), 0.0, 0.14]
    elif clip_name == "ember_burst":
        swell = math.sin(smoothstep(p) * math.pi)
        j["CloakTorso"]["rot_rad_mc"] = [round(-0.24 * swell, 4), 0.0, 0.0]
        j["PumpkinHead"]["rot_rad_mc"] = [round(-0.35 * swell, 4), 0.0, 0.0]
        j["ArmL"]["rot_rad_mc"] = [round(-1.2 * swell, 4), 0.0, round(-0.55 * swell - 0.14, 4)]
        j["ArmR"]["rot_rad_mc"] = [round(-1.2 * swell, 4), 0.0, round(0.55 * swell + 0.14, 4)]
    elif clip_name == "slash_swipe":
        s = math.sin(smoothstep(p) * math.pi)
        j["CloakTorso"]["rot_rad_mc"] = [0.16 * s, round(-0.4 * s, 4), 0.0]
        j["ArmR"]["rot_rad_mc"] = [round(-1.4 * s, 4), round(0.35 * s, 4), 0.2]
        j["HandR"]["rot_rad_mc"] = [round(-0.55 * s, 4), 0.0, 0.0]
    return j


CLIPS = [
    ("lurk_sway", True, 2.2, 15, 1),
    ("stalk_walk", True, 1.0, 15, 56),
    ("ember_burst", False, 1.1, 15, 86),
    ("slash_swipe", False, 0.7, 15, 118),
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
    "entity_id": "noclip_backrooms:jack_o_lantern",
    "display_name_zh_tw": "傑克燈籠",
    "display_name_en_us": "Jack-O-Lantern",
    "texture_atlas": {
        "file": "jack_o_lantern.png",
        "width": 256,
        "height": 256,
        "regions": {
            "cloak": {"u": 0, "v": 0, "w": 64, "h": 64},
            "pumpkin": {"u": 64, "v": 0, "w": 64, "h": 64},
            "vine": {"u": 128, "v": 0, "w": 64, "h": 64},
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
cam.location = (3.0, -3.6, 1.8)
aim_target = bpy.data.objects["CloakTorso"].matrix_world.translation
cam.rotation_euler = (aim_target - cam.location).to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("EmberKey", type="POINT")
key.energy = 240.0
key.color = (1.0, 0.72, 0.42)
key_obj = bpy.data.objects.new("EmberKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (2.6, -2.8, 3.2)

bpy.ops.mesh.primitive_plane_add(size=6.0, location=(0, 0, 0))
floor = bpy.context.active_object
floor.name = "Preview_Lawn"
floor.data.materials.append(make_mat("DarkLawn", (0.10, 0.12, 0.09, 1.0), 0.9))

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
