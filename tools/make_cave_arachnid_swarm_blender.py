"""Build Cave Arachnid Swarm (洞穴蛛蟎群: spiders + ticks + mites) in Blender 5.3 and export BoxRig JSON + preview.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_cave_arachnid_swarm_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "cave_arachnid_swarm"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "cave_arachnid_swarm.json"
BLEND_OUT = ART_DIR / "cave_arachnid_swarm.blend"
PREVIEW_OUT = ART_DIR / "cave_arachnid_swarm_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 120

world = bpy.data.worlds.new("SwarmCave")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.04, 0.04, 0.045, 1.0)
bg.inputs[1].default_value = 1.0


def make_mat(name, rgba, roughness=0.55, emit=0.0):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = roughness
    if emit > 0.0:
        bsdf.inputs["Emission Color"].default_value = rgba
        bsdf.inputs["Emission Strength"].default_value = emit
    return mat


mat_spider = make_mat("Swarm_Spider", (0.09, 0.08, 0.08, 1.0), 0.48)
mat_leg = make_mat("Swarm_Leg", (0.16, 0.13, 0.11, 1.0), 0.62)
mat_tick = make_mat("Swarm_Tick", (0.34, 0.10, 0.08, 1.0), 0.35)
mat_mite = make_mat("Swarm_Mite", (0.58, 0.50, 0.40, 1.0), 0.72)
mat_eye = make_mat("Swarm_Eye", (0.85, 0.20, 0.14, 1.0), 0.20, emit=1.5)
mat_belly = make_mat("Swarm_Belly", (0.14, 0.10, 0.10, 1.0), 0.70)

root = bpy.data.objects.new("Swarm_Root", None)
scene.collection.objects.link(root)

UV_SPIDER = [0, 0]
UV_LEG = [64, 0]
UV_TICK = [128, 0]
UV_MITE = [192, 0]
UV_EYE = [0, 64]
UV_BELLY = [64, 64]

parts_spec = []
joints_bl = {}
rest_poses = {}
ground_positions = {}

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
    ground_positions[name] = list(pivot_mc)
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


swarm_root = add_joint("SwarmRoot", "root", [0.0, 24.0, 0.0])

# 4 small cave spiders (compact body + plump abdomen + 3 splayed leg pairs + eyespots)
SPIDERS = [
    ("Spider1", -3.4, -1.6, -2.8,  0.22, 1.05),
    ("Spider2",  3.2, -1.7, -1.9, -0.35, 0.95),
    ("Spider3", -2.2, -1.8,  2.7,  0.48, 1.00),
    ("Spider4",  2.8, -1.6,  2.9, -0.52, 0.92),
]

LEG_JOINTS = []
SPECIMENS = []

for name, gx, gy, gz, gyaw, sc in SPIDERS:
    sp = add_joint(name, "SwarmRoot", [gx, gy, gz], [0.0, gyaw, 0.0])
    # Head + bulbous abdomen
    add_box(sp, [-1.1 * sc, -0.8 * sc, -1.5 * sc], [2.2 * sc, 1.4 * sc, 2.0 * sc], UV_SPIDER, mat_spider)
    add_box(sp, [-1.3 * sc, -1.1 * sc, 0.5 * sc], [2.6 * sc, 1.8 * sc, 2.5 * sc], UV_SPIDER, mat_spider)
    add_box(sp, [-0.9 * sc,  0.5 * sc, -0.8 * sc], [1.8 * sc, 0.4 * sc, 2.2 * sc], UV_BELLY, mat_belly)
    # Eyespots
    add_box(sp, [-0.65 * sc, -0.5 * sc, -1.65 * sc], [0.45 * sc, 0.45 * sc, 0.3], UV_EYE, mat_eye)
    add_box(sp, [0.20 * sc, -0.5 * sc, -1.65 * sc], [0.45 * sc, 0.45 * sc, 0.3], UV_EYE, mat_eye)
    for l_idx, (pz, y_spread) in enumerate([(-0.9, 0.45), (0.0, 0.0), (0.9, -0.45)], start=1):
        for s_name, s in [("L", 1.0), ("R", -1.0)]:
            hip_n = f"{name}_Leg{l_idx}{s_name}"
            hip_rot = [0.0, y_spread * s, -0.32 * s]
            hip = add_joint(hip_n, name, [1.0 * s * sc, 0.2, pz * sc], hip_rot)
            if s > 0:
                add_box(hip, [0.0, -0.22, -0.22], [1.7 * sc, 0.44, 0.44], UV_LEG, mat_leg)
            else:
                add_box(hip, [-1.7 * sc, -0.22, -0.22], [1.7 * sc, 0.44, 0.44], UV_LEG, mat_leg)
            knee_n = f"{name}_Knee{l_idx}{s_name}"
            knee_rot = [0.0, 0.0, 1.15 * s]
            knee = add_joint(knee_n, hip_n, [1.65 * s * sc, 0.0, 0.0], knee_rot)
            if s > 0:
                add_box(knee, [0.0, -0.18, -0.18], [1.85 * sc, 0.36, 0.36], UV_LEG, mat_leg)
            else:
                add_box(knee, [-1.85 * sc, -0.18, -0.18], [1.85 * sc, 0.36, 0.36], UV_LEG, mat_leg)
            LEG_JOINTS.append((name, l_idx, s_name, s, hip_n, hip_rot))
    SPECIMENS.append((name, "spider", gx, gy, gz, gyaw))

# 3 swollen blood-ticks
TICKS = [
    ("Tick1",  0.3, -1.1, -3.5,  0.12),
    ("Tick2", -4.4, -1.1,  0.6,  0.85),
    ("Tick3",  4.2, -1.1,  0.4, -0.78),
]
for name, gx, gy, gz, gyaw in TICKS:
    tk = add_joint(name, "SwarmRoot", [gx, gy, gz], [0.0, gyaw, 0.0])
    add_box(tk, [-0.95, -0.75, -0.9], [1.9, 1.4, 2.3], UV_TICK, mat_tick)
    add_box(tk, [-0.55, -0.35, -1.45], [1.1, 0.7, 0.65], UV_SPIDER, mat_spider)
    for side_s in (-1.0, 1.0):
        for lz in (-0.6, 0.1, 0.7):
            x0 = 0.85 if side_s > 0 else -1.85
            add_box(tk, [x0, 0.3, lz], [1.0, 0.35, 0.35], UV_LEG, mat_leg)
    SPECIMENS.append((name, "tick", gx, gy, gz, gyaw))

# 3 pale cave mites
MITES = [
    ("Mite1", -0.8, -0.8,  0.3, -0.25),
    ("Mite2",  1.5, -0.8, -0.4,  0.45),
    ("Mite3",  0.1, -0.8,  3.8,  0.10),
]
for name, gx, gy, gz, gyaw in MITES:
    mt = add_joint(name, "SwarmRoot", [gx, gy, gz], [0.0, gyaw, 0.0])
    add_box(mt, [-0.7, -0.55, -0.85], [1.4, 1.05, 1.7], UV_MITE, mat_mite)
    add_box(mt, [-0.4, -0.25, -1.35], [0.25, 0.25, 0.6], UV_LEG, mat_leg)
    add_box(mt, [0.15, -0.25, -1.35], [0.25, 0.25, 0.6], UV_LEG, mat_leg)
    for side_s in (-1.0, 1.0):
        for lz in (-0.4, 0.3):
            x0 = 0.65 if side_s > 0 else -1.45
            add_box(mt, [x0, 0.2, lz], [0.8, 0.28, 0.28], UV_LEG, mat_leg)
    SPECIMENS.append((name, "mite", gx, gy, gz, gyaw))


def base_pose():
    out = {}
    for name, rot in rest_poses.items():
        entry = {"rot_rad_mc": list(rot)}
        if name in [s[0] for s in SPECIMENS] or name == "SwarmRoot":
            entry["pos_mc"] = list(ground_positions[name])
        out[name] = entry
    return out


def make_pose(p, clip_name):
    a = p * TAU
    j = base_pose()
    if clip_name == "idle":
        for idx, (name, kind, gx, gy, gz, gyaw) in enumerate(SPECIMENS):
            ph = a + idx * 0.72
            j[name]["pos_mc"] = [
                round(gx + 0.32 * math.sin(ph), 4),
                round(gy + 0.14 * abs(math.cos(ph * 1.5)), 4),
                round(gz + 0.32 * math.cos(ph * 0.8), 4),
            ]
            j[name]["rot_rad_mc"] = [
                round(0.06 * math.sin(ph), 4),
                round(gyaw + 0.22 * math.sin(ph * 0.5), 4),
                round(0.06 * math.cos(ph), 4),
            ]
    elif clip_name == "walk":
        for idx, (name, kind, gx, gy, gz, gyaw) in enumerate(SPECIMENS):
            ph = a * 2.0 + idx * 0.85
            j[name]["pos_mc"] = [
                round(gx + 0.65 * math.sin(ph), 4),
                round(gy - 0.28 * abs(math.sin(ph * 1.5)), 4),
                round(gz + 0.75 * math.cos(ph), 4),
            ]
            j[name]["rot_rad_mc"] = [
                round(0.12 * math.sin(ph), 4),
                round(gyaw + 0.35 * math.sin(ph), 4),
                0.0,
            ]
        for s_name, l_idx, side_s, s, hip_n, hrot in LEG_JOINTS:
            ph = a * 2.0 + (l_idx + (0 if side_s == "L" else 1)) * math.pi
            j[hip_n]["rot_rad_mc"] = [
                0.0,
                round(hrot[1] + 0.34 * math.sin(ph), 4),
                round(hrot[2] - 0.26 * max(0.0, math.cos(ph)) * s, 4),
            ]
    elif clip_name == "cling":
        # Crawl in a cylindrical ring around the host's boots & calves (y_mc = 10.5..21.5, radius ~4.4..5.4 px)
        for idx, (name, kind, gx, gy, gz, gyaw) in enumerate(SPECIMENS):
            base_ang = (idx / len(SPECIMENS)) * TAU
            crawl_ang = base_ang + 0.22 * math.sin(a + idx * 0.9)
            rad = 4.65 + 0.55 * ((idx % 3) - 1)
            cy = -3.2 - (idx % 5) * 2.2 - 1.1 * math.sin(a + idx * 1.1)
            px = math.cos(crawl_ang) * rad
            pz = math.sin(crawl_ang) * rad
            j[name]["pos_mc"] = [round(px, 4), round(cy, 4), round(pz, 4)]
            # Pitch up to cling vertically against the calf and face up/inward
            j[name]["rot_rad_mc"] = [
                round(-1.28 + 0.22 * math.sin(a * 2.0 + idx), 4),
                round(-crawl_ang - math.pi * 0.5, 4),
                0.0,
            ]
        for s_name, l_idx, side_s, s, hip_n, hrot in LEG_JOINTS:
            ph = a * 2.0 + l_idx * 1.4
            j[hip_n]["rot_rad_mc"] = [
                0.0,
                round(hrot[1] + 0.42 * math.sin(ph), 4),
                round(hrot[2] - 0.30 * abs(math.cos(ph)) * s, 4),
            ]
    return j


CLIPS = [
    ("idle", True, 1.4, 9, 1),
    ("walk", True, 0.7, 9, 45),
    ("cling", True, 1.0, 9, 80),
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
                obj.location = mc_pos_to_bl(j_val["pos_mc"], is_root_child=(j_name == "SwarmRoot"))
                obj.keyframe_insert(data_path="location", frame=frame)
    animations_spec[clip_name] = {"loop": loop, "keyframes": keyframes}

scene.frame_set(4)

spec_doc = {
    "entity_id": "noclip_backrooms:cave_arachnid_swarm",
    "display_name_zh_tw": "洞穴蛛蟎群",
    "display_name_en_us": "Cave Arachnid Swarm",
    "texture_atlas": {
        "file": "cave_arachnid_swarm.png",
        "width": 256,
        "height": 256,
        "regions": {
            "spider_body": {"u": 0, "v": 0, "w": 64, "h": 64},
            "spider_leg": {"u": 64, "v": 0, "w": 64, "h": 64},
            "tick_body": {"u": 128, "v": 0, "w": 64, "h": 64},
            "mite_pale": {"u": 192, "v": 0, "w": 64, "h": 64},
            "eye_dot": {"u": 0, "v": 64, "w": 64, "h": 64},
            "belly": {"u": 64, "v": 64, "w": 64, "h": 64},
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
cam.location = (0.95, -1.25, 0.72)
direction = (root.location) - cam.location
cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("CaveKey", type="POINT")
key.energy = 45.0
key_obj = bpy.data.objects.new("CaveKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (0.9, -1.1, 1.5)

bpy.ops.mesh.primitive_plane_add(size=2.5, location=(0, 0, 0))
floor = bpy.context.active_object
floor.name = "Preview_CaveFloor"
floor.data.materials.append(make_mat("CaveRock", (0.14, 0.14, 0.13, 1.0), 0.9))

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
