"""Build Nightwood Critter (夜林默獸) in Blender 5.3
and export BoxRig JSON + preview render.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_nightwood_critter_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "nightwood_critter"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "nightwood_critter.json"
BLEND_OUT = ART_DIR / "nightwood_critter.blend"
PREVIEW_OUT = ART_DIR / "nightwood_critter_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 140

world = bpy.data.worlds.new("NightwoodForest")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.04, 0.05, 0.06, 1.0)
bg.inputs[1].default_value = 1.0


def make_mat(name, rgba, roughness=0.82, emit=0.0):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = roughness
    if emit > 0.0:
        bsdf.inputs["Emission Color"].default_value = rgba
        bsdf.inputs["Emission Strength"].default_value = emit
    return mat


mat_fur = make_mat("Critter_Fur", (0.14, 0.15, 0.17, 1.0), 0.88)
mat_belly = make_mat("Critter_Belly", (0.24, 0.24, 0.26, 1.0), 0.90)
mat_eye = make_mat("Critter_Eye", (0.72, 0.78, 0.86, 1.0), 0.20, emit=0.9)

root = bpy.data.objects.new("NightwoodCritter_Root", None)
scene.collection.objects.link(root)

UV_FUR = [0, 0]
UV_BELLY = [64, 0]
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


# --- Silent Nocturnal Hare / Marten (~0.65 block tall, legs touch y_mc = 24.0) ---
ROOT_Y = 18.0
body = add_joint("BodyRoot", "root", [0.0, ROOT_Y, 0.0])
add_box(body, [-3.0, -2.5, -4.5], [6.0, 5.0, 9.0], UV_FUR, mat_fur)
add_box(body, [-2.2, 1.0, -4.0], [4.4, 2.0, 8.0], UV_BELLY, mat_belly)

head = add_joint("Head", "BodyRoot", [0.0, -2.2, -4.2], [0.06, 0.0, 0.0])
add_box(head, [-2.4, -3.2, -4.2], [4.8, 4.2, 4.6], UV_FUR, mat_fur)
add_box(head, [-1.4, -1.6, -5.0], [2.8, 2.0, 1.2], UV_BELLY, mat_belly)
add_box(head, [-2.55, -2.1, -3.2], [0.4, 1.0, 1.1], UV_EYE, mat_eye)
add_box(head, [2.15, -2.1, -3.2], [0.4, 1.0, 1.1], UV_EYE, mat_eye)

ear_l = add_joint("EarL", "Head", [-1.4, -3.0, -1.2], [0.22, 0.0, -0.14])
add_box(ear_l, [-0.8, -5.5, -0.8], [1.6, 5.5, 1.2], UV_FUR, mat_fur)

ear_r = add_joint("EarR", "Head", [1.4, -3.0, -1.2], [0.22, 0.0, 0.14])
add_box(ear_r, [-0.8, -5.5, -0.8], [1.6, 5.5, 1.2], UV_FUR, mat_fur)

tail = add_joint("Tail", "BodyRoot", [0.0, -1.0, 4.4], [-0.3, 0.0, 0.0])
add_box(tail, [-1.4, -1.4, 0.0], [2.8, 2.8, 3.0], UV_BELLY, mat_belly)

# Four nimble legs extending down to y_mc = 24.0 (y_local = +6.0)
for name, px, pz in (("LegFL", -2.1, -3.0), ("LegFR", 2.1, -3.0), ("LegBL", -2.3, 3.0), ("LegBR", 2.3, 3.0)):
    leg = add_joint(name, "BodyRoot", [px, 1.5, pz])
    add_box(leg, [-0.9, 0.0, -1.0], [1.8, 4.5, 2.0], UV_FUR, mat_fur)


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
    if clip_name == "idle_freeze":
        j["Head"]["rot_rad_mc"] = [round(0.06 + 0.03 * math.sin(a), 4), round(0.06 * math.sin(a * 0.5), 4), 0.0]
        j["EarL"]["rot_rad_mc"] = [round(0.22 + 0.08 * math.sin(a * 2.0), 4), 0.0, -0.14]
        j["EarR"]["rot_rad_mc"] = [round(0.22 - 0.08 * math.sin(a * 2.0), 4), 0.0, 0.14]
    elif clip_name == "hop_flee":
        # One complete, graceful rabbit bound arc: coil (0..0.22) -> airborne parabola (0.22..0.78) -> cushion (0.78..1.0)
        if p < 0.22:
            t = smoothstep(p / 0.22)
            y_off = 0.7 * t
            pitch = 0.16 * t
            fl_r = 0.25 * t
            bl_r = -0.65 * t
            ear_b = 0.22 + 0.10 * t
        elif p < 0.78:
            u = (p - 0.22) / 0.56
            arc = math.sin(u * math.pi)
            phase = math.cos(u * math.pi)
            c = smoothstep(1.0 - abs(2.0 * u - 1.0))
            y_off = 0.7 * (1.0 - arc) - 4.2 * arc
            pitch = -0.34 * phase
            fl_r = 0.25 * (1.0 - arc) - 0.85 * arc
            bl_r = -0.65 * (1.0 - c) + 1.10 * arc
            ear_b = 0.22 + 0.42 * arc
        else:
            t = smoothstep((p - 0.78) / 0.22)
            y_off = 0.5 * math.sin(t * math.pi)
            pitch = 0.14 * (1.0 - t)
            fl_r = 0.18 * (1.0 - t)
            bl_r = -0.40 * (1.0 - t)
            ear_b = 0.22
        j["BodyRoot"]["pos_mc"] = [0.0, round(ROOT_Y + y_off, 4), 0.0]
        j["BodyRoot"]["rot_rad_mc"] = [round(pitch, 4), 0.0, 0.0]
        j["Head"]["rot_rad_mc"] = [round(0.06 - pitch * 0.45, 4), 0.0, 0.0]
        j["LegFL"]["rot_rad_mc"] = [round(fl_r, 4), 0.0, 0.0]
        j["LegFR"]["rot_rad_mc"] = [round(fl_r, 4), 0.0, 0.0]
        j["LegBL"]["rot_rad_mc"] = [round(bl_r, 4), 0.0, 0.0]
        j["LegBR"]["rot_rad_mc"] = [round(bl_r, 4), 0.0, 0.0]
        j["EarL"]["rot_rad_mc"] = [round(ear_b, 4), 0.0, -0.16]
        j["EarR"]["rot_rad_mc"] = [round(ear_b, 4), 0.0, 0.16]
    elif clip_name == "nose_twitch":
        tw = math.sin(a * 2.0)
        j["Head"]["rot_rad_mc"] = [round(0.06 + 0.04 * tw, 4), round(0.12 * math.sin(a), 4), 0.0]
        j["EarL"]["rot_rad_mc"] = [round(0.22 + 0.08 * tw, 4), 0.0, -0.14]
        j["EarR"]["rot_rad_mc"] = [round(0.22 + 0.08 * tw, 4), 0.0, 0.14]
        j["Tail"]["rot_rad_mc"] = [round(-0.3 + 0.12 * tw, 4), 0.0, 0.0]
    return j


CLIPS = [
    ("idle_freeze", True, 2.0, 15, 1),
    ("hop_flee", True, 0.80, 15, 52),
    ("nose_twitch", True, 2.2, 15, 76),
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
    "entity_id": "noclip_backrooms:nightwood_critter",
    "display_name_zh_tw": "夜林默獸",
    "display_name_en_us": "Nightwood Critter",
    "texture_atlas": {
        "file": "nightwood_critter.png",
        "width": 256,
        "height": 256,
        "regions": {
            "fur": {"u": 0, "v": 0, "w": 64, "h": 64},
            "belly": {"u": 64, "v": 0, "w": 64, "h": 64},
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
cam.location = (1.6, -2.0, 1.0)
aim_target = bpy.data.objects["BodyRoot"].matrix_world.translation
cam.rotation_euler = (aim_target - cam.location).to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("MoonKey", type="POINT")
key.energy = 120.0
key.color = (0.76, 0.85, 1.0)
key_obj = bpy.data.objects.new("MoonKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (1.8, -2.0, 2.2)

bpy.ops.mesh.primitive_plane_add(size=4.0, location=(0, 0, 0))
floor = bpy.context.active_object
floor.name = "Preview_Forest"
floor.data.materials.append(make_mat("ForestSoil", (0.08, 0.10, 0.08, 1.0), 0.9))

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
