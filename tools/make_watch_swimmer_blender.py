"""Build Neighborhood Watch: Swimmer (鄰里守望·水泳者) in Blender 5.3
and export BoxRig JSON + preview render.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_watch_swimmer_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "watch_swimmer"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "watch_swimmer.json"
BLEND_OUT = ART_DIR / "watch_swimmer.blend"
PREVIEW_OUT = ART_DIR / "watch_swimmer_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 150

world = bpy.data.worlds.new("WatchNight")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.04, 0.05, 0.06, 1.0)
bg.inputs[1].default_value = 1.0


def make_mat(name, rgba, roughness=0.22, emit=0.0):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = roughness
    if emit > 0.0:
        bsdf.inputs["Emission Color"].default_value = rgba
        bsdf.inputs["Emission Strength"].default_value = emit
    return mat


mat_sclera = make_mat("Swimmer_Sclera", (0.68, 0.72, 0.68, 1.0), 0.18)
mat_mantle = make_mat("Swimmer_Mantle", (0.20, 0.24, 0.25, 1.0), 0.24)
mat_tentacle = make_mat("Swimmer_Tentacle", (0.24, 0.18, 0.20, 1.0), 0.25)
mat_iris = make_mat("Swimmer_Iris", (0.38, 0.76, 0.56, 1.0), 0.16, emit=0.7)
mat_pupil = make_mat("Swimmer_Pupil", (0.03, 0.04, 0.05, 1.0), 0.12)

root = bpy.data.objects.new("WatchSwimmer_Root", None)
scene.collection.objects.link(root)

UV_SCLERA = [0, 0]
UV_MANTLE = [64, 0]
UV_TENTACLE = [128, 0]
UV_IRIS = [192, 0]
UV_PUPIL = [0, 64]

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


# --- Dog-sized central slick eyeball + 8 octopus optic-nerve tentacles ---
BODY_Y = 17.5
eye_body = add_joint("EyeBody", "root", [0.0, BODY_Y, 0.0])
add_box(eye_body, [-4.5, -4.5, -4.5], [9.0, 9.0, 9.0], UV_SCLERA, mat_sclera)
add_box(eye_body, [-5.3, -3.5, -3.5], [10.6, 7.0, 7.0], UV_SCLERA, mat_sclera)
add_box(eye_body, [-3.5, -5.3, -3.5], [7.0, 10.6, 7.0], UV_SCLERA, mat_sclera)
add_box(eye_body, [-3.5, -3.5, -5.4], [7.0, 7.0, 10.8], UV_SCLERA, mat_sclera)
# Wet glistening collar around base
add_box(eye_body, [-4.8, 2.2, -4.8], [9.6, 2.4, 9.6], UV_MANTLE, mat_mantle)

iris_ring = add_joint("IrisRing", "EyeBody", [0.0, -0.3, -5.3])
add_box(iris_ring, [-3.0, -3.0, -0.6], [6.0, 1.2, 0.6], UV_IRIS, mat_iris)
add_box(iris_ring, [-3.0, 1.8, -0.6], [6.0, 1.2, 0.6], UV_IRIS, mat_iris)
add_box(iris_ring, [-3.0, -1.8, -0.6], [1.2, 3.6, 0.6], UV_IRIS, mat_iris)
add_box(iris_ring, [1.8, -1.8, -0.6], [1.2, 3.6, 0.6], UV_IRIS, mat_iris)

pupil_core = add_joint("PupilCore", "IrisRing", [0.0, 0.0, -0.4])
add_box(pupil_core, [-1.9, -1.9, -0.4], [3.8, 3.8, 0.5], UV_PUPIL, mat_pupil)

# 8 Tentacles spaced at 45 deg around the base
TENTACLES = []
for idx in range(8):
    ang = (idx - 3.5) * (TAU / 8.0)
    # idx 3,4 are front-facing (-Z), 0,7 are rear (+Z)
    yaw = math.atan2(-math.sin(ang), math.cos(ang))
    px = math.sin(ang) * 4.4
    pz = -math.cos(ang) * 4.4
    bn = f"Tentacle_{idx}_Base"
    tn = f"Tentacle_{idx}_Tip"
    is_front = pz < -1.0
    seg1 = 6.8 if is_front else 5.8
    seg2 = 6.4 if is_front else 5.4

    b_rot = [-0.25, yaw, 0.0]
    b_spec = add_joint(bn, "EyeBody", [px, 3.6, pz], b_rot)
    add_box(b_spec, [-0.95, -0.95, -seg1], [1.9, 1.9, seg1], UV_TENTACLE, mat_tentacle)
    add_box(b_spec, [-0.6, 0.7, -seg1 * 0.65], [1.2, 0.6, 1.4], UV_SCLERA, mat_sclera)

    t_rot = [0.22, 0.0, 0.0]
    t_spec = add_joint(tn, bn, [0.0, 0.0, -seg1], t_rot)
    add_box(t_spec, [-0.65, -0.65, -seg2], [1.3, 1.3, seg2], UV_MANTLE, mat_mantle)
    TENTACLES.append((idx, is_front, bn, b_rot, tn, t_rot))


def base_pose():
    out = {name: {"rot_rad_mc": list(rot)} for name, rot in rest_poses.items()}
    out["EyeBody"]["pos_mc"] = [0.0, BODY_Y, 0.0]
    return out


def make_pose(p, clip_name):
    a = p * TAU
    j = base_pose()
    if clip_name == "swim_idle":
        j["EyeBody"]["pos_mc"] = [0.0, round(BODY_Y + 0.6 * math.sin(a), 4), 0.0]
        j["EyeBody"]["rot_rad_mc"] = [round(0.06 * math.sin(a), 4), round(0.12 * math.sin(a * 0.5), 4), 0.0]
        j["IrisRing"]["rot_rad_mc"] = [0.0, round(0.14 * math.sin(a * 2.0), 4), round(0.2 * math.sin(a), 4)]
        for idx, is_front, bn, b_rot, tn, t_rot in TENTACLES:
            ph = a + idx * 0.78
            j[bn]["rot_rad_mc"] = [round(b_rot[0] + 0.22 * math.sin(ph), 4), b_rot[1], 0.0]
            j[tn]["rot_rad_mc"] = [round(t_rot[0] + 0.34 * math.sin(ph - 0.9), 4), 0.0, 0.0]
    elif clip_name == "crawl_chase":
        j["EyeBody"]["pos_mc"] = [0.0, round(BODY_Y + 0.7 * abs(math.sin(a)), 4), round(-0.8 * math.sin(a), 4)]
        j["EyeBody"]["rot_rad_mc"] = [-0.10, round(0.08 * math.sin(a), 4), 0.0]
        for idx, is_front, bn, b_rot, tn, t_rot in TENTACLES:
            ph = a + (0.0 if idx % 2 == 0 else math.pi)
            j[bn]["rot_rad_mc"] = [round(b_rot[0] + 0.36 * math.sin(ph), 4), round(b_rot[1] + 0.16 * math.cos(ph), 4), 0.0]
            j[tn]["rot_rad_mc"] = [round(t_rot[0] + 0.42 * math.cos(ph), 4), 0.0, 0.0]
    elif clip_name == "drag_drown":
        snap = math.sin(min(1.0, max(0.0, (p - 0.15) / 0.65)) * math.pi)
        j["EyeBody"]["pos_mc"] = [0.0, round(BODY_Y + 0.8 * snap, 4), round(-2.2 * snap, 4)]
        j["EyeBody"]["rot_rad_mc"] = [round(-0.18 * snap, 4), 0.0, 0.0]
        for idx, is_front, bn, b_rot, tn, t_rot in TENTACLES:
            if is_front:
                j[bn]["rot_rad_mc"] = [round(b_rot[0] + 0.55 * snap, 4), round(b_rot[1] * (1.0 - 0.5 * snap), 4), 0.0]
                j[tn]["rot_rad_mc"] = [round(t_rot[0] + 0.65 * snap, 4), 0.0, 0.0]
            else:
                j[bn]["rot_rad_mc"] = [round(b_rot[0] - 0.25 * snap, 4), b_rot[1], 0.0]
    return j


CLIPS = [
    ("swim_idle", True, 2.2, 15, 1),
    ("crawl_chase", True, 1.0, 15, 58),
    ("drag_drown", False, 0.95, 15, 90),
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
                obj.location = mc_pos_to_bl(j_val["pos_mc"], is_root_child=(j_name == "EyeBody"))
                obj.keyframe_insert(data_path="location", frame=frame)
    animations_spec[clip_name] = {"loop": loop, "keyframes": keyframes}

scene.frame_set(10)
bpy.context.view_layer.update()

spec_doc = {
    "entity_id": "noclip_backrooms:watch_swimmer",
    "display_name_zh_tw": "鄰里守望・水泳者",
    "display_name_en_us": "Neighborhood Watch (Swimmer)",
    "texture_atlas": {
        "file": "watch_swimmer.png",
        "width": 256,
        "height": 256,
        "regions": {
            "sclera": {"u": 0, "v": 0, "w": 64, "h": 64},
            "mantle": {"u": 64, "v": 0, "w": 64, "h": 64},
            "tentacle": {"u": 128, "v": 0, "w": 64, "h": 64},
            "iris": {"u": 192, "v": 0, "w": 64, "h": 64},
            "pupil": {"u": 0, "v": 64, "w": 64, "h": 64},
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
cam.location = (1.65, -2.25, 1.15)
aim_target = bpy.data.objects["EyeBody"].matrix_world.translation
cam.rotation_euler = (aim_target - cam.location).to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("SodiumKey", type="POINT")
key.energy = 120.0
key.color = (0.75, 0.90, 0.85)
key_obj = bpy.data.objects.new("SodiumKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (1.4, -1.8, 2.2)

bpy.ops.mesh.primitive_plane_add(size=4.0, location=(0, 0, 0))
floor = bpy.context.active_object
floor.name = "Preview_Puddle"
floor.data.materials.append(make_mat("Puddle", (0.06, 0.09, 0.11, 1.0), 0.15))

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
