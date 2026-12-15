"""Build Neighborhood Watch: Strider (鄰里守望·挺進者) in Blender 5.3
and export BoxRig JSON + preview render.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_watch_strider_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "watch_strider"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "watch_strider.json"
BLEND_OUT = ART_DIR / "watch_strider.blend"
PREVIEW_OUT = ART_DIR / "watch_strider_preview.png"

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


def make_mat(name, rgba, roughness=0.5, emit=0.0):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = roughness
    if emit > 0.0:
        bsdf.inputs["Emission Color"].default_value = rgba
        bsdf.inputs["Emission Strength"].default_value = emit
    return mat


mat_sclera = make_mat("Strider_Sclera", (0.74, 0.72, 0.66, 1.0), 0.35)
mat_choroid = make_mat("Strider_Choroid", (0.28, 0.11, 0.12, 1.0), 0.62)
mat_limb = make_mat("Strider_Limb", (0.20, 0.14, 0.15, 1.0), 0.72)
mat_iris = make_mat("Strider_Iris", (0.76, 0.28, 0.22, 1.0), 0.22, emit=0.65)
mat_pupil = make_mat("Strider_Pupil", (0.04, 0.03, 0.04, 1.0), 0.15)
mat_claw = make_mat("Strider_Claw", (0.58, 0.52, 0.46, 1.0), 0.55)

root = bpy.data.objects.new("WatchStrider_Root", None)
scene.collection.objects.link(root)

UV_SCLERA = [0, 0]
UV_CHOROID = [64, 0]
UV_LIMB = [128, 0]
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
    empty.empty_display_size = 0.07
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


# --- Tall 6-limbed Choroid Stalk & Eyeball Crown (~3.4 blocks tall: y_mc = -30..24) ---
BODY_Y = -14.0
base_body = add_joint("BaseBody", "root", [0.0, BODY_Y, 0.0])
# Muscular choroid collar + socket hub beneath eyeball
add_box(base_body, [-5.5, -3.5, -5.0], [11.0, 6.5, 10.5], UV_CHOROID, mat_choroid)
add_box(base_body, [-4.0, 2.5, -3.8], [8.0, 3.8, 7.6], UV_LIMB, mat_limb)
add_box(base_body, [-3.0, -5.5, 3.0], [6.0, 7.0, 3.8], UV_CHOROID, mat_choroid)

# Giant Eyeball Crown (~1.25 blocks across)
eye_crown = add_joint("EyeCrown", "BaseBody", [0.0, -9.5, -0.5])
add_box(eye_crown, [-8.5, -8.5, -8.5], [17.0, 17.0, 17.0], UV_SCLERA, mat_sclera)
add_box(eye_crown, [-10.0, -6.5, -6.5], [20.0, 13.0, 13.0], UV_SCLERA, mat_sclera)
add_box(eye_crown, [-6.5, -10.0, -6.5], [13.0, 20.0, 13.0], UV_SCLERA, mat_sclera)
add_box(eye_crown, [-6.5, -6.5, -10.0], [13.0, 13.0, 20.0], UV_SCLERA, mat_sclera)
# Raised choroid veins wrapping crown + hollow 4-bar corneal rim
add_box(eye_crown, [-10.4, -2.5, -2.5], [1.1, 4.0, 8.5], UV_CHOROID, mat_choroid)
add_box(eye_crown, [9.3, -3.5, -1.5], [1.1, 4.5, 8.0], UV_CHOROID, mat_choroid)
add_box(eye_crown, [-2.5, -10.4, -1.0], [5.0, 1.1, 8.5], UV_CHOROID, mat_choroid)
add_box(eye_crown, [-6.2, -6.2, -10.3], [12.4, 1.4, 1.0], UV_CHOROID, mat_choroid)
add_box(eye_crown, [-6.2, 4.8, -10.3], [12.4, 1.4, 1.0], UV_CHOROID, mat_choroid)
add_box(eye_crown, [-6.2, -4.8, -10.3], [1.4, 9.6, 1.0], UV_CHOROID, mat_choroid)
add_box(eye_crown, [4.8, -4.8, -10.3], [1.4, 9.6, 1.0], UV_CHOROID, mat_choroid)

# Pivot IrisRing at EyeCrown center [0,0,0] so iris/pupil orbit outside sclera without clipping
iris_ring = add_joint("IrisRing", "EyeCrown", [0.0, 0.0, 0.0])
add_box(iris_ring, [-5.0, -5.0, -11.3], [10.0, 1.9, 0.9], UV_IRIS, mat_iris)
add_box(iris_ring, [-5.0, 3.1, -11.3], [10.0, 1.9, 0.9], UV_IRIS, mat_iris)
add_box(iris_ring, [-5.0, -3.1, -11.3], [1.9, 6.2, 0.9], UV_IRIS, mat_iris)
add_box(iris_ring, [3.1, -3.1, -11.3], [1.9, 6.2, 0.9], UV_IRIS, mat_iris)

pupil_core = add_joint("PupilCore", "IrisRing", [0.0, 0.0, -11.0])
add_box(pupil_core, [-3.2, -3.2, -0.6], [6.4, 6.4, 0.7], UV_PUPIL, mat_pupil)

# --- 6 Articulated Long Limbs (3 joints each: Hip -> Upper -> Lower) ---
# Placed around BaseBody (y_mc = -14); +rx pitches -Z DOWN toward +Y, -rx pitches -Z UP toward -Y.
# So upper angles upward (-0.58 rad) and knee bends sharply downward (+1.74 rad -> net +1.16 rad down) to plant claws on y_mc = 24.0.
LIMB_DEFS = [
    # (idx, side_name, side_sign, yaw_y, hip_piv, up_len, lo_len, hip_x_rest, knee_x_rest, is_front)
    (0, "FL", -1.0, 0.78, [-5.4, 2.0, -3.6], 18.0, 44.0, -0.55, 1.72, True),
    (1, "FR", 1.0, -0.78, [5.4, 2.0, -3.6], 18.0, 44.0, -0.55, 1.72, True),
    (2, "ML", -1.0, 1.58, [-6.0, 2.2, 0.4], 16.5, 43.0, -0.52, 1.70, False),
    (3, "MR", 1.0, -1.58, [6.0, 2.2, 0.4], 16.5, 43.0, -0.52, 1.70, False),
    (4, "BL", -1.0, 2.38, [-5.0, 2.2, 4.2], 17.5, 43.5, -0.54, 1.71, False),
    (5, "BR", 1.0, -2.38, [5.0, 2.2, 4.2], 17.5, 43.5, -0.54, 1.71, False),
]

LIMB_SPECS = []
for idx, label, s, yaw_y, hip_piv, up_len, lo_len, hip_x, knee_x, is_front in LIMB_DEFS:
    hip_n = f"Limb_{idx}_Hip"
    up_n = f"Limb_{idx}_Upper"
    lo_n = f"Limb_{idx}_Lower"

    hip = add_joint(hip_n, "BaseBody", hip_piv, [0.0, yaw_y, 0.0])
    add_box(hip, [-1.5, -1.5, -1.5], [3.0, 3.0, 3.0], UV_CHOROID, mat_choroid)

    # Upper extends forward (-Z in hip local) then knee bends sharply down
    up = add_joint(up_n, hip_n, [0.0, 0.0, -0.5], [hip_x, 0.0, 0.0])
    add_box(up, [-1.25, -1.25, -up_len], [2.5, 2.5, up_len], UV_LIMB, mat_limb)
    # Tendon node mid-upper
    add_box(up, [-1.6, -1.5, -up_len * 0.55], [3.2, 3.0, 3.4], UV_CHOROID, mat_choroid)

    lo = add_joint(lo_n, up_n, [0.0, 0.0, -up_len], [knee_x, 0.0, 0.0])
    add_box(lo, [-0.95, -0.95, -lo_len], [1.9, 1.9, lo_len], UV_LIMB, mat_limb)
    # Forked claw tips at foot/grab end
    claw_w = 0.85 if is_front else 0.7
    add_box(lo, [-1.2, -0.7, -lo_len - 3.0], [claw_w, 1.4, 3.4], UV_SCLERA, mat_claw)
    add_box(lo, [1.2 - claw_w, -0.7, -lo_len - 3.0], [claw_w, 1.4, 3.4], UV_SCLERA, mat_claw)

    LIMB_SPECS.append((idx, label, s, is_front, hip_n, yaw_y, up_n, hip_x, lo_n, knee_x))


def base_pose():
    out = {name: {"rot_rad_mc": list(rot)} for name, rot in rest_poses.items()}
    out["BaseBody"]["pos_mc"] = [0.0, BODY_Y, 0.0]
    return out


def make_pose(p, clip_name):
    a = p * TAU
    j = base_pose()
    if clip_name == "idle":
        j["BaseBody"]["pos_mc"] = [0.0, round(BODY_Y + 1.1 * math.sin(a), 4), 0.0]
        j["BaseBody"]["rot_rad_mc"] = [round(0.05 * math.sin(a), 4), round(0.08 * math.sin(a * 0.5), 4), 0.0]
        j["EyeCrown"]["rot_rad_mc"] = [round(0.08 * math.sin(a), 4), round(0.22 * math.sin(a * 0.5), 4), 0.0]
        j["IrisRing"]["rot_rad_mc"] = [0.0, round(0.14 * math.cos(a * 2.0), 4), round(0.12 * math.sin(a), 4)]
        for idx, label, s, is_front, hip_n, yaw_y, up_n, hip_x, lo_n, knee_x in LIMB_SPECS:
            ph = a + idx * 0.7
            j[up_n]["rot_rad_mc"] = [round(hip_x + 0.05 * math.sin(ph), 4), 0.0, 0.0]
            j[lo_n]["rot_rad_mc"] = [round(knee_x - 0.06 * math.sin(ph), 4), 0.0, 0.0]
    elif clip_name == "stalk_run":
        # Slow, heavy, towering tripod stride: grounded 62% stance + deliberate weighted lift 38%
        j["BaseBody"]["pos_mc"] = [0.0, round(BODY_Y + 2.6 * (0.5 - 0.5 * math.cos(a * 2.0)), 4), 0.0]
        j["BaseBody"]["rot_rad_mc"] = [round(-0.10 + 0.05 * math.cos(a * 2.0), 4), round(0.06 * math.sin(a), 4), round(0.08 * math.sin(a), 4)]
        j["EyeCrown"]["rot_rad_mc"] = [round(0.10 - 0.04 * math.cos(a * 2.0), 4), round(-0.06 * math.sin(a), 4), 0.0]
        for idx, label, s, is_front, hip_n, yaw_y, up_n, hip_x, lo_n, knee_x in LIMB_SPECS:
            tripod = 0.0 if idx in (0, 3, 4) else 0.5
            u = (p + tripod) % 1.0
            if u < 0.38:
                # Heavy forward reach & lift phase
                t = u / 0.38
                s_smooth = t * t * (3.0 - 2.0 * t)
                swing = -0.38 + 0.76 * s_smooth
                lift = math.sin(t * math.pi)
            else:
                # Weighted planted push-back phase (62% of stride)
                t = (u - 0.38) / 0.62
                swing = 0.38 - 0.76 * t
                lift = 0.0
            j[hip_n]["rot_rad_mc"] = [0.0, round(yaw_y + swing * 0.65, 4), 0.0]
            j[up_n]["rot_rad_mc"] = [round(hip_x - 0.32 * lift, 4), 0.0, 0.0]
            j[lo_n]["rot_rad_mc"] = [round(knee_x + 0.40 * lift, 4), 0.0, 0.0]
    elif clip_name == "reach_grab":
        snap = math.sin(min(1.0, max(0.0, (p - 0.15) / 0.65)) * math.pi)
        j["BaseBody"]["pos_mc"] = [0.0, round(BODY_Y + 2.5 * snap, 4), round(-4.5 * snap, 4)]
        j["BaseBody"]["rot_rad_mc"] = [round(0.18 * snap, 4), 0.0, 0.0]
        j["EyeCrown"]["rot_rad_mc"] = [round(-0.14 * snap, 4), 0.0, 0.0]
        for idx, label, s, is_front, hip_n, yaw_y, up_n, hip_x, lo_n, knee_x in LIMB_SPECS:
            if is_front:
                j[hip_n]["rot_rad_mc"] = [0.0, round(yaw_y * (1.0 - 0.65 * snap), 4), 0.0]
                j[up_n]["rot_rad_mc"] = [round(hip_x + 0.35 * snap, 4), 0.0, 0.0]
                j[lo_n]["rot_rad_mc"] = [round(knee_x - 1.35 * snap, 4), 0.0, 0.0]
            else:
                j[up_n]["rot_rad_mc"] = [round(hip_x - 0.12 * snap, 4), 0.0, 0.0]
    elif clip_name == "slam_attack":
        rear = math.sin(min(1.0, p / 0.45) * math.pi * 0.5) if p < 0.45 else max(0.0, 1.0 - (p - 0.45) / 0.25)
        slam = math.sin(min(1.0, max(0.0, (p - 0.42) / 0.38)) * math.pi)
        j["BaseBody"]["pos_mc"] = [0.0, round(BODY_Y - 3.0 * rear + 4.5 * slam, 4), round(-2.2 * slam, 4)]
        j["BaseBody"]["rot_rad_mc"] = [round(-0.24 * rear + 0.30 * slam, 4), 0.0, 0.0]
        for idx, label, s, is_front, hip_n, yaw_y, up_n, hip_x, lo_n, knee_x in LIMB_SPECS:
            if is_front:
                j[hip_n]["rot_rad_mc"] = [0.0, round(yaw_y * 0.6, 4), 0.0]
                j[up_n]["rot_rad_mc"] = [round(hip_x - 0.72 * rear + 0.55 * slam, 4), 0.0, 0.0]
                j[lo_n]["rot_rad_mc"] = [round(knee_x - 0.95 * rear - 0.25 * slam, 4), 0.0, 0.0]
    elif clip_name == "stunned":
        twitch = 0.08 * math.sin(a * 4.0)
        j["BaseBody"]["pos_mc"] = [round(twitch * 8.0, 4), round(BODY_Y + 12.0, 4), 0.0]
        j["BaseBody"]["rot_rad_mc"] = [0.22, round(twitch, 4), round(0.18 * math.cos(a * 3.0), 4)]
        j["EyeCrown"]["rot_rad_mc"] = [0.35, round(-twitch * 2.0, 4), 0.0]
        for idx, label, s, is_front, hip_n, yaw_y, up_n, hip_x, lo_n, knee_x in LIMB_SPECS:
            j[up_n]["rot_rad_mc"] = [round(hip_x - 0.45 + 0.08 * math.sin(a * 4.0 + idx), 4), 0.0, 0.0]
            j[lo_n]["rot_rad_mc"] = [round(knee_x + 0.45, 4), 0.0, 0.0]
    return j


CLIPS = [
    ("idle", True, 2.4, 15, 1),
    ("stalk_run", True, 1.9, 15, 62),
    ("reach_grab", False, 1.1, 15, 112),
    ("slam_attack", False, 0.9, 15, 144),
    ("stunned", True, 1.6, 15, 170),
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
                obj.location = mc_pos_to_bl(j_val["pos_mc"], is_root_child=(j_name == "BaseBody"))
                obj.keyframe_insert(data_path="location", frame=frame)
    animations_spec[clip_name] = {"loop": loop, "keyframes": keyframes}

scene.frame_set(8)
bpy.context.view_layer.update()

spec_doc = {
    "entity_id": "noclip_backrooms:watch_strider",
    "display_name_zh_tw": "鄰里守望・挺進者",
    "display_name_en_us": "Neighborhood Watch (Strider)",
    "texture_atlas": {
        "file": "watch_strider.png",
        "width": 256,
        "height": 256,
        "regions": {
            "sclera": {"u": 0, "v": 0, "w": 64, "h": 64},
            "choroid": {"u": 64, "v": 0, "w": 64, "h": 64},
            "limb": {"u": 128, "v": 0, "w": 64, "h": 64},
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
cam.location = (5.0, -5.8, 3.0)
aim_target = bpy.data.objects["BaseBody"].matrix_world.translation
cam.rotation_euler = (aim_target - cam.location).to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("SodiumKey", type="POINT")
key.energy = 320.0
key.color = (1.0, 0.78, 0.45)
key_obj = bpy.data.objects.new("SodiumKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (3.4, -3.8, 4.8)

rim = bpy.data.lights.new("NightRim", type="POINT")
rim.energy = 140.0
rim.color = (0.55, 0.65, 0.85)
rim_obj = bpy.data.objects.new("NightRim", rim)
scene.collection.objects.link(rim_obj)
rim_obj.location = (-3.2, 3.0, 3.6)

bpy.ops.mesh.primitive_plane_add(size=8.0, location=(0, 0, 0))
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
