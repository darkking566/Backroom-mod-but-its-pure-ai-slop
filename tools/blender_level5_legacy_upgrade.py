"""Headless Blender generator upgrading 4 iconic legacy Level 5 furniture pieces to high-detail 3D meshes:
  - hotel_chesterfield (3W x 1D x 1H): rolled-arm crimson velvet Chesterfield sofa
  - hotel_grandfather_clock (1W x 1D x 2H): mahogany tallcase grandfather clock with brass pendulum & dial
  - hotel_phonograph (1W x 1D x 1H): 1920s antique gramophone with flared brass horn & vinyl record
  - beverly_mahjong_table (1W x 1D x 1H): Beverly Room unfinished Mahjong parlor table with tiles & drinks

Run with:
  "C:\\Program Files (x86)\\Steam\\steamapps\\common\\Blender\\blender.exe" -b --python tools/blender_level5_legacy_upgrade.py
"""
import bpy
import math
import os

REPO_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
OUT_DIR = os.path.join(REPO_ROOT, "src", "main", "resources", "assets", "noclip_backrooms", "models", "blender_props")
os.makedirs(OUT_DIR, exist_ok=True)


def reset_scene():
    bpy.ops.wm.read_factory_settings(use_empty=True)


def make_mat(name, color, emit=False):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    bsdf = next(n for n in m.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = (*color, 1.0)
    if emit:
        bsdf.inputs["Emission Color"].default_value = (*color, 1.0)
        bsdf.inputs["Emission Strength"].default_value = 2.8
    return m


def mats():
    return {
        "mahogany": make_mat("MAT_MAHOGANY", (0.28, 0.13, 0.07)),
        "walnut": make_mat("MAT_WALNUT", (0.40, 0.23, 0.12)),
        "crimson": make_mat("MAT_CRIMSON", (0.46, 0.08, 0.09)),
        "crimson_dark": make_mat("MAT_CRIMSON_DARK", (0.32, 0.05, 0.06)),
        "brass": make_mat("MAT_BRASS", (0.84, 0.65, 0.24)),
        "brass_dark": make_mat("MAT_BRASS_DARK", (0.62, 0.45, 0.16)),
        "vinyl": make_mat("MAT_VINYL", (0.07, 0.07, 0.08)),
        "label_red": make_mat("MAT_LABEL_RED", (0.68, 0.16, 0.14)),
        "felt_green": make_mat("MAT_FELT_GREEN", (0.10, 0.36, 0.20)),
        "ivory": make_mat("MAT_IVORY", (0.93, 0.90, 0.80)),
        "jade": make_mat("MAT_JADE", (0.16, 0.56, 0.34)),
        "glass": make_mat("MAT_GLASS", (0.72, 0.86, 0.90)),
        "amber_drink": make_mat("MAT_AMBER", (0.82, 0.54, 0.18)),
        "cream_dial": make_mat("MAT_CREAM_DIAL", (0.90, 0.86, 0.74)),
        "emit_main": make_mat("EMIT_MAIN", (1.0, 0.76, 0.34), emit=True),
    }


def smooth(obj, flag=False):
    if obj.type == "MESH":
        for p in obj.data.polygons:
            p.use_smooth = flag
    return obj


def add_box(name, loc, scale, mat, bevel=0.012, rot=(0, 0, 0)):
    bpy.ops.mesh.primitive_cube_add(size=1.0, location=loc, rotation=rot)
    o = bpy.context.active_object
    o.name = name
    o.scale = scale
    bpy.ops.object.transform_apply(scale=True)
    if bevel > 0:
        m = o.modifiers.new("Bevel", "BEVEL")
        m.width = bevel
        m.segments = 1
    o.data.materials.append(mat)
    return smooth(o, False)


def add_cyl(name, loc, radius, depth, mat, verts=16, rot=(0, 0, 0)):
    bpy.ops.mesh.primitive_cylinder_add(vertices=verts, radius=radius, depth=depth, location=loc, rotation=rot)
    o = bpy.context.active_object
    o.name = name
    o.data.materials.append(mat)
    return smooth(o, True)


def add_cone(name, loc, r1, r2, depth, mat, verts=18, rot=(0, 0, 0)):
    bpy.ops.mesh.primitive_cone_add(vertices=verts, radius1=r1, radius2=r2, depth=depth, location=loc, rotation=rot)
    o = bpy.context.active_object
    o.name = name
    o.data.materials.append(mat)
    return smooth(o, True)


def add_sphere(name, loc, scale, mat, segs=12, rings=8):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=segs, ring_count=rings, radius=1.0, location=loc)
    o = bpy.context.active_object
    o.name = name
    o.scale = scale
    bpy.ops.object.transform_apply(scale=True)
    o.data.materials.append(mat)
    return smooth(o, True)


def export_prop(name):
    out_obj = os.path.join(OUT_DIR, f"{name}.obj")
    bpy.ops.wm.obj_export(
        filepath=out_obj,
        export_triangulated_mesh=True,
        export_normals=True,
        export_uv=False,
        export_materials=True,
        apply_modifiers=True,
        forward_axis="NEGATIVE_Z",
        up_axis="Y",
    )
    print(f"EXPORTED LEGACY UPGRADE {name}.obj")


# =============================================================================
# 1. HOTEL CHESTERFIELD SOFA (3W x 1D x 1H, X in [-0.46 .. 2.46])
# =============================================================================
def build_chesterfield():
    reset_scene()
    M = mats()
    # Center X = 1.0, Y in [-0.42 .. +0.42], Z in [0 .. 0.94]
    # 6 turned mahogany bun feet
    for fx in (-0.34, 1.00, 2.34):
        for fy in (-0.32, 0.32):
            add_sphere("Foot", (fx, fy, 0.06), (0.065, 0.065, 0.06), M["mahogany"], segs=10, rings=6)
    # Lower carved mahogany plinth & velvet base apron
    add_box("Plinth", (1.00, 0.0, 0.14), (2.78, 0.78, 0.06), M["mahogany"], bevel=0.01)
    add_box("BaseFrame", (1.00, 0.0, 0.25), (2.74, 0.76, 0.18), M["crimson_dark"], bevel=0.02)
    # 3 plush rounded velvet seat cushions
    for cx in (0.14, 1.00, 1.86):
        add_box("Cushion", (cx, 0.05, 0.42), (0.82, 0.66, 0.18), M["crimson"], bevel=0.045)
    # Thick tufted backrest + rolled top crest
    add_box("Backrest", (1.00, -0.30, 0.62), (2.76, 0.22, 0.56), M["crimson"], bevel=0.03)
    add_cyl("BackRoll", (1.00, -0.30, 0.88), 0.125, 2.84, M["crimson"], verts=16, rot=(0, math.pi / 2, 0))
    # Rolled Chesterfield armrests (left & right)
    for ax in (-0.34, 2.34):
        add_box("ArmBase", (ax, 0.02, 0.48), (0.24, 0.78, 0.42), M["crimson"], bevel=0.025)
        add_cyl("ArmRoll", (ax, 0.02, 0.68), 0.14, 0.82, M["crimson"], verts=16, rot=(math.pi / 2, 0, 0))
        # Brass nailhead trim ring on front of rolled arm
        add_cyl("NailTrim", (ax, 0.432, 0.68), 0.11, 0.012, M["brass"], verts=14, rot=(math.pi / 2, 0, 0))
    # Brass diamond-tufted buttons across backrest
    for i in range(9):
        bx = -0.10 + i * 0.275
        for bz in (0.56, 0.72):
            off = 0.13 if bz > 0.65 else 0.0
            if bx + off <= 2.12:
                add_sphere("TuftBtn", (bx + off, -0.185, bz), (0.018, 0.012, 0.018), M["brass"], segs=8, rings=6)
    export_prop("hotel_chesterfield")


# =============================================================================
# 2. HOTEL GRANDFATHER CLOCK (1W x 1D x 2H, X in [-0.42..0.42], Z in [0..1.98])
# =============================================================================
def build_grandfather_clock():
    reset_scene()
    M = mats()
    # Stepped mahogany plinth base
    add_box("PlinthLow", (0.0, -0.02, 0.06), (0.76, 0.56, 0.12), M["mahogany"], bevel=0.012)
    add_box("PlinthMid", (0.0, -0.02, 0.26), (0.68, 0.48, 0.30), M["mahogany"], bevel=0.012)
    # Recessed waist trunk with glass-framed pendulum cavity
    add_box("TrunkBack", (0.0, -0.14, 0.84), (0.56, 0.20, 0.90), M["mahogany"], bevel=0.01)
    for sx in (-0.24, 0.24):
        add_box("TrunkSide", (sx, 0.02, 0.84), (0.08, 0.40, 0.90), M["mahogany"], bevel=0.008)
    # Brass pendulum rod, gleaming bob & twin weights inside waist
    add_cyl("PendulumRod", (0.0, 0.04, 0.86), 0.01, 0.68, M["brass"], verts=8)
    add_cyl("PendulumBob", (0.0, 0.04, 0.52), 0.09, 0.03, M["brass"], verts=16, rot=(math.pi / 2, 0, 0))
    for wx in (-0.11, 0.11):
        add_cyl("Weight", (wx, 0.00, 0.72), 0.032, 0.24, M["brass_dark"], verts=10)
    # Clock hood & glowing vintage dial
    add_box("HoodBody", (0.0, -0.02, 1.50), (0.68, 0.48, 0.46), M["mahogany"], bevel=0.012)
    add_cyl("DialRim", (0.0, 0.22, 1.50), 0.21, 0.03, M["brass"], verts=20, rot=(math.pi / 2, 0, 0))
    add_cyl("DialFace", (0.0, 0.232, 1.50), 0.185, 0.015, M["emit_main"], verts=20, rot=(math.pi / 2, 0, 0))
    # Clock hands (frozen at 11:55)
    add_box("HourHand", (-0.02, 0.245, 1.54), (0.016, 0.01, 0.10), M["vinyl"], bevel=0.0, rot=(0, 0.35, 0))
    add_box("MinHand", (-0.04, 0.247, 1.56), (0.012, 0.01, 0.15), M["vinyl"], bevel=0.0, rot=(0, 0.55, 0))
    # Stepped swan-neck crown molding + central brass finial
    add_box("CrownBase", (0.0, -0.02, 1.76), (0.76, 0.54, 0.07), M["mahogany"], bevel=0.012)
    add_box("CrownTop", (0.0, -0.02, 1.84), (0.56, 0.44, 0.09), M["mahogany"], bevel=0.012)
    add_cyl("FinialStem", (0.0, -0.02, 1.91), 0.025, 0.08, M["brass"], verts=10)
    add_sphere("FinialOrb", (0.0, -0.02, 1.95), (0.045, 0.045, 0.055), M["brass"], segs=10, rings=8)
    export_prop("hotel_grandfather_clock")


# =============================================================================
# 3. HOTEL ANTIQUE PHONOGRAPH (1W x 1D x 1H, true flared brass horn!)
# =============================================================================
def build_phonograph():
    reset_scene()
    M = mats()
    # Ornate mahogany base box
    add_box("BaseFeet", (0.0, 0.0, 0.03), (0.58, 0.58, 0.06), M["mahogany"], bevel=0.01)
    add_box("Cabinet", (0.0, 0.0, 0.19), (0.52, 0.52, 0.28), M["walnut"], bevel=0.014)
    add_box("TopRim", (0.0, 0.0, 0.34), (0.56, 0.56, 0.04), M["mahogany"], bevel=0.01)
    # Side brass winding crank
    add_cyl("CrankShaft", (0.31, 0.0, 0.20), 0.014, 0.12, M["brass"], verts=8, rot=(0, math.pi / 2, 0))
    add_cyl("CrankHandle", (0.37, 0.04, 0.16), 0.018, 0.10, M["mahogany"], verts=8, rot=(0, math.pi / 2, 0))
    # Brass turntable platter + black vinyl record + red center label
    add_cyl("Platter", (0.0, 0.02, 0.37), 0.21, 0.025, M["brass_dark"], verts=20)
    add_cyl("Vinyl", (0.0, 0.02, 0.388), 0.195, 0.012, M["vinyl"], verts=22)
    add_cyl("Label", (0.0, 0.02, 0.396), 0.065, 0.008, M["label_red"], verts=16)
    add_cyl("Spindle", (0.0, 0.02, 0.415), 0.01, 0.04, M["brass"], verts=8)
    # Rear brass horn bracket & curved tonearm
    add_cyl("HornPost", (0.0, -0.20, 0.50), 0.026, 0.30, M["brass"], verts=10)
    add_cyl("ToneArm", (0.05, -0.06, 0.43), 0.012, 0.26, M["brass"], verts=8, rot=(1.35, 0, -0.35))
    # Flared 3-stage morning-glory brass gramophone horn!
    add_cone("HornNeck", (0.0, -0.14, 0.62), 0.028, 0.075, 0.18, M["brass_dark"], verts=16, rot=(0.95, 0, 0))
    add_cone("HornMid", (0.0, -0.01, 0.72), 0.075, 0.155, 0.22, M["brass"], verts=18, rot=(1.10, 0, 0))
    add_cone("HornBell", (0.0, 0.14, 0.80), 0.155, 0.275, 0.16, M["brass"], verts=20, rot=(1.18, 0, 0))
    export_prop("hotel_phonograph")


# =============================================================================
# 4. BEVERLY ROOM UNFINISHED MAHJONG TABLE (1W x 1D x 1H)
# =============================================================================
def build_mahjong_table():
    reset_scene()
    M = mats()
    # 4 carved mahogany legs
    for lx in (-0.38, 0.38):
        for ly in (-0.38, 0.38):
            add_cyl("Leg", (lx, ly, 0.38), 0.04, 0.76, M["mahogany"], verts=10)
            add_sphere("Foot", (lx, ly, 0.04), (0.052, 0.052, 0.04), M["brass_dark"], segs=8, rings=6)
    # Mahogany apron & tabletop frame
    add_box("Apron", (0.0, 0.0, 0.70), (0.86, 0.86, 0.10), M["mahogany"], bevel=0.01)
    add_box("TableFrame", (0.0, 0.0, 0.78), (0.94, 0.94, 0.06), M["mahogany"], bevel=0.012)
    # Recessed emerald green baize felt surface
    add_box("Felt", (0.0, 0.0, 0.805), (0.78, 0.78, 0.025), M["felt_green"], bevel=0.004)
    # 4 walls of Mahjong tiles (ivory tops + jade green backs — unfinished game!)
    for side in range(4):
        for k in range(6):
            off = -0.18 + k * 0.072
            if side == 0:
                tx, ty, sx, sy = off, 0.26, 0.055, 0.038
            elif side == 1:
                tx, ty, sx, sy = off, -0.26, 0.055, 0.038
            elif side == 2:
                tx, ty, sx, sy = 0.26, off, 0.038, 0.055
            else:
                tx, ty, sx, sy = -0.26, off, 0.038, 0.055
            add_box("TileBase", (tx, ty, 0.832), (sx, sy, 0.022), M["jade"], bevel=0.003)
            add_box("TileTop", (tx, ty, 0.848), (sx, sy, 0.014), M["ivory"], bevel=0.003)
    # Scattered played tiles in center
    for px, py, rotz in ((-0.08, 0.05, 0.3), (0.06, -0.04, -0.5), (0.01, 0.09, 1.1), (-0.05, -0.09, 0.7)):
        add_box("MidTile", (px, py, 0.832), (0.048, 0.034, 0.022), M["ivory"], bevel=0.003, rot=(0, 0, rotz))
    # 2 vintage crystal coupe cocktail glasses at opposite corners
    for gx, gy in ((-0.36, 0.36), (0.36, -0.36)):
        add_cyl("GlassFoot", (gx, gy, 0.82), 0.042, 0.012, M["glass"], verts=12)
        add_cyl("GlassStem", (gx, gy, 0.865), 0.01, 0.08, M["glass"], verts=8)
        add_cone("GlassBowl", (gx, gy, 0.925), 0.015, 0.055, 0.055, M["glass"], verts=14)
        add_cyl("Drink", (gx, gy, 0.935), 0.045, 0.02, M["amber_drink"], verts=12)
    export_prop("beverly_mahjong_table")


def main():
    build_chesterfield()
    build_grandfather_clock()
    build_phonograph()
    build_mahjong_table()
    print("ALL 4 LEGACY LEVEL 5 ICONIC PROPS UPGRADED TO BLENDER 3D.")


if __name__ == "__main__":
    main()
