"""Headless Blender generator for 9 detailed 1920s-1930s Level 5 hotel props.

Exports triangulated .obj + .mtl to:
  src/main/resources/assets/noclip_backrooms/models/blender_props/

Coordinate convention (Blender -> OBJ forward='-Z', up='Y' -> Minecraft World):
  - Master block (part=0) bottom-center = (0, 0, 0).
  - Multi-block (W wide x D deep x H tall) when facing NORTH (-Z front):
      * X: [-0.5 .. W - 0.5]  (extends +X right)
      * Y: [-(D - 0.5) .. +0.5] (front looks +Y -> MC -Z NORTH; depth extends -Y -> MC +Z)
      * Z: [0.0 .. H]

Run with:
  "C:\\Program Files (x86)\\Steam\\steamapps\\common\\Blender\\blender.exe" -b --python tools/blender_level5_hotel_props.py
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
        bsdf.inputs["Emission Strength"].default_value = 3.2
    return m


def mats():
    return {
        "mahogany": make_mat("MAT_MAHOGANY", (0.30, 0.14, 0.08)),
        "oak": make_mat("MAT_OAK", (0.58, 0.42, 0.24)),
        "maple": make_mat("MAT_MAPLE", (0.76, 0.60, 0.38)),
        "brass": make_mat("MAT_BRASS", (0.82, 0.64, 0.24)),
        "copper": make_mat("MAT_COPPER", (0.78, 0.38, 0.18)),
        "cast_iron": make_mat("MAT_CAST_IRON", (0.14, 0.15, 0.17)),
        "steel": make_mat("MAT_STEEL", (0.64, 0.67, 0.71)),
        "silver": make_mat("MAT_SILVER", (0.82, 0.84, 0.86)),
        "porcelain": make_mat("MAT_PORCELAIN", (0.92, 0.91, 0.87)),
        "marble": make_mat("MAT_MARBLE", (0.88, 0.87, 0.84)),
        "linen": make_mat("MAT_LINEN", (0.90, 0.88, 0.83)),
        "towel_cream": make_mat("MAT_TOWEL_CREAM", (0.82, 0.78, 0.68)),
        "towel_green": make_mat("MAT_TOWEL_GREEN", (0.18, 0.44, 0.32)),
        "canvas": make_mat("MAT_CANVAS", (0.68, 0.62, 0.48)),
        "rubber": make_mat("MAT_RUBBER", (0.10, 0.10, 0.11)),
        "enamel_cream": make_mat("MAT_ENAMEL_CREAM", (0.85, 0.82, 0.74)),
        "red_cord": make_mat("MAT_RED_CORD", (0.68, 0.16, 0.15)),
        "bottle_blue": make_mat("MAT_BOTTLE_BLUE", (0.24, 0.52, 0.68)),
        "bottle_amber": make_mat("MAT_BOTTLE_AMBER", (0.62, 0.36, 0.12)),
        "rope": make_mat("MAT_ROPE", (0.66, 0.54, 0.34)),
        "emit_main": make_mat("EMIT_MAIN", (1.0, 0.68, 0.24), emit=True),
        "emit_alt": make_mat("EMIT_ALT", (0.28, 0.88, 0.44), emit=True),
        "emit_hot": make_mat("EMIT_HOT", (1.0, 0.38, 0.12), emit=True),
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


def add_sphere(name, loc, scale, mat, segs=14, rings=10):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=segs, ring_count=rings, radius=1.0, location=loc)
    o = bpy.context.active_object
    o.name = name
    o.scale = scale
    bpy.ops.object.transform_apply(scale=True)
    o.data.materials.append(mat)
    return smooth(o, True)


def add_torus(name, loc, maj, minr, mat, rot=(0, 0, 0), maj_seg=18, min_seg=8):
    bpy.ops.mesh.primitive_torus_add(
        major_segments=maj_seg, minor_segments=min_seg,
        major_radius=maj, minor_radius=minr, location=loc, rotation=rot,
    )
    o = bpy.context.active_object
    o.name = name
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
    print(f"EXPORTED PROP {name}.obj")


# =============================================================================
# 1. HOTEL HOUSEKEEPING CART (1W x 2D x 2H)
# =============================================================================
def build_housekeeping_cart():
    reset_scene()
    M = mats()
    # Center Y = -0.5 (spans Y in [-1.42 .. +0.42], X in [-0.38 .. +0.38])
    # 4 rubber wheels + brass forks
    for wx in (-0.30, 0.30):
        for wy in (-1.22, 0.22):
            add_cyl("Wheel", (wx, wy, 0.08), 0.075, 0.045, M["rubber"], verts=14, rot=(0, math.pi / 2, 0))
            add_box("Fork", (wx, wy, 0.13), (0.06, 0.07, 0.08), M["brass"], bevel=0.004)
    # Mahogany base & bumper
    add_box("Base", (0.0, -0.50, 0.19), (0.72, 1.56, 0.06), M["mahogany"], bevel=0.012)
    add_box("Bumper", (0.0, -0.50, 0.19), (0.76, 1.60, 0.03), M["rubber"], bevel=0.008)
    # Main cabinet body (center section Y in [-1.05 .. +0.18])
    add_box("BackPanel", (-0.33, -0.44, 0.68), (0.04, 1.18, 0.94), M["mahogany"], bevel=0.006)
    add_box("EndFront", (0.0, 0.15, 0.68), (0.68, 0.04, 0.94), M["mahogany"], bevel=0.006)
    add_box("EndRear", (0.0, -1.03, 0.68), (0.68, 0.04, 0.94), M["mahogany"], bevel=0.006)
    # 3 shelves
    for sz in (0.50, 0.82, 1.14):
        add_box("Shelf", (0.0, -0.44, sz), (0.66, 1.16, 0.035), M["mahogany"], bevel=0.006)
    # 4 brass corner posts + finials
    for px in (-0.33, 0.33):
        for py in (-1.03, 0.15):
            add_cyl("Post", (px, py, 0.72), 0.022, 1.06, M["brass"], verts=10)
            add_sphere("Finial", (px, py, 1.27), (0.035, 0.035, 0.035), M["brass"], segs=10, rings=8)
    # Top brass gallery rails
    add_cyl("RailL", (-0.33, -0.44, 1.24), 0.012, 1.18, M["brass"], verts=8, rot=(math.pi / 2, 0, 0))
    add_cyl("RailR", (0.33, -0.44, 1.24), 0.012, 1.18, M["brass"], verts=8, rot=(math.pi / 2, 0, 0))
    add_cyl("RailF", (0.0, 0.15, 1.24), 0.012, 0.66, M["brass"], verts=8, rot=(0, math.pi / 2, 0))
    # Front brass push handle (at +Y)
    add_cyl("PushBar", (0.0, 0.36, 1.06), 0.018, 0.62, M["brass"], verts=10, rot=(0, math.pi / 2, 0))
    for px in (-0.28, 0.28):
        add_cyl("PushArm", (px, 0.25, 1.06), 0.014, 0.22, M["brass"], verts=8, rot=(math.pi / 2, 0, 0))
    # Hanging canvas laundry bag on rear (-Y)
    add_box("BagFrame", (0.0, -1.24, 1.08), (0.58, 0.38, 0.03), M["brass"], bevel=0.004)
    add_box("LaundryBag", (0.0, -1.24, 0.68), (0.52, 0.34, 0.78), M["canvas"], bevel=0.04)
    # Stacks of crisp white folded sheets & towels on shelves
    for sy in (-0.82, -0.44, -0.06):
        for k in range(3):
            add_box("SheetLow", (0.02, sy, 0.26 + k * 0.065), (0.52, 0.30, 0.055), M["linen"], bevel=0.012)
        for k in range(3):
            mat_t = M["towel_green"] if (sy > -0.2 and k == 2) else M["towel_cream"]
            add_box("TowelMid", (0.02, sy, 0.56 + k * 0.065), (0.50, 0.28, 0.055), mat_t, bevel=0.012)
        for k in range(2):
            add_box("LinenTop", (0.02, sy, 0.88 + k * 0.075), (0.50, 0.28, 0.065), M["linen"], bevel=0.014)
    # Cleaning bottles & caddy on top tray
    add_cyl("Bottle1", (-0.14, -0.10, 1.26), 0.045, 0.20, M["bottle_blue"], verts=10)
    add_cyl("Bottle2", (0.0, -0.18, 1.25), 0.04, 0.18, M["bottle_amber"], verts=10)
    add_cyl("Bottle3", (0.14, -0.08, 1.24), 0.038, 0.16, M["linen"], verts=10)
    add_box("AmenityTray", (0.0, -0.68, 1.20), (0.46, 0.44, 0.08), M["oak"], bevel=0.008)
    export_prop("hotel_housekeeping_cart")


# =============================================================================
# 2. HOTEL LINEN SHELF (2W x 1D x 2H)
# =============================================================================
def build_linen_shelf():
    reset_scene()
    M = mats()
    # Center X = 0.5 (spans X in [-0.46 .. +1.46]), Y in [-0.40 .. +0.40], Z in [0 .. 1.94]
    add_box("Plinth", (0.50, 0.0, 0.06), (1.90, 0.76, 0.12), M["mahogany"], bevel=0.01)
    add_box("BackWall", (0.50, -0.36, 0.98), (1.88, 0.04, 1.84), M["mahogany"], bevel=0.006)
    for sx in (-0.43, 0.50, 1.43):
        add_box("SidePanel", (sx, 0.0, 0.98), (0.05, 0.76, 1.84), M["mahogany"], bevel=0.008)
    add_box("Crown", (0.50, 0.02, 1.91), (1.96, 0.82, 0.07), M["mahogany"], bevel=0.012)
    # 4 shelves + brass label plates
    shelf_zs = (0.14, 0.58, 1.02, 1.46)
    for sz in shelf_zs:
        add_box("Shelf", (0.50, 0.0, sz), (1.84, 0.72, 0.04), M["mahogany"], bevel=0.006)
        for lx in (0.04, 0.96):
            add_box("Label", (lx, 0.365, sz), (0.20, 0.015, 0.03), M["brass"], bevel=0.002)
    # Shelf 1: thick folded bedsheet stacks
    for bx in (-0.18, 0.22, 0.76, 1.16):
        for k in range(4):
            add_box("Sheet", (bx, 0.02, 0.20 + k * 0.075), (0.34, 0.56, 0.065), M["linen"], bevel=0.014)
    # Shelf 2: cream & emerald folded towels
    for bx in (-0.18, 0.22, 0.76):
        for k in range(4):
            mat_t = M["towel_green"] if (k % 2 == 1 and bx > 0.5) else M["towel_cream"]
            add_box("Towel", (bx, 0.02, 0.64 + k * 0.07), (0.34, 0.54, 0.06), mat_t, bevel=0.014)
    # Rolled bath towels on right bay
    for r in range(3):
        for c in range(3 - r):
            add_cyl("RolledTowel", (1.02 + c * 0.13 + r * 0.065, 0.02, 0.66 + r * 0.11),
                    0.058, 0.52, M["linen"], verts=12, rot=(math.pi / 2, 0, 0))
    # Shelf 3: spare pillows
    for px in (-0.16, 0.20, 0.76, 1.14):
        for k in range(2):
            add_sphere("Pillow", (px, 0.02, 1.12 + k * 0.15), (0.17, 0.26, 0.075), M["linen"], segs=12, rings=8)
    # Shelf 4: wicker basket + extra linen rolls
    add_box("Basket", (0.04, 0.02, 1.62), (0.56, 0.52, 0.26), M["oak"], bevel=0.018)
    for bx in (0.76, 1.16):
        for k in range(3):
            add_box("TopSheet", (bx, 0.02, 1.52 + k * 0.08), (0.34, 0.54, 0.07), M["towel_cream"], bevel=0.014)
    export_prop("hotel_linen_shelf")


# =============================================================================
# 3. HOTEL COMMERCIAL KITCHEN STOVE (2W x 1D x 2H)
# =============================================================================
def build_kitchen_stove():
    reset_scene()
    M = mats()
    # Center X = 0.5, Y in [-0.44 .. +0.44], Z in [0 .. 1.68]
    # 4 heavy cast-iron legs
    for lx in (-0.38, 1.38):
        for ly in (-0.34, 0.34):
            add_cyl("Leg", (lx, ly, 0.08), 0.055, 0.16, M["cast_iron"], verts=10)
    # Main cast-iron range body
    add_box("Body", (0.50, 0.0, 0.52), (1.92, 0.84, 0.76), M["cast_iron"], bevel=0.016)
    # 2 recessed oven doors + brass handles + temp dials
    for ox in (0.04, 0.96):
        add_box("OvenDoor", (ox, 0.42, 0.48), (0.78, 0.04, 0.50), M["cast_iron"], bevel=0.012)
        add_box("OvenTrim", (ox, 0.442, 0.48), (0.72, 0.015, 0.44), M["steel"], bevel=0.004)
        add_cyl("OvenHandle", (ox, 0.47, 0.66), 0.018, 0.54, M["brass"], verts=10, rot=(0, math.pi / 2, 0))
        add_cyl("TempDial", (ox, 0.45, 0.52), 0.05, 0.02, M["brass"], verts=12, rot=(math.pi / 2, 0, 0))
        # Subtle warm oven ember vent slit
        add_box("EmberSlit", (ox, 0.446, 0.28), (0.36, 0.01, 0.03), M["emit_hot"], bevel=0.0)
    # Brass front rail & 6 burner control knobs
    add_cyl("FrontRail", (0.50, 0.47, 0.84), 0.016, 1.88, M["brass"], verts=10, rot=(0, math.pi / 2, 0))
    for i in range(6):
        kx = -0.26 + i * 0.304
        add_cyl("Knob", (kx, 0.44, 0.84), 0.028, 0.04, M["brass"], verts=10, rot=(math.pi / 2, 0, 0))
    # 6 burner grates on cooktop (Z = 0.91)
    for bx in (-0.12, 0.50, 1.12):
        for by in (-0.18, 0.18):
            add_torus("Burner", (bx, by, 0.92), 0.13, 0.016, M["cast_iron"], maj_seg=14, min_seg=6)
    # Copper stockpot with brass handles on left rear burner
    add_cyl("CopperPot", (-0.12, -0.14, 1.07), 0.19, 0.28, M["copper"], verts=16)
    add_cyl("PotLid", (-0.12, -0.14, 1.22), 0.195, 0.025, M["copper"], verts=16)
    add_torus("LidHandle", (-0.12, -0.14, 1.25), 0.045, 0.012, M["brass"], rot=(math.pi / 2, 0, 0), maj_seg=12)
    # Cast-iron skillet on right front burner
    add_cyl("Skillet", (1.12, 0.16, 0.955), 0.17, 0.055, M["cast_iron"], verts=16)
    add_box("SkilletHandle", (1.12, 0.42, 0.96), (0.04, 0.28, 0.02), M["cast_iron"], bevel=0.004)
    # High splashback + overhead warming shelf
    add_box("Splashback", (0.50, -0.39, 1.30), (1.92, 0.06, 0.80), M["steel"], bevel=0.008)
    add_box("WarmingShelf", (0.50, -0.24, 1.66), (1.92, 0.34, 0.05), M["steel"], bevel=0.008)
    for sx in (-0.40, 1.40):
        add_cyl("ShelfPipe", (sx, -0.36, 1.28), 0.025, 0.76, M["brass"], verts=10)
    export_prop("hotel_kitchen_stove")


# =============================================================================
# 4. HOTEL KITCHEN PREP ISLAND (2W x 1D x 1H)
# =============================================================================
def build_prep_island():
    reset_scene()
    M = mats()
    # Center X = 0.5, Y in [-0.44 .. +0.44], Z in [0 .. 0.98]
    # 4 steel legs + lower pot rack
    for lx in (-0.40, 1.40):
        for ly in (-0.36, 0.36):
            add_cyl("Leg", (lx, ly, 0.44), 0.032, 0.88, M["steel"], verts=10)
    add_box("LowerShelf", (0.50, 0.0, 0.24), (1.82, 0.74, 0.04), M["steel"], bevel=0.006)
    add_box("Apron", (0.50, 0.0, 0.80), (1.84, 0.76, 0.12), M["steel"], bevel=0.008)
    # Thick maple butcher-block top
    add_box("ButcherTop", (0.50, 0.0, 0.91), (1.94, 0.86, 0.09), M["maple"], bevel=0.012)
    # Stacked bowls & copper pan on lower shelf
    add_cyl("MetalBowl1", (0.05, 0.0, 0.32), 0.18, 0.12, M["silver"], verts=14)
    add_cyl("MetalBowl2", (0.05, 0.0, 0.39), 0.15, 0.09, M["silver"], verts=14)
    add_cyl("LowerPan", (0.98, 0.02, 0.32), 0.20, 0.12, M["copper"], verts=14)
    # Cutting board + chef knife on left side of top
    add_box("CuttingBoard", (-0.02, 0.04, 0.975), (0.52, 0.38, 0.035), M["oak"], bevel=0.006)
    add_box("KnifeBlade", (0.02, 0.04, 1.00), (0.24, 0.055, 0.008), M["silver"], bevel=0.002, rot=(0, 0, 0.25))
    add_box("KnifeHandle", (-0.14, 0.00, 1.005), (0.11, 0.03, 0.022), M["mahogany"], bevel=0.004, rot=(0, 0, 0.25))
    # Gleaming silver domed cloche on platter on right side
    add_cyl("Platter", (0.96, 0.0, 0.965), 0.24, 0.02, M["silver"], verts=18)
    add_sphere("ClocheDome", (0.96, 0.0, 0.97), (0.20, 0.20, 0.18), M["silver"], segs=16, rings=10)
    add_sphere("ClocheKnob", (0.96, 0.0, 1.16), (0.032, 0.032, 0.032), M["brass"], segs=10, rings=8)
    export_prop("hotel_prep_island")


# =============================================================================
# 5. HOTEL DUMBWAITER (1W x 1D x 2H)
# =============================================================================
def build_dumbwaiter():
    reset_scene()
    M = mats()
    # Recessed mahogany shaft frame (X in [-0.48..0.48], Y in [-0.46..0.46], Z in [0..1.98])
    add_box("BackWall", (0.0, -0.44, 0.99), (0.96, 0.06, 1.98), M["mahogany"], bevel=0.006)
    add_box("SideL", (-0.44, 0.0, 0.99), (0.08, 0.92, 1.98), M["mahogany"], bevel=0.008)
    add_box("SideR", (0.44, 0.0, 0.99), (0.08, 0.92, 1.98), M["mahogany"], bevel=0.008)
    add_box("LowerPanel", (0.0, 0.42, 0.42), (0.86, 0.08, 0.84), M["mahogany"], bevel=0.01)
    add_box("Sill", (0.0, 0.45, 0.85), (0.98, 0.14, 0.05), M["mahogany"], bevel=0.01)
    add_box("Header", (0.0, 0.42, 1.84), (0.98, 0.12, 0.26), M["mahogany"], bevel=0.01)
    # Half-raised brass-trimmed sliding hatch
    add_box("Hatch", (0.0, 0.41, 1.56), (0.80, 0.04, 0.34), M["oak"], bevel=0.008)
    add_cyl("HatchHandle", (0.0, 0.445, 1.43), 0.014, 0.24, M["brass"], verts=10, rot=(0, math.pi / 2, 0))
    # Interior wooden lift car + silver serving tray
    add_box("CarFloor", (0.0, -0.02, 0.88), (0.76, 0.74, 0.04), M["oak"], bevel=0.006)
    add_cyl("Tray", (0.0, 0.02, 0.915), 0.22, 0.02, M["silver"], verts=16)
    add_sphere("TrayCloche", (0.0, 0.02, 0.92), (0.17, 0.17, 0.14), M["silver"], segs=14, rings=8)
    # Pulley & rope inside top shaft
    add_cyl("Pulley", (0.0, -0.10, 1.66), 0.10, 0.04, M["cast_iron"], verts=14, rot=(0, math.pi / 2, 0))
    add_cyl("Rope", (0.0, -0.10, 1.32), 0.015, 0.72, M["rope"], verts=8)
    # Brass floor indicator dial + glowing call light on header
    add_cyl("Dial", (0.0, 0.485, 1.84), 0.09, 0.02, M["brass"], verts=14, rot=(math.pi / 2, 0, 0))
    add_box("CallPlate", (0.34, 0.485, 1.10), (0.08, 0.02, 0.14), M["brass"], bevel=0.004)
    add_sphere("CallLight", (0.34, 0.50, 1.13), (0.022, 0.015, 0.022), M["emit_main"], segs=8, rings=6)
    export_prop("hotel_dumbwaiter")


# =============================================================================
# 6. HOTEL VINTAGE ROTARY WASHER (2W x 1D x 2H)
# =============================================================================
def build_vintage_washer():
    reset_scene()
    M = mats()
    # Center X = 0.5, Y in [-0.42 .. +0.42], Z in [0 .. 1.42]
    # Heavy cast-iron A-frame end stands
    for sx in (-0.34, 1.34):
        add_box("StandBase", (sx, 0.0, 0.06), (0.12, 0.78, 0.12), M["cast_iron"], bevel=0.01)
        add_box("StandPostF", (sx, 0.24, 0.42), (0.10, 0.10, 0.68), M["cast_iron"], bevel=0.008)
        add_box("StandPostB", (sx, -0.24, 0.42), (0.10, 0.10, 0.68), M["cast_iron"], bevel=0.008)
    # Large horizontal cylindrical drum
    add_cyl("Drum", (0.50, 0.0, 0.66), 0.38, 1.56, M["enamel_cream"], verts=20, rot=(0, math.pi / 2, 0))
    # Brass reinforcing bands around drum
    for bx in (-0.22, 0.18, 0.82, 1.22):
        add_cyl("Band", (bx, 0.0, 0.66), 0.392, 0.045, M["brass"], verts=20, rot=(0, math.pi / 2, 0))
    # Front loading hatch + brass latch bar
    add_box("DrumDoor", (0.50, 0.37, 0.72), (0.62, 0.05, 0.28), M["steel"], bevel=0.01)
    add_cyl("Latch", (0.50, 0.41, 0.72), 0.016, 0.46, M["brass"], verts=10, rot=(0, math.pi / 2, 0))
    # Top-mounted double rubber wringer rollers + hand crank
    for wx in (0.10, 0.90):
        add_box("WringerPost", (wx, 0.0, 1.18), (0.07, 0.12, 0.36), M["cast_iron"], bevel=0.008)
    add_cyl("RollerLow", (0.50, 0.0, 1.14), 0.065, 0.76, M["rubber"], verts=14, rot=(0, math.pi / 2, 0))
    add_cyl("RollerTop", (0.50, 0.0, 1.27), 0.065, 0.76, M["rubber"], verts=14, rot=(0, math.pi / 2, 0))
    add_box("WringerTop", (0.50, 0.0, 1.36), (0.86, 0.10, 0.05), M["brass"], bevel=0.006)
    # Side flywheel & pressure gauge
    add_torus("Flywheel", (1.42, 0.0, 0.66), 0.24, 0.028, M["cast_iron"], rot=(0, math.pi / 2, 0), maj_seg=18)
    add_cyl("Gauge", (-0.34, 0.26, 0.96), 0.065, 0.03, M["brass"], verts=12, rot=(math.pi / 2, 0, 0))
    export_prop("hotel_vintage_washer")


# =============================================================================
# 7. HOTEL MARBLE VANITY SINK (1W x 1D x 1H)
# =============================================================================
def build_vanity_sink():
    reset_scene()
    M = mats()
    # Brass front legs & crossbar
    for lx in (-0.36, 0.36):
        add_cyl("BrassLeg", (lx, 0.30, 0.40), 0.022, 0.80, M["brass"], verts=10)
        add_cyl("SideBar", (lx, -0.04, 0.24), 0.014, 0.68, M["brass"], verts=8, rot=(math.pi / 2, 0, 0))
    add_cyl("FrontBar", (0.0, 0.30, 0.24), 0.015, 0.72, M["brass"], verts=8, rot=(0, math.pi / 2, 0))
    # Drain P-trap pipe under basin
    add_cyl("DrainPipe", (0.0, -0.02, 0.48), 0.032, 0.56, M["brass"], verts=10)
    # Marble slab & backsplash
    add_box("MarbleSlab", (0.0, -0.02, 0.82), (0.90, 0.76, 0.08), M["marble"], bevel=0.01)
    add_box("Backsplash", (0.0, -0.37, 0.96), (0.90, 0.06, 0.22), M["marble"], bevel=0.008)
    # Porcelain oval basin rim
    add_torus("BasinRim", (0.0, 0.02, 0.865), 0.22, 0.035, M["porcelain"], maj_seg=18, min_seg=8)
    add_cyl("BasinInner", (0.0, 0.02, 0.78), 0.21, 0.14, M["porcelain"], verts=16)
    # Brass gooseneck faucet + twin handles
    add_cyl("FaucetStem", (0.0, -0.24, 0.94), 0.02, 0.18, M["brass"], verts=10)
    add_torus("FaucetArc", (0.0, -0.17, 1.01), 0.07, 0.016, M["brass"], rot=(0, math.pi / 2, 0), maj_seg=14, min_seg=6)
    for hx in (-0.11, 0.11):
        add_cyl("TapBase", (hx, -0.24, 0.89), 0.018, 0.07, M["brass"], verts=10)
        add_box("TapCross", (hx, -0.24, 0.93), (0.07, 0.018, 0.018), M["brass"], bevel=0.002)
    # Draped hand towel on right side bar
    add_box("HandTowel", (0.38, 0.02, 0.56), (0.04, 0.26, 0.34), M["linen"], bevel=0.01)
    export_prop("hotel_vanity_sink")


# =============================================================================
# 8. HOTEL VINTAGE TOILET (1W x 1D x 1H)
# =============================================================================
def build_vintage_toilet():
    reset_scene()
    M = mats()
    # Porcelain pedestal base + curved bowl
    add_cyl("Base", (0.0, 0.02, 0.05), 0.19, 0.10, M["porcelain"], verts=16)
    add_cyl("Pedestal", (0.0, -0.02, 0.22), 0.13, 0.28, M["porcelain"], verts=14)
    add_sphere("Bowl", (0.0, 0.06, 0.38), (0.21, 0.25, 0.13), M["porcelain"], segs=16, rings=10)
    # Mahogany seat & closed lid
    add_torus("Seat", (0.0, 0.07, 0.48), 0.18, 0.032, M["mahogany"], maj_seg=16, min_seg=8)
    add_cyl("Lid", (0.0, 0.07, 0.515), 0.20, 0.03, M["mahogany"], verts=16)
    # Rear mahogany cistern tank + brass flush pipe & pull handle
    add_box("Tank", (0.0, -0.32, 0.82), (0.50, 0.24, 0.42), M["mahogany"], bevel=0.014)
    add_box("TankLid", (0.0, -0.32, 1.04), (0.54, 0.28, 0.04), M["mahogany"], bevel=0.008)
    add_cyl("FlushPipe", (0.0, -0.26, 0.56), 0.028, 0.34, M["brass"], verts=10)
    add_cyl("FlushChain", (0.28, -0.28, 0.72), 0.008, 0.32, M["brass"], verts=8)
    add_cyl("PullHandle", (0.28, -0.28, 0.54), 0.022, 0.07, M["porcelain"], verts=10)
    export_prop("hotel_vintage_toilet")


# =============================================================================
# 9. HOTEL 1930s CORD-PLUG TELEPHONE SWITCHBOARD (2W x 1D x 2H)
# =============================================================================
def build_switchboard():
    reset_scene()
    M = mats()
    # Center X = 0.5, Y in [-0.42 .. +0.42], Z in [0 .. 1.48]
    # Mahogany desk side pedestals & knee well
    for px in (-0.34, 1.34):
        add_box("Pedestal", (px, -0.02, 0.36), (0.24, 0.76, 0.72), M["mahogany"], bevel=0.012)
    add_box("BackPanel", (0.50, -0.36, 0.36), (1.76, 0.06, 0.72), M["mahogany"], bevel=0.008)
    # Sloped plug shelf desk top
    add_box("PlugShelf", (0.50, 0.04, 0.74), (1.92, 0.84, 0.08), M["mahogany"], bevel=0.012)
    # Tall vertical jack-field backboard
    add_box("JackBoard", (0.50, -0.22, 1.12), (1.88, 0.34, 0.68), M["mahogany"], bevel=0.012)
    add_box("JackFace", (0.50, -0.04, 1.12), (1.72, 0.03, 0.54), M["cast_iron"], bevel=0.004)
    # Glowing amber & green call indicator lamps across the jack field
    for i in range(8):
        lx = -0.24 + i * 0.21
        add_sphere("LampTop", (lx, -0.02, 1.28), (0.022, 0.016, 0.022),
                   M["emit_main"] if (i % 3 != 0) else M["emit_alt"], segs=8, rings=6)
        add_cyl("JackRow", (lx, -0.02, 1.10), 0.018, 0.03, M["brass"], verts=8, rot=(math.pi / 2, 0, 0))
        add_cyl("JackRow2", (lx, -0.02, 0.96), 0.018, 0.03, M["brass"], verts=8, rot=(math.pi / 2, 0, 0))
    # Patch cord plugs & draped red/dark cords on the plug shelf
    for i in range(6):
        cx = -0.18 + i * 0.27
        add_cyl("Plug", (cx, 0.16, 0.81), 0.015, 0.09, M["brass"], verts=8)
        cord_mat = M["red_cord"] if (i % 2 == 0) else M["towel_green"]
        add_cyl("Cord", (cx, 0.06, 0.94), 0.012, 0.32, cord_mat, verts=8, rot=(0.55, 0, 0))
    # Twin brass ringer bells on top & operator headset hook on right
    for bx in (0.36, 0.64):
        add_sphere("Bell", (bx, -0.16, 1.48), (0.075, 0.075, 0.055), M["brass"], segs=12, rings=8)
    add_cyl("HeadsetHook", (1.46, 0.06, 1.06), 0.012, 0.12, M["brass"], verts=8, rot=(0, math.pi / 2, 0))
    add_torus("HeadsetBand", (1.50, 0.06, 0.98), 0.075, 0.014, M["cast_iron"], rot=(0, math.pi / 2, 0), maj_seg=14)
    export_prop("hotel_switchboard")


def main():
    build_housekeeping_cart()
    build_linen_shelf()
    build_kitchen_stove()
    build_prep_island()
    build_dumbwaiter()
    build_vintage_washer()
    build_vanity_sink()
    build_vintage_toilet()
    build_switchboard()
    print("ALL 9 LEVEL 5 BLENDER HOTEL PROPS EXPORTED.")


if __name__ == "__main__":
    main()
