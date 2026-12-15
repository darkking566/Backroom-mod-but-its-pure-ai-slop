"""Build Woodland Dunkling Subspecies (巨臂林地灌籃崽亞種, Entity 12) in Blender 5.3
and export BoxRig JSON + preview render.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_dunkling_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "dunkling"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "dunkling.json"
BLEND_OUT = ART_DIR / "dunkling.blend"
PREVIEW_OUT = ART_DIR / "dunkling_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 190

world = bpy.data.worlds.new("WoodlandDunkling")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.06, 0.04, 0.05, 1.0)
bg.inputs[1].default_value = 1.0


def make_mat(name, rgba, roughness=0.75):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = roughness
    return mat


mat_rock = make_mat("Dunk_RockHide", (0.28, 0.27, 0.29, 1.0), 0.85)
mat_moss = make_mat("Dunk_RedMoss", (0.42, 0.14, 0.16, 1.0), 0.88)
mat_trunk = make_mat("Dunk_HandTrunk", (0.46, 0.42, 0.40, 1.0), 0.65)
mat_horn = make_mat("Dunk_TwistedHorn", (0.68, 0.63, 0.56, 1.0), 0.50)
mat_eye = make_mat("Dunk_GentleEye", (0.09, 0.09, 0.11, 1.0), 0.30)

root = bpy.data.objects.new("Dunkling_Root", None)
scene.collection.objects.link(root)

UV_ROCK = [0, 0]
UV_MOSS = [64, 0]
UV_TRUNK = [128, 0]
UV_HORN = [192, 0]
UV_EYE = [0, 64]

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


# --- Stout chubby body (~15 px long, ~11.5 px wide, ~8 px thick) ---
BODY_Y = 16.5
body = add_joint("Body", "root", [0.0, BODY_Y, 0.5])
add_box(body, [-5.6, -4.4, -7.2], [11.2, 7.6, 13.8], UV_ROCK, mat_rock)
# Pebbled rock carapace + woodland crimson moss patches across back
add_box(body, [-4.4, -5.3, -5.8], [8.8, 1.3, 10.6], UV_MOSS, mat_moss)
add_box(body, [-5.8, -3.2, -3.5], [1.1, 3.8, 7.0], UV_MOSS, mat_moss)
add_box(body, [4.7, -3.2, -3.5], [1.1, 3.8, 7.0], UV_MOSS, mat_moss)

# Stubby tail
tail = add_joint("Tail", "Body", [0.0, -1.0, 6.5], [0.45, 0.0, 0.0])
add_box(tail, [-0.8, 0.0, -0.8], [1.6, 3.4, 1.6], UV_ROCK, mat_rock)

# --- 4 short chubby round legs reaching y_mc=24.0 ---
LEG_SPECS = [
    ("LegFL", [-3.5, 2.2, -4.6]),
    ("LegFR", [3.5, 2.2, -4.6]),
    ("LegBL", [-3.5, 2.2, 4.0]),
    ("LegBR", [3.5, 2.2, 4.0]),
]
for lname, lpiv in LEG_SPECS:
    leg = add_joint(lname, "Body", lpiv)
    add_box(leg, [-1.7, 0.0, -1.7], [3.4, 5.3, 3.4], UV_ROCK, mat_rock)
    add_box(leg, [-1.8, 4.3, -1.9], [3.6, 1.0, 3.6], UV_TRUNK, mat_trunk)

# --- Smooth mouthless head + small gentle eyes + side flaps ---
head = add_joint("Head", "Body", [0.0, -1.4, -6.8])
add_box(head, [-4.2, -4.0, -5.4], [8.4, 7.0, 6.2], UV_ROCK, mat_rock)
# Rock-moss brow crest
add_box(head, [-3.6, -4.6, -4.6], [7.2, 1.0, 4.8], UV_MOSS, mat_moss)
# Small dark eyes (no mouth below!)
add_box(head, [-3.9, -2.0, -4.8], [0.8, 1.2, 1.2], UV_EYE, mat_eye)
add_box(head, [3.1, -2.0, -4.8], [0.8, 1.2, 1.2], UV_EYE, mat_eye)
# Rounded ear plates
add_box(head, [-5.0, -2.8, -2.4], [1.0, 3.8, 2.4], UV_ROCK, mat_rock)
add_box(head, [4.0, -2.8, -2.4], [1.0, 3.8, 2.4], UV_ROCK, mat_rock)

# --- Intertwined twisted protein horns growing forward-upward from top of head ---
HORN_SPECS = []
for side_name, s in [("HornL", -1.0), ("HornR", 1.0)]:
    h_rot = [0.22, -0.18 * s, -0.14 * s]
    horn = add_joint(side_name, "Head", [2.1 * s, -3.7, -3.0], h_rot)
    # Continuous overlapping twisted-horn segments converging & crossing cleanly
    add_box(horn, [-0.7, -2.9, -0.7], [1.4, 3.1, 1.4], UV_HORN, mat_horn)
    add_box(horn, [-1.45 * s - 0.65, -5.0, -1.55], [1.3, 2.5, 1.3], UV_HORN, mat_horn)
    add_box(horn, [-2.15 * s - 0.5, -7.0, -2.55], [1.0, 2.4, 1.0], UV_HORN, mat_horn)
    HORN_SPECS.append((side_name, h_rot))

# --- Iconic human-arm-like Trunk with hand + opposable thumb + 4 stubby fingers ---
TRUNK_BASE_REST = [0.22, 0.0, 0.0]
trunk_base = add_joint("TrunkBase", "Head", [0.0, 0.5, -5.0], TRUNK_BASE_REST)
add_box(trunk_base, [-1.4, -1.4, -4.6], [2.8, 2.8, 4.8], UV_TRUNK, mat_trunk)

TRUNK_MID_REST = [-0.28, 0.0, 0.0]
trunk_mid = add_joint("TrunkMid", "TrunkBase", [0.0, 0.0, -4.4], TRUNK_MID_REST)
add_box(trunk_mid, [-1.25, -1.25, -4.6], [2.5, 2.5, 4.8], UV_TRUNK, mat_trunk)

TRUNK_HAND_REST = [0.08, 0.0, 0.0]
trunk_hand = add_joint("TrunkHand", "TrunkMid", [0.0, 0.0, -4.4], TRUNK_HAND_REST)
# Palm
add_box(trunk_hand, [-1.8, -1.1, -2.4], [3.6, 2.2, 2.6], UV_TRUNK, mat_trunk)
# 4 human-like stubby fingers reaching forward
for fx in (-1.45, -0.55, 0.35, 1.25):
    add_box(trunk_hand, [fx, -0.55, -4.4], [0.7, 1.1, 2.1], UV_TRUNK, mat_trunk)
# Opposable thumb tucked to the left side
add_box(trunk_hand, [-2.7, -0.2, -3.0], [1.1, 1.0, 1.8], UV_TRUNK, mat_trunk)


def base_pose():
    out = {name: {"rot_rad_mc": list(rot)} for name, rot in rest_poses.items()}
    out["Body"]["pos_mc"] = [0.0, BODY_Y, 0.5]
    return out


def make_pose(p, clip_name):
    a = p * TAU
    j = base_pose()
    if clip_name == "idle":
        j["Body"]["pos_mc"] = [0.0, round(BODY_Y + 0.25 * math.sin(a), 4), 0.5]
        j["Head"]["rot_rad_mc"] = [round(0.06 * math.sin(a), 4), round(0.14 * math.sin(a * 0.5), 4), 0.0]
        j["TrunkBase"]["rot_rad_mc"] = [round(TRUNK_BASE_REST[0] + 0.10 * math.sin(a), 4), round(0.10 * math.cos(a), 4), 0.0]
        j["TrunkMid"]["rot_rad_mc"] = [round(TRUNK_MID_REST[0] - 0.14 * math.sin(a), 4), 0.0, 0.0]
        j["TrunkHand"]["rot_rad_mc"] = [round(0.18 * math.sin(a * 2.0), 4), 0.0, 0.0]
        j["Tail"]["rot_rad_mc"] = [0.45, 0.0, round(0.18 * math.sin(a * 2.0), 4)]
    elif clip_name == "walk":
        j["Body"]["pos_mc"] = [0.0, round(BODY_Y - 0.2 + 0.4 * abs(math.sin(a)), 4), 0.5]
        j["Body"]["rot_rad_mc"] = [0.0, 0.0, round(0.06 * math.sin(a), 4)]
        j["Head"]["rot_rad_mc"] = [0.05, round(-0.08 * math.sin(a), 4), 0.0]
        j["TrunkBase"]["rot_rad_mc"] = [round(TRUNK_BASE_REST[0] + 0.16 * math.sin(a * 2.0), 4), 0.0, 0.0]
        j["TrunkMid"]["rot_rad_mc"] = [round(TRUNK_MID_REST[0] - 0.12 * math.sin(a * 2.0), 4), 0.0, 0.0]
        j["LegFL"]["rot_rad_mc"] = [round(0.38 * math.sin(a), 4), 0.0, 0.0]
        j["LegBR"]["rot_rad_mc"] = [round(0.38 * math.sin(a), 4), 0.0, 0.0]
        j["LegFR"]["rot_rad_mc"] = [round(-0.38 * math.sin(a), 4), 0.0, 0.0]
        j["LegBL"]["rot_rad_mc"] = [round(-0.38 * math.sin(a), 4), 0.0, 0.0]
    elif clip_name == "shy_tuck":
        # Curls its hand-trunk tightly beneath its chin/belly so nobody can tap the tip!
        j["Body"]["pos_mc"] = [0.0, round(BODY_Y + 0.6, 4), 1.2]
        j["Head"]["rot_rad_mc"] = [round(-0.18 + 0.05 * math.sin(a), 4), round(0.12 * math.sin(a), 4), 0.0]
        j["TrunkBase"]["rot_rad_mc"] = [1.18, 0.0, 0.0]
        j["TrunkMid"]["rot_rad_mc"] = [1.05, 0.0, 0.0]
        j["TrunkHand"]["rot_rad_mc"] = [0.85, 0.0, 0.0]
    elif clip_name == "sit":
        j["Body"]["pos_mc"] = [0.0, 19.2, 1.0]
        j["Head"]["rot_rad_mc"] = [0.08, round(0.10 * math.sin(a), 4), 0.0]
        j["LegFL"]["rot_rad_mc"] = [-0.55, 0.0, 0.0]
        j["LegFR"]["rot_rad_mc"] = [-0.55, 0.0, 0.0]
        j["LegBL"]["rot_rad_mc"] = [0.75, 0.0, 0.0]
        j["LegBR"]["rot_rad_mc"] = [0.75, 0.0, 0.0]
        j["TrunkBase"]["rot_rad_mc"] = [0.45, 0.0, 0.0]
        j["TrunkMid"]["rot_rad_mc"] = [-0.35, 0.0, 0.0]
        j["TrunkHand"]["rot_rad_mc"] = [0.15, 0.0, 0.0]
    elif clip_name == "ram_grab":
        # Phase 1: hand-trunk whips forward to snatch/pull prey; Phase 2: head lowers horns & body rams!
        reach = math.sin(min(1.0, p * 2.0) * math.pi)
        ram = math.sin(max(0.0, (p - 0.35) / 0.65) * math.pi)
        j["Body"]["pos_mc"] = [0.0, round(BODY_Y + 0.4 * ram, 4), round(0.5 - 3.4 * ram, 4)]
        j["Head"]["rot_rad_mc"] = [round(0.45 * ram - 0.12 * reach, 4), 0.0, 0.0]
        j["TrunkBase"]["rot_rad_mc"] = [round(-0.18 * reach + 0.40 * ram, 4), 0.0, 0.0]
        j["TrunkMid"]["rot_rad_mc"] = [round(0.12 * reach + 0.35 * ram, 4), 0.0, 0.0]
        j["TrunkHand"]["rot_rad_mc"] = [round(-0.25 * reach + 0.40 * ram, 4), 0.0, 0.0]
    return j


CLIPS = [
    ("idle", True, 2.4, 9, 1),
    ("walk", True, 1.1, 9, 60),
    ("shy_tuck", True, 1.6, 9, 92),
    ("sit", True, 2.0, 9, 134),
    ("ram_grab", False, 0.8, 9, 180),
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
                obj.location = mc_pos_to_bl(j_val["pos_mc"], is_root_child=(j_name == "Body"))
                obj.keyframe_insert(data_path="location", frame=frame)
    animations_spec[clip_name] = {"loop": loop, "keyframes": keyframes}

scene.frame_set(4)
bpy.context.view_layer.update()

spec_doc = {
    "entity_id": "noclip_backrooms:dunkling",
    "display_name_zh_tw": "林地灌籃崽",
    "display_name_en_us": "Woodland Dunkling",
    "texture_atlas": {
        "file": "dunkling.png",
        "width": 256,
        "height": 256,
        "regions": {
            "rock_hide": {"u": 0, "v": 0, "w": 64, "h": 64},
            "moss_crest": {"u": 64, "v": 0, "w": 64, "h": 64},
            "hand_trunk": {"u": 128, "v": 0, "w": 64, "h": 64},
            "twisted_horn": {"u": 192, "v": 0, "w": 64, "h": 64},
            "gentle_eye": {"u": 0, "v": 64, "w": 64, "h": 64},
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
cam.location = (2.15, -2.75, 1.35)
aim_target = bpy.data.objects["Head"].matrix_world.translation
direction = aim_target - cam.location
cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("DunklingKey", type="POINT")
key.energy = 120.0
key_obj = bpy.data.objects.new("DunklingKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (1.8, -2.3, 2.5)

bpy.ops.mesh.primitive_plane_add(size=4.5, location=(0, 0, 0))
floor = bpy.context.active_object
floor.name = "Preview_WoodlandFloor"
floor.data.materials.append(make_mat("WoodlandMoss", (0.28, 0.08, 0.08, 1.0), 0.9))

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
