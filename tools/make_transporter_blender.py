"""Build Transporter (傳送者, Entity 13) in Blender 5.3
and export BoxRig JSON + preview render.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_transporter_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "transporter"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "transporter.json"
BLEND_OUT = ART_DIR / "transporter.blend"
PREVIEW_OUT = ART_DIR / "transporter_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 180

world = bpy.data.worlds.new("TransporterVoid")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.04, 0.045, 0.055, 1.0)
bg.inputs[1].default_value = 1.0


def make_mat(name, rgba, roughness=0.9, emit=0.0):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = roughness
    if emit > 0.0:
        bsdf.inputs["Emission Color"].default_value = rgba
        bsdf.inputs["Emission Strength"].default_value = emit
    return mat


mat_black = make_mat("Transporter_Black", (0.012, 0.012, 0.018, 1.0), 0.98)
mat_hem = make_mat("Transporter_Hem", (0.035, 0.032, 0.036, 1.0), 0.92)
mat_eye = make_mat("Transporter_Eye", (0.88, 0.88, 0.90, 1.0), 0.25, emit=0.6)

root = bpy.data.objects.new("Transporter_Root", None)
scene.collection.objects.link(root)

UV_BLACK = [0, 0]
UV_HEM = [64, 0]
UV_EYE = [128, 0]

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


# --- Legless Levitating Pitch-Black Trench-Coat Silhouette (~2.35 blocks tall) ---
# BodyRoot hovers at y_mc = 1.0; coat tails hang down to y_mc = 20.5 (clear hover gap over y_mc = 24.0)
ROOT_Y = 1.0
body = add_joint("BodyRoot", "root", [0.0, ROOT_Y, 0.0])

coat_torso = add_joint("CoatTorso", "BodyRoot", [0.0, 0.0, 0.0])
add_box(coat_torso, [-4.5, -9.0, -2.6], [9.0, 14.0, 5.2], UV_BLACK, mat_black)
# High upturned trench lapels + collar
add_box(coat_torso, [-4.8, -11.8, -1.8], [1.5, 3.8, 4.4], UV_BLACK, mat_black)
add_box(coat_torso, [3.3, -11.8, -1.8], [1.5, 3.8, 4.4], UV_BLACK, mat_black)
add_box(coat_torso, [-4.2, -12.0, 1.4], [8.4, 3.6, 1.6], UV_BLACK, mat_black)

# Trailing worn/muddy coat skirt panels (missing legs/pelvis underneath)
skirt_l = add_joint("CoatSkirtL", "CoatTorso", [-2.2, 4.5, 0.0], [0.04, 0.0, -0.05])
add_box(skirt_l, [-2.5, 0.0, -2.5], [4.6, 15.0, 5.0], UV_HEM, mat_hem)

skirt_r = add_joint("CoatSkirtR", "CoatTorso", [2.2, 4.5, 0.0], [0.04, 0.0, 0.05])
add_box(skirt_r, [-2.1, 0.0, -2.5], [4.6, 15.0, 5.0], UV_HEM, mat_hem)

skirt_b = add_joint("CoatSkirtB", "CoatTorso", [0.0, 4.5, 1.6], [0.08, 0.0, 0.0])
add_box(skirt_b, [-4.3, 0.0, -1.0], [8.6, 15.5, 2.2], UV_HEM, mat_hem)

# Pitch-black Head with single stark unblinking eye
head = add_joint("Head", "CoatTorso", [0.0, -10.5, 0.0])
add_box(head, [-3.1, -6.5, -3.1], [6.2, 6.8, 6.2], UV_BLACK, mat_black)
add_box(head, [-1.4, -4.4, -3.35], [2.8, 2.2, 0.5], UV_EYE, mat_eye)
add_box(head, [-0.65, -3.9, -3.55], [1.3, 1.3, 0.45], UV_BLACK, mat_black)

# Wide-brimmed telescoping flat-top black hat
hat = add_joint("WideHat", "Head", [0.0, -6.2, 0.0], [-0.04, 0.0, 0.03])
add_box(hat, [-7.2, -1.0, -7.2], [14.4, 1.0, 14.4], UV_BLACK, mat_black)
add_box(hat, [-4.2, -4.2, -4.2], [8.4, 3.2, 8.4], UV_BLACK, mat_black)
add_box(hat, [-3.2, -6.4, -3.2], [6.4, 2.2, 6.4], UV_HEM, mat_hem)

# Two 2-joint elongated reaching arms
arm_l = add_joint("ArmL", "CoatTorso", [-5.4, -8.2, 0.0], [-0.15, 0.0, -0.08])
add_box(arm_l, [-1.2, 0.0, -1.2], [2.4, 9.0, 2.4], UV_BLACK, mat_black)
hand_l = add_joint("HandL", "ArmL", [0.0, 8.5, 0.0], [-0.25, 0.0, 0.0])
add_box(hand_l, [-1.1, 0.0, -1.1], [2.2, 8.5, 2.2], UV_HEM, mat_hem)

arm_r = add_joint("ArmR", "CoatTorso", [5.4, -8.2, 0.0], [-0.15, 0.0, 0.08])
add_box(arm_r, [-1.2, 0.0, -1.2], [2.4, 9.0, 2.4], UV_BLACK, mat_black)
hand_r = add_joint("HandR", "ArmR", [0.0, 8.5, 0.0], [-0.25, 0.0, 0.0])
add_box(hand_r, [-1.1, 0.0, -1.1], [2.2, 8.5, 2.2], UV_HEM, mat_hem)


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
    if clip_name == "float_idle":
        j["BodyRoot"]["pos_mc"] = [0.0, round(ROOT_Y + 1.2 * math.sin(a), 4), 0.0]
        j["CoatTorso"]["rot_rad_mc"] = [round(0.04 * math.sin(a), 4), 0.0, round(0.03 * math.cos(a), 4)]
        j["CoatSkirtL"]["rot_rad_mc"] = [round(0.06 + 0.08 * math.sin(a + 0.4), 4), 0.0, -0.06]
        j["CoatSkirtR"]["rot_rad_mc"] = [round(0.06 + 0.08 * math.cos(a + 0.4), 4), 0.0, 0.06]
        j["CoatSkirtB"]["rot_rad_mc"] = [round(0.10 + 0.09 * math.sin(a), 4), 0.0, 0.0]
        j["Head"]["rot_rad_mc"] = [round(0.04 * math.cos(a), 4), round(0.18 * math.sin(a * 0.5), 4), 0.0]
    elif clip_name == "glide_chase":
        j["BodyRoot"]["pos_mc"] = [0.0, round(ROOT_Y + 0.8 * math.sin(a * 2.0), 4), 0.0]
        j["CoatTorso"]["rot_rad_mc"] = [0.22, 0.0, round(0.05 * math.sin(a), 4)]
        j["Head"]["rot_rad_mc"] = [-0.18, 0.0, 0.0]
        j["CoatSkirtL"]["rot_rad_mc"] = [round(0.28 + 0.08 * math.sin(a), 4), 0.0, -0.10]
        j["CoatSkirtR"]["rot_rad_mc"] = [round(0.28 + 0.08 * math.cos(a), 4), 0.0, 0.10]
        j["CoatSkirtB"]["rot_rad_mc"] = [round(0.36 + 0.10 * math.sin(a), 4), 0.0, 0.0]
        j["ArmL"]["rot_rad_mc"] = [round(-0.95 + 0.12 * math.sin(a), 4), 0.0, -0.16]
        j["ArmR"]["rot_rad_mc"] = [round(-0.95 - 0.12 * math.sin(a), 4), 0.0, 0.16]
        j["HandL"]["rot_rad_mc"] = [-0.35, 0.0, 0.0]
        j["HandR"]["rot_rad_mc"] = [-0.35, 0.0, 0.0]
    elif clip_name == "wall_grab":
        reach = smoothstep(p)
        tremor = 0.06 * math.sin(a * 4.0)
        j["BodyRoot"]["pos_mc"] = [0.0, round(ROOT_Y - 1.0 * reach, 4), round(-3.5 * reach, 4)]
        j["CoatTorso"]["rot_rad_mc"] = [round(0.16 * reach, 4), round(tremor * 0.5, 4), 0.0]
        j["ArmL"]["rot_rad_mc"] = [round(-1.35 * reach + tremor, 4), round(0.25 * reach, 4), -0.18]
        j["ArmR"]["rot_rad_mc"] = [round(-1.35 * reach - tremor, 4), round(-0.25 * reach, 4), 0.18]
        j["HandL"]["rot_rad_mc"] = [round(-0.55 * reach, 4), 0.0, 0.25]
        j["HandR"]["rot_rad_mc"] = [round(-0.55 * reach, 4), 0.0, -0.25]
    elif clip_name == "stagger_recoil":
        recoil = math.sin(smoothstep(p) * math.pi)
        j["BodyRoot"]["pos_mc"] = [0.0, round(ROOT_Y + 1.5 * recoil, 4), round(4.0 * recoil, 4)]
        j["CoatTorso"]["rot_rad_mc"] = [round(-0.28 * recoil, 4), round(0.22 * math.sin(a * 2.0), 4), 0.0]
        j["WideHat"]["rot_rad_mc"] = [round(-0.22 * recoil, 4), 0.0, round(0.18 * recoil, 4)]
        j["ArmL"]["rot_rad_mc"] = [round(-0.4 * recoil, 4), 0.0, -0.55]
        j["ArmR"]["rot_rad_mc"] = [round(-0.4 * recoil, 4), 0.0, 0.55]
    return j


CLIPS = [
    ("float_idle", True, 2.4, 15, 1),
    ("glide_chase", True, 1.0, 15, 60),
    ("wall_grab", False, 1.2, 15, 92),
    ("stagger_recoil", False, 1.0, 15, 130),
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
    "entity_id": "noclip_backrooms:transporter",
    "display_name_zh_tw": "傳送者",
    "display_name_en_us": "Transporter",
    "texture_atlas": {
        "file": "transporter.png",
        "width": 256,
        "height": 256,
        "regions": {
            "black": {"u": 0, "v": 0, "w": 64, "h": 64},
            "hem": {"u": 64, "v": 0, "w": 64, "h": 64},
            "eye": {"u": 128, "v": 0, "w": 64, "h": 64},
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
aim_target = bpy.data.objects["CoatTorso"].matrix_world.translation
cam.rotation_euler = (aim_target - cam.location).to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("SodiumKey", type="POINT")
key.energy = 280.0
key.color = (1.0, 0.82, 0.52)
key_obj = bpy.data.objects.new("SodiumKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (2.8, -3.2, 3.6)

rim = bpy.data.lights.new("NightRim", type="POINT")
rim.energy = 180.0
rim.color = (0.58, 0.70, 0.95)
rim_obj = bpy.data.objects.new("NightRim", rim)
scene.collection.objects.link(rim_obj)
rim_obj.location = (-2.6, 2.8, 2.8)

bpy.ops.mesh.primitive_plane_add(size=6.0, location=(0, 0, 0))
floor = bpy.context.active_object
floor.name = "Preview_Asphalt"
floor.data.materials.append(make_mat("Asphalt", (0.12, 0.12, 0.13, 1.0), 0.9))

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
