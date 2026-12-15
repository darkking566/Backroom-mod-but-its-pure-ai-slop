"""Build Entity 35 (Light Guide / 微光嚮導) in Blender 5.3 and export BoxRig JSON + preview.

Run in background Blender (does not touch any open user Blender instance):
    "C:/Program Files (x86)/Steam/steamapps/common/Blender/blender.exe" --background --python tools/make_light_guide_blender.py
"""
import json
import math
from pathlib import Path

import bpy

ROOT = Path(__file__).resolve().parent.parent
ART_DIR = ROOT / "art" / "monsters" / "light_guide"
ART_DIR.mkdir(parents=True, exist_ok=True)
SPEC_OUT = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "monsters" / "light_guide.json"
BLEND_OUT = ART_DIR / "light_guide.blend"
PREVIEW_OUT = ART_DIR / "light_guide_preview.png"

PX = 1.0 / 16.0  # 16 Minecraft pixels = 1 Blender metre
TAU = math.tau

# Clear default scene cleanly
bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = 24
scene.frame_start = 1
scene.frame_end = 164

# World: dark cave backdrop so emissive cyan light orb stands out cleanly
world = bpy.data.worlds.new("CaveDark")
scene.world = world
world.use_nodes = True
bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
bg.inputs[0].default_value = (0.012, 0.018, 0.022, 1.0)
bg.inputs[1].default_value = 1.0


def make_emissive_mat(name, rgba, strength):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    nt = mat.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    emit = nt.nodes.new("ShaderNodeEmission")
    emit.inputs[0].default_value = rgba
    emit.inputs[1].default_value = strength
    nt.links.new(emit.outputs[0], out.inputs[0])
    return mat


mat_core = make_emissive_mat("LG_Core", (0.88, 1.0, 0.99, 1.0), 7.5)
mat_inner = make_emissive_mat("LG_Inner", (0.25, 0.92, 0.82, 1.0), 4.8)
mat_ring = make_emissive_mat("LG_Ring", (0.18, 0.76, 0.88, 1.0), 3.2)
mat_mote = make_emissive_mat("LG_Mote", (0.48, 0.98, 0.90, 1.0), 4.2)

root = bpy.data.objects.new("LightGuide_Root", None)
scene.collection.objects.link(root)

# 128x128 texture atlas quadrants
UV_CORE = [8, 8]
UV_INNER = [72, 8]
UV_RING = [8, 72]
UV_MOTE = [72, 72]

parts_spec = []
joints_bl = {}
joint_pivots = {}


def add_joint(name, parent_name, pivot_mc, rest_rot_mc=(0.0, 0.0, 0.0)):
    empty = bpy.data.objects.new(name, None)
    empty.empty_display_type = "PLAIN_AXES"
    empty.empty_display_size = 0.04
    scene.collection.objects.link(empty)
    if parent_name == "root":
        empty.parent = root
        empty.location = (-pivot_mc[0] * PX, pivot_mc[2] * PX, (24.0 - pivot_mc[1]) * PX)
    else:
        empty.parent = joints_bl[parent_name]
        empty.location = (-pivot_mc[0] * PX, pivot_mc[2] * PX, -pivot_mc[1] * PX)
    empty.rotation_mode = "XYZ"
    empty.rotation_euler = (-rest_rot_mc[0], rest_rot_mc[2], -rest_rot_mc[1])
    joints_bl[name] = empty
    joint_pivots[name] = list(pivot_mc)
    spec = {
        "name": name,
        "parent": parent_name,
        "pivot_mc": [round(v, 4) for v in pivot_mc],
        "rest_rot_rad_mc": [round(v, 4) for v in rest_rot_mc],
        "cubes": [],
    }
    parts_spec.append(spec)
    return spec


def add_box(part_spec, origin_mc, size_mc, uv_region, mat_bl, subpart_rot_mc=None, subpart_offset_mc=(0.0, 0.0, 0.0)):
    cube_spec = {
        "origin_mc": [round(v, 4) for v in origin_mc],
        "size_mc": [round(v, 4) for v in size_mc],
        "uv_region": list(uv_region),
    }
    if subpart_rot_mc is not None:
        cube_spec["needs_subpart"] = True
        cube_spec["subpart_offset_mc"] = [round(v, 4) for v in subpart_offset_mc]
        cube_spec["subpart_rot_rad_mc"] = [round(v, 4) for v in subpart_rot_mc]
    part_spec["cubes"].append(cube_spec)

    cx_mc = origin_mc[0] + size_mc[0] * 0.5
    cy_mc = origin_mc[1] + size_mc[1] * 0.5
    cz_mc = origin_mc[2] + size_mc[2] * 0.5
    bpy.ops.mesh.primitive_cube_add(size=1.0)
    obj = bpy.context.active_object
    obj.name = f"{part_spec['name']}_box_{len(part_spec['cubes'])}"
    obj.scale = (size_mc[0] * PX, size_mc[2] * PX, size_mc[1] * PX)
    bpy.ops.object.transform_apply(scale=True)
    obj.parent = joints_bl[part_spec["name"]]
    if subpart_rot_mc is not None:
        obj.location = (
            -(subpart_offset_mc[0] + cx_mc) * PX,
            (subpart_offset_mc[2] + cz_mc) * PX,
            -(subpart_offset_mc[1] + cy_mc) * PX,
        )
        obj.rotation_mode = "XYZ"
        obj.rotation_euler = (-subpart_rot_mc[0], subpart_rot_mc[2], -subpart_rot_mc[1])
    else:
        obj.location = (-cx_mc * PX, cz_mc * PX, -cy_mc * PX)
    obj.data.materials.append(mat_bl)


# --- Build the 3D Light Guide hierarchy ---
# Core sits at y_mc = 20.5 (roughly center of 0.38-block-tall orb)
core = add_joint("Core", "root", [0.0, 20.5, 0.0])
add_box(core, [-0.95, -0.95, -0.95], [1.9, 1.9, 1.9], UV_CORE, mat_core)
add_box(core, [-1.25, -0.65, -0.65], [2.5, 1.3, 1.3], UV_INNER, mat_inner)
add_box(core, [-0.65, -1.25, -0.65], [1.3, 2.5, 1.3], UV_INNER, mat_inner)
add_box(core, [-0.65, -0.65, -1.25], [1.3, 1.3, 2.5], UV_INNER, mat_inner)
# Rotated inner octahedron-like crystal facet
add_box(core, [-0.85, -0.85, -0.85], [1.7, 1.7, 1.7], UV_CORE, mat_core, subpart_rot_mc=[0.7854, 0.0, 0.7854])

# Inner Ring A (4 thin glowing crystal bars forming a floating halo)
ring_a = add_joint("InnerRingA", "Core", [0.0, 0.0, 0.0], [0.42, 0.0, 0.24])
add_box(ring_a, [-1.8, -0.2, -2.15], [3.6, 0.4, 0.4], UV_RING, mat_ring)
add_box(ring_a, [-1.8, -0.2, 1.75], [3.6, 0.4, 0.4], UV_RING, mat_ring)
add_box(ring_a, [-2.15, -0.2, -1.75], [0.4, 0.4, 3.5], UV_RING, mat_ring)
add_box(ring_a, [1.75, -0.2, -1.75], [0.4, 0.4, 3.5], UV_RING, mat_ring)

# Inner Ring B (counter-tilted orthogonal halo)
ring_b = add_joint("InnerRingB", "Core", [0.0, 0.0, 0.0], [-0.52, 0.35, -0.32])
add_box(ring_b, [-2.15, -0.18, -2.5], [4.3, 0.36, 0.36], UV_RING, mat_ring)
add_box(ring_b, [-2.15, -0.18, 2.14], [4.3, 0.36, 0.36], UV_RING, mat_ring)
add_box(ring_b, [-2.5, -0.18, -2.14], [0.36, 0.36, 4.28], UV_RING, mat_ring)
add_box(ring_b, [2.14, -0.18, -2.14], [0.36, 0.36, 4.28], UV_RING, mat_ring)

# Orbit hub + 4 delicate floating satellite motes
orbit = add_joint("OrbitHub", "Core", [0.0, 0.0, 0.0])
MOTE_BASE = [
    ("Mote1", [3.1, -0.5, 0.0]),
    ("Mote2", [-3.1, 0.5, 0.0]),
    ("Mote3", [0.0, -0.4, -3.1]),
    ("Mote4", [0.0, 0.4, 3.1]),
]
for m_name, pos in MOTE_BASE:
    mote = add_joint(m_name, "OrbitHub", pos)
    add_box(mote, [-0.42, -0.42, -0.42], [0.84, 0.84, 0.84], UV_MOTE, mat_mote)
    add_box(mote, [-0.26, -0.75, -0.26], [0.52, 1.5, 0.52], UV_CORE, mat_core)


def make_pose(p, clip_name):
    """Return dict of joint -> {'rot_rad_mc': [...], 'pos_mc': [...] (for Core & Motes)} for progress p in [0, 1]."""
    a = p * TAU
    joints = {}
    if clip_name == "hover":
        joints["Core"] = {
            "pos_mc": [0.0, round(20.5 + 0.85 * math.sin(a), 4), 0.0],
            "rot_rad_mc": [round(0.08 * math.sin(a), 4), round(a, 4), round(0.06 * math.cos(a), 4)],
        }
        joints["InnerRingA"] = {"rot_rad_mc": [round(0.42 + 0.14 * math.sin(a), 4), round(a, 4), round(0.24 + 0.12 * math.cos(a), 4)]}
        joints["InnerRingB"] = {"rot_rad_mc": [round(-0.52 + 0.14 * math.cos(a), 4), round(-a, 4), round(-0.32 - 0.12 * math.sin(a), 4)]}
        joints["OrbitHub"] = {"rot_rad_mc": [round(0.12 * math.sin(a), 4), round(a, 4), round(0.10 * math.cos(a), 4)]}
        for idx, (m_name, base) in enumerate(MOTE_BASE):
            ph = a + idx * (TAU * 0.25)
            joints[m_name] = {
                "pos_mc": [round(base[0], 4), round(base[1] + 0.45 * math.sin(ph), 4), round(base[2], 4)],
                "rot_rad_mc": [round(0.3 * math.sin(ph), 4), round(ph, 4), round(0.2 * math.cos(ph), 4)],
            }
    elif clip_name == "dance":
        # Rhythmic figure-8 beckoning display + satellites blooming outward
        bloom = 1.25 + 0.25 * math.sin(a * 2.0)
        joints["Core"] = {
            "pos_mc": [round(1.4 * math.sin(a), 4), round(20.1 + 1.1 * math.sin(a * 2.0), 4), round(0.8 * math.cos(a), 4)],
            "rot_rad_mc": [round(0.22 * math.sin(a * 2.0), 4), round(a * 2.0, 4), round(0.25 * math.cos(a), 4)],
        }
        joints["InnerRingA"] = {"rot_rad_mc": [round(0.55 + 0.3 * math.sin(a * 2.0), 4), round(a * 2.0, 4), round(0.35 * math.cos(a), 4)]}
        joints["InnerRingB"] = {"rot_rad_mc": [round(-0.6 + 0.3 * math.cos(a * 2.0), 4), round(-a * 2.0, 4), round(-0.4 * math.sin(a), 4)]}
        joints["OrbitHub"] = {"rot_rad_mc": [round(0.28 * math.sin(a), 4), round(a * 2.0, 4), round(0.24 * math.cos(a), 4)]}
        for idx, (m_name, base) in enumerate(MOTE_BASE):
            ph = a * 2.0 + idx * (TAU * 0.25)
            joints[m_name] = {
                "pos_mc": [round(base[0] * bloom, 4), round(base[1] + 0.7 * math.sin(ph), 4), round(base[2] * bloom, 4)],
                "rot_rad_mc": [round(0.6 * math.sin(ph), 4), round(ph, 4), round(0.5 * math.cos(ph), 4)],
            }
    elif clip_name == "warn":
        # Urgent tight pulse & rapid tilted spin
        pulse = 0.78 + 0.14 * math.sin(a * 2.0)
        joints["Core"] = {
            "pos_mc": [round(0.45 * math.sin(a * 3.0), 4), round(20.3 + 0.45 * math.cos(a * 2.0), 4), 0.0],
            "rot_rad_mc": [round(0.35 * math.sin(a * 2.0), 4), round(a * 3.0, 4), round(0.35 * math.cos(a * 2.0), 4)],
        }
        joints["InnerRingA"] = {"rot_rad_mc": [round(0.85 * math.sin(a), 4), round(a * 3.0, 4), round(0.55, 4)]}
        joints["InnerRingB"] = {"rot_rad_mc": [round(-0.85 * math.cos(a), 4), round(-a * 3.0, 4), round(-0.55, 4)]}
        joints["OrbitHub"] = {"rot_rad_mc": [round(0.42 * math.cos(a), 4), round(-a * 2.0, 4), round(0.42 * math.sin(a), 4)]}
        for idx, (m_name, base) in enumerate(MOTE_BASE):
            ph = a * 3.0 + idx * (TAU * 0.25)
            joints[m_name] = {
                "pos_mc": [round(base[0] * pulse, 4), round(base[1] * pulse, 4), round(base[2] * pulse, 4)],
                "rot_rad_mc": [round(0.9 * math.sin(ph), 4), round(ph, 4), round(0.9 * math.cos(ph), 4)],
            }
    elif clip_name == "disturbed":
        # Non-looping startled recoil + trembling scatter -> settle
        recoil = math.sin(p * math.pi)
        jitter = math.sin(p * TAU * 4.0) * (1.0 - p * 0.7)
        spread = 1.0 + 0.75 * recoil
        joints["Core"] = {
            "pos_mc": [round(0.7 * jitter, 4), round(20.5 - 1.3 * recoil, 4), round(2.6 * recoil, 4)],
            "rot_rad_mc": [round(0.45 * recoil + 0.2 * jitter, 4), round(0.8 * jitter, 4), round(0.35 * jitter, 4)],
        }
        joints["InnerRingA"] = {"rot_rad_mc": [round(0.42 + 1.1 * recoil, 4), round(2.2 * p, 4), round(0.24 + 0.7 * jitter, 4)]}
        joints["InnerRingB"] = {"rot_rad_mc": [round(-0.52 - 1.1 * recoil, 4), round(-2.2 * p, 4), round(-0.32 - 0.7 * jitter, 4)]}
        joints["OrbitHub"] = {"rot_rad_mc": [round(0.6 * recoil, 4), round(1.8 * p, 4), round(0.4 * jitter, 4)]}
        for idx, (m_name, base) in enumerate(MOTE_BASE):
            joints[m_name] = {
                "pos_mc": [round(base[0] * spread, 4), round(base[1] - 0.6 * recoil + 0.3 * jitter, 4), round(base[2] * spread, 4)],
                "rot_rad_mc": [round(1.2 * jitter, 4), round(3.0 * p, 4), round(1.2 * recoil, 4)],
            }
    return joints


CLIPS = [
    ("hover", True, 2.0, 9, 1),
    ("dance", True, 1.6, 9, 60),
    ("warn", True, 0.8, 9, 110),
    ("disturbed", False, 1.0, 9, 140),
]

animations_spec = {}
for clip_name, loop, dur, n_keys, start_frame in CLIPS:
    keyframes = []
    for k in range(n_keys):
        p = k / (n_keys - 1)
        t_sec = round(p * dur, 4)
        pose = make_pose(p, clip_name)
        keyframes.append({"time_sec": t_sec, "joints": pose})

        # Also keyframe into the Blender timeline so the .blend file carries real animation tracks
        frame = start_frame + round(p * dur * 24)
        for j_name, j_val in pose.items():
            obj = joints_bl[j_name]
            rot = j_val["rot_rad_mc"]
            obj.rotation_euler = (-rot[0], rot[2], -rot[1])
            obj.keyframe_insert(data_path="rotation_euler", frame=frame)
            if "pos_mc" in j_val:
                pmc = j_val["pos_mc"]
                if j_name == "Core":
                    obj.location = (-pmc[0] * PX, pmc[2] * PX, (24.0 - pmc[1]) * PX)
                else:
                    obj.location = (-pmc[0] * PX, pmc[2] * PX, -pmc[1] * PX)
                obj.keyframe_insert(data_path="location", frame=frame)
    animations_spec[clip_name] = {"loop": loop, "keyframes": keyframes}

# Reset viewport to frame 6 (hover pose) for preview render
scene.frame_set(6)

# Export BoxRig JSON
spec_doc = {
    "entity_id": "noclip_backrooms:light_guide",
    "display_name_zh_tw": "微光嚮導",
    "display_name_en_us": "Light Guide",
    "texture_atlas": {
        "file": "light_guide.png",
        "width": 128,
        "height": 128,
        "regions": {
            "core": {"u": 0, "v": 0, "w": 64, "h": 64},
            "inner": {"u": 64, "v": 0, "w": 64, "h": 64},
            "ring": {"u": 0, "v": 64, "w": 64, "h": 64},
            "mote": {"u": 64, "v": 64, "w": 64, "h": 64},
        },
    },
    "parts": parts_spec,
    "animations": animations_spec,
}
SPEC_OUT.parent.mkdir(parents=True, exist_ok=True)
SPEC_OUT.write_text(json.dumps(spec_doc, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

# Set up camera & soft point light for preview
cam_data = bpy.data.cameras.new("PreviewCam")
cam = bpy.data.objects.new("PreviewCam", cam_data)
scene.collection.objects.link(cam)
cam.location = (0.78, -0.95, 0.56)
direction = (root.location + bpy.data.objects["Core"].location) - cam.location
cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
scene.camera = cam

light_data = bpy.data.lights.new("OrbGlow", type="POINT")
light_data.energy = 12.0
light_data.color = (0.25, 0.90, 0.85)
light = bpy.data.objects.new("OrbGlow", light_data)
scene.collection.objects.link(light)
light.location = (0.0, 0.0, 0.25)

# Dark limestone floor plane for scale context in preview
bpy.ops.mesh.primitive_plane_add(size=1.2, location=(0, 0, 0))
floor = bpy.context.active_object
floor.name = "Preview_CaveFloor"
floor_mat = bpy.data.materials.new("CaveFloor")
floor_mat.use_nodes = True
bsdf = next(n for n in floor_mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
bsdf.inputs["Base Color"].default_value = (0.08, 0.09, 0.10, 1.0)
bsdf.inputs["Roughness"].default_value = 0.82
floor.data.materials.append(floor_mat)

bpy.ops.wm.save_as_mainfile(filepath=str(BLEND_OUT))

# Render preview safely regardless of Blender 5.3 engine identifier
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
print("Saved blend:", BLEND_OUT)
print("Rendered preview:", PREVIEW_OUT, "using", scene.render.engine)
