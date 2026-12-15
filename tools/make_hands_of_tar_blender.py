"""Build Hands of Tar (焦油之手, Wikidot Level 8) in Blender 5.3 and export BoxRig JSON + preview.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_hands_of_tar_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix, Vector

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "hands_of_tar"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "hands_of_tar.json"
BLEND_OUT = ART_DIR / "hands_of_tar.blend"
PREVIEW_OUT = ART_DIR / "hands_of_tar_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 170

world = bpy.data.worlds.new("TarCave")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.04, 0.035, 0.035, 1.0)
bg.inputs[1].default_value = 1.0


def make_mat(name, rgba, roughness=0.32, emit=0.0):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = rgba
    bsdf.inputs["Roughness"].default_value = roughness
    if emit > 0.0:
        bsdf.inputs["Emission Color"].default_value = rgba
        bsdf.inputs["Emission Strength"].default_value = emit
    return mat


mat_tar = make_mat("Tar_Skin", (0.045, 0.045, 0.055, 1.0), 0.18)
mat_drip = make_mat("Tar_GlossDrip", (0.025, 0.025, 0.032, 1.0), 0.10)
mat_knuckle = make_mat("Tar_Knuckle", (0.075, 0.070, 0.082, 1.0), 0.28)
mat_mound = make_mat("Tar_PoolMound", (0.03, 0.03, 0.038, 1.0), 0.14)
mat_ember = make_mat("Tar_HeatEmber", (0.88, 0.34, 0.08, 1.0), 0.25, emit=2.6)
mat_palm = make_mat("Tar_PalmDark", (0.05, 0.04, 0.05, 1.0), 0.22)

root = bpy.data.objects.new("HandsOfTar_Root", None)
scene.collection.objects.link(root)

UV_TAR_SKIN = [0, 0]
UV_GLOSSY_DRIP = [64, 0]
UV_KNUCKLE = [128, 0]
UV_POOL_MOUND = [192, 0]
UV_HEAT_EMBER = [0, 64]
UV_PALM_DARK = [64, 64]

parts_spec = []
joints_bl = {}
rest_poses = {}
base_positions = {}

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
    base_positions[name] = list(pivot_mc)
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


# --- Churning tar surface mound resting flush on pool top (y_mc = 24.0) ---
tar_base = add_joint("TarBase", "root", [0.0, 24.0, 0.0])
add_box(tar_base, [-9.5, -1.2, -9.5], [19.0, 1.2, 19.0], UV_POOL_MOUND, mat_mound)
add_box(tar_base, [-6.8, -2.1, -6.8], [13.6, 1.1, 13.6], UV_POOL_MOUND, mat_mound)
# Simmering 95C heat cracks around the boiling mound
for cx, cz, sx, sz in [
    (-5.2, -2.5, 3.2, 0.7), (2.4, -4.8, 0.8, 3.0),
    (-3.0, 4.2, 3.6, 0.7), (3.8, 2.1, 2.2, 0.7),
]:
    add_box(tar_base, [cx, -2.25, cz], [sx, 0.3, sz], UV_HEAT_EMBER, mat_ember)

# --- 1. Central Giant Humanoid Arm & 5-fingered Grasping Hand ---
main_arm = add_joint("MainArm", "TarBase", [0.0, 0.0, 0.5], [0.12, 0.0, 0.0])
add_box(main_arm, [-2.4, -12.5, -2.2], [4.8, 13.5, 4.4], UV_TAR_SKIN, mat_tar)
add_box(main_arm, [-2.7, -8.5, 1.6], [1.6, 5.5, 1.2], UV_GLOSSY_DRIP, mat_drip)
add_box(main_arm, [1.2, -5.0, -2.5], [1.4, 4.2, 1.1], UV_GLOSSY_DRIP, mat_drip)

main_hand = add_joint("MainHand", "MainArm", [0.0, -12.5, 0.0], [0.18, 0.0, 0.0])
add_box(main_hand, [-3.0, -4.6, -1.6], [6.0, 4.8, 3.2], UV_PALM_DARK, mat_palm)
add_box(main_hand, [-2.8, -4.2, 1.3], [5.6, 1.2, 0.6], UV_KNUCKLE, mat_knuckle)
add_box(main_hand, [-0.9, -4.9, -1.75], [1.8, 2.4, 0.35], UV_HEAT_EMBER, mat_ember)

MAIN_FINGERS = []
for f_idx, fx in enumerate([-2.3, -0.8, 0.7, 2.1], start=1):
    fn = f"MainFinger{f_idx}"
    frot = [0.32, 0.0, (fx * 0.04)]
    f_joint = add_joint(fn, "MainHand", [fx, -4.5, 0.0], frot)
    flen = 5.4 if f_idx in (2, 3) else 4.6
    add_box(f_joint, [-0.55, -flen, -0.6], [1.1, flen, 1.2], UV_KNUCKLE, mat_knuckle)
    # Distal claw tip
    tip_n = f"MainTip{f_idx}"
    trot = [0.46, 0.0, 0.0]
    t_joint = add_joint(tip_n, fn, [0.0, -flen + 0.2, 0.0], trot)
    add_box(t_joint, [-0.42, -3.2, -0.48], [0.84, 3.2, 0.96], UV_GLOSSY_DRIP, mat_drip)
    MAIN_FINGERS.append((fn, frot, tip_n, trot))

thumb = add_joint("MainThumb", "MainHand", [-3.0, -1.8, -0.4], [0.25, 0.45, -0.58])
add_box(thumb, [-0.55, -4.4, -0.55], [1.1, 4.4, 1.1], UV_KNUCKLE, mat_knuckle)

# --- 4 Surrounding Grasping Hands breaking out of the tar ---
SIDE_ARMS = [
    ("HandFL", [-5.4, 0.5, -4.2], [0.24,  0.38, -0.22], 1.02),
    ("HandFR", [ 5.4, 0.5, -4.0], [0.22, -0.40,  0.22], 0.96),
    ("HandBL", [-5.0, 1.0,  4.4], [0.30, -0.45, -0.25], 0.92),
    ("HandBR", [ 5.2, 1.0,  4.2], [0.28,  0.42,  0.26], 0.98),
]

SIDE_JOINTS = []
for hname, hpiv, hrot, sc in SIDE_ARMS:
    arm = add_joint(hname, "TarBase", hpiv, hrot)
    hlen = 10.5 * sc
    add_box(arm, [-1.45 * sc, -hlen, -1.45 * sc], [2.9 * sc, hlen + 2.0, 2.9 * sc], UV_TAR_SKIN, mat_tar)
    add_box(arm, [-1.6 * sc, -hlen * 0.65, 1.1 * sc], [1.2 * sc, 3.8 * sc, 0.8 * sc], UV_GLOSSY_DRIP, mat_drip)

    wrist_n = f"{hname}_Wrist"
    wrot = [0.28, 0.0, 0.0]
    wrist = add_joint(wrist_n, hname, [0.0, -hlen, 0.0], wrot)
    add_box(wrist, [-1.9 * sc, -3.4 * sc, -1.0 * sc], [3.8 * sc, 3.6 * sc, 2.0 * sc], UV_PALM_DARK, mat_palm)

    # Three flexed grasping fingers per side hand
    fingers_n = f"{hname}_Fingers"
    frot = [0.42, 0.0, 0.0]
    fingers = add_joint(fingers_n, wrist_n, [0.0, -3.3 * sc, 0.0], frot)
    for ox in (-1.3, 0.0, 1.3):
        add_box(fingers, [(ox - 0.42) * sc, -4.4 * sc, -0.45 * sc], [0.84 * sc, 4.4 * sc, 0.9 * sc], UV_KNUCKLE, mat_knuckle)
    SIDE_JOINTS.append((hname, hpiv, hrot, sc, wrist_n, wrot, fingers_n, frot))


ALL_MOVING = (
    ["MainArm", "MainHand", "MainThumb"]
    + [f[0] for f in MAIN_FINGERS]
    + [f[2] for f in MAIN_FINGERS]
    + [s[0] for s in SIDE_JOINTS]
    + [s[4] for s in SIDE_JOINTS]
    + [s[6] for s in SIDE_JOINTS]
)


def base_pose():
    out = {}
    for name, rot in rest_poses.items():
        entry = {"rot_rad_mc": list(rot)}
        if name in base_positions and (name == "MainArm" or any(name == s[0] for s in SIDE_JOINTS) or name == "TarBase"):
            entry["pos_mc"] = list(base_positions[name])
        out[name] = entry
    return out


def make_pose(p, clip_name):
    a = p * TAU
    j = base_pose()
    if clip_name == "submerged":
        # Sunk beneath the mound: only twitching fingertips barely crest above y_mc=22
        j["MainArm"]["pos_mc"] = [0.0, round(15.2 + 0.6 * math.sin(a), 4), 0.5]
        j["MainArm"]["rot_rad_mc"] = [round(0.06 * math.sin(a), 4), 0.0, 0.0]
        j["MainHand"]["rot_rad_mc"] = [round(0.22 + 0.14 * math.sin(a * 2.0), 4), 0.0, 0.0]
        for idx, (hname, hpiv, hrot, sc, wn, wr, fn, fr) in enumerate(SIDE_JOINTS):
            j[hname]["pos_mc"] = [hpiv[0], round(13.8 + 0.7 * math.sin(a + idx * 1.4), 4), hpiv[2]]
            j[fn]["rot_rad_mc"] = [round(0.35 + 0.25 * math.sin(a * 2.0 + idx), 4), 0.0, 0.0]
    elif clip_name == "emerge":
        # All 5 arms risen tall and swaying out of the boiling tar
        j["MainArm"]["pos_mc"] = [0.0, round(-0.5 + 0.8 * math.sin(a), 4), 0.5]
        j["MainArm"]["rot_rad_mc"] = [round(0.16 + 0.10 * math.sin(a), 4), round(0.12 * math.cos(a), 4), 0.0]
        j["MainHand"]["rot_rad_mc"] = [round(0.24 + 0.18 * math.sin(a * 2.0), 4), 0.0, 0.0]
        for fn, frot, tn, trot in MAIN_FINGERS:
            j[fn]["rot_rad_mc"] = [round(frot[0] + 0.28 * math.sin(a * 2.0), 4), 0.0, frot[2]]
            j[tn]["rot_rad_mc"] = [round(trot[0] + 0.25 * math.cos(a * 2.0), 4), 0.0, 0.0]
        for idx, (hname, hpiv, hrot, sc, wn, wr, fn, fr) in enumerate(SIDE_JOINTS):
            ph = a + idx * 1.5
            j[hname]["pos_mc"] = [hpiv[0], round(hpiv[1] - 0.8 + 0.9 * math.sin(ph), 4), hpiv[2]]
            j[hname]["rot_rad_mc"] = [round(hrot[0] + 0.14 * math.sin(ph), 4), hrot[1], hrot[2]]
            j[wn]["rot_rad_mc"] = [round(wr[0] + 0.22 * math.cos(ph), 4), 0.0, 0.0]
            j[fn]["rot_rad_mc"] = [round(0.42 + 0.30 * math.sin(ph * 1.5), 4), 0.0, 0.0]
    elif clip_name == "grab_pull":
        # Clutching lunge forward and yanking downward
        yank = math.sin(a)
        grip = 0.5 + 0.5 * math.cos(a)
        j["MainArm"]["pos_mc"] = [0.0, round(0.8 + 2.4 * yank, 4), round(0.5 - 2.2 * max(0.0, -yank), 4)]
        j["MainArm"]["rot_rad_mc"] = [round(0.45 + 0.28 * yank, 4), round(0.10 * math.sin(a * 2.0), 4), 0.0]
        j["MainHand"]["rot_rad_mc"] = [round(0.35 + 0.30 * grip, 4), 0.0, 0.0]
        for fn, frot, tn, trot in MAIN_FINGERS:
            j[fn]["rot_rad_mc"] = [round(0.40 + 0.58 * grip, 4), 0.0, frot[2]]
            j[tn]["rot_rad_mc"] = [round(0.55 + 0.52 * grip, 4), 0.0, 0.0]
        j["MainThumb"]["rot_rad_mc"] = [round(0.35 + 0.45 * grip, 4), 0.45, -0.75]
        for idx, (hname, hpiv, hrot, sc, wn, wr, fn, fr) in enumerate(SIDE_JOINTS):
            ph = a + idx * 0.9
            j[hname]["pos_mc"] = [hpiv[0], round(hpiv[1] + 1.8 * math.sin(ph), 4), hpiv[2]]
            j[hname]["rot_rad_mc"] = [round(hrot[0] + 0.36 + 0.22 * math.sin(ph), 4), hrot[1], hrot[2]]
            j[fn]["rot_rad_mc"] = [round(0.65 + 0.50 * grip, 4), 0.0, 0.0]
    elif clip_name == "recoil":
        # Flinching violently and sinking down beneath the oil
        sink = math.sin(p * math.pi)
        j["MainArm"]["pos_mc"] = [0.0, round(15.0 * sink, 4), round(0.5 + 1.5 * sink, 4)]
        j["MainArm"]["rot_rad_mc"] = [round(-0.35 * sink, 4), round(0.35 * math.sin(p * TAU * 2.0) * sink, 4), 0.0]
        for idx, (hname, hpiv, hrot, sc, wn, wr, fn, fr) in enumerate(SIDE_JOINTS):
            j[hname]["pos_mc"] = [hpiv[0], round(hpiv[1] + 13.5 * sink, 4), hpiv[2]]
            j[hname]["rot_rad_mc"] = [round(-0.3 * sink, 4), hrot[1], hrot[2]]
    return j


CLIPS = [
    ("submerged", True, 2.2, 9, 1),
    ("emerge", True, 1.8, 9, 45),
    ("grab_pull", True, 1.1, 9, 95),
    ("recoil", False, 0.85, 9, 135),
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
                obj.location = mc_pos_to_bl(j_val["pos_mc"], is_root_child=(j_name == "TarBase"))
                obj.keyframe_insert(data_path="location", frame=frame)
    animations_spec[clip_name] = {"loop": loop, "keyframes": keyframes}

# Frame 50 is mid-'emerge' so preview showcases all 5 emerged gripping arms cleanly!
scene.frame_set(50)

spec_doc = {
    "entity_id": "noclip_backrooms:hands_of_tar",
    "display_name_zh_tw": "焦油之手",
    "display_name_en_us": "Hands of Tar",
    "texture_atlas": {
        "file": "hands_of_tar.png",
        "width": 256,
        "height": 256,
        "regions": {
            "tar_skin": {"u": 0, "v": 0, "w": 64, "h": 64},
            "glossy_drip": {"u": 64, "v": 0, "w": 64, "h": 64},
            "knuckle_oil": {"u": 128, "v": 0, "w": 64, "h": 64},
            "pool_mound": {"u": 192, "v": 0, "w": 64, "h": 64},
            "heat_ember_crack": {"u": 0, "v": 64, "w": 64, "h": 64},
            "palm_dark": {"u": 64, "v": 64, "w": 64, "h": 64},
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
cam.location = (2.05, -2.35, 1.55)
direction = (root.location + Vector((0.0, 0.0, 0.65))) - cam.location
cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("CaveKey", type="POINT")
key.energy = 110.0
key_obj = bpy.data.objects.new("CaveKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (1.9, -2.0, 2.7)

bpy.ops.mesh.primitive_plane_add(size=4.5, location=(0, 0, 0))
floor = bpy.context.active_object
floor.name = "Preview_TarFloor"
floor.data.materials.append(make_mat("TarPoolFloor", (0.02, 0.02, 0.025, 1.0), 0.15))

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
