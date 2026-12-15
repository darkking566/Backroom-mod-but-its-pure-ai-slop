"""Build The Mangled (殘缺者, Entity 63 / 163) in Blender 5.3
and export BoxRig JSON + preview render.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_the_mangled_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "the_mangled"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "the_mangled.json"
BLEND_OUT = ART_DIR / "the_mangled.blend"
PREVIEW_OUT = ART_DIR / "the_mangled_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 220

world = bpy.data.worlds.new("MangledFogNight")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.03, 0.035, 0.045, 1.0)
bg.inputs[1].default_value = 1.0


def make_mat(name, rgba, roughness=0.75, emit=0.0):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = roughness
    if emit > 0.0:
        bsdf.inputs["Emission Color"].default_value = rgba
        bsdf.inputs["Emission Strength"].default_value = emit
    return mat


mat_bark = make_mat("Mangled_Bark", (0.06, 0.055, 0.06, 1.0), 0.88)
mat_core = make_mat("Mangled_Core", (0.14, 0.07, 0.07, 1.0), 0.72)
mat_tendril = make_mat("Mangled_Tendril", (0.09, 0.08, 0.09, 1.0), 0.78)
mat_fissure = make_mat("Mangled_Fissure", (0.68, 0.66, 0.62, 1.0), 0.35, emit=0.75)

root = bpy.data.objects.new("TheMangled_Root", None)
scene.collection.objects.link(root)

UV_BARK = [0, 0]
UV_CORE = [64, 0]
UV_TENDRIL = [128, 0]
UV_FISSURE = [192, 0]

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
    empty.empty_display_size = 0.09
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


# --- Towering ~5.8-block (92px) Gnarled Tree-Limb Titan ---
# Base pivot at y_mc = 6.0; bottom of trunk & roots touch y_mc = 24.0 (y_local = +18.0)
BASE_Y = 6.0
trunk_base = add_joint("TrunkBase", "root", [0.0, BASE_Y, 0.0])
add_box(trunk_base, [-9.0, -18.0, -9.0], [18.0, 36.0, 18.0], UV_BARK, mat_bark)
add_box(trunk_base, [-10.5, 4.0, -6.5], [21.0, 14.0, 13.0], UV_BARK, mat_bark)
add_box(trunk_base, [-6.5, 2.0, -10.5], [13.0, 16.0, 21.0], UV_BARK, mat_bark)
add_box(trunk_base, [-5.0, -12.0, -9.6], [10.0, 20.0, 1.8], UV_CORE, mat_core)
add_box(trunk_base, [-2.5, -9.0, -10.0], [5.0, 14.0, 1.0], UV_FISSURE, mat_fissure)

# 4 Grounded Root Buttresses flaring out to ground y_mc = 24.0
ROOT_YAW = [0.75, -0.75, 2.38, -2.38]
for idx, yaw in enumerate(ROOT_YAW, start=1):
    r_joint = add_joint(f"Root{idx}", "TrunkBase", [0.0, 10.0, 0.0], [0.46, yaw, 0.0])
    # At pitch +0.46 rad down, length 18 along -Z drops by 18 * sin(0.46) = 7.98px (from y_mc 16 -> 24)
    add_box(r_joint, [-4.2, -3.5, -18.0], [8.4, 7.0, 16.0], UV_BARK, mat_bark)
    add_box(r_joint, [-3.0, -2.0, -24.5], [6.0, 5.2, 8.0], UV_TENDRIL, mat_tendril)

# MidTrunk: pivots at y_mc = -12.0, rises to y_mc = -36.0
mid_trunk = add_joint("MidTrunk", "TrunkBase", [0.0, -18.0, 0.0], [0.08, 0.0, 0.0])
add_box(mid_trunk, [-8.0, -25.0, -8.0], [16.0, 26.0, 16.0], UV_BARK, mat_bark)
add_box(mid_trunk, [-9.5, -18.0, -4.5], [4.0, 18.0, 11.0], UV_CORE, mat_core)
add_box(mid_trunk, [5.5, -20.0, -6.0], [4.2, 19.0, 10.0], UV_CORE, mat_core)
add_box(mid_trunk, [-3.5, -19.0, -8.4], [7.0, 15.0, 1.4], UV_FISSURE, mat_fissure)

# CrownHub: knotted hollow core + twisted canopy spikes up to y_mc = -68.0 (~5.75 blocks tall)
crown_hub = add_joint("CrownHub", "MidTrunk", [0.0, -24.0, 0.0], [-0.06, 0.0, 0.0])
add_box(crown_hub, [-11.5, -20.0, -11.5], [23.0, 22.0, 23.0], UV_BARK, mat_bark)
add_box(crown_hub, [-14.0, -26.0, -7.0], [8.0, 18.0, 14.0], UV_BARK, mat_bark)
add_box(crown_hub, [6.0, -28.0, -7.0], [8.5, 20.0, 14.0], UV_BARK, mat_bark)
add_box(crown_hub, [-6.5, -32.0, 2.0], [13.0, 16.0, 10.0], UV_BARK, mat_bark)
# Hollow glowing bone-ash maw in crown center
add_box(crown_hub, [-6.0, -15.5, -12.1], [12.0, 12.0, 2.2], UV_CORE, mat_core)
add_box(crown_hub, [-4.0, -13.0, -12.6], [3.0, 8.0, 1.2], UV_FISSURE, mat_fissure)
add_box(crown_hub, [1.2, -12.0, -12.6], [2.8, 7.0, 1.2], UV_FISSURE, mat_fissure)

# 4 Articulated 3-Segment Grasping Tendrils
TENDRIL_DEFS = [
    ("TendrilFL", [-11.0, -14.0, -4.0], 0.85, -0.35),
    ("TendrilFR", [11.0, -14.0, -4.0], -0.85, -0.35),
    ("TendrilBL", [-10.0, -16.0, 6.5], 2.05, -0.45),
    ("TendrilBR", [10.0, -16.0, 6.5], -2.05, -0.45),
]
TENDRIL_SPECS = []
for name, piv, yaw_y, up_rx in TENDRIL_DEFS:
    up = add_joint(f"{name}_Upper", "CrownHub", piv, [up_rx, yaw_y, 0.0])
    add_box(up, [-2.2, -2.2, -18.0], [4.4, 4.4, 18.5], UV_TENDRIL, mat_tendril)
    add_box(up, [-2.6, -2.5, -10.5], [5.2, 5.0, 4.0], UV_CORE, mat_core)

    mid = add_joint(f"{name}_Mid", f"{name}_Upper", [0.0, 0.0, -17.5], [0.68, 0.0, 0.0])
    add_box(mid, [-1.8, -1.8, -17.0], [3.6, 3.6, 17.5], UV_TENDRIL, mat_tendril)
    add_box(mid, [-1.0, -2.0, -13.0], [2.0, 1.2, 7.0], UV_FISSURE, mat_fissure)

    tip = add_joint(f"{name}_Tip", f"{name}_Mid", [0.0, 0.0, -16.5], [0.58, 0.0, 0.0])
    add_box(tip, [-1.3, -1.3, -14.0], [2.6, 2.6, 14.5], UV_BARK, mat_bark)
    add_box(tip, [-0.8, -0.8, -17.5], [1.6, 1.6, 4.5], UV_FISSURE, mat_fissure)

    TENDRIL_SPECS.append((name, yaw_y, up_rx))


def smoothstep(x):
    x = max(0.0, min(1.0, x))
    return x * x * (3.0 - 2.0 * x)


def base_pose():
    out = {name: {"rot_rad_mc": list(rot)} for name, rot in rest_poses.items()}
    out["TrunkBase"]["pos_mc"] = [0.0, BASE_Y, 0.0]
    return out


def make_pose(p, clip_name):
    a = p * TAU
    j = base_pose()
    if clip_name == "idle_sway":
        j["TrunkBase"]["rot_rad_mc"] = [round(0.04 * math.sin(a), 4), 0.0, round(0.04 * math.cos(a), 4)]
        j["MidTrunk"]["rot_rad_mc"] = [round(0.08 + 0.05 * math.sin(a + 0.4), 4), 0.0, round(0.05 * math.sin(a), 4)]
        j["CrownHub"]["rot_rad_mc"] = [round(-0.06 + 0.07 * math.cos(a), 4), round(0.08 * math.sin(a * 0.5), 4), 0.0]
        for idx, (t_name, yaw_y, up_rx) in enumerate(TENDRIL_SPECS):
            ph = a + idx * 1.1
            j[f"{t_name}_Upper"]["rot_rad_mc"] = [round(up_rx + 0.14 * math.sin(ph), 4), yaw_y, round(0.1 * math.cos(ph), 4)]
            j[f"{t_name}_Mid"]["rot_rad_mc"] = [round(0.68 + 0.18 * math.cos(ph), 4), 0.0, 0.0]
            j[f"{t_name}_Tip"]["rot_rad_mc"] = [round(0.58 + 0.22 * math.sin(ph + 0.6), 4), 0.0, 0.0]
    elif clip_name == "stalk_stride":
        bob = 1.6 * abs(math.sin(a * 2.0))
        j["TrunkBase"]["pos_mc"] = [0.0, round(BASE_Y - bob, 4), 0.0]
        j["TrunkBase"]["rot_rad_mc"] = [0.10, round(0.08 * math.sin(a), 4), round(0.06 * math.cos(a), 4)]
        j["MidTrunk"]["rot_rad_mc"] = [round(0.12 + 0.06 * math.sin(a * 2.0), 4), 0.0, 0.0]
        j["CrownHub"]["rot_rad_mc"] = [round(-0.14 + 0.06 * math.cos(a * 2.0), 4), round(-0.08 * math.sin(a), 4), 0.0]
        for idx, yaw in enumerate(ROOT_YAW, start=1):
            ph = a + (0.0 if idx in (1, 4) else math.pi)
            j[f"Root{idx}"]["rot_rad_mc"] = [round(0.46 - 0.16 * max(0.0, math.sin(ph)), 4), round(yaw + 0.22 * math.cos(ph), 4), 0.0]
        for idx, (t_name, yaw_y, up_rx) in enumerate(TENDRIL_SPECS):
            ph = a + idx * 0.8
            j[f"{t_name}_Upper"]["rot_rad_mc"] = [round(up_rx + 0.22 * math.sin(ph), 4), yaw_y, 0.0]
            j[f"{t_name}_Mid"]["rot_rad_mc"] = [round(0.65 + 0.25 * math.cos(ph), 4), 0.0, 0.0]
    elif clip_name == "tendril_telegraph":
        swell = smoothstep(p)
        pulse = 0.08 * math.sin(a * 4.0)
        j["TrunkBase"]["pos_mc"] = [0.0, round(BASE_Y - 1.5 * swell, 4), 0.0]
        j["MidTrunk"]["rot_rad_mc"] = [round(0.08 - 0.20 * swell, 4), 0.0, 0.0]
        j["CrownHub"]["rot_rad_mc"] = [round(-0.06 - 0.16 * swell, 4), 0.0, 0.0]
        for idx, (t_name, yaw_y, up_rx) in enumerate(TENDRIL_SPECS):
            is_front = idx < 2
            aim_yaw = yaw_y * (1.0 - 0.55 * swell) if is_front else yaw_y
            j[f"{t_name}_Upper"]["rot_rad_mc"] = [round(up_rx - (0.48 * swell if is_front else 0.2 * swell) + pulse, 4), round(aim_yaw, 4), 0.0]
            j[f"{t_name}_Mid"]["rot_rad_mc"] = [round(0.68 - 0.52 * swell, 4), 0.0, 0.0]
            j[f"{t_name}_Tip"]["rot_rad_mc"] = [round(0.58 - 0.40 * swell + pulse, 4), 0.0, 0.0]
    elif clip_name == "tendril_snatch":
        snap = math.sin(smoothstep(p) * math.pi)
        j["TrunkBase"]["pos_mc"] = [0.0, round(BASE_Y + 2.2 * snap, 4), round(-5.5 * snap, 4)]
        j["MidTrunk"]["rot_rad_mc"] = [round(0.08 + 0.28 * snap, 4), 0.0, 0.0]
        j["CrownHub"]["rot_rad_mc"] = [round(-0.06 + 0.16 * snap, 4), 0.0, 0.0]
        for idx, (t_name, yaw_y, up_rx) in enumerate(TENDRIL_SPECS):
            is_front = idx < 2
            if is_front:
                j[f"{t_name}_Upper"]["rot_rad_mc"] = [round(up_rx + 0.72 * snap, 4), round(yaw_y * 0.25, 4), 0.0]
                j[f"{t_name}_Mid"]["rot_rad_mc"] = [round(0.32 + 0.65 * snap, 4), 0.0, 0.0]
                j[f"{t_name}_Tip"]["rot_rad_mc"] = [round(0.45 + 0.75 * snap, 4), 0.0, 0.0]
            else:
                j[f"{t_name}_Upper"]["rot_rad_mc"] = [round(up_rx + 0.25 * snap, 4), round(yaw_y * 0.75, 4), 0.0]
    elif clip_name == "stomp_slam":
        slam = math.sin(smoothstep(p) * math.pi)
        j["TrunkBase"]["pos_mc"] = [0.0, round(BASE_Y - 3.5 * math.sin(min(1.0, p * 2.0) * math.pi) + 4.5 * slam, 4), 0.0]
        j["MidTrunk"]["rot_rad_mc"] = [round(0.08 + 0.24 * slam, 4), 0.0, 0.0]
        for idx, (t_name, yaw_y, up_rx) in enumerate(TENDRIL_SPECS):
            j[f"{t_name}_Upper"]["rot_rad_mc"] = [round(up_rx + 0.55 * slam, 4), yaw_y, 0.0]
            j[f"{t_name}_Mid"]["rot_rad_mc"] = [round(0.68 + 0.45 * slam, 4), 0.0, 0.0]
    return j


CLIPS = [
    ("idle_sway", True, 2.8, 15, 1),
    ("stalk_stride", True, 1.2, 15, 72),
    ("tendril_telegraph", False, 1.4, 15, 106),
    ("tendril_snatch", False, 0.9, 15, 144),
    ("stomp_slam", False, 1.0, 15, 170),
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
                obj.location = mc_pos_to_bl(j_val["pos_mc"], is_root_child=(j_name == "TrunkBase"))
                obj.keyframe_insert(data_path="location", frame=frame)
    animations_spec[clip_name] = {"loop": loop, "keyframes": keyframes}

scene.frame_set(10)
bpy.context.view_layer.update()

spec_doc = {
    "entity_id": "noclip_backrooms:the_mangled",
    "display_name_zh_tw": "殘缺者",
    "display_name_en_us": "The Mangled",
    "texture_atlas": {
        "file": "the_mangled.png",
        "width": 256,
        "height": 256,
        "regions": {
            "bark": {"u": 0, "v": 0, "w": 64, "h": 64},
            "core": {"u": 64, "v": 0, "w": 64, "h": 64},
            "tendril": {"u": 128, "v": 0, "w": 64, "h": 64},
            "fissure": {"u": 192, "v": 0, "w": 64, "h": 64},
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
cam.location = (8.8, -10.5, 4.8)
aim_target = bpy.data.objects["MidTrunk"].matrix_world.translation
cam.rotation_euler = (aim_target - cam.location).to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("FogKey", type="POINT")
key.energy = 680.0
key.color = (0.85, 0.88, 1.0)
key_obj = bpy.data.objects.new("FogKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (6.0, -7.0, 6.5)

rim = bpy.data.lights.new("MistRim", type="POINT")
rim.energy = 420.0
rim.color = (0.75, 0.45, 0.40)
rim_obj = bpy.data.objects.new("MistRim", rim)
scene.collection.objects.link(rim_obj)
rim_obj.location = (-5.5, 5.0, 5.0)

bpy.ops.mesh.primitive_plane_add(size=14.0, location=(0, 0, 0))
floor = bpy.context.active_object
floor.name = "Preview_Crater"
floor.data.materials.append(make_mat("CraterFloor", (0.12, 0.11, 0.11, 1.0), 0.9))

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
