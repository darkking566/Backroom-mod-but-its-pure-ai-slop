"""Blender 5.3, background: blender -b -P tools/blender_moth_brood.py

For each of the three moths, builds the jointed model from art/monsters/moth_brood/NAME_minecraft_spec.json
(written by make_moth_brood.py), bakes every clip into its own NLA track, saves NAME.blend and NAME.glb and
renders a preview of each clip's most telling frame into art/monsters/moth_brood/previews/.
"""
import json
import math
import sys
from pathlib import Path

import bpy
from mathutils import Euler, Vector

# After "--": another art folder and model names, for other BoxRig creatures (tools/make_ant_colony.py).
ARGS = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else ["moth_brood", "moth_larva", "praetor_moth", "moth_queen"]
ART = Path(__file__).resolve().parent.parent / "art/monsters" / ARGS[0]
FPS = 24


def pos(x, y, z, ground=False):
    return Vector((x / 16, z / 16, ((24 - y) if ground else -y) / 16))


def rot(rx, ry, rz):
    # Minecraft turns X, then Y, then Z; with Y(down) -> -Z and Z -> Y that is Blender order XZY.
    return Euler((rx, rz, -ry), "XZY")


def box(name, c, atlas, mat):
    (ox, oy, oz), (w, h, d) = c["origin_mc"], c["size_mc"]
    u, v = c["uv_region"]
    iw, ih, idp = int(w), int(h), int(d)
    corner = lambda i, j, k: tuple(pos(ox + i * w, oy + j * h, oz + k * d))
    # (corners, uv rect) with the texture's top-left first, as Minecraft lays a box out.
    faces = [
        ([(0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0)], (idp, 0, iw, idp)),
        ([(0, 1, 1), (1, 1, 1), (1, 1, 0), (0, 1, 0)], (idp + iw, 0, iw, idp)),
    ]
    if h > 0:
        faces += [
            ([(0, 0, 0), (1, 0, 0), (1, 1, 0), (0, 1, 0)], (idp, idp, iw, ih)),
            ([(1, 0, 1), (0, 0, 1), (0, 1, 1), (1, 1, 1)], (2 * idp + iw, idp, iw, ih)),
            ([(0, 0, 1), (0, 0, 0), (0, 1, 0), (0, 1, 1)], (0, idp, idp, ih)),
            ([(1, 0, 0), (1, 0, 1), (1, 1, 1), (1, 1, 0)], (idp + iw, idp, idp, ih)),
        ]
    else:
        faces = faces[:1]  # a flat membrane: one two-sided quad, or the two faces would z-fight
    verts, polys, uvs = [], [], []
    for ring, (a, b, fw, fh) in faces:
        base = len(verts)
        verts += [corner(*k) for k in ring]
        polys.append((base, base + 1, base + 2, base + 3))
        fw, fh = max(fw, 1), max(fh, 1)
        for px, py in ((a, b), (a + fw, b), (a + fw, b + fh), (a, b + fh)):
            uvs.append(((u + px) / atlas, 1 - (v + py) / atlas))
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(verts, [], polys)
    layer = mesh.uv_layers.new(name="UV")
    for i, xy in enumerate(uvs):
        layer.data[i].uv = xy
    mesh.materials.append(mat)
    return bpy.data.objects.new(name, mesh)


def material(name):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    nodes, links = mat.node_tree.nodes, mat.node_tree.links
    bsdf = next(n for n in nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Roughness"].default_value = 0.7
    for suffix, inputs in (("", ("Base Color", "Alpha")), ("_eyes", ("Emission Color",))):
        tex = nodes.new("ShaderNodeTexImage")
        path = ART / f"{name}.png" if not suffix else ART.parents[2] / f"src/main/resources/assets/noclip_backrooms/textures/entity/{name}_eyes.png"
        if not path.is_file():
            continue  # nothing glows
        tex.image = bpy.data.images.load(str(path))
        tex.interpolation = "Closest"
        links.new(tex.outputs["Color"], bsdf.inputs[inputs[0]])
        if len(inputs) > 1:
            links.new(tex.outputs["Alpha"], bsdf.inputs[inputs[1]])
    bsdf.inputs["Emission Strength"].default_value = 2.0 if bsdf.inputs["Emission Color"].is_linked else 0.0
    return mat


def build(name):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    spec = json.loads((ART / f"{name}_minecraft_spec.json").read_text(encoding="utf8"))
    scene = bpy.context.scene
    scene.render.fps = FPS
    mat = material(name)
    atlas = spec["texture_atlas"]["width"]

    def empty(label, parent, location, turn):
        obj = bpy.data.objects.new(label, None)
        obj.empty_display_size = 0.05
        obj.rotation_mode = "XZY"
        obj.location, obj.rotation_euler = location, turn
        scene.collection.objects.link(obj)
        obj.parent = parent
        return obj

    root = empty(f"{name}_root", None, Vector(), Euler((0, 0, 0), "XZY"))
    joints = {"root": root}
    for p in spec["parts"]:  # the generator lists parents first
        joint = empty(p["name"], joints[p["parent"]], pos(*p["pivot_mc"], ground=p["parent"] == "root"),
                      rot(*p["rest_rot_rad_mc"]))
        joints[p["name"]] = joint
        for i, c in enumerate(p["cubes"]):
            obj = box(f"{p['name']}_box_{i}", c, atlas, mat)
            scene.collection.objects.link(obj)
            obj.parent = joint
            if c.get("needs_subpart"):
                obj.parent = empty(f"{p['name']}_sub_{i}", joint, pos(*c["subpart_offset_mc"]), rot(*c["subpart_rot_rad_mc"]))

    ranges, cursor = {}, 1
    moving = [(n, o) for n, o in joints.items() if n != "root"]
    for clip_name, clip in spec["animations"].items():
        for jname, obj in moving:
            obj.animation_data_create().use_nla = False
            obj.animation_data.action = bpy.data.actions.new(f"{clip_name}_{jname}")
        for key in clip["keyframes"]:
            frame = cursor + round(key["time_sec"] * FPS)
            for jname, data in key["joints"].items():
                obj = joints[jname]
                obj.rotation_euler = rot(*data["rot_rad_mc"])
                obj.keyframe_insert("rotation_euler", frame=frame)
                if "pos_mc" in data:
                    obj.location = pos(*data["pos_mc"], ground=True)
                    obj.keyframe_insert("location", frame=frame)
        end = cursor + round(clip["keyframes"][-1]["time_sec"] * FPS)
        for _, obj in moving:
            action = obj.animation_data.action
            action.use_fake_user = True
            track = obj.animation_data.nla_tracks.new()
            track.name = clip_name
            strip = track.strips.new(clip_name, cursor, action)
            strip.extrapolation = "NOTHING"
            obj.animation_data.action = None
        ranges[clip_name] = (cursor, end)
        cursor = end + 12
    for _, obj in moving:
        obj.animation_data.use_nla = True
    scene.frame_start, scene.frame_end = 1, cursor - 12
    for clip_name, (start, _) in ranges.items():
        scene.timeline_markers.new(clip_name, frame=start)

    scene.frame_set(1)
    bpy.ops.wm.save_as_mainfile(filepath=str(ART / f"{name}.blend"))
    bpy.ops.export_scene.gltf(filepath=str(ART / f"{name}.glb"), export_format="GLB", export_animations=True)
    render(name, scene, ranges)


def shot(clip_name, start, end):
    return start + (end - start) * (1 if clip_name == "curl" else 2) // 4


def render(name, scene, ranges):
    points = []  # every previewed frame, so a pose that climbs out of the rest shape stays in view
    for clip_name, (start, end) in ranges.items():
        scene.frame_set(shot(clip_name, start, end))
        bpy.context.view_layer.update()
        points += [o.matrix_world @ Vector(c) for o in scene.objects if o.type == "MESH" for c in o.bound_box]
    low = Vector(min(p[i] for p in points) for i in range(3))
    high = Vector(max(p[i] for p in points) for i in range(3))
    middle, size = (low + high) / 2, max(high - low)

    scene.render.engine = "BLENDER_EEVEE"
    scene.render.resolution_x = scene.render.resolution_y = 640
    world = bpy.data.worlds.new("studio")
    scene.world = world
    world.use_nodes = True
    world.node_tree.nodes["Background"].inputs[0].default_value = (0.32, 0.31, 0.29, 1)
    for label, where, energy in (("key", (-1, -1.2, 1.4), 45), ("fill", (1.3, -0.8, 0.5), 20), ("rim", (0.6, 1.4, 1.0), 40)):
        light = bpy.data.objects.new(label, bpy.data.lights.new(label, "AREA"))
        light.data.energy = energy * size * size
        light.data.size = size
        light.location = middle + Vector(where) * size
        light.rotation_euler = (middle - light.location).to_track_quat("-Z", "Y").to_euler()
        scene.collection.objects.link(light)
    camera = bpy.data.objects.new("camera", bpy.data.cameras.new("camera"))
    camera.data.lens = 55
    # The model faces +Y in Blender's frame here (Minecraft's -Z is its front), so look from the -Y side mirrored.
    camera.location = middle + Vector((0.85, -1.5, 0.75)).normalized() * size * 2.1
    camera.rotation_euler = (middle - camera.location).to_track_quat("-Z", "Y").to_euler()
    scene.collection.objects.link(camera)
    scene.camera = camera
    (ART / "previews").mkdir(exist_ok=True)
    for clip_name, (start, end) in ranges.items():
        scene.frame_set(shot(clip_name, start, end))
        scene.render.filepath = str(ART / "previews" / f"{name}_{clip_name}.png")
        bpy.ops.render.render(write_still=True)


for model in ARGS[1:]:
    build(model)
print(ARGS[0], "done ->", ART)
