"""Run inside Blender 5.3 (blender -b -P tools/blender_death_rat.py):
Builds the complete articulated Death Rat ("Entity 24" / 屍鼠) rig from
art/monsters/death_rat/death_rat_minecraft_spec.json, attaches UV-mapped sculpted boxes
+ 512x512 fur/horn atlas + emissive red horn-tip glow layer, bakes all 6 animation clips
into Blender Actions/NLA, saves death_rat.blend, exports death_rat.glb, and renders
hero + screech + Level 2 hairless previews.
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Vector

ROOT = Path(__file__).resolve().parent.parent
ART = ROOT / "art/monsters/death_rat"
SPEC = ART / "death_rat_minecraft_spec.json"
TEX = ART / "death_rat.png"
TEX_HAIRLESS = ART / "death_rat_hairless.png"
TEX_GLOW = ART / "death_rat_glow.png"

spec = json.loads(SPEC.read_text(encoding="utf8"))
W = spec["texture_atlas"]["width"]
H = spec["texture_atlas"]["height"]


def mc_pos_to_blender(x, y, z, root_ground=False):
    if root_ground:
        return Vector((x / 16.0, z / 16.0, (24.0 - y) / 16.0))
    return Vector((x / 16.0, z / 16.0, -y / 16.0))


def mc_rot_to_blender(rx, ry, rz):
    return Euler((rx, rz, -ry), "XYZ")


def make_box(name, origin, size, uv):
    x, y, z = origin
    w, h, d = size
    c = lambda dx, dy, dz: mc_pos_to_blender(x + dx, y + dy, z + dz, False)
    corners = {(i, j, k): c(i * w, j * h, k * d) for i in (0, 1) for j in (0, 1) for k in (0, 1)}
    quads = {
        "front": ([(0, 1, 0), (1, 1, 0), (1, 0, 0), (0, 0, 0)], (d, d, w, h)),
        "back": ([(1, 1, 1), (0, 1, 1), (0, 0, 1), (1, 0, 1)], (d + w + d, d, w, h)),
        "left": ([(1, 1, 0), (1, 1, 1), (1, 0, 1), (1, 0, 0)], (0, d, d, h)),
        "right": ([(0, 1, 1), (0, 1, 0), (0, 0, 0), (0, 0, 1)], (d + w, d, d, h)),
        "top": ([(0, 0, 0), (1, 0, 0), (1, 0, 1), (0, 0, 1)], (d, 0, w, d)),
        "bottom": ([(0, 1, 1), (1, 1, 1), (1, 1, 0), (0, 1, 0)], (d + w, 0, w, d)),
    }
    verts, faces, uvs = [], [], []
    for _, (ring, (a, b, fw, fh)) in quads.items():
        base = len(verts)
        verts += [corners[k] for k in ring]
        faces.append((base, base + 1, base + 2, base + 3))
        u0, v0 = uv[0] + a, uv[1] + b
        u1, v1 = u0 + fw, v0 + fh
        rect = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
        uvs += [(px / W, 1.0 - py / H) for px, py in rect]
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata([tuple(v) for v in verts], [], faces)
    layer = mesh.uv_layers.new(name="UV")
    for i, uv_xy in enumerate(uvs):
        layer.data[i].uv = uv_xy
    return bpy.data.objects.new(name, mesh)


def clear_scene():
    for obj in list(bpy.data.objects):
        bpy.data.objects.remove(obj, do_unlink=True)
    for mesh in list(bpy.data.meshes):
        bpy.data.meshes.remove(mesh)
    for mat in list(bpy.data.materials):
        bpy.data.materials.remove(mat)
    for act in list(bpy.data.actions):
        bpy.data.actions.remove(act)


def build_rig():
    clear_scene()
    col = bpy.context.scene.collection

    image = bpy.data.images.load(str(TEX), check_existing=False)
    image.colorspace_settings.name = "sRGB"
    glow_img = bpy.data.images.load(str(TEX_GLOW), check_existing=False)
    glow_img.colorspace_settings.name = "sRGB"

    mat = bpy.data.materials.new("mat_death_rat")
    mat.use_nodes = True
    nodes = mat.node_tree.nodes
    links = mat.node_tree.links
    tex = nodes.new("ShaderNodeTexImage")
    tex.name = "BaseAtlas"
    tex.image = image
    tex.interpolation = "Closest"

    glow_tex = nodes.new("ShaderNodeTexImage")
    glow_tex.name = "GlowAtlas"
    glow_tex.image = glow_img
    glow_tex.interpolation = "Closest"

    bsdf = next((n for n in nodes if n.type == "BSDF_PRINCIPLED"), None) or nodes.new("ShaderNodeBsdfPrincipled")
    out = next((n for n in nodes if n.type == "OUTPUT_MATERIAL"), None) or nodes.new("ShaderNodeOutputMaterial")
    links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
    bsdf.inputs["Roughness"].default_value = 0.78
    if "Emission Color" in bsdf.inputs:
        links.new(glow_tex.outputs["Color"], bsdf.inputs["Emission Color"])
        links.new(glow_tex.outputs["Alpha"], bsdf.inputs["Emission Strength"])
        # Amplify glow strength with Math Multiply node
        mul = nodes.new("ShaderNodeMath")
        mul.operation = "MULTIPLY"
        mul.inputs[1].default_value = 2.6
        links.new(glow_tex.outputs["Alpha"], mul.inputs[0])
        links.new(mul.outputs["Value"], bsdf.inputs["Emission Strength"])
    links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])

    root_empty = bpy.data.objects.new("DeathRat_Root", None)
    root_empty.empty_display_size = 0.15
    col.objects.link(root_empty)

    joints = {"root": root_empty}
    pending = list(spec["parts"])
    while pending:
        for p in list(pending):
            if p["parent"] not in joints:
                continue
            parent_obj = joints[p["parent"]]
            j_obj = bpy.data.objects.new(p["name"], None)
            j_obj.empty_display_size = 0.05
            j_obj.rotation_mode = "XYZ"
            px, py, pz = p["pivot_mc"]
            j_obj.location = mc_pos_to_blender(px, py, pz, root_ground=(p["parent"] == "root"))
            rx, ry, rz = p["rest_rot_rad_mc"]
            j_obj.rotation_euler = mc_rot_to_blender(rx, ry, rz)
            col.objects.link(j_obj)
            j_obj.parent = parent_obj
            joints[p["name"]] = j_obj

            for idx, c in enumerate(p["cubes"]):
                box = make_box(f"{p['name']}_box_{idx}", c["origin_mc"], c["size_mc"], c["uv_region"])
                box.data.materials.append(mat)
                col.objects.link(box)
                if c.get("needs_subpart"):
                    sub = bpy.data.objects.new(f"{p['name']}_sub_{idx}", None)
                    sub.rotation_mode = "XYZ"
                    ox, oy, oz = c["subpart_offset_mc"]
                    srx, sry, srz = c["subpart_rot_rad_mc"]
                    sub.location = mc_pos_to_blender(ox, oy, oz, False)
                    sub.rotation_euler = mc_rot_to_blender(srx, sry, srz)
                    col.objects.link(sub)
                    sub.parent = j_obj
                    box.parent = sub
                else:
                    box.parent = j_obj
            pending.remove(p)

    fps = 24
    scene = bpy.context.scene
    scene.render.fps = fps
    clip_ranges = {}
    cursor_frame = 1

    for clip_name, clip in spec["animations"].items():
        start_frame = cursor_frame
        end_frame = start_frame + int(round(clip["keyframes"][-1]["time_sec"] * fps))
        clip_ranges[clip_name] = (start_frame, end_frame)

        for jname, obj in joints.items():
            if jname == "root":
                continue
            if obj.animation_data is None:
                obj.animation_data_create()
            obj.animation_data.use_nla = False
            act = bpy.data.actions.new(name=f"{clip_name}_{jname}")
            act.use_fake_user = True
            obj.animation_data.action = act

        for kf in clip["keyframes"]:
            f = start_frame + int(round(kf["time_sec"] * fps))
            scene.frame_set(f)
            for jname, data in kf["joints"].items():
                obj = joints.get(jname)
                if obj is None:
                    continue
                rx, ry, rz = data["rot_rad_mc"]
                obj.rotation_euler = mc_rot_to_blender(rx, ry, rz)
                obj.keyframe_insert(data_path="rotation_euler", frame=f)
                if "pos_mc" in data:
                    px, py, pz = data["pos_mc"]
                    obj.location = mc_pos_to_blender(px, py, pz, root_ground=True)
                    obj.keyframe_insert(data_path="location", frame=f)

        for jname, obj in joints.items():
            if jname == "root" or obj.animation_data is None or obj.animation_data.action is None:
                continue
            act = obj.animation_data.action
            track = obj.animation_data.nla_tracks.new()
            track.name = clip_name
            strip = track.strips.new(clip_name, start_frame, act)
            strip.action_frame_start = start_frame
            strip.action_frame_end = max(start_frame + 1, end_frame)
            strip.extrapolation = "NOTHING"
            obj.animation_data.action = None

        cursor_frame = end_frame + 12

    for jname, obj in joints.items():
        if jname != "root" and obj.animation_data is not None:
            obj.animation_data.use_nla = True

    scene.frame_start = 1
    scene.frame_end = cursor_frame - 12
    return root_empty, joints, clip_ranges


def setup_stage_and_render(clip_ranges):
    bpy.ops.wm.open_mainfile(filepath=str(ART / "death_rat.blend"))
    scene = bpy.context.scene
    scene.render.engine = "BLENDER_EEVEE"
    scene.render.resolution_x = 800
    scene.render.resolution_y = 800
    scene.render.film_transparent = False

    world = bpy.data.worlds.new("BackroomsDarkStudio") if not scene.world else scene.world
    scene.world = world
    world.use_nodes = True
    world.node_tree.nodes["Background"].inputs[0].default_value = (0.14, 0.14, 0.13, 1.0)
    world.node_tree.nodes["Background"].inputs[1].default_value = 0.75

    floor = bpy.data.objects.new("StudioFloor", bpy.data.meshes.new("StudioFloor"))
    floor.data.from_pydata([(-3, -3, 0), (3, -3, 0), (3, 3, 0), (-3, 3, 0)], [], [(0, 1, 2, 3)])
    scene.collection.objects.link(floor)
    fmat = bpy.data.materials.new("mat_floor")
    fmat.use_nodes = True
    fbsdf = next(n for n in fmat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    fbsdf.inputs["Base Color"].default_value = (0.11, 0.11, 0.10, 1.0)
    floor.data.materials.append(fmat)

    key = bpy.data.objects.new("KeyLight", bpy.data.lights.new("KeyLight", "AREA"))
    key.data.energy = 85
    key.data.size = 1.8
    key.location = (-1.3, -1.7, 1.35)
    key.rotation_euler = (math.radians(58), 0, math.radians(-38))
    scene.collection.objects.link(key)

    fill = bpy.data.objects.new("FillLight", bpy.data.lights.new("FillLight", "AREA"))
    fill.data.energy = 40
    fill.data.size = 2.0
    fill.data.color = (0.82, 0.90, 1.0)
    fill.location = (1.5, -1.3, 0.85)
    fill.rotation_euler = (math.radians(74), 0, math.radians(48))
    scene.collection.objects.link(fill)

    rim = bpy.data.objects.new("RimLight", bpy.data.lights.new("RimLight", "AREA"))
    rim.data.energy = 75
    rim.data.color = (1.0, 0.84, 0.78)
    rim.location = (1.0, 1.4, 1.2)
    rim.rotation_euler = (math.radians(-62), 0, math.radians(146))
    scene.collection.objects.link(rim)

    cam = bpy.data.objects.new("Camera", bpy.data.cameras.new("Camera"))
    cam.location = (0.95, -1.55, 0.58)
    direction = Vector((0.0, -0.05, 0.24)) - cam.location
    cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
    cam.data.lens = 48
    scene.collection.objects.link(cam)
    scene.camera = cam

    # 1. Hero preview at idle_sniff
    id_start, id_end = clip_ranges["idle_sniff"]
    scene.frame_set(id_start + (id_end - id_start) // 3)
    scene.render.filepath = str(ART / "death_rat_preview.png")
    bpy.ops.render.render(write_still=True)

    # 2. Screech Event preview (rearing up with open jaw & glowing red horn tips)
    sc_start, sc_end = clip_ranges["screech_event"]
    scene.frame_set(sc_start + int((sc_end - sc_start) * 0.42))
    cam.location = (0.98, -1.92, 0.78)
    direction = Vector((0.0, 0.04, 0.44)) - cam.location
    cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
    scene.render.filepath = str(ART / "death_rat_screech_preview.png")
    bpy.ops.render.render(write_still=True)

    # 3. Level 2 Hairless adaptation preview
    mat = bpy.data.materials.get("mat_death_rat")
    if mat and mat.use_nodes:
        base_node = mat.node_tree.nodes.get("BaseAtlas")
        if base_node:
            hairless_img = bpy.data.images.load(str(TEX_HAIRLESS), check_existing=False)
            hairless_img.colorspace_settings.name = "sRGB"
            base_node.image = hairless_img
    scurry_start, scurry_end = clip_ranges["scurry_run"]
    scene.frame_set(scurry_start + (scurry_end - scurry_start) // 4)
    cam.location = (1.02, -1.52, 0.56)
    direction = Vector((0.0, -0.04, 0.24)) - cam.location
    cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
    scene.render.filepath = str(ART / "death_rat_hairless_preview.png")
    bpy.ops.render.render(write_still=True)


def main():
    _root, _joints, clip_ranges = build_rig()
    ART.mkdir(parents=True, exist_ok=True)
    bpy.context.scene.frame_set(1)
    bpy.context.view_layer.update()
    bpy.ops.wm.save_as_mainfile(filepath=str(ART / "death_rat.blend"))
    bpy.ops.export_scene.gltf(filepath=str(ART / "death_rat.glb"), export_format="GLB", export_animations=True)
    setup_stage_and_render(clip_ranges)
    print("Saved death_rat.blend, death_rat.glb, and 3 preview renders ->", ART)


if __name__ == "__main__":
    main()
