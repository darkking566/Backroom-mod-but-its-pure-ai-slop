"""Build Neighborhood Watch: Watcher (鄰里守望·守望者) in Blender 5.3
and export BoxRig JSON + preview render.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_watch_watcher_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "watch_watcher"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "watch_watcher.json"
BLEND_OUT = ART_DIR / "watch_watcher.blend"
PREVIEW_OUT = ART_DIR / "watch_watcher_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 220

world = bpy.data.worlds.new("WatchNight")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.04, 0.05, 0.06, 1.0)
bg.inputs[1].default_value = 1.0


def make_mat(name, rgba, roughness=0.45, emit=0.0):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = roughness
    if emit > 0.0:
        bsdf.inputs["Emission Color"].default_value = rgba
        bsdf.inputs["Emission Strength"].default_value = emit
    return mat


mat_sclera = make_mat("Watcher_Sclera", (0.76, 0.74, 0.68, 1.0), 0.35)
mat_vein = make_mat("Watcher_Vein", (0.44, 0.12, 0.13, 1.0), 0.55)
mat_iris = make_mat("Watcher_Iris", (0.72, 0.58, 0.24, 1.0), 0.22, emit=0.6)
mat_pupil = make_mat("Watcher_Pupil", (0.04, 0.03, 0.04, 1.0), 0.15)
mat_beam = make_mat("Watcher_BeamCore", (0.95, 0.88, 0.52, 1.0), 0.1, emit=2.2)
mat_nerve = make_mat("Watcher_Nerve", (0.36, 0.16, 0.18, 1.0), 0.65)

root = bpy.data.objects.new("WatchWatcher_Root", None)
scene.collection.objects.link(root)

UV_SCLERA = [0, 0]
UV_VEIN = [64, 0]
UV_IRIS = [128, 0]
UV_PUPIL = [192, 0]
UV_NERVE = [0, 64]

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
    empty.empty_display_size = 0.08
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


# --- Sculpted Giant Eyeball (~2.3 blocks wide, floating at y_mc = 2.0 -> 1.38 blocks above floor) ---
EYE_Y = -2.0
eye_root = add_joint("EyeRoot", "root", [0.0, EYE_Y, 0.0])

# Stepped spherical sclera layers (3 orthogonal overlapping slabs + intermediate bevel shells)
add_box(eye_root, [-14.0, -14.0, -14.0], [28.0, 28.0, 28.0], UV_SCLERA, mat_sclera)
add_box(eye_root, [-16.5, -11.5, -11.5], [33.0, 23.0, 23.0], UV_SCLERA, mat_sclera)
add_box(eye_root, [-11.5, -16.5, -11.5], [23.0, 33.0, 23.0], UV_SCLERA, mat_sclera)
add_box(eye_root, [-11.5, -11.5, -16.5], [23.0, 23.0, 33.0], UV_SCLERA, mat_sclera)
add_box(eye_root, [-18.0, -8.0, -8.0], [36.0, 16.0, 16.0], UV_SCLERA, mat_sclera)
add_box(eye_root, [-8.0, -18.0, -8.0], [16.0, 36.0, 16.0], UV_SCLERA, mat_sclera)
add_box(eye_root, [-8.0, -8.0, -17.2], [16.0, 16.0, 35.0], UV_SCLERA, mat_sclera)

# Protruding choroid blood-vein ridges wrapping over the sclera
vein_ridges = [
    ([-17.2, -2.0, -3.5], [1.4, 3.2, 13.5]),
    ([15.8, -4.5, -2.0], [1.4, 3.8, 12.5]),
    ([-3.0, -17.4, -2.0], [4.0, 1.4, 14.0]),
    ([-1.5, 16.0, -1.0], [3.5, 1.4, 13.0]),
    ([-15.0, -11.5, 3.0], [2.4, 7.5, 4.5]),
    ([12.6, 5.0, 4.0], [2.4, 7.2, 4.2]),
    ([-13.0, 7.0, -9.0], [3.0, 3.0, 9.0]),
    ([10.5, -10.5, -8.5], [3.0, 3.2, 8.5]),
]
for orig, sz in vein_ridges:
    add_box(eye_root, orig, sz, UV_VEIN, mat_vein)

# Corneal rim hollow 4-bar ring so orbiting IrisRing/PupilCore never clip behind the cornea
add_box(eye_root, [-10.2, -10.2, -17.9], [20.4, 2.2, 1.5], UV_VEIN, mat_vein)
add_box(eye_root, [-10.2, 8.0, -17.9], [20.4, 2.2, 1.5], UV_VEIN, mat_vein)
add_box(eye_root, [-10.2, -8.0, -17.9], [2.2, 16.0, 1.5], UV_VEIN, mat_vein)
add_box(eye_root, [8.0, -8.0, -17.9], [2.2, 16.0, 1.5], UV_VEIN, mat_vein)

# Articulated Iris Ring pivoted at eyeball center [0,0,0] so saccades orbit outside sclera surface
iris_ring = add_joint("IrisRing", "EyeRoot", [0.0, 0.0, 0.0])
add_box(iris_ring, [-8.0, -8.0, -19.2], [16.0, 2.9, 1.2], UV_IRIS, mat_iris)
add_box(iris_ring, [-8.0, 5.1, -19.2], [16.0, 2.9, 1.2], UV_IRIS, mat_iris)
add_box(iris_ring, [-8.0, -5.1, -19.2], [2.9, 10.2, 1.2], UV_IRIS, mat_iris)
add_box(iris_ring, [5.1, -5.1, -19.2], [2.9, 10.2, 1.2], UV_IRIS, mat_iris)

pupil_core = add_joint("PupilCore", "IrisRing", [0.0, 0.0, -18.9])
add_box(pupil_core, [-5.1, -5.1, -0.75], [10.2, 10.2, 0.9], UV_PUPIL, mat_pupil)
add_box(pupil_core, [-2.2, -2.2, -1.05], [4.4, 4.4, 0.5], UV_IRIS, mat_beam)

# Rear optic nerve collar + 4 trailing severed optic-nerve wisps (+Z)
add_box(eye_root, [-7.5, -7.5, 15.5], [15.0, 15.0, 3.5], UV_VEIN, mat_vein)
NERVES = []
for idx, (nx, ny, rz) in enumerate([(-4.5, -4.2, -0.35), (4.5, -4.2, 0.35), (-4.2, 4.5, -0.28), (4.2, 4.5, 0.28)]):
    bn = f"NerveBase_{idx}"
    tn = f"NerveTip_{idx}"
    b_rot = [0.08 if ny < 0 else -0.08, 0.14 * (-1 if nx < 0 else 1), rz]
    b_spec = add_joint(bn, "EyeRoot", [nx, ny, 17.5], b_rot)
    add_box(b_spec, [-1.6, -1.6, 0.0], [3.2, 3.2, 9.5], UV_NERVE, mat_nerve)
    t_rot = [-0.14, 0.12 * (1 if nx < 0 else -1), 0.0]
    t_spec = add_joint(tn, bn, [0.0, 0.0, 9.0], t_rot)
    add_box(t_spec, [-1.1, -1.1, 0.0], [2.2, 2.2, 8.5], UV_NERVE, mat_nerve)
    NERVES.append((idx, bn, b_rot, tn, t_rot))


def base_pose():
    out = {name: {"rot_rad_mc": list(rot)} for name, rot in rest_poses.items()}
    out["EyeRoot"]["pos_mc"] = [0.0, EYE_Y, 0.0]
    return out


def make_pose(p, clip_name):
    a = p * TAU
    j = base_pose()
    if clip_name == "hover_idle":
        j["EyeRoot"]["pos_mc"] = [0.0, round(EYE_Y + 1.8 * math.sin(a), 4), 0.0]
        j["EyeRoot"]["rot_rad_mc"] = [round(0.06 * math.sin(a), 4), round(0.14 * math.sin(a * 0.5), 4), round(0.04 * math.cos(a), 4)]
        saccade_x = 0.06 * math.sin(a * 3.0)
        saccade_y = 0.10 * math.cos(a * 2.0)
        j["IrisRing"]["rot_rad_mc"] = [round(saccade_x, 4), round(saccade_y, 4), round(0.18 * math.sin(a), 4)]
        for idx, bn, b_rot, tn, t_rot in NERVES:
            ph = a + idx * 1.4
            j[bn]["rot_rad_mc"] = [round(b_rot[0] + 0.16 * math.sin(ph), 4), round(b_rot[1] + 0.14 * math.cos(ph), 4), b_rot[2]]
            j[tn]["rot_rad_mc"] = [round(t_rot[0] + 0.24 * math.sin(ph - 0.8), 4), round(t_rot[1] + 0.20 * math.cos(ph - 0.8), 4), 0.0]
    elif clip_name == "glide_patrol":
        j["EyeRoot"]["pos_mc"] = [0.0, round(EYE_Y + 1.0 * math.sin(a), 4), 0.0]
        j["EyeRoot"]["rot_rad_mc"] = [round(-0.14 + 0.05 * math.sin(a), 4), round(0.24 * math.sin(a), 4), round(0.06 * math.cos(a), 4)]
        j["IrisRing"]["rot_rad_mc"] = [0.05, round(0.16 * math.sin(a * 2.0), 4), round(0.12 * a, 4)]
        for idx, bn, b_rot, tn, t_rot in NERVES:
            ph = a * 2.0 + idx * 1.2
            j[bn]["rot_rad_mc"] = [round(b_rot[0] - 0.18 + 0.12 * math.sin(ph), 4), round(b_rot[1] + 0.12 * math.cos(ph), 4), b_rot[2]]
            j[tn]["rot_rad_mc"] = [round(t_rot[0] - 0.12 + 0.22 * math.sin(ph - 0.7), 4), round(t_rot[1] + 0.18 * math.cos(ph - 0.7), 4), 0.0]
    elif clip_name == "beam_charge":
        tremor = 0.03 * math.sin(p * TAU * 8.0) * p
        j["EyeRoot"]["pos_mc"] = [round(tremor * 6.0, 4), round(EYE_Y - 1.2 * p, 4), round(1.5 * p, 4)]
        j["EyeRoot"]["rot_rad_mc"] = [round(-0.06 * p, 4), round(tremor, 4), round(0.08 * math.sin(p * TAU * 4.0) * p, 4)]
        j["IrisRing"]["rot_rad_mc"] = [0.0, 0.0, round(p * TAU * 0.5, 4)]
        j["PupilCore"]["pos_mc"] = [0.0, 0.0, round(-18.9 - 0.55 * p, 4)]
        for idx, bn, b_rot, tn, t_rot in NERVES:
            flare = 0.35 * p
            j[bn]["rot_rad_mc"] = [round(b_rot[0] + (-flare if idx < 2 else flare), 4), round(b_rot[1] * (1.0 + flare), 4), b_rot[2]]
            j[tn]["rot_rad_mc"] = [round(t_rot[0] * 1.4, 4), round(t_rot[1] * 1.4, 4), 0.0]
    elif clip_name == "beam_fire":
        recoil = 0.5 + 0.5 * math.sin(a * 2.0)
        j["EyeRoot"]["pos_mc"] = [0.0, round(EYE_Y - 1.0, 4), round(1.8 + 0.7 * recoil, 4)]
        j["EyeRoot"]["rot_rad_mc"] = [round(-0.08 + 0.04 * recoil, 4), 0.0, 0.0]
        j["IrisRing"]["rot_rad_mc"] = [0.0, 0.0, round(a, 4)]
        j["PupilCore"]["pos_mc"] = [0.0, 0.0, round(-19.45 - 0.3 * recoil, 4)]
        for idx, bn, b_rot, tn, t_rot in NERVES:
            ph = a * 2.0 + idx * 1.1
            j[bn]["rot_rad_mc"] = [round(b_rot[0] + 0.35 * (-1 if idx < 2 else 1) + 0.1 * math.sin(ph), 4), round(b_rot[1] * 1.5, 4), b_rot[2]]
            j[tn]["rot_rad_mc"] = [round(t_rot[0] + 0.2 * math.sin(ph), 4), round(t_rot[1] * 1.5, 4), 0.0]
    return j


CLIPS = [
    ("hover_idle", True, 3.0, 15, 1),
    ("glide_patrol", True, 1.8, 15, 76),
    ("beam_charge", False, 1.5, 15, 125),
    ("beam_fire", True, 0.8, 15, 168),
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
                obj.location = mc_pos_to_bl(j_val["pos_mc"], is_root_child=(j_name == "EyeRoot"))
                obj.keyframe_insert(data_path="location", frame=frame)
    animations_spec[clip_name] = {"loop": loop, "keyframes": keyframes}

scene.frame_set(12)
bpy.context.view_layer.update()

spec_doc = {
    "entity_id": "noclip_backrooms:watch_watcher",
    "display_name_zh_tw": "鄰里守望・守望者",
    "display_name_en_us": "Neighborhood Watch (Watcher)",
    "texture_atlas": {
        "file": "watch_watcher.png",
        "width": 256,
        "height": 256,
        "regions": {
            "sclera": {"u": 0, "v": 0, "w": 64, "h": 64},
            "vein": {"u": 64, "v": 0, "w": 64, "h": 64},
            "iris": {"u": 128, "v": 0, "w": 64, "h": 64},
            "pupil": {"u": 192, "v": 0, "w": 64, "h": 64},
            "nerve": {"u": 0, "v": 64, "w": 64, "h": 64},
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
cam.location = (3.8, -3.5, 2.4)
aim_target = bpy.data.objects["EyeRoot"].matrix_world.translation
cam.rotation_euler = (aim_target - cam.location).to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("SodiumKey", type="POINT")
key.energy = 260.0
key.color = (1.0, 0.78, 0.45)
key_obj = bpy.data.objects.new("SodiumKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (2.8, -3.2, 3.8)

rim = bpy.data.lights.new("NightRim", type="POINT")
rim.energy = 120.0
rim.color = (0.55, 0.65, 0.85)
rim_obj = bpy.data.objects.new("NightRim", rim)
scene.collection.objects.link(rim_obj)
rim_obj.location = (-2.6, 2.5, 2.8)

bpy.ops.mesh.primitive_plane_add(size=6.0, location=(0, 0, 0))
floor = bpy.context.active_object
floor.name = "Preview_Asphalt"
floor.data.materials.append(make_mat("Asphalt", (0.10, 0.11, 0.12, 1.0), 0.85))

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
