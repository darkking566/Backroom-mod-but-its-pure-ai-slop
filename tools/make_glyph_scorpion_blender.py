"""Build Glyph Cave Scorpion (象形洞穴蠍, Wikidot Level 8 Arachnids + Footnote #3 Veiled Arcane Glyph mutations)
in Blender 5.3 and export BoxRig JSON + preview.

Run in background Blender:
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_glyph_scorpion_blender.py
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Matrix

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "glyph_scorpion"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "glyph_scorpion.json"
BLEND_OUT = ART_DIR / "glyph_scorpion.blend"
PREVIEW_OUT = ART_DIR / "glyph_scorpion_preview.png"

PX = 1.0 / 16.0
TAU = math.tau

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 190

world = bpy.data.worlds.new("ScorpionCave")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.04, 0.035, 0.055, 1.0)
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


mat_carapace = make_mat("Scorp_Carapace", (0.08, 0.08, 0.10, 1.0), 0.35)
mat_tail = make_mat("Scorp_Tail", (0.12, 0.10, 0.14, 1.0), 0.30)
mat_leg = make_mat("Scorp_Leg", (0.14, 0.12, 0.13, 1.0), 0.55)
mat_pincer = make_mat("Scorp_Pincer", (0.05, 0.05, 0.07, 1.0), 0.25)
mat_glow = make_mat("Scorp_ArcaneGlow", (0.76, 0.22, 0.96, 1.0), 0.15, emit=3.8)
mat_under = make_mat("Scorp_Under", (0.11, 0.09, 0.11, 1.0), 0.68)

root = bpy.data.objects.new("GlyphScorpion_Root", None)
scene.collection.objects.link(root)

UV_CARAPACE = [0, 0]
UV_TAIL = [64, 0]
UV_LEG = [128, 0]
UV_PINCER = [192, 0]
UV_GLOW = [0, 64]
UV_UNDER = [64, 64]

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


# --- Broad armored prosoma + mesosoma body ---
body = add_joint("Body", "root", [0.0, 17.5, -1.0])
add_box(body, [-5.5, -2.0, -7.0], [11.0, 3.8, 13.5], UV_CARAPACE, mat_carapace)
add_box(body, [-4.2, -3.1, -6.2], [8.4, 1.3, 10.5], UV_CARAPACE, mat_carapace)
add_box(body, [-4.6, 1.6, -5.8], [9.2, 1.2, 11.2], UV_UNDER, mat_under)
# Armored shoulder ridges
add_box(body, [-6.4, -1.6, -5.5], [1.2, 2.2, 8.0], UV_PINCER, mat_pincer)
add_box(body, [5.2, -1.6, -5.5], [1.2, 2.2, 8.0], UV_PINCER, mat_pincer)
# Front chelicerae fangs & median eyes + Veiled arcane glyph sigil embossed on dorsal plate
add_box(body, [-1.8, 0.2, -8.3], [1.1, 1.1, 1.5], UV_PINCER, mat_pincer)
add_box(body, [0.7, 0.2, -8.3], [1.1, 1.1, 1.5], UV_PINCER, mat_pincer)
for ex, ey, ez, sx, sy, sz in [
    (-2.0, -1.6, -7.2, 0.8, 0.8, 0.5),
    (1.2, -1.6, -7.2, 0.8, 0.8, 0.5),
    (-0.4, -2.4, -5.4, 0.8, 0.8, 0.8),
    # Carved Veiled Glyph Sigil bars on the back
    (-2.6, -3.45, -3.2, 5.2, 0.5, 0.8),
    (-0.4, -3.45, -4.6, 0.8, 0.5, 5.6),
    (-2.8, -3.45, 0.2, 1.0, 0.5, 2.0),
    (1.8, -3.45, 0.2, 1.0, 0.5, 2.0),
]:
    add_box(body, [ex, ey, ez], [sx, sy, sz], UV_GLOW, mat_glow)

# --- Heavy articulated pedipalp pincers (Left & Right) ---
ARM_SPECS = []
for side_name, s in [("L", 1.0), ("R", -1.0)]:
    arm_rot = [0.05, 0.35 * s, -0.10 * s]
    arm = add_joint(f"Arm{side_name}", "Body", [5.2 * s, 0.1, -6.0], arm_rot)
    add_box(arm, [-1.1 if s < 0 else 0.0, -1.2, -5.5], [2.4, 2.4, 5.8], UV_CARAPACE, mat_carapace)

    fore_rot = [-0.10, -0.58 * s, 0.0]
    fore = add_joint(f"Forearm{side_name}", f"Arm{side_name}", [0.6 * s, 0.0, -5.3], fore_rot)
    add_box(fore, [-1.6, -1.5, -5.6], [3.2, 3.0, 5.6], UV_PINCER, mat_pincer)
    # Arcane glyph inlay on claw palm
    add_box(fore, [-0.5, -1.65, -4.2], [1.0, 0.4, 2.8], UV_GLOW, mat_glow)

    jaw_o_rot = [0.0, 0.20 * s, 0.0]
    jaw_o = add_joint(f"ClawOuter{side_name}", f"Forearm{side_name}", [0.8 * s, 0.0, -5.4], jaw_o_rot)
    add_box(jaw_o, [-0.7, -0.9, -4.4], [1.4, 1.8, 4.6], UV_PINCER, mat_pincer)

    jaw_i_rot = [0.0, -0.18 * s, 0.0]
    jaw_i = add_joint(f"ClawInner{side_name}", f"Forearm{side_name}", [-0.7 * s, 0.0, -5.4], jaw_i_rot)
    add_box(jaw_i, [-0.55, -0.75, -4.0], [1.1, 1.5, 4.2], UV_PINCER, mat_pincer)
    ARM_SPECS.append((side_name, s, arm_rot, fore_rot, jaw_o_rot, jaw_i_rot))

# --- 5-segment curving metasoma tail arching overhead + glowing venomous telson & stinger ---
TAIL_SPECS = [
    ("Tail1", "Body",  [0.0, -0.8, 6.2],  [0.42, 0.0, 0.0], 4.4, 3.8, UV_TAIL, mat_tail),
    ("Tail2", "Tail1", [0.0, 0.0, 3.6],   [0.52, 0.0, 0.0], 3.8, 3.6, UV_TAIL, mat_tail),
    ("Tail3", "Tail2", [0.0, 0.0, 3.4],   [0.56, 0.0, 0.0], 3.2, 3.6, UV_TAIL, mat_tail),
    ("Tail4", "Tail3", [0.0, 0.0, 3.4],   [0.54, 0.0, 0.0], 2.7, 3.6, UV_TAIL, mat_tail),
    ("Tail5", "Tail4", [0.0, 0.0, 3.4],   [0.48, 0.0, 0.0], 2.2, 3.4, UV_TAIL, mat_tail),
]
TAIL_REST = {}
for tname, tparent, tpiv, trot, tw, tlen, tuv, tmat in TAIL_SPECS:
    part = add_joint(tname, tparent, tpiv, trot)
    add_box(part, [-tw * 0.5, -tw * 0.42, 0.0], [tw, tw * 0.84, tlen], tuv, tmat)
    # Glyph spine seam on dorsal tail ridge
    add_box(part, [-0.35, -tw * 0.48, tlen * 0.25], [0.7, 0.35, tlen * 0.5], UV_GLOW, mat_glow)
    TAIL_REST[tname] = list(trot)

telson_rot = [0.55, 0.0, 0.0]
telson = add_joint("Telson", "Tail5", [0.0, 0.0, 3.2], telson_rot)
add_box(telson, [-1.5, -1.3, 0.0], [3.0, 2.6, 2.8], UV_GLOW, mat_glow)
TAIL_REST["Telson"] = list(telson_rot)

stinger_rot = [0.62, 0.0, 0.0]
stinger = add_joint("Stinger", "Telson", [0.0, -0.3, 2.6], stinger_rot)
add_box(stinger, [-0.45, -0.45, 0.0], [0.9, 0.9, 2.8], UV_PINCER, mat_pincer)
add_box(stinger, [-0.25, -0.25, 2.6], [0.5, 0.5, 1.4], UV_GLOW, mat_glow)
TAIL_REST["Stinger"] = list(stinger_rot)

# --- 4 pairs of armored walking legs reaching down to y_mc=24.0 ---
LEG_SPECS = [
    (1, -3.5,  0.48, 7.2, 8.2, 1.3),
    (2, -1.2,  0.14, 8.0, 8.6, 1.25),
    (3,  1.2, -0.18, 8.2, 8.8, 1.2),
    (4,  3.6, -0.52, 8.0, 8.6, 1.15),
]
LEG_JOINTS = []
for idx, pz, yaw_s, flen, tlen, thick in LEG_SPECS:
    for side_name, s in [("L", 1.0), ("R", -1.0)]:
        hip_n = f"Leg{idx}{side_name}_Hip"
        knee_n = f"Leg{idx}{side_name}_Knee"
        hip_rot = [0.0, yaw_s * s, -0.42 * s]
        hip = add_joint(hip_n, "Body", [5.0 * s, 0.8, pz], hip_rot)
        if s > 0:
            add_box(hip, [0.0, -thick * 0.5, -thick * 0.5], [flen, thick, thick], UV_LEG, mat_leg)
        else:
            add_box(hip, [-flen, -thick * 0.5, -thick * 0.5], [flen, thick, thick], UV_LEG, mat_leg)

        knee_rot = [0.0, 0.0, 1.56 * s]
        knee = add_joint(knee_n, hip_n, [flen * s, 0.0, 0.0], knee_rot)
        t_th = thick * 0.72
        if s > 0:
            add_box(knee, [0.0, -t_th * 0.5, -t_th * 0.5], [tlen, t_th, t_th], UV_LEG, mat_leg)
        else:
            add_box(knee, [-tlen, -t_th * 0.5, -t_th * 0.5], [tlen, t_th, t_th], UV_LEG, mat_leg)
        LEG_JOINTS.append((idx, side_name, s, hip_n, knee_n, hip_rot, knee_rot))


def base_pose():
    out = {name: {"rot_rad_mc": list(rot)} for name, rot in rest_poses.items()}
    out["Body"]["pos_mc"] = [0.0, 17.5, -1.0]
    return out


def make_pose(p, clip_name):
    a = p * TAU
    j = base_pose()
    if clip_name == "idle":
        j["Body"]["pos_mc"] = [0.0, round(17.5 + 0.3 * math.sin(a), 4), -1.0]
        j["Body"]["rot_rad_mc"] = [round(0.03 * math.sin(a), 4), 0.0, 0.0]
        j["Tail2"]["rot_rad_mc"] = [round(TAIL_REST["Tail2"][0] + 0.08 * math.sin(a), 4), 0.0, 0.0]
        j["Tail4"]["rot_rad_mc"] = [round(TAIL_REST["Tail4"][0] + 0.10 * math.sin(a - 0.6), 4), 0.0, 0.0]
        for side_name, s, arot, frot, jor, jir in ARM_SPECS:
            j[f"Arm{side_name}"]["rot_rad_mc"] = [round(0.05 + 0.06 * math.sin(a), 4), arot[1], arot[2]]
            j[f"ClawOuter{side_name}"]["rot_rad_mc"] = [0.0, round((0.22 + 0.10 * math.sin(a * 2.0)) * s, 4), 0.0]
    elif clip_name == "walk":
        j["Body"]["pos_mc"] = [0.0, round(17.2 + 0.4 * abs(math.sin(a * 2.0)), 4), -1.0]
        j["Body"]["rot_rad_mc"] = [0.04, round(0.06 * math.sin(a), 4), round(0.05 * math.cos(a), 4)]
        j["Tail1"]["rot_rad_mc"] = [round(TAIL_REST["Tail1"][0] + 0.08 * math.sin(a * 2.0), 4), round(0.08 * math.sin(a), 4), 0.0]
        for side_name, s, arot, frot, jor, jir in ARM_SPECS:
            ph = a if side_name == "L" else a + math.pi
            j[f"Arm{side_name}"]["rot_rad_mc"] = [0.04, round((0.35 + 0.14 * math.sin(ph)) * s, 4), arot[2]]
        for idx, side_name, s, hip_n, knee_n, hrot, krot in LEG_JOINTS:
            ph = a + ((idx + (0 if side_name == "L" else 1)) % 2) * math.pi
            j[hip_n]["rot_rad_mc"] = [0.0, round(hrot[1] + 0.24 * math.sin(ph), 4), round(hrot[2] - max(0.0, math.cos(ph)) * 0.25 * s, 4)]
            j[knee_n]["rot_rad_mc"] = [0.0, 0.0, round(krot[2] + max(0.0, math.cos(ph)) * 0.12 * s, 4)]
    elif clip_name == "pincer_crush":
        lunge = math.sin(p * math.pi)
        snap = max(0.0, math.sin((p - 0.3) * 1.45 * math.pi))
        j["Body"]["pos_mc"] = [0.0, round(17.5 - 1.0 * lunge, 4), round(-1.0 - 2.2 * lunge, 4)]
        for side_name, s, arot, frot, jor, jir in ARM_SPECS:
            j[f"Arm{side_name}"]["rot_rad_mc"] = [round(-0.15 * lunge, 4), round((0.35 - 0.30 * snap) * s, 4), arot[2]]
            j[f"Forearm{side_name}"]["rot_rad_mc"] = [0.0, round((-0.58 + 0.25 * snap) * s, 4), 0.0]
            j[f"ClawOuter{side_name}"]["rot_rad_mc"] = [0.0, round((0.45 - 0.55 * snap) * s, 4), 0.0]
            j[f"ClawInner{side_name}"]["rot_rad_mc"] = [0.0, round((-0.35 + 0.45 * snap) * s, 4), 0.0]
    elif clip_name == "tail_sting":
        arch = math.sin(p * math.pi)
        j["Body"]["pos_mc"] = [0.0, round(17.5 + 0.8 * arch, 4), round(-1.0 - 1.8 * arch, 4)]
        j["Body"]["rot_rad_mc"] = [round(0.16 * arch, 4), 0.0, 0.0]
        # Whip all 5 tail segments sharply forward over the carapace!
        for k, delta in [("Tail1", 0.28), ("Tail2", 0.34), ("Tail3", 0.32), ("Tail4", 0.28), ("Tail5", 0.22)]:
            j[k]["rot_rad_mc"] = [round(TAIL_REST[k][0] + delta * arch, 4), 0.0, 0.0]
        j["Telson"]["rot_rad_mc"] = [round(TAIL_REST["Telson"][0] + 0.26 * arch, 4), 0.0, 0.0]
    elif clip_name == "water_recoil":
        rec = math.sin(p * math.pi)
        shk = math.sin(p * TAU * 3.0) * rec
        j["Body"]["pos_mc"] = [round(0.5 * shk, 4), round(17.5 - 1.1 * rec, 4), round(-1.0 + 2.6 * rec, 4)]
        j["Body"]["rot_rad_mc"] = [round(-0.28 * rec, 4), round(0.16 * shk, 4), 0.0]
        for side_name, s, arot, frot, jor, jir in ARM_SPECS:
            j[f"Arm{side_name}"]["rot_rad_mc"] = [round(-0.45 * rec, 4), round((0.55 + 0.2 * shk) * s, 4), arot[2]]
    return j


CLIPS = [
    ("idle", True, 2.2, 9, 1),
    ("walk", True, 0.9, 9, 60),
    ("pincer_crush", False, 0.65, 9, 95),
    ("tail_sting", False, 0.75, 9, 130),
    ("water_recoil", False, 0.75, 9, 165),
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

scene.frame_set(5)

spec_doc = {
    "entity_id": "noclip_backrooms:glyph_scorpion",
    "display_name_zh_tw": "象形洞穴蠍",
    "display_name_en_us": "Glyph Cave Scorpion",
    "texture_atlas": {
        "file": "glyph_scorpion.png",
        "width": 256,
        "height": 256,
        "regions": {
            "obsidian_carapace": {"u": 0, "v": 0, "w": 64, "h": 64},
            "plated_tail": {"u": 64, "v": 0, "w": 64, "h": 64},
            "leg_chitin": {"u": 128, "v": 0, "w": 64, "h": 64},
            "pincer_blade": {"u": 192, "v": 0, "w": 64, "h": 64},
            "arcane_glyph_glow": {"u": 0, "v": 64, "w": 64, "h": 64},
            "underside": {"u": 64, "v": 64, "w": 64, "h": 64},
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
cam.location = (2.25, -2.55, 1.55)
direction = (root.location + bpy.data.objects["Body"].location) - cam.location
cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

key = bpy.data.lights.new("CaveKey", type="POINT")
key.energy = 95.0
key_obj = bpy.data.objects.new("CaveKey", key)
scene.collection.objects.link(key_obj)
key_obj.location = (1.9, -2.1, 2.7)

bpy.ops.mesh.primitive_plane_add(size=4.5, location=(0, 0, 0))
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
