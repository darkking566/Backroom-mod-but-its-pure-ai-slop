"""Run inside Blender 5.3 (blender -b -P tools/blender_samantha.py):
Builds the complete articulated Samantha ("Entity 26" / 薩曼莎) rig from
art/monsters/samantha/samantha_minecraft_spec.json, attaches UV-mapped sculpted boxes
+ 512x512 tuxedo-cat fur atlas + emissive green-eye glow layer, bakes all 6 animation clips
into Blender Actions/NLA, saves samantha.blend, exports samantha.glb, and renders
sit_stare + lie_groom + bristle_hiss previews.
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Vector

ROOT = Path(__file__).resolve().parent.parent
ART = ROOT / "art/monsters/samantha"
SPEC = ART / "samantha_minecraft_spec.json"
TEX = ART / "samantha.png"
TEX_GLOW = ART / "samantha_glow.png"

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

    mat = bpy.data.materials.new("mat_samantha")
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
    bsdf.inputs["Roughness"].default_value = 0.74
    if "Emission Color" in bsdf.inputs:
        links.new(glow_tex.outputs["Color"], bsdf.inputs["Emission Color"])
        mul = nodes.new("ShaderNodeMath")
        mul.operation = "MULTIPLY"
        mul.inputs[1].default_value = 2.0
        links.new(glow_tex.outputs["Alpha"], mul.inputs[0])
        links.new(mul.outputs["Value"], bsdf.inputs["Emission Strength"])
    links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])

    root_empty = bpy.data.objects.new("Samantha_Root", None)
    root_empty.empty_display_size = 0.14
    col.objects.link(root_empty)

    joints = {"root": root_empty}
    pending = list(spec["parts"])
    while pending:
        for p in list(pending):
            if p["parent"] not in joints:
                continue
            parent_obj = joints[p["parent"]]
            j_obj = bpy.data.objects.new(p["name"], None)
            j_obj.empty_display_size = 0.045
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
                    obj.location = mc_pos_to_blender(px, py, pz, root_ground=(jname == "Pelvis"))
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
    bpy.ops.wm.open_mainfile(filepath=str(ART / "samantha.blend"))
    scene = bpy.context.scene
    scene.render.engine = "BLENDER_EEVEE"
    scene.render.resolution_x = 800
    scene.render.resolution_y = 800
    scene.render.film_transparent = False

    # Level 5 dim lounge mood with warm fireplace key + cool hall rim so white/black fur & glowing green eyes pop
    world = bpy.data.worlds.new("Level5FireplaceStudio") if not scene.world else scene.world
    scene.world = world
    world.use_nodes = True
    world.node_tree.nodes["Background"].inputs[0].default_value = (0.10, 0.08, 0.08, 1.0)
    world.node_tree.nodes["Background"].inputs[1].default_value = 0.65

    floor = bpy.data.objects.new("StudioCushion", bpy.data.meshes.new("StudioCushion"))
    floor.data.from_pydata([(-3, -3, 0), (3, -3, 0), (3, 3, 0), (-3, 3, 0)], [], [(0, 1, 2, 3)])
    scene.collection.objects.link(floor)
    fmat = bpy.data.materials.new("mat_cushion")
    fmat.use_nodes = True
    fbsdf = next(n for n in fmat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    fbsdf.inputs["Base Color"].default_value = (0.16, 0.07, 0.07, 1.0)
    fbsdf.inputs["Roughness"].default_value = 0.85
    floor.data.materials.append(fmat)

    key = bpy.data.objects.new("FireplaceKey", bpy.data.lights.new("FireplaceKey", "AREA"))
    key.data.energy = 68
    key.data.size = 1.6
    key.data.color = (1.0, 0.80, 0.58)
    key.location = (-1.15, -1.65, 1.15)
    key.rotation_euler = (math.radians(56), 0, math.radians(-35))
    scene.collection.objects.link(key)

    fill = bpy.data.objects.new("LobbyFill", bpy.data.lights.new("LobbyFill", "AREA"))
    fill.data.energy = 34
    fill.data.size = 2.0
    fill.data.color = (0.72, 0.82, 0.96)
    fill.location = (1.35, -1.25, 0.85)
    fill.rotation_euler = (math.radians(72), 0, math.radians(46))
    scene.collection.objects.link(fill)

    rim = bpy.data.objects.new("HallRim", bpy.data.lights.new("HallRim", "AREA"))
    rim.data.energy = 62
    rim.data.color = (0.95, 0.88, 0.78)
    rim.location = (0.85, 1.35, 1.05)
    rim.rotation_euler = (math.radians(-62), 0, math.radians(146))
    scene.collection.objects.link(rim)

    cam = bpy.data.objects.new("Camera", bpy.data.cameras.new("Camera"))
    cam.data.lens = 50
    scene.collection.objects.link(cam)
    scene.camera = cam

    def aim_cam(loc, target):
        cam.location = Vector(loc)
        direction = Vector(target) - cam.location
        cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()

    # 1. Hero preview: sit_stare (front-3/4 showing tuxedo coat, glowing emerald eyes, serrated fangs)
    st_start, st_end = clip_ranges["sit_stare"]
    scene.frame_set(st_start + (st_end - st_start) // 4)
    aim_cam((0.52, -1.22, 0.44), (0.0, -0.10, 0.24))
    scene.render.filepath = str(ART / "samantha_preview.png")
    bpy.ops.render.render(write_still=True)

    # 2. Groom preview: lie_groom (curled down licking raised right paw)
    gr_start, gr_end = clip_ranges["lie_groom"]
    scene.frame_set(gr_start + (gr_end - gr_start) // 4)
    aim_cam((0.76, -1.08, 0.42), (0.0, -0.05, 0.16))
    scene.render.filepath = str(ART / "samantha_groom_preview.png")
    bpy.ops.render.render(write_still=True)

    # 3. Bristle preview: bristle_hiss (arched back, flared hackles, open serrated jaw, upright puffed tail)
    br_start, br_end = clip_ranges["bristle_hiss"]
    scene.frame_set(br_start + (br_end - br_start) // 4)
    aim_cam((1.02, -1.05, 0.50), (0.0, 0.02, 0.26))
    scene.render.filepath = str(ART / "samantha_bristle_preview.png")
    bpy.ops.render.render(write_still=True)


def main():
    _root, _joints, clip_ranges = build_rig()
    ART.mkdir(parents=True, exist_ok=True)
    bpy.context.scene.frame_set(1)
    bpy.context.view_layer.update()
    bpy.ops.wm.save_as_mainfile(filepath=str(ART / "samantha.blend"))
    bpy.ops.export_scene.gltf(filepath=str(ART / "samantha.glb"), export_format="GLB", export_animations=True)
    setup_stage_and_render(clip_ranges)
    print("Saved samantha.blend, samantha.glb, and 3 preview renders ->", ART)


if __name__ == "__main__":
    main()
