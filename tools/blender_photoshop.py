"""Run inside Blender 5.3 (blender -b -P tools/blender_photoshop.py):
Builds the complete articulated Entity 104 ("Photoshop") rig from
art/monsters/photoshop/photoshop_minecraft_spec.json, attaches UV-mapped boxes
+ 512x512 muscle-cube/photo-collage atlas + emissive cyan-handle / crimson-rage glow layers,
bakes all 7 animation clips into Blender Actions/NLA, saves photoshop.blend, exports photoshop.glb,
and renders 4 verification previews (statue front, camera-flattered pose, bloody arm grab, extruded dark-red legs).
"""
import json
import math
from pathlib import Path

import bpy
from mathutils import Euler, Vector

ROOT = Path(__file__).resolve().parent.parent
ART = ROOT / "art/monsters/photoshop"
SPEC = ART / "photoshop_minecraft_spec.json"
TEX = ART / "photoshop.png"
TEX_GLOW = ART / "photoshop_glow.png"
TEX_RAGE_GLOW = ART / "photoshop_rage_glow.png"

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
    for fname, (ring, (a, b, fw, fh)) in quads.items():
        base = len(verts)
        verts += [corners[k] for k in ring]
        faces.append((base, base + 1, base + 2, base + 3))
        u0, v0 = uv[0] + a, uv[1] + b
        u1, v1 = u0 + fw, v0 + fh
        if fname in ("front", "back", "left", "right"):
            rect = [(u0, v1), (u1, v1), (u1, v0), (u0, v0)]
        else:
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

    mat = bpy.data.materials.new("mat_photoshop")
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
    bsdf.inputs["Roughness"].default_value = 0.42
    if "Metallic" in bsdf.inputs:
        bsdf.inputs["Metallic"].default_value = 0.08
    if "Emission Color" in bsdf.inputs:
        links.new(glow_tex.outputs["Color"], bsdf.inputs["Emission Color"])
        mul = nodes.new("ShaderNodeMath")
        mul.operation = "MULTIPLY"
        mul.inputs[1].default_value = 2.2
        links.new(glow_tex.outputs["Alpha"], mul.inputs[0])
        links.new(mul.outputs["Value"], bsdf.inputs["Emission Strength"])
    links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])

    root_empty = bpy.data.objects.new("Photoshop_Root", None)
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


def aim_cam(cam, pos, target):
    cam.location = Vector(pos)
    direction = Vector(target) - cam.location
    cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()


def set_branch_visible(root_name, visible):
    root = bpy.data.objects.get(root_name)
    if not root:
        return
    stack = [root]
    while stack:
        obj = stack.pop()
        obj.hide_render = not visible
        stack.extend(obj.children)


def setup_stage_and_render(clip_ranges):
    bpy.ops.wm.open_mainfile(filepath=str(ART / "photoshop.blend"))
    scene = bpy.context.scene
    scene.render.engine = "BLENDER_EEVEE"
    scene.render.resolution_x = 800
    scene.render.resolution_y = 800
    scene.render.film_transparent = False

    world = bpy.data.worlds.new("BackroomsStudio") if not scene.world else scene.world
    scene.world = world
    world.use_nodes = True
    world.node_tree.nodes["Background"].inputs[0].default_value = (0.11, 0.11, 0.10, 1.0)
    world.node_tree.nodes["Background"].inputs[1].default_value = 0.90

    floor = bpy.data.objects.new("StudioFloor", bpy.data.meshes.new("StudioFloor"))
    floor.data.from_pydata([(-4, -4, 0), (4, -4, 0), (4, 4, 0), (-4, 4, 0)], [], [(0, 1, 2, 3)])
    scene.collection.objects.link(floor)
    fmat = bpy.data.materials.new("mat_floor")
    fmat.use_nodes = True
    fbsdf = next(n for n in fmat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    fbsdf.inputs["Base Color"].default_value = (0.08, 0.08, 0.08, 1.0)
    floor.data.materials.append(fmat)

    key = bpy.data.objects.new("KeyLight", bpy.data.lights.new("KeyLight", "AREA"))
    key.data.energy = 175
    key.data.size = 2.6
    key.location = (-1.6, -2.7, 2.5)
    key.rotation_euler = (math.radians(56), 0, math.radians(-32))
    scene.collection.objects.link(key)

    fill = bpy.data.objects.new("FillLight", bpy.data.lights.new("FillLight", "AREA"))
    fill.data.energy = 85
    fill.data.size = 2.6
    fill.data.color = (0.86, 0.92, 1.0)
    fill.location = (2.2, -2.0, 1.8)
    fill.rotation_euler = (math.radians(68), 0, math.radians(48))
    scene.collection.objects.link(fill)

    back_light = bpy.data.objects.new("BackLight", bpy.data.lights.new("BackLight", "AREA"))
    back_light.data.energy = 190
    back_light.data.size = 2.6
    back_light.data.color = (1.0, 0.94, 0.88)
    back_light.location = (-0.5, 2.9, 2.0)
    back_light.rotation_euler = (math.radians(-62), 0, math.radians(170))
    scene.collection.objects.link(back_light)

    cam = bpy.data.objects.new("Camera", bpy.data.cameras.new("Camera"))
    cam.data.lens = 42
    scene.collection.objects.link(cam)
    scene.camera = cam

    # 1. Statue front 3/4 view (legs & screen hidden)
    set_branch_visible("LegRoot", False)
    set_branch_visible("ScreenPortal", False)
    s_start, _ = clip_ranges["statue_idle"]
    scene.frame_set(s_start + 4)
    aim_cam(cam, (1.45, -2.85, 1.15), (0.0, 0.0, 0.65))
    scene.render.filepath = str(ART / "preview_statue_front.png")
    bpy.ops.render.render(write_still=True)

    # 2. Flattered camera pose
    f_start, f_end = clip_ranges["pose_flattered"]
    scene.frame_set(f_start + (f_end - f_start) // 3)
    aim_cam(cam, (-1.25, -2.75, 1.15), (0.0, 0.0, 0.72))
    scene.render.filepath = str(ART / "preview_flattered.png")
    bpy.ops.render.render(write_still=True)

    # 3. CRT screen tear & bloody white arm reaching out
    set_branch_visible("ScreenPortal", True)
    a_start, a_end = clip_ranges["arm_grab"]
    scene.frame_set(a_start + int((a_end - a_start) * 0.38))
    aim_cam(cam, (2.35, -3.25, 1.25), (0.45, -0.25, 0.72))
    scene.render.filepath = str(ART / "preview_arm_grab.png")
    bpy.ops.render.render(write_still=True)

    # 4. Dark-red rendered item legs extruded + crimson rage glow
    set_branch_visible("ScreenPortal", False)
    set_branch_visible("LegRoot", True)
    mat = bpy.data.materials.get("mat_photoshop")
    if mat and mat.use_nodes:
        glow_node = mat.node_tree.nodes.get("GlowAtlas")
        if glow_node:
            rage_img = bpy.data.images.load(str(TEX_RAGE_GLOW), check_existing=False)
            rage_img.colorspace_settings.name = "sRGB"
            glow_node.image = rage_img
    p_start, p_end = clip_ranges["prowl_walk"]
    scene.frame_set(p_start + (p_end - p_start) // 3)
    aim_cam(cam, (2.25, -3.65, 1.75), (0.0, 0.0, 1.15))
    scene.render.filepath = str(ART / "preview_prowl_legs.png")
    bpy.ops.render.render(write_still=True)


def main():
    _root, _joints, clip_ranges = build_rig()
    ART.mkdir(parents=True, exist_ok=True)
    bpy.context.scene.frame_set(1)
    bpy.context.view_layer.update()
    bpy.ops.wm.save_as_mainfile(filepath=str(ART / "photoshop.blend"))
    bpy.ops.export_scene.gltf(filepath=str(ART / "photoshop.glb"), export_format="GLB", export_animations=True)
    setup_stage_and_render(clip_ranges)
    print("Saved photoshop.blend, photoshop.glb, and 4 preview renders ->", ART)


if __name__ == "__main__":
    main()
