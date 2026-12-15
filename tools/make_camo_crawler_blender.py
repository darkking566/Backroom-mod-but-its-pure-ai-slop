"""Build Camo Crawler (迷彩爬行者, Entity 31 - blind four-armed camouflage hunter) in Blender 5.3
and export BoxRig JSON + preview render.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_camo_crawler_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "camo_crawler"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "camo_crawler.json"
BLEND_OUT = ART_DIR / "camo_crawler.blend"
PREVIEW_OUT = ART_DIR / "camo_crawler_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 190

world = bpy.data.worlds.new("ArmWoodland")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.07, 0.04, 0.05, 1.0)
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


mat_hide = make_mat("Crawler_Hide", (0.32, 0.28, 0.25, 1.0), 0.88)
mat_armor = make_mat("Crawler_Armor", (0.24, 0.21, 0.19, 1.0), 0.80)
mat_limb = make_mat("Crawler_Limb", (0.29, 0.26, 0.24, 1.0), 0.78)
mat_eye = make_mat("Crawler_BlindEye", (0.93, 0.94, 0.92, 1.0), 0.25, emit=0.12)
mat_mandible = make_mat("Crawler_Mandible", (0.14, 0.12, 0.11, 1.0), 0.45)

root = bpy.data.objects.new("CamoCrawler_Root", None)
scene.collection.objects.link(root)

UV_HIDE = [0, 0]
UV_ARMOR = [64, 0]
UV_LIMB = [128, 0]
UV_EYE = [192, 0]
UV_MANDIBLE = [0, 64]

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


# --- Pelvis & gaunt hunched torso ---
PELVIS_Y = 10.5
pelvis = add_joint("Pelvis", "root", [0.0, PELVIS_Y, 0.0])
add_box(pelvis, [-3.4, -2.0, -2.0], [6.8, 3.0, 4.0], UV_ARMOR, mat_armor)

TORSO_REST = [-0.22, 0.0, 0.0]
torso = add_joint("Torso", "Pelvis", [0.0, -1.8, 0.0], TORSO_REST)
# Narrow waist + broad four-shoulder ribcage + cracked dry-stone spine plates
add_box(torso, [-3.0, -5.0, -2.1], [6.0, 5.2, 4.2], UV_HIDE, mat_hide)
add_box(torso, [-4.3, -10.8, -2.5], [8.6, 6.2, 5.0], UV_ARMOR, mat_armor)
for sy in (-9.6, -6.8, -4.0):
    add_box(torso, [-1.1, sy, 2.2], [2.2, 1.8, 1.1], UV_ARMOR, mat_armor)

# --- Head: huge blind white eyes + twin insectoid mandibles ---
HEAD_REST = [0.24, 0.0, 0.0]
head = add_joint("Head", "Torso", [0.0, -10.8, -0.6], HEAD_REST)
add_box(head, [-3.0, -5.2, -3.4], [6.0, 5.2, 6.0], UV_HIDE, mat_hide)
# Heavy brow ridges above blind sockets
add_box(head, [-3.2, -4.4, -3.8], [2.6, 1.0, 1.0], UV_ARMOR, mat_armor)
add_box(head, [0.6, -4.4, -3.8], [2.6, 1.0, 1.0], UV_ARMOR, mat_armor)
# Huge opaque blind white eyes protruding slightly
add_box(head, [-2.8, -3.5, -4.1], [2.1, 2.0, 1.1], UV_EYE, mat_eye)
add_box(head, [0.7, -3.5, -4.1], [2.1, 2.0, 1.1], UV_EYE, mat_eye)
# Ear slits on sides of skull (acoustic hunting organ)
add_box(head, [-3.4, -3.6, -1.2], [0.6, 2.2, 1.8], UV_MANDIBLE, mat_mandible)
add_box(head, [2.8, -3.6, -1.2], [0.6, 2.2, 1.8], UV_MANDIBLE, mat_mandible)

mandible_l = add_joint("MandibleL", "Head", [-1.5, -0.6, -3.2], [0.15, 0.25, 0.0])
add_box(mandible_l, [-0.5, -0.5, -2.5], [1.0, 1.2, 2.6], UV_MANDIBLE, mat_mandible)
mandible_r = add_joint("MandibleR", "Head", [1.5, -0.6, -3.2], [0.15, -0.25, 0.0])
add_box(mandible_r, [-0.5, -0.5, -2.5], [1.0, 1.2, 2.6], UV_MANDIBLE, mat_mandible)

# --- 4 Arms: Upper pair (primary long arms) + Lower pair (secondary predatory arms) ---
ARM_SPECS = []
for pair, y_piv, x_off, rot_init, yaw_s, seg1, seg2 in [
    ("Upper", -9.8, 4.4, [0.35, 0.0, 0.22], 0.10, 6.4, 7.2),
    ("Lower", -5.2, 4.0, [0.58, 0.0, 0.62], -0.28, 5.6, 6.4),
]:
    for side_name, s in [("L", -1.0), ("R", 1.0)]:
        arm_n = f"{pair}Arm{side_name}"
        fore_n = f"{pair}Forearm{side_name}"
        a_rot = [rot_init[0], yaw_s * s, rot_init[2] * s]
        arm = add_joint(arm_n, "Torso", [x_off * s, y_piv, -0.3], a_rot)
        ox = -2.2 if s < 0 else 0.0
        add_box(arm, [ox, -0.6, -1.1], [2.2, seg1, 2.2], UV_LIMB, mat_limb)

        f_rot = [-0.58, 0.0, -0.10 * s]
        fore = add_joint(fore_n, arm_n, [1.1 * s, seg1 - 0.8, 0.0], f_rot)
        add_box(fore, [-1.0, 0.0, -1.0], [2.0, seg2, 2.0], UV_HIDE, mat_hide)
        # Clawed fingers at wrist tip
        add_box(fore, [-0.9, seg2 - 0.3, -1.6], [0.6, 2.0, 1.1], UV_MANDIBLE, mat_mandible)
        add_box(fore, [0.3, seg2 - 0.3, -1.6], [0.6, 2.0, 1.1], UV_MANDIBLE, mat_mandible)
        ARM_SPECS.append((pair, side_name, s, arm_n, a_rot, fore_n, f_rot))

# --- Legs: Thigh + Shin down to y_mc=24.0 ---
LEG_SPECS = []
for side_name, s in [("L", -1.0), ("R", 1.0)]:
    thigh_n = f"Thigh{side_name}"
    shin_n = f"Shin{side_name}"
    t_rot = [-0.24, 0.0, 0.04 * s]
    thigh = add_joint(thigh_n, "Pelvis", [2.1 * s, 0.4, 0.2], t_rot)
    add_box(thigh, [-1.35, 0.0, -1.35], [2.7, 6.8, 2.7], UV_LIMB, mat_limb)

    s_rot = [0.34, 0.0, 0.0]
    shin = add_joint(shin_n, thigh_n, [0.0, 6.5, 0.0], s_rot)
    add_box(shin, [-1.15, 0.0, -1.15], [2.3, 6.8, 2.3], UV_ARMOR, mat_armor)
    add_box(shin, [-1.3, 5.8, -2.1], [2.6, 1.2, 2.8], UV_MANDIBLE, mat_mandible)
    LEG_SPECS.append((side_name, s, thigh_n, t_rot, shin_n, s_rot))


def base_pose():
    out = {name: {"rot_rad_mc": list(rot)} for name, rot in rest_poses.items()}
    out["Pelvis"]["pos_mc"] = [0.0, PELVIS_Y, 0.0]
    return out


def make_pose(p, clip_name):
    a = p * TAU
    j = base_pose()
    if clip_name == "idle":
        j["Pelvis"]["pos_mc"] = [0.0, round(PELVIS_Y + 0.25 * math.sin(a), 4), 0.0]
        j["Torso"]["rot_rad_mc"] = [round(TORSO_REST[0] + 0.04 * math.sin(a), 4), 0.0, 0.0]
        j["Head"]["rot_rad_mc"] = [round(HEAD_REST[0] - 0.05 * math.sin(a), 4), round(0.18 * math.sin(a * 0.5), 4), round(0.08 * math.cos(a), 4)]
        j["MandibleL"]["rot_rad_mc"] = [0.15, round(0.25 + 0.14 * max(0.0, math.sin(a * 3.0)), 4), 0.0]
        j["MandibleR"]["rot_rad_mc"] = [0.15, round(-0.25 - 0.14 * max(0.0, math.sin(a * 3.0)), 4), 0.0]
        for idx, (pair, side_name, s, an, arot, fn, frot) in enumerate(ARM_SPECS):
            ph = a + idx * 0.9
            j[an]["rot_rad_mc"] = [round(arot[0] + 0.08 * math.sin(ph), 4), 0.0, arot[2]]
            j[fn]["rot_rad_mc"] = [round(frot[0] + 0.09 * math.cos(ph), 4), 0.0, frot[2]]
    elif clip_name == "walk":
        j["Pelvis"]["pos_mc"] = [0.0, round(PELVIS_Y + 0.5 * abs(math.sin(a)), 4), 0.0]
        j["Torso"]["rot_rad_mc"] = [round(-0.34 + 0.06 * math.sin(a * 2.0), 4), round(0.09 * math.sin(a), 4), 0.0]
        j["Head"]["rot_rad_mc"] = [0.30, round(-0.08 * math.sin(a), 4), 0.0]
        for side_name, s, tn, trot, sn, srot in LEG_SPECS:
            ph = a if side_name == "L" else a + math.pi
            swing = 0.52 * math.sin(ph)
            j[tn]["rot_rad_mc"] = [round(trot[0] + swing, 4), 0.0, trot[2]]
            j[sn]["rot_rad_mc"] = [round(srot[0] + max(0.0, -swing) * 0.75, 4), 0.0, 0.0]
        for pair, side_name, s, an, arot, fn, frot in ARM_SPECS:
            ph = (a + math.pi if side_name == "L" else a) + (0.7 if pair == "Lower" else 0.0)
            j[an]["rot_rad_mc"] = [round(arot[0] + 0.48 * math.sin(ph), 4), 0.0, arot[2]]
            j[fn]["rot_rad_mc"] = [round(-0.72 + 0.25 * math.cos(ph), 4), 0.0, frot[2]]
    elif clip_name == "camo_hide":
        # Crouched very low against Arm Woodland stone/calcite, all 4 arms tucked tight inward
        j["Pelvis"]["pos_mc"] = [0.0, 16.2, 1.5]
        j["Torso"]["rot_rad_mc"] = [-0.52, 0.0, 0.0]
        j["Head"]["rot_rad_mc"] = [0.36, round(0.04 * math.sin(a), 4), 0.0]
        for side_name, s, tn, trot, sn, srot in LEG_SPECS:
            j[tn]["rot_rad_mc"] = [-0.95, round(-0.18 * s, 4), round(0.16 * s, 4)]
            j[sn]["rot_rad_mc"] = [1.35, 0.0, 0.0]
        for pair, side_name, s, an, arot, fn, frot in ARM_SPECS:
            j[an]["rot_rad_mc"] = [0.75 if pair == "Upper" else 0.90, round(0.35 * s, 4), round(-0.14 * s, 4)]
            j[fn]["rot_rad_mc"] = [-1.45, 0.0, round(-0.18 * s, 4)]
    elif clip_name == "investigate":
        # Stops, raises upper arms slowly and cocks blind head side-to-side listening
        tilt = math.sin(a)
        j["Pelvis"]["pos_mc"] = [0.0, round(PELVIS_Y - 0.3 * abs(tilt), 4), -0.4]
        j["Torso"]["rot_rad_mc"] = [-0.14, round(0.16 * tilt, 4), 0.0]
        j["Head"]["rot_rad_mc"] = [0.06, round(0.45 * tilt, 4), round(0.32 * math.cos(a), 4)]
        j["MandibleL"]["rot_rad_mc"] = [0.22, round(0.38 + 0.20 * abs(tilt), 4), 0.0]
        j["MandibleR"]["rot_rad_mc"] = [0.22, round(-0.38 - 0.20 * abs(tilt), 4), 0.0]
        for pair, side_name, s, an, arot, fn, frot in ARM_SPECS:
            raise_a = 0.42 if pair == "Upper" else 0.16
            j[an]["rot_rad_mc"] = [round(arot[0] + raise_a, 4), 0.0, round(0.22 * s, 4)]
            j[fn]["rot_rad_mc"] = [round(frot[0] - 0.25, 4), 0.0, 0.0]
    elif clip_name == "slash":
        lunge = math.sin(p * math.pi)
        snap = math.sin(min(1.0, max(0.0, (p - 0.25) / 0.5)) * math.pi)
        j["Pelvis"]["pos_mc"] = [0.0, round(PELVIS_Y + 0.6 * lunge, 4), round(-2.8 * lunge, 4)]
        j["Torso"]["rot_rad_mc"] = [round(-0.42 + 0.35 * snap, 4), round(0.18 * math.sin(p * TAU), 4), 0.0]
        j["Head"]["rot_rad_mc"] = [round(0.10 - 0.18 * snap, 4), 0.0, 0.0]
        j["MandibleL"]["rot_rad_mc"] = [0.28, round(0.55 * snap + 0.20, 4), 0.0]
        j["MandibleR"]["rot_rad_mc"] = [0.28, round(-0.55 * snap - 0.20, 4), 0.0]
        for pair, side_name, s, an, arot, fn, frot in ARM_SPECS:
            lag = 1.0 if pair == "Upper" else 0.85
            j[an]["rot_rad_mc"] = [round(1.55 * snap * lag - 0.35 * (1.0 - snap), 4), round(-0.22 * s * snap, 4), round(0.28 * s, 4)]
            j[fn]["rot_rad_mc"] = [round(-0.22 - 0.25 * (1.0 - snap), 4), 0.0, 0.0]
    return j


CLIPS = [
    ("idle", True, 2.2, 9, 1),
    ("walk", True, 0.9, 9, 58),
    ("camo_hide", True, 2.4, 9, 86),
    ("investigate", False, 1.1, 9, 140),
    ("slash", False, 0.7, 9, 170),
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
                obj.location = mc_pos_to_bl(j_val["pos_mc"], is_root_child=(j_name == "Pelvis"))
                obj.keyframe_insert(data_path="location", frame=frame)
    animations_spec[clip_name] = {"loop": loop, "keyframes": keyframes}

scene.frame_set(4)
bpy.context.view_layer.update()

spec_doc = {
    "entity_id": "noclip_backrooms:camo_crawler",
    "display_name_zh_tw": "迷彩爬行者",
    "display_name_en_us": "Camo Crawler",
    "texture_atlas": {
        "file": "camo_crawler.png",
        "width": 256,
        "height": 256,
        "regions": {
            "dry_hide": {"u": 0, "v": 0, "w": 64, "h": 64},
            "hard_armor": {"u": 64, "v": 0, "w": 64, "h": 64},
            "limb_skin": {"u": 128, "v": 0, "w": 64, "h": 64},
            "blind_eyes": {"u": 192, "v": 0, "w": 64, "h": 64},
            "mandible_chitin": {"u": 0, "v": 64, "w": 64, "h": 64},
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
cam.location = (2.75, -3.55, 1.85)
aim_target = bpy.data.objects["Torso"].matrix_world.translation
direction = aim_target - cam.location
cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("WoodlandKey", type="POINT")
key.energy = 140.0
key_obj = bpy.data.objects.new("WoodlandKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (2.1, -2.8, 3.0)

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
