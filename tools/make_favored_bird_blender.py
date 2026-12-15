"""Build Favored Bird (受眷鳥, Entity 37 - Curabis natans) in Blender 5.3
and export BoxRig JSON + preview render.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_favored_bird_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "favored_bird"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "favored_bird.json"
BLEND_OUT = ART_DIR / "favored_bird.blend"
PREVIEW_OUT = ART_DIR / "favored_bird_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 150

world = bpy.data.worlds.new("NeoMoville")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.04, 0.05, 0.045, 1.0)
bg.inputs[1].default_value = 1.0


def make_mat(name, rgba, roughness=0.65, emit=0.0):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = roughness
    if emit > 0.0:
        bsdf.inputs["Emission Color"].default_value = rgba
        bsdf.inputs["Emission Strength"].default_value = emit
    return mat


mat_plumage = make_mat("Favored_Plumage", (0.42, 0.30, 0.22, 1.0), 0.72)
mat_limbs = make_mat("Favored_LimbsBeak", (0.28, 0.21, 0.16, 1.0), 0.60)
mat_sac = make_mat("Favored_FloatSac", (0.58, 0.74, 0.56, 1.0), 0.28, emit=0.35)
mat_gel = make_mat("Favored_LimeGlow", (0.27, 0.89, 0.20, 1.0), 0.18, emit=3.6)
mat_eye = make_mat("Favored_EyeTalon", (0.07, 0.07, 0.09, 1.0), 0.22)

root = bpy.data.objects.new("FavoredBird_Root", None)
scene.collection.objects.link(root)

UV_PLUMAGE = [0, 0]
UV_LIMBS = [64, 0]
UV_SAC = [128, 0]
UV_GEL_GLOW = [192, 0]
UV_EYE_TALON = [0, 64]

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
    empty.empty_display_size = 0.045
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


# --- Streamlined hanging brown bird torso suspended beneath bulging Float Sac ---
BODY_Y = 12.2
body = add_joint("Body", "root", [0.0, BODY_Y, 0.0], [0.14, 0.0, 0.0])
add_box(body, [-2.8, -1.8, -3.5], [5.6, 4.4, 7.6], UV_PLUMAGE, mat_plumage)
# Tapered rump + stubby featherless tail fan
add_box(body, [-1.8, -1.0, 3.8], [3.6, 2.8, 3.0], UV_PLUMAGE, mat_plumage)
add_box(body, [-2.2, -0.8, 6.2], [4.4, 0.7, 2.6], UV_LIMBS, mat_limbs)

# Prominent bulging dorsal Float Sac: glowing lime-green Curabitur Gel pillow framed by organic membrane ribs
float_sac = add_joint("FloatSac", "Body", [0.0, -2.0, 0.4], [-0.08, 0.0, 0.0])
# Rounded bright lime-green Curabitur Gel core (illuminates via EyesLayer!)
add_box(float_sac, [-2.5, -4.4, -2.6], [5.0, 3.8, 5.6], UV_GEL_GLOW, mat_gel)
add_box(float_sac, [-2.0, -5.1, -2.1], [4.0, 0.9, 4.6], UV_GEL_GLOW, mat_gel)
# Slender organic outer sac ribs & base collar framing the glowing core
add_box(float_sac, [-2.9, -1.3, -3.0], [5.8, 1.1, 6.4], UV_SAC, mat_sac)
add_box(float_sac, [-2.9, -4.7, -0.5], [5.8, 0.7, 1.2], UV_SAC, mat_sac)
add_box(float_sac, [-0.55, -5.3, -2.9], [1.1, 1.0, 6.2], UV_SAC, mat_sac)
add_box(float_sac, [-2.85, -4.5, -2.85], [0.65, 3.6, 0.75], UV_SAC, mat_sac)
add_box(float_sac, [2.20, -4.5, -2.85], [0.65, 3.6, 0.75], UV_SAC, mat_sac)
add_box(float_sac, [-2.85, -4.5, 2.30], [0.65, 3.6, 0.75], UV_SAC, mat_sac)
add_box(float_sac, [2.20, -4.5, 2.30], [0.65, 3.6, 0.75], UV_SAC, mat_sac)

# --- Head: large dark saucer eyes + horizontal broad hinged beak ---
head = add_joint("Head", "Body", [0.0, -0.6, -3.4], [-0.14, 0.0, 0.0])
add_box(head, [-2.3, -2.2, -3.6], [4.6, 3.8, 4.0], UV_PLUMAGE, mat_plumage)
# Large glassy blind-ish eyes
add_box(head, [-2.6, -1.6, -2.6], [0.6, 1.8, 1.8], UV_EYE_TALON, mat_eye)
add_box(head, [2.0, -1.6, -2.6], [0.6, 1.8, 1.8], UV_EYE_TALON, mat_eye)

# Broad horizontal beak
upper_beak = add_joint("UpperBeak", "Head", [0.0, -0.3, -3.5])
add_box(upper_beak, [-1.9, -0.5, -2.8], [3.8, 0.9, 2.9], UV_LIMBS, mat_limbs)

LOWER_BEAK_REST = [0.0, 0.0, 0.0]
lower_beak = add_joint("LowerBeak", "Head", [0.0, 0.5, -3.4], LOWER_BEAK_REST)
add_box(lower_beak, [-1.7, -0.2, -2.6], [3.4, 0.8, 2.7], UV_LIMBS, mat_limbs)

# --- Bioluminescent Lime-Green Tongue (hidden inside beak when resting, extends & sways in lure) ---
TONGUE_BASE_REST = [0.0, 0.1, -2.0]
tongue_base = add_joint("TongueBase", "Head", TONGUE_BASE_REST, [0.10, 0.0, 0.0])
add_box(tongue_base, [-0.45, -0.35, -3.0], [0.9, 0.7, 3.0], UV_GEL_GLOW, mat_gel)

TONGUE_TIP_REST = [0.0, 0.0, -3.2]
tongue_tip = add_joint("TongueTip", "TongueBase", TONGUE_TIP_REST, [0.15, 0.0, 0.0])
add_box(tongue_tip, [-0.55, -0.35, -3.9], [1.1, 0.7, 4.0], UV_GEL_GLOW, mat_gel)

# --- Short stubby featherless paddle forelimbs ---
WING_SPECS = []
for side_name, s in [("L", -1.0), ("R", 1.0)]:
    w_rot = [0.15, -0.18 * s, 0.35 * s]
    wing = add_joint(f"Wing{side_name}", "Body", [2.7 * s, 0.0, -1.0], w_rot)
    ox = -2.2 if s < 0 else 0.0
    add_box(wing, [ox, -0.45, -0.7], [2.2, 0.9, 2.4], UV_LIMBS, mat_limbs)
    WING_SPECS.append((side_name, s, w_rot))

# --- Long muscular legs + vestigial tarsometatarsal claws + razor hooked main talons ---
LEG_SPECS = []
for side_name, s in [("L", -1.0), ("R", 1.0)]:
    leg_n = f"Leg{side_name}"
    talon_n = f"Talon{side_name}"
    l_rot = [0.16, 0.0, 0.05 * s]
    leg = add_joint(leg_n, "Body", [1.6 * s, 2.2, 0.6], l_rot)
    # Muscular upper thigh + slender tarsometatarsus
    add_box(leg, [-0.95, 0.0, -0.95], [1.9, 3.2, 1.9], UV_PLUMAGE, mat_plumage)
    add_box(leg, [-0.65, 3.0, -0.65], [1.3, 4.4, 1.3], UV_LIMBS, mat_limbs)
    # Pair of tiny vestigial claws on tarsometatarsus
    add_box(leg, [-0.85, 5.2, 0.45], [0.5, 0.9, 0.8], UV_EYE_TALON, mat_eye)
    add_box(leg, [0.35, 5.2, 0.45], [0.5, 0.9, 0.8], UV_EYE_TALON, mat_eye)

    t_rot = [0.22, 0.0, 0.0]
    talon = add_joint(talon_n, leg_n, [0.0, 7.2, 0.0], t_rot)
    # Strong hooked forward-curving piercing claw + rear brace claw
    add_box(talon, [-0.55, 0.0, -2.0], [1.1, 0.8, 2.5], UV_EYE_TALON, mat_eye)
    add_box(talon, [-0.45, 0.4, -2.8], [0.9, 1.4, 1.0], UV_EYE_TALON, mat_eye)
    add_box(talon, [-0.40, 0.0, 0.5], [0.8, 0.9, 1.2], UV_EYE_TALON, mat_eye)
    LEG_SPECS.append((side_name, s, leg_n, l_rot, talon_n, t_rot))


def base_pose():
    out = {name: {"rot_rad_mc": list(rot)} for name, rot in rest_poses.items()}
    out["Body"]["pos_mc"] = [0.0, BODY_Y, 0.0]
    out["TongueBase"]["pos_mc"] = list(TONGUE_BASE_REST)
    out["TongueTip"]["pos_mc"] = list(TONGUE_TIP_REST)
    return out


def make_pose(p, clip_name):
    a = p * TAU
    j = base_pose()
    if clip_name == "hover":
        j["Body"]["pos_mc"] = [0.0, round(BODY_Y + 0.55 * math.sin(a), 4), 0.0]
        j["FloatSac"]["rot_rad_mc"] = [round(-0.08 + 0.04 * math.sin(a), 4), 0.0, round(0.03 * math.cos(a), 4)]
        j["LowerBeak"]["rot_rad_mc"] = [0.0, 0.0, 0.0]
        # Retracted inside mouth/beak when hovering quietly
        j["TongueBase"]["pos_mc"] = [0.0, 0.1, -0.4]
        j["TongueTip"]["pos_mc"] = [0.0, 0.0, -0.8]
        for side_name, s, wrot in WING_SPECS:
            j[f"Wing{side_name}"]["rot_rad_mc"] = [round(wrot[0] + 0.14 * math.sin(a * 2.0), 4), wrot[1], round((0.35 + 0.12 * math.cos(a * 2.0)) * s, 4)]
        for side_name, s, ln, lrot, tn, trot in LEG_SPECS:
            j[ln]["rot_rad_mc"] = [round(lrot[0] + 0.06 * math.sin(a + (0.0 if s < 0 else 0.8)), 4), 0.0, lrot[2]]
    elif clip_name == "move":
        # Pushes forward slightly pitched; short featherless forelimbs paddle rhythmically backward
        j["Body"]["pos_mc"] = [0.0, round(BODY_Y + 0.35 * math.sin(a * 2.0), 4), round(-0.5 * math.sin(a * 2.0), 4)]
        j["Body"]["rot_rad_mc"] = [0.24, 0.0, 0.0]
        j["Head"]["rot_rad_mc"] = [-0.22, 0.0, 0.0]
        j["TongueBase"]["pos_mc"] = [0.0, 0.1, -0.4]
        j["TongueTip"]["pos_mc"] = [0.0, 0.0, -0.8]
        for side_name, s, wrot in WING_SPECS:
            flick = math.sin(a)
            j[f"Wing{side_name}"]["rot_rad_mc"] = [round(0.25 + 0.55 * flick, 4), round((-0.25 + 0.45 * flick) * s, 4), round(0.22 * s, 4)]
        for side_name, s, ln, lrot, tn, trot in LEG_SPECS:
            j[ln]["rot_rad_mc"] = [round(0.32 + 0.10 * math.sin(a), 4), 0.0, lrot[2]]
    elif clip_name == "lure":
        # Beak opens wide; glowing lime-green tongue shoots out & waves side-to-side like a lantern beacon!
        j["Body"]["pos_mc"] = [0.0, round(BODY_Y + 0.45 * math.sin(a), 4), 0.0]
        j["Head"]["rot_rad_mc"] = [-0.08, round(0.14 * math.sin(a), 4), 0.0]
        j["LowerBeak"]["rot_rad_mc"] = [0.46, 0.0, 0.0]
        j["TongueBase"]["pos_mc"] = list(TONGUE_BASE_REST)
        j["TongueTip"]["pos_mc"] = list(TONGUE_TIP_REST)
        j["TongueBase"]["rot_rad_mc"] = [round(0.22 + 0.10 * math.sin(a * 2.0), 4), round(0.48 * math.sin(a), 4), 0.0]
        j["TongueTip"]["rot_rad_mc"] = [round(0.28 + 0.14 * math.cos(a * 2.0), 4), round(0.62 * math.sin(a - 0.6), 4), 0.0]
        # Muscular legs cock forward ready to impale attracted Deathmoth
        for side_name, s, ln, lrot, tn, trot in LEG_SPECS:
            j[ln]["rot_rad_mc"] = [-0.22, 0.0, lrot[2]]
            j[tn]["rot_rad_mc"] = [-0.15, 0.0, 0.0]
    elif clip_name == "talon_strike":
        # Explosive forward thrust of muscular legs & hooked talons!
        thrust = math.sin(p * math.pi)
        snap = max(0.0, math.sin(min(1.0, p * 1.4) * math.pi))
        j["Body"]["pos_mc"] = [0.0, round(BODY_Y - 0.6 * thrust, 4), round(-2.6 * thrust, 4)]
        j["Body"]["rot_rad_mc"] = [round(0.14 - 0.34 * thrust, 4), 0.0, 0.0]
        j["LowerBeak"]["rot_rad_mc"] = [round(0.20 * (1.0 - snap), 4), 0.0, 0.0]
        j["TongueBase"]["pos_mc"] = [0.0, 0.1, round(-2.0 + 1.6 * snap, 4)]
        j["TongueTip"]["pos_mc"] = [0.0, 0.0, round(-2.9 + 2.1 * snap, 4)]
        for side_name, s, ln, lrot, tn, trot in LEG_SPECS:
            j[ln]["rot_rad_mc"] = [round(lrot[0] - 1.25 * snap, 4), 0.0, round(0.08 * s, 4)]
            j[tn]["rot_rad_mc"] = [round(0.48 * snap, 4), 0.0, 0.0]
    return j


CLIPS = [
    ("hover", True, 2.4, 9, 1),
    ("move", True, 1.0, 9, 60),
    ("lure", True, 1.4, 9, 90),
    ("talon_strike", False, 0.7, 9, 128),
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

# Set frame to lure clip midpoint so preview clearly shows the open beak & glowing lime-green tongue!
scene.frame_set(96)
bpy.context.view_layer.update()

spec_doc = {
    "entity_id": "noclip_backrooms:favored_bird",
    "display_name_zh_tw": "受眷鳥",
    "display_name_en_us": "Favored Bird",
    "texture_atlas": {
        "file": "favored_bird.png",
        "width": 256,
        "height": 256,
        "regions": {
            "plumage": {"u": 0, "v": 0, "w": 64, "h": 64},
            "limbs_beak": {"u": 64, "v": 0, "w": 64, "h": 64},
            "float_sac": {"u": 128, "v": 0, "w": 64, "h": 64},
            "curabitur_glow": {"u": 192, "v": 0, "w": 64, "h": 64},
            "eye_talon": {"u": 0, "v": 64, "w": 64, "h": 64},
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
cam.location = (1.65, -2.05, 1.15)
aim_target = bpy.data.objects["Body"].matrix_world.translation
direction = aim_target - cam.location
cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("MovileKey", type="POINT")
key.energy = 85.0
key_obj = bpy.data.objects.new("MovileKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (1.5, -1.8, 2.2)

bpy.ops.mesh.primitive_plane_add(size=4.0, location=(0, 0, 0))
floor = bpy.context.active_object
floor.name = "Preview_MovileFloor"
floor.data.materials.append(make_mat("SulfurMat", (0.45, 0.42, 0.22, 1.0), 0.9))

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
