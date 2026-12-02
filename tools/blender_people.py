"""Run inside Blender 5.3 (blender -b -P tools/blender_people.py):
1. Builds the articulated people rig from art/people/people_spec.json (including rotated subparts & card props),
   bakes all animation clips (idle, walk, work, furniture activities, and the seated 'cards' game clip) into
   Blender Actions/NLA, and saves art/people/people.blend.
2. Stages the 8 Beverly Room Originals seated on 8 hotel dining chairs around the 2x2 linen card table at
   staggered phases of the 'cards' animation and renders preview_originals_cards.png + preview_originals_closeup.png.
Pass `-- --all-looks` to also re-render all 43 standing look portraits.
"""
import json
import math
import sys
from pathlib import Path

import bpy
from mathutils import Euler, Vector

ROOT = Path(__file__).resolve().parent.parent
ART = ROOT / "art" / "people"
TEX = ROOT / "src/main/resources/assets/noclip_backrooms/textures/entity/people"
LEVEL5_TEX = ROOT / "src/main/resources/assets/noclip_backrooms/textures/block/level5"
spec = json.loads((ART / "people_spec.json").read_text(encoding="utf8"))
W = spec["texture_atlas"]["width"]
H = spec["texture_atlas"]["height"]

ALL_ACCESSORIES = set()
for shown in spec["looks"].values():
    ALL_ACCESSORIES.update(shown)
CARD_PROPS = {"Cards", "CardR"}


def mc_pos_to_blender(x, y, z, root_ground=False):
    if root_ground:
        return Vector((x / 16.0, z / 16.0, (24.0 - y) / 16.0))
    return Vector((x / 16.0, z / 16.0, -y / 16.0))


def mc_rot_to_blender(rx, ry, rz):
    # Matches Minecraft ModelPart.translateAndRotate (intrinsic ZYX in +X left, +Y down, -Z forward)
    return Euler((rx, rz, -ry), "XZY")


def make_box(name, origin, size, uv):
    x, y, z = origin
    w, h, d = size
    iw, ih, id_ = int(w), int(h), int(d)
    c = lambda dx, dy, dz: mc_pos_to_blender(x + dx, y + dy, z + dz, False)
    corners = {(i, j, k): c(i * w, j * h, k * d) for i in (0, 1) for j in (0, 1) for k in (0, 1)}
    quads = {
        "front": ([(0, 1, 0), (1, 1, 0), (1, 0, 0), (0, 0, 0)], (id_, id_, iw, ih)),
        "back": ([(1, 1, 1), (0, 1, 1), (0, 0, 1), (1, 0, 1)], (id_ + iw + id_, id_, iw, ih)),
        "left": ([(1, 1, 0), (1, 1, 1), (1, 0, 1), (1, 0, 0)], (0, id_, id_, ih)),
        "right": ([(0, 1, 1), (0, 1, 0), (0, 0, 0), (0, 0, 1)], (id_ + iw, id_, id_, ih)),
        "top": ([(0, 0, 0), (1, 0, 0), (1, 0, 1), (0, 0, 1)], (id_, 0, iw, id_)),
        "bottom": ([(0, 1, 1), (1, 1, 1), (1, 1, 0), (0, 1, 0)], (id_ + iw, 0, iw, id_)),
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


def make_look_material(look):
    mat_name = f"mat_{look}"
    if mat_name in bpy.data.materials:
        return bpy.data.materials[mat_name]
    image = bpy.data.images.load(str(TEX / f"{look}.png"), check_existing=True)
    image.colorspace_settings.name = "sRGB"
    mat = bpy.data.materials.new(mat_name)
    mat.use_nodes = True
    nodes = mat.node_tree.nodes
    tex = nodes.new("ShaderNodeTexImage")
    tex.image = image
    tex.interpolation = "Closest"
    bsdf = next((n for n in nodes if n.type == "BSDF_PRINCIPLED"), None) or nodes.new("ShaderNodeBsdfPrincipled")
    out = next((n for n in nodes if n.type == "OUTPUT_MATERIAL"), None) or nodes.new("ShaderNodeOutputMaterial")
    mat.node_tree.links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
    mat.node_tree.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])
    bsdf.inputs["Roughness"].default_value = 0.88
    return mat


def make_solid_material(name, color, roughness=0.75, emission=0.0):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = (*color, 1.0)
    bsdf.inputs["Roughness"].default_value = roughness
    if emission > 0 and "Emission Color" in bsdf.inputs:
        bsdf.inputs["Emission Color"].default_value = (*color, 1.0)
        bsdf.inputs["Emission Strength"].default_value = emission
    return mat


def clear_all():
    for obj in list(bpy.data.objects):
        bpy.data.objects.remove(obj, do_unlink=True)
    for mesh in list(bpy.data.meshes):
        bpy.data.meshes.remove(mesh)
    for mat in list(bpy.data.materials):
        bpy.data.materials.remove(mat)
    for act in list(bpy.data.actions):
        bpy.data.actions.remove(act)


def spawn_rigged_person(prefix, look, collection, show_cards=False, show_card_r=False):
    mat = make_look_material(look)
    visible = set(spec["looks"][look])
    root_empty = bpy.data.objects.new(f"{prefix}_Root", None)
    root_empty.empty_display_size = 0.1
    collection.objects.link(root_empty)

    joints = {"root": root_empty}
    pivots = {}
    pending = list(spec["parts"])
    while pending:
        for p in list(pending):
            if p["parent"] not in joints:
                continue
            pname = p["name"]
            pivots[pname] = p["pivot_mc"]
            j_obj = bpy.data.objects.new(f"{prefix}_{pname}", None)
            j_obj.empty_display_size = 0.04
            j_obj.rotation_mode = "XZY"
            px, py, pz = p["pivot_mc"]
            j_obj.location = mc_pos_to_blender(px, py, pz, root_ground=(p["parent"] == "root"))
            rx, ry, rz = p["rest_rot_rad_mc"]
            j_obj.rotation_euler = mc_rot_to_blender(rx, ry, rz)
            collection.objects.link(j_obj)
            j_obj.parent = joints[p["parent"]]
            joints[pname] = j_obj

            hide_part = (pname in ALL_ACCESSORIES and pname not in visible) or (
                pname == "Cards" and not show_cards
            ) or (pname == "CardR" and not show_card_r)

            if not hide_part:
                for idx, c in enumerate(p["cubes"]):
                    box = make_box(f"{prefix}_{pname}_box_{idx}", c["origin_mc"], c["size_mc"], c["uv_region"])
                    box.data.materials.append(mat)
                    collection.objects.link(box)
                    if c.get("needs_subpart"):
                        sub = bpy.data.objects.new(f"{prefix}_{pname}_sub_{idx}", None)
                        sub.rotation_mode = "XZY"
                        ox, oy, oz = c["subpart_offset_mc"]
                        srx, sry, srz = c["subpart_rot_rad_mc"]
                        sub.location = mc_pos_to_blender(ox, oy, oz, False)
                        sub.rotation_euler = mc_rot_to_blender(srx, sry, srz)
                        collection.objects.link(sub)
                        sub.parent = j_obj
                        box.parent = sub
                    else:
                        box.parent = j_obj
            pending.remove(p)
    return root_empty, joints, pivots


def bake_all_nla(joints, pivots):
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
                    bx, by, bz = pivots[jname]
                    dx, dy, dz = data["pos_mc"]
                    obj.location = mc_pos_to_blender(bx + dx, by + dy, bz + dz, root_ground=(jname == "Body"))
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
    return clip_ranges


def catmull_rom(t, p0, p1, p2, p3):
    return 0.5 * (
        (2.0 * p1)
        + (-p0 + p2) * t
        + (2.0 * p0 - 5.0 * p1 + 4.0 * p2 - p3) * (t * t)
        + (-p0 + 3.0 * p1 - 3.0 * p2 + p3) * (t * t * t)
    )


def apply_clip_at_time(joints, pivots, clip, t_sec):
    keys = clip["keyframes"]
    loop = clip["loop"]
    count = len(keys)
    # Match BoxRig.Clip loop handling when last key repeats first
    if loop and count > 2:
        count_eff = count - 1
        length = keys[-1]["time_sec"]
    else:
        count_eff = count
        length = keys[-1]["time_sec"]
    time = t_sec % length if loop else max(0.0, min(t_sec, length))
    k_idx = count_eff - 1
    for k in range(count_eff - 1):
        if time < keys[k + 1]["time_sec"]:
            k_idx = k
            break
    nxt = (k_idx + 1) % count_eff if loop else min(k_idx + 1, count_eff - 1)
    end_t = keys[k_idx + 1]["time_sec"] if (k_idx + 1 < count_eff) else length
    start_t = keys[k_idx]["time_sec"]
    prog = (time - start_t) / (end_t - start_t) if end_t > start_t else 0.0
    bef = (k_idx - 1) % count_eff if loop else max(0, k_idx - 1)
    aft = (nxt + 1) % count_eff if loop else min(count_eff - 1, nxt + 1)

    for jname in keys[0]["joints"]:
        obj = joints.get(jname)
        if obj is None:
            continue
        r = [
            catmull_rom(
                prog,
                keys[bef]["joints"][jname]["rot_rad_mc"][ax],
                keys[k_idx]["joints"][jname]["rot_rad_mc"][ax],
                keys[nxt]["joints"][jname]["rot_rad_mc"][ax],
                keys[aft]["joints"][jname]["rot_rad_mc"][ax],
            )
            for ax in range(3)
        ]
        obj.rotation_euler = mc_rot_to_blender(r[0], r[1], r[2])
        if "pos_mc" in keys[0]["joints"][jname]:
            bx, by, bz = pivots[jname]
            p = [
                catmull_rom(
                    prog,
                    keys[bef]["joints"][jname]["pos_mc"][ax],
                    keys[k_idx]["joints"][jname]["pos_mc"][ax],
                    keys[nxt]["joints"][jname]["pos_mc"][ax],
                    keys[aft]["joints"][jname]["pos_mc"][ax],
                )
                for ax in range(3)
            ]
            obj.location = mc_pos_to_blender(bx + p[0], by + p[1], bz + p[2], root_ground=(jname == "Body"))


def add_block_prism(name, x0, y0, z0, x1, y1, z1, mat, parent=None):
    verts = [
        (x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0),
        (x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1),
    ]
    faces = [
        (0, 3, 2, 1), (4, 5, 6, 7),
        (0, 1, 5, 4), (2, 3, 7, 6),
        (1, 2, 6, 5), (3, 0, 4, 7),
    ]
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(verts, [], faces)
    obj = bpy.data.objects.new(name, mesh)
    obj.data.materials.append(mat)
    bpy.context.scene.collection.objects.link(obj)
    if parent is not None:
        obj.parent = parent
    return obj


def build_chair(name, wx, wy, yaw_deg, wood_mat, velvet_mat):
    root = bpy.data.objects.new(name, None)
    root.location = (wx, wy, 0.0)
    root.rotation_euler = (0.0, 0.0, math.radians(yaw_deg))
    bpy.context.scene.collection.objects.link(root)
    # Exact hotel_dining_chair.json dimensions (centered at block center 8,8; facing -Y when yaw=0)
    for lx0, ly0 in ((3.5, 3.5), (11.2, 3.5), (3.5, 11.2), (11.2, 11.2)):
        add_block_prism(
            f"{name}_leg",
            (lx0 - 8.0) / 16.0, (ly0 - 8.0) / 16.0, 0.0,
            (lx0 + 1.3 - 8.0) / 16.0, (ly0 + 1.3 - 8.0) / 16.0, 7.2 / 16.0,
            wood_mat, root,
        )
    add_block_prism(
        f"{name}_seat",
        (3.0 - 8.0) / 16.0, (3.0 - 8.0) / 16.0, 7.2 / 16.0,
        (13.0 - 8.0) / 16.0, (13.0 - 8.0) / 16.0, 8.6 / 16.0,
        velvet_mat, root,
    )
    add_block_prism(
        f"{name}_back",
        (3.5 - 8.0) / 16.0, (11.3 - 8.0) / 16.0, 8.6 / 16.0,
        (12.5 - 8.0) / 16.0, (12.6 - 8.0) / 16.0, 15.0 / 16.0,
        wood_mat, root,
    )
    return root


def build_people_blend():
    clear_all()
    col = bpy.context.scene.collection
    _, joints, pivots = spawn_rigged_person("Earhart", "earhart", col, show_cards=True, show_card_r=True)
    clip_ranges = bake_all_nla(joints, pivots)
    # Jump timeline to the 'cards' clip so opening people.blend immediately displays the new animation
    if "cards" in clip_ranges:
        bpy.context.scene.frame_set(clip_ranges["cards"][0] + 52)
    bpy.ops.wm.save_as_mainfile(filepath=str(ART / "people.blend"))
    print("saved", ART / "people.blend", "clips:", list(clip_ranges.keys()))


def render_originals_card_table():
    clear_all()
    scene = bpy.context.scene
    col = scene.collection
    scene.render.engine = "BLENDER_EEVEE"
    scene.render.film_transparent = False

    world = bpy.data.worlds.new("BeverlyWorld") if not scene.world else scene.world
    scene.world = world
    world.use_nodes = True
    world.node_tree.nodes["Background"].inputs[0].default_value = (0.14, 0.11, 0.08, 1.0)
    world.node_tree.nodes["Background"].inputs[1].default_value = 0.75

    wood_mat = make_solid_material("mat_mahogany", (0.24, 0.11, 0.06), roughness=0.65)
    velvet_mat = make_solid_material("mat_velvet", (0.48, 0.09, 0.11), roughness=0.88)
    linen_mat = make_solid_material("mat_linen", (0.91, 0.89, 0.84), roughness=0.82)
    floor_mat = make_solid_material("mat_dancefloor", (0.36, 0.23, 0.12), roughness=0.58)
    brass_mat = make_solid_material("mat_brass", (0.78, 0.61, 0.22), roughness=0.35)
    lamp_mat = make_solid_material("mat_banker_shade", (0.14, 0.48, 0.24), roughness=0.35, emission=2.4)

    # Parquet dancefloor
    add_block_prism("BeverlyFloor", -4.0, -4.0, -0.05, 4.0, 4.0, 0.0, floor_mat)

    # 2x2 hotel_dining_table centered at (0, 0): spans X=[-1, 1], Y=[-1, 1], top at 14/16 m
    add_block_prism("TablePedestalL", -0.62, -0.18, 0.0, -0.38, 0.18, 11.8 / 16.0, wood_mat)
    add_block_prism("TablePedestalR", 0.38, -0.18, 0.0, 0.62, 0.18, 11.8 / 16.0, wood_mat)
    add_block_prism("TableApron", -0.92, -0.92, 11.2 / 16.0, 0.92, 0.92, 12.6 / 16.0, wood_mat)
    add_block_prism("TableLinenTop", -0.98, -0.98, 12.6 / 16.0, 0.98, 0.98, 14.0 / 16.0, linen_mat)
    add_block_prism("TableSkirt", -1.00, -1.00, 10.6 / 16.0, 1.00, 1.00, 12.65 / 16.0, linen_mat)

    # Vintage green banker's lamp on NW corner of the 2x2 table (-0.5, -0.5)
    add_block_prism("BankerBase", -0.60, -0.60, 14.0 / 16.0, -0.40, -0.40, 15.2 / 16.0, brass_mat)
    add_block_prism("BankerStem", -0.53, -0.53, 15.2 / 16.0, -0.47, -0.47, 20.5 / 16.0, brass_mat)
    add_block_prism("BankerShade", -0.68, -0.62, 20.0 / 16.0, -0.32, -0.38, 23.0 / 16.0, lamp_mat)

    # Center deck & dealt cards on the white tablecloth
    card_back_mat = make_solid_material("mat_deck_back", (0.55, 0.11, 0.14), roughness=0.6)
    add_block_prism("CenterDeck", -0.08, -0.06, 14.0 / 16.0, 0.08, 0.06, 14.45 / 16.0, card_back_mat)

    # 8 seats around the 2x2 table: (wx, wy, yaw_deg in Blender where 0 faces -Y)
    # Note: in Blender, character local forward is -Y.
    # North side (wy = +1.5): faces -Y -> yaw = 0
    # South side (wy = -1.5): faces +Y -> yaw = 180
    # East side  (wx = +1.5): faces -X -> yaw = -90
    # West side  (wx = -1.5): faces +X -> yaw = +90
    seats = [
        ("earhart", -0.5, 1.5, 0.0, 2.15),
        ("astor", 0.5, 1.5, 0.0, 0.4),
        ("fawcett", 1.5, 0.5, -90.0, 3.35),
        ("smith", 1.5, -0.5, -90.0, 5.25),
        ("christie", 0.5, -1.5, 180.0, 3.85),
        ("bierce", -0.5, -1.5, 180.0, 6.6),
        ("guggenheim", -1.5, -0.5, 90.0, 1.3),
        ("arnold", -1.5, 0.5, 90.0, 4.9),
    ]
    cards_clip = spec["animations"]["cards"]
    for look, wx, wy, yaw_deg, t_phase in seats:
        build_chair(f"Chair_{look}", wx, wy, yaw_deg, wood_mat, velvet_mat)
        in_hand_r = 2.05 <= (t_phase % 8.0) <= 5.55
        p_root, p_joints, p_pivots = spawn_rigged_person(
            f"Orig_{look}", look, col, show_cards=True, show_card_r=in_hand_r
        )
        p_root.location = (wx, wy, 0.0)
        p_root.rotation_euler = (0.0, 0.0, math.radians(yaw_deg))
        apply_clip_at_time(p_joints, p_pivots, cards_clip, t_phase)

    # Warm hotel chandelier + green banker's lamp glow + soft fill
    chandelier = bpy.data.objects.new("ChandelierWarm", bpy.data.lights.new("ChandelierWarm", "AREA"))
    chandelier.data.energy = 160
    chandelier.data.size = 2.4
    chandelier.data.color = (1.0, 0.86, 0.66)
    chandelier.location = (0.0, 0.0, 3.4)
    chandelier.rotation_euler = (0.0, 0.0, 0.0)
    col.objects.link(chandelier)

    fill = bpy.data.objects.new("FillLight", bpy.data.lights.new("FillLight", "SUN"))
    fill.data.energy = 1.6
    fill.data.color = (0.95, 0.92, 0.88)
    fill.rotation_euler = (math.radians(52), math.radians(12), math.radians(-38))
    col.objects.link(fill)

    banker_pt = bpy.data.objects.new("BankerGlow", bpy.data.lights.new("BankerGlow", "POINT"))
    banker_pt.data.energy = 18
    banker_pt.data.color = (0.55, 1.0, 0.68)
    banker_pt.location = (-0.5, -0.5, 1.32)
    col.objects.link(banker_pt)

    cam = bpy.data.objects.new("Cam", bpy.data.cameras.new("Cam"))
    col.objects.link(cam)
    scene.camera = cam

    # 1. Wide 3/4 view of all 8 Originals around the card table
    scene.render.resolution_x, scene.render.resolution_y = 1280, 860
    cam.data.lens = 30
    cam.location = (3.15, -3.65, 2.95)
    direction = Vector((0.0, 0.0, 0.78)) - cam.location
    cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
    scene.render.filepath = str(ART / "preview_originals_cards.png")
    bpy.ops.render.render(write_still=True)

    # 2. Close-up across the felt showing left-hand fanned cards, right-hand draw/play & skirt/chair fit
    scene.render.resolution_x, scene.render.resolution_y = 1100, 800
    cam.data.lens = 50
    cam.location = (1.65, -2.05, 1.58)
    direction2 = Vector((-0.25, 0.65, 0.92)) - cam.location
    cam.rotation_euler = direction2.to_track_quat("-Z", "Y").to_euler()
    scene.render.filepath = str(ART / "preview_originals_closeup.png")
    bpy.ops.render.render(write_still=True)
    print("rendered card table previews")


def render_all_looks():
    clear_all()
    scene = bpy.context.scene
    col = scene.collection
    scene.render.engine = "BLENDER_EEVEE"
    scene.render.resolution_x, scene.render.resolution_y = 600, 900
    scene.render.film_transparent = False
    world = bpy.data.worlds.new("w") if not scene.world else scene.world
    scene.world = world
    world.use_nodes = True
    world.node_tree.nodes["Background"].inputs[0].default_value = (0.18, 0.17, 0.12, 1)
    world.node_tree.nodes["Background"].inputs[1].default_value = 0.8
    floor_mat = make_solid_material("mat_floor", (0.22, 0.20, 0.17))
    add_block_prism("floor", -2, -2, -0.02, 2, 2, 0, floor_mat)
    sun = bpy.data.objects.new("sun", bpy.data.lights.new("sun", "SUN"))
    sun.data.energy = 3.2
    sun.rotation_euler = (math.radians(50), math.radians(10), math.radians(-35))
    col.objects.link(sun)
    cam = bpy.data.objects.new("cam", bpy.data.cameras.new("cam"))
    cam.location = (1.6, -3.4, 1.35)
    cam.rotation_euler = (math.radians(88), 0, math.radians(25))
    cam.data.lens = 55
    col.objects.link(cam)
    scene.camera = cam
    for look in spec["looks"]:
        p_root, _, _ = spawn_rigged_person("Look", look, col)
        scene.render.filepath = str(ART / f"preview_{look}.png")
        bpy.ops.render.render(write_still=True)
        for obj in [o for o in list(bpy.data.objects) if o.name.startswith("Look_")]:
            bpy.data.objects.remove(obj, do_unlink=True)


if "--all-looks" in sys.argv:
    render_all_looks()
render_originals_card_table()
build_people_blend()
print("people done")
