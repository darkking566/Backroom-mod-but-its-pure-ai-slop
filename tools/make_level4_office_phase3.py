"""Generates textures (with labPBR _n/_s), block models, blockstates, item defs, and base loot tables
for Level 4 Phase 3 realistic office spaces (manager office, server/wiring room, and janitor closet).

Run with miniconda3 python:
    & "$env:USERPROFILE/miniconda3/python.exe" tools/make_level4_office_phase3.py

Follows docs/6-畫面規範/風格規範.md:
- 128x128 for full-block architectural surfaces (office_raised_floor, office_utility_floor, office_executive_carpet)
- 64x64 for all furniture, electronics, utility gear, and signage
- All model box coordinates kept strictly within [0.0 .. 16.0] to prevent baking UV errors.
"""

import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

sys.dont_write_bytecode = True
TOOLS = Path(__file__).resolve().parent
ROOT = TOOLS.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
REALISTIC_TEX = ROOT / "src/main/resources/resourcepacks/realistic/assets/noclip_backrooms/textures/block/level4"
DATA = ROOT / "src/main/resources/data/noclip_backrooms"
TEXTURES = ASSETS / "textures/block/level4"
MODELS = ASSETS / "models/block/level4"
ITEM_MODELS = ASSETS / "models/item"
ITEMS_DEF = ASSETS / "items"
BLOCKSTATES = ASSETS / "blockstates"
LOOT = DATA / "loot_table/blocks"
NS = "noclip_backrooms:block/level4/"


def write_json(path: Path, obj: dict):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n", encoding="utf-8")


def fbm_noise(seed: int, size: int) -> np.ndarray:
    rng = np.random.default_rng(seed)
    fine = rng.normal(0.0, 1.0, (size, size)).astype(np.float32)
    mid_img = Image.fromarray(
        np.clip(rng.normal(0.5, 0.28, (max(4, size // 4), max(4, size // 4))) * 255, 0, 255).astype("uint8"), "L"
    )
    mid = np.asarray(
        mid_img.resize((size, size), Image.Resampling.BILINEAR).filter(ImageFilter.GaussianBlur(1.2)),
        dtype=np.float32,
    ) / 127.5 - 1.0
    coarse_img = Image.fromarray(
        np.clip(rng.normal(0.5, 0.30, (max(2, size // 8), max(2, size // 8))) * 255, 0, 255).astype("uint8"), "L"
    )
    coarse = np.asarray(
        coarse_img.resize((size, size), Image.Resampling.BILINEAR).filter(ImageFilter.GaussianBlur(2.4)),
        dtype=np.float32,
    ) / 127.5 - 1.0
    combined = fine * 0.28 + mid * 0.44 + coarse * 0.28
    peak = max(1e-4, float(np.max(np.abs(combined))))
    return combined / peak


def height_to_normal(height: np.ndarray, strength: float = 2.8, ao: np.ndarray | None = None) -> Image.Image:
    h = height.astype(np.float32)
    dx = np.roll(h, -1, axis=1) - np.roll(h, 1, axis=1)
    dy = np.roll(h, -1, axis=0) - np.roll(h, 1, axis=0)
    r = np.clip(np.rint(128.0 - dx * (strength * 28.0)), 0, 255)
    g = np.clip(np.rint(128.0 - dy * (strength * 28.0)), 0, 255)
    b = np.full_like(h, 255.0) if ao is None else np.clip(np.rint(ao), 135, 255)
    a = np.clip(np.rint(128.0 + h * 52.0), 20, 255)
    return Image.fromarray(np.stack([r, g, b, a], axis=-1).astype("uint8"), "RGBA")


def make_spec(
    size: int,
    smooth: np.ndarray,
    metal: np.ndarray | int = 10,
    porosity: np.ndarray | int = 20,
    emissive: np.ndarray | int = 0,
) -> Image.Image:
    arr = np.zeros((size, size, 4), dtype="uint8")
    arr[..., 0] = np.clip(np.rint(smooth), 0, 255)
    arr[..., 1] = np.clip(np.rint(metal), 0, 255)
    arr[..., 2] = np.clip(np.rint(porosity), 0, 255)
    if isinstance(emissive, np.ndarray):
        arr[..., 3] = np.where(emissive > 0, np.clip(emissive, 0, 254), 255)
    else:
        arr[..., 3] = 255 if emissive == 0 else np.clip(emissive, 0, 254)
    return Image.fromarray(arr, "RGBA")


def blend_wear(rgba: Image.Image, noise: np.ndarray, amt: float = 8.0) -> Image.Image:
    arr = np.asarray(rgba.convert("RGBA"), dtype=np.float32)
    alpha = arr[..., 3:4]
    arr[..., :3] = np.clip(arr[..., :3] + (noise * amt)[..., None], 0, 255)
    arr[..., 3:4] = alpha
    return Image.fromarray(np.rint(arr).astype("uint8"), "RGBA")


def save_tex(name: str, rgba: Image.Image, n_img: Image.Image, s_img: Image.Image):
    for folder in (TEXTURES, REALISTIC_TEX):
        folder.mkdir(parents=True, exist_ok=True)
        rgba.save(folder / f"{name}.png", optimize=True)
        n_img.save(folder / f"{name}_n.png", optimize=True)
        s_img.save(folder / f"{name}_s.png", optimize=True)


def flat_item_and_loot(name: str, model_parent: str | None = None, has_loot: bool = True):
    parent = model_parent or f"{NS}{name}"
    write_json(ITEM_MODELS / f"{name}.json", {"parent": parent})
    write_json(ITEMS_DEF / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:item/{name}"}})
    if has_loot:
        write_json(LOOT / f"{name}.json", {
            "type": "minecraft:block",
            "pools": [{
                "rolls": 1.0,
                "conditions": [{"condition": "minecraft:survives_explosion"}],
                "entries": [{"type": "minecraft:item", "name": f"noclip_backrooms:{name}"}]
            }]
        })


def facing_variants(model_for_north: str) -> dict:
    return {
        "facing=north": {"model": model_for_north},
        "facing=east": {"model": model_for_north, "y": 90},
        "facing=south": {"model": model_for_north, "y": 180},
        "facing=west": {"model": model_for_north, "y": 270},
    }


def make_box_element(fx, fy, fz, tx, ty, tz, tex_all: str, faces: dict | None = None) -> dict:
    fx = max(0.0, min(16.0, float(fx)))
    fy = max(0.0, min(16.0, float(fy)))
    fz = max(0.0, min(16.0, float(fz)))
    tx = max(0.0, min(16.0, float(tx)))
    ty = max(0.0, min(16.0, float(ty)))
    tz = max(0.0, min(16.0, float(tz)))
    default_faces = {d: {"texture": tex_all} for d in ("north", "south", "east", "west", "up", "down")}
    if faces:
        for k, v in faces.items():
            if v is None:
                default_faces.pop(k, None)
            else:
                default_faces[k] = v
    return {"from": [fx, fy, fz], "to": [tx, ty, tz], "faces": default_faces}


def write_cube_block(name: str):
    write_json(MODELS / f"{name}.json", {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": f"{NS}{name}"}
    })
    write_json(BLOCKSTATES / f"{name}.json", {"variants": {"": {"model": f"{NS}{name}"}}})
    flat_item_and_loot(name)


# ---------------------------------------------------------------------------
# 1. Surface 128x128 textures: Raised Server Floor, Utility Floor, Exec Carpet
# ---------------------------------------------------------------------------
def build_phase3_surfaces():
    sz = 128

    # Office Raised Floor (2x2 perforated anti-static data center steel tiles)
    rn = fbm_noise(5301, sz)
    base = np.full((sz, sz, 4), [196, 200, 204, 255], dtype=np.float32)
    h = rn * 0.08
    smooth = np.full((sz, sz), 122.0, dtype=np.float32) + rn * 10.0
    metal = np.full((sz, sz), 68.0, dtype=np.float32)
    ao = np.full((sz, sz), 255.0, dtype=np.float32)
    for ty in (0, 64):
        for tx in (0, 64):
            # recessed corner lock grommets
            for cy, cx in ((ty + 5, tx + 5), (ty + 5, tx + 58), (ty + 58, tx + 5), (ty + 58, tx + 58)):
                base[cy - 1:cy + 2, cx - 1:cx + 2, :3] = [132, 136, 142]
                h[cy - 1:cy + 2, cx - 1:cx + 2] -= 0.35
                metal[cy - 1:cy + 2, cx - 1:cx + 2] = 190.0
            # inner airflow perforation matrix
            if (tx + ty) % 128 == 0:
                for py in range(ty + 14, ty + 50, 4):
                    for px in range(tx + 14, tx + 50, 4):
                        base[py:py + 2, px:px + 2, :3] = [74, 80, 88]
                        h[py:py + 2, px:px + 2] -= 0.6
                        ao[py:py + 2, px:px + 2] = 175.0
                        smooth[py:py + 2, px:px + 2] = 38.0
    for seam in (0, 64):
        base[seam:seam + 2, :, :3] = [94, 98, 104]
        base[:, seam:seam + 2, :3] = [94, 98, 104]
        h[seam:seam + 2, :] -= 0.75
        h[:, seam:seam + 2] -= 0.75
        ao[seam:seam + 2, :] = 170.0
        ao[:, seam:seam + 2] = 170.0
        metal[seam:seam + 2, :] = 155.0
        metal[:, seam:seam + 2] = 155.0
    raised_img = blend_wear(Image.fromarray(np.clip(base, 0, 255).astype("uint8"), "RGBA"), rn, 5.5)
    save_tex("office_raised_floor", raised_img, height_to_normal(h, 2.2, ao), make_spec(sz, smooth, metal=metal, porosity=16))
    write_cube_block("office_raised_floor")

    # Office Utility Floor (sealed concrete slab + expansion joints + epoxy sheen)
    un = fbm_noise(5303, sz)
    urng = np.random.default_rng(5304)
    u_base = np.full((sz, sz, 4), [142, 144, 140, 255], dtype=np.float32) + (un * 11.0)[..., None]
    u_base[..., 3] = 255.0
    uh = un * 0.22
    u_smooth = np.full((sz, sz), 118.0, dtype=np.float32) + un * 18.0
    u_ao = np.full((sz, sz), 250.0, dtype=np.float32)
    # mineral grit + faint dark mop water stain patches
    for _ in range(180):
        x, y = int(urng.integers(0, sz)), int(urng.integers(0, sz))
        u_base[y, x, :3] *= 0.86 if urng.random() < 0.55 else 1.12
    # slab expansion joint crosshair
    u_base[63:65, :, :3] = [98, 100, 96]
    u_base[:, 63:65, :3] = [98, 100, 96]
    uh[63:65, :] -= 0.7
    uh[:, 63:65] -= 0.7
    u_ao[63:65, :] = 180.0
    u_ao[:, 63:65] = 180.0
    util_img = Image.fromarray(np.clip(u_base, 0, 255).astype("uint8"), "RGBA")
    save_tex("office_utility_floor", util_img, height_to_normal(uh, 2.0, u_ao), make_spec(sz, u_smooth, metal=10, porosity=42))
    write_cube_block("office_utility_floor")

    # Office Executive Carpet (deep tailored burgundy-walnut weave)
    cn = fbm_noise(5305, sz)
    c_base = np.full((sz, sz, 4), [92, 54, 52, 255], dtype=np.float32)
    yy, xx = np.mgrid[0:sz, 0:sz]
    herringbone = ((xx + (yy % 8) * 2) % 6 < 3).astype(np.float32) - 0.5
    c_base[..., 0] += herringbone * 8.0 + cn * 7.0
    c_base[..., 1] += herringbone * 5.0 + cn * 5.0
    c_base[..., 2] += herringbone * 5.0 + cn * 5.0
    # subtle 2x2 executive carpet tile seam
    for pos in (0, 64):
        c_base[pos:pos + 1, :, :3] *= 0.84
        c_base[:, pos:pos + 1, :3] *= 0.84
    ch = cn * 0.25 + herringbone * 0.16
    c_smooth = np.full((sz, sz), 34.0, dtype=np.float32) + cn * 8.0
    exec_img = Image.fromarray(np.clip(c_base, 0, 255).astype("uint8"), "RGBA")
    save_tex("office_executive_carpet", exec_img, height_to_normal(ch, 2.4), make_spec(sz, c_smooth, metal=0, porosity=175))
    write_cube_block("office_executive_carpet")


# ---------------------------------------------------------------------------
# 2. Manager Office props (desk, bookshelf, executive chair, diploma, lamp)
# ---------------------------------------------------------------------------
def build_manager_props():
    sz = 64
    n1 = fbm_noise(5401, sz)

    # Shared mahogany wood grain texture (warm satin walnut/mahogany)
    mahog = np.full((sz, sz, 4), [96, 52, 34, 255], dtype=np.float32)
    yy, xx = np.mgrid[0:sz, 0:sz]
    grain = np.sin(yy * 0.45 + n1 * 3.5) * 9.0 + n1 * 6.0
    mahog[..., 0] = np.clip(mahog[..., 0] + grain, 48, 136)
    mahog[..., 1] = np.clip(mahog[..., 1] + grain * 0.55, 24, 82)
    mahog[..., 2] = np.clip(mahog[..., 2] + grain * 0.35, 16, 62)
    mahog_img = Image.fromarray(mahog.astype("uint8"), "RGBA")
    save_tex("office_mahogany_wood", mahog_img, height_to_normal(n1 * 0.16 + np.sin(yy * 0.45) * 0.08, 1.8),
             make_spec(sz, np.full((sz, sz), 148.0), metal=6, porosity=26))

    # Executive desk drawer front + brass pull + inlaid leather blotter top
    blotter = mahog.copy()
    blotter[8:56, 10:54, :3] = [44, 38, 36]
    blotter_noise = fbm_noise(5402, sz)
    blotter[8:56, 10:54, :3] += (blotter_noise[8:56, 10:54] * 4.5)[..., None]
    blotter_img = Image.fromarray(np.clip(blotter, 0, 255).astype("uint8"), "RGBA")
    save_tex("office_exec_blotter", blotter_img, height_to_normal(n1 * 0.14, 1.5),
             make_spec(sz, np.full((sz, sz), 116.0), metal=4, porosity=40))

    drawers = mahog_img.copy()
    dd = ImageDraw.Draw(drawers)
    for y0, y1 in ((6, 20), (24, 38), (42, 58)):
        dd.rectangle([6, y0, 57, y1], outline=(56, 30, 18, 255), width=2)
        dd.rectangle([24, (y0 + y1) // 2 - 1, 39, (y0 + y1) // 2 + 1], fill=(198, 162, 82, 255))
    save_tex("office_exec_drawers", drawers, height_to_normal(n1 * 0.18, 2.2),
             make_spec(sz, np.full((sz, sz), 132.0), metal=25, porosity=22))

    # Executive Desk (FacingShapeBlock: single, left, mid, right)
    desk_variants = {}
    for shape in ("single", "left", "mid", "right"):
        elems = [
            make_box_element(0, 14.5, 1, 16, 16, 15, "#top"),
            make_box_element(0, 2, 13.5, 16, 14.5, 14.8, "#wood"),  # modesty front apron
        ]
        if shape in ("single", "left"):
            elems.append(make_box_element(0.5, 0, 1.5, 5.5, 14.5, 14.5, "#drawers"))
        if shape in ("single", "right"):
            elems.append(make_box_element(10.5, 0, 1.5, 15.5, 14.5, 14.5, "#drawers"))
        if shape == "mid":
            elems.append(make_box_element(0, 12.2, 1.8, 16, 14.5, 14.2, "#drawers"))
        m_name = f"office_executive_desk_{shape}"
        write_json(MODELS / f"{m_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}office_mahogany_wood",
                "top": f"{NS}office_exec_blotter" if shape in ("single", "mid") else f"{NS}office_mahogany_wood",
                "wood": f"{NS}office_mahogany_wood",
                "drawers": f"{NS}office_exec_drawers",
            },
            "elements": elems,
        })
        for d, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            key = f"facing={d},shape={shape}"
            desk_variants[key] = {"model": f"{NS}{m_name}", **({"y": rot} if rot else {})}
    write_json(BLOCKSTATES / "office_executive_desk.json", {"variants": desk_variants})
    flat_item_and_loot("office_executive_desk", f"{NS}office_executive_desk_single")

    # Executive Chair (brown leather + chrome 5-star caster base)
    leather = np.full((sz, sz, 4), [68, 42, 34, 255], dtype=np.float32) + (n1 * 6.0)[..., None]
    leather[..., 3] = 255.0
    l_img = Image.fromarray(np.clip(leather, 0, 255).astype("uint8"), "RGBA")
    ld = ImageDraw.Draw(l_img)
    ld.line([(8, 22), (55, 22)], fill=(48, 28, 22, 255), width=2)
    ld.line([(8, 42), (55, 42)], fill=(48, 28, 22, 255), width=2)
    save_tex("office_exec_leather", l_img, height_to_normal(n1 * 0.22, 2.2),
             make_spec(sz, np.full((sz, sz), 112.0), metal=2, porosity=46))
    write_json(MODELS / "office_executive_chair.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}office_exec_leather",
            "leather": f"{NS}office_exec_leather",
            "chrome": f"{NS}office_chrome",
        },
        "elements": [
            make_box_element(3.5, 0, 7.2, 12.5, 1.2, 8.8, "#chrome"),
            make_box_element(7.2, 0, 3.5, 8.8, 1.2, 12.5, "#chrome"),
            make_box_element(7.3, 1.2, 7.3, 8.7, 6.2, 8.7, "#chrome"),
            make_box_element(2.8, 6.2, 2.8, 13.2, 8.4, 13.0, "#leather"),
            make_box_element(3.0, 8.4, 11.4, 13.0, 16.0, 13.4, "#leather"),
            make_box_element(2.2, 8.4, 4.0, 3.3, 11.2, 11.8, "#chrome"),
            make_box_element(12.7, 8.4, 4.0, 13.8, 11.2, 11.8, "#chrome"),
        ],
    })
    write_json(BLOCKSTATES / "office_executive_chair.json", {"variants": facing_variants(f"{NS}office_executive_chair")})
    flat_item_and_loot("office_executive_chair")

    # Executive Bookshelf (FACING + UPPER + STYLE 0..3)
    book_palettes = [
        [(36, 56, 86), (112, 42, 42), (48, 78, 54), (132, 102, 54)],
        [(62, 68, 78), (146, 132, 98), (94, 52, 44), (58, 86, 102)],
        [(82, 76, 68), (118, 112, 102), (66, 70, 62), (148, 140, 124)],
    ]
    for s_idx, pal in enumerate(book_palettes):
        b_img = Image.new("RGBA", (sz, sz), (46, 26, 18, 255))
        bd = ImageDraw.Draw(b_img)
        brng = np.random.default_rng(5420 + s_idx)
        for shelf_y in (4, 34):
            bd.rectangle([2, shelf_y + 24, 61, shelf_y + 27], fill=(82, 44, 28, 255))
            x = 4
            while x < 56:
                if s_idx == 2 and brng.random() < 0.36:
                    x += int(brng.integers(4, 9))
                    continue
                bw = int(brng.integers(3, 7))
                bh = int(brng.integers(17, 23))
                col = pal[int(brng.integers(0, len(pal)))]
                bd.rectangle([x, shelf_y + (24 - bh), min(59, x + bw), shelf_y + 23], fill=col + (255,))
                bd.line([(x, shelf_y + (24 - bh) + 3), (min(59, x + bw), shelf_y + (24 - bh) + 3)],
                        fill=(208, 178, 96, 255), width=1)
                x += bw + 1
        save_tex(f"office_books_s{s_idx}", b_img, height_to_normal(n1 * 0.2, 2.2),
                 make_spec(sz, np.full((sz, sz), 68.0), metal=8, porosity=72))

    bs_variants = {}
    for s_idx in range(3):
        for upper in (False, True):
            tag = "upper" if upper else "lower"
            m_name = f"office_bookshelf_{tag}_s{s_idx}"
            elems = [
                make_box_element(0, 0, 14.5, 16, 16, 16, "#wood"),
                make_box_element(0, 0, 2, 1.2, 16, 14.5, "#wood"),
                make_box_element(14.8, 0, 2, 16, 16, 14.5, "#wood"),
                make_box_element(1.2, 0, 2.2, 14.8, 1.2, 14.5, "#wood"),
                make_box_element(1.2, 7.6, 2.2, 14.8, 8.8, 14.5, "#wood"),
                make_box_element(1.4, 1.2, 3.0, 14.6, 7.6, 14.2, "#books"),
                make_box_element(1.4, 8.8, 3.0, 14.6, 15.0, 14.2, "#books"),
            ]
            if upper:
                elems.append(make_box_element(0, 15.0, 1.5, 16, 16, 16, "#wood"))
            write_json(MODELS / f"{m_name}.json", {
                "parent": "minecraft:block/block",
                "textures": {
                    "particle": f"{NS}office_mahogany_wood",
                    "wood": f"{NS}office_mahogany_wood",
                    "books": f"{NS}office_books_s{s_idx}",
                },
                "elements": elems,
            })
        for style_prop in range(4):
            mapped_s = 2 if style_prop >= 2 else style_prop
            for upper in (False, True):
                tag = "upper" if upper else "lower"
                m_name = f"office_bookshelf_{tag}_s{mapped_s}"
                u_str = "true" if upper else "false"
                for d, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
                    key = f"facing={d},style={style_prop},upper={u_str}"
                    bs_variants[key] = {"model": f"{NS}{m_name}", **({"y": rot} if rot else {})}
    write_json(BLOCKSTATES / "office_bookshelf.json", {"variants": bs_variants})
    flat_item_and_loot("office_bookshelf", f"{NS}office_bookshelf_lower_s0")

    # Diploma / Award Frame
    dip = Image.new("RGBA", (sz, sz), (84, 48, 28, 255))
    dp = ImageDraw.Draw(dip)
    dp.rectangle([5, 7, 58, 56], fill=(198, 166, 86, 255))
    dp.rectangle([8, 10, 55, 53], fill=(236, 228, 206, 255))
    dp.rectangle([16, 17, 47, 21], fill=(56, 62, 72, 255))
    dp.line([(14, 27), (49, 27)], fill=(96, 98, 102, 255), width=2)
    dp.line([(16, 33), (47, 33)], fill=(116, 118, 122, 255), width=2)
    dp.ellipse([40, 39, 50, 49], fill=(176, 46, 42, 255), outline=(212, 176, 76, 255), width=1)
    save_tex("office_diploma_frame", dip, height_to_normal(n1 * 0.12, 1.6),
             make_spec(sz, np.full((sz, sz), 148.0), metal=25, porosity=12))
    write_json(MODELS / "office_diploma_frame.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}office_diploma_frame",
            "frame": f"{NS}office_diploma_frame",
            "back": f"{NS}office_mahogany_wood",
        },
        "elements": [
            make_box_element(2.5, 3.5, 14.5, 13.5, 13.5, 16.0, "#back", faces={"north": {"texture": "#frame"}}),
        ],
    })
    write_json(BLOCKSTATES / "office_diploma_frame.json", {"variants": facing_variants(f"{NS}office_diploma_frame")})
    flat_item_and_loot("office_diploma_frame")

    # Brass / Banker's Desk Lamp (lit=false / lit=true)
    brass = np.full((sz, sz, 4), [194, 158, 78, 255], dtype=np.float32) + (n1 * 8.0)[..., None]
    brass[..., 3] = 255.0
    save_tex("office_brass_trim", Image.fromarray(np.clip(brass, 0, 255).astype("uint8"), "RGBA"),
             height_to_normal(n1 * 0.1, 1.4), make_spec(sz, np.full((sz, sz), 210.0), metal=220, porosity=4))

    for lit in (False, True):
        shade_col = (242, 206, 116) if lit else (34, 116, 72)
        em = 210 if lit else 0
        shade = Image.new("RGBA", (sz, sz), shade_col + (255,))
        sd = ImageDraw.Draw(shade)
        sd.rectangle([0, 0, 63, 7], fill=(182, 146, 68, 255))
        sd.rectangle([0, 56, 63, 63], fill=(182, 146, 68, 255))
        save_tex(f"office_lamp_shade_{'on' if lit else 'off'}", shade,
                 height_to_normal(n1 * 0.08, 1.2),
                 make_spec(sz, np.full((sz, sz), 215.0), metal=10, porosity=0, emissive=em))
        suffix = "on" if lit else "off"
        write_json(MODELS / f"office_desk_lamp_{suffix}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}office_brass_trim",
                "brass": f"{NS}office_brass_trim",
                "shade": f"{NS}office_lamp_shade_{suffix}",
            },
            "elements": [
                make_box_element(5.2, 0.0, 5.2, 10.8, 1.2, 10.8, "#brass"),
                make_box_element(7.4, 1.2, 7.6, 8.6, 9.2, 8.8, "#brass"),
                make_box_element(7.4, 8.2, 5.6, 8.6, 9.4, 8.8, "#brass"),
                make_box_element(4.2, 8.6, 4.2, 11.8, 12.2, 9.2, "#shade"),
            ],
        })
    lamp_variants = {}
    for lit in (False, True):
        m_name = f"office_desk_lamp_{'on' if lit else 'off'}"
        l_str = "true" if lit else "false"
        for d, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            lamp_variants[f"facing={d},lit={l_str}"] = {"model": f"{NS}{m_name}", **({"y": rot} if rot else {})}
    write_json(BLOCKSTATES / "office_desk_lamp.json", {"variants": lamp_variants})
    flat_item_and_loot("office_desk_lamp", f"{NS}office_desk_lamp_off")


# ---------------------------------------------------------------------------
# 3. Server Room props (server rack, overhead cable tray, UPS, patch console)
# ---------------------------------------------------------------------------
def build_server_props():
    sz = 64
    n1 = fbm_noise(5501, sz)

    # Dark anodized rack chassis
    chassis = np.full((sz, sz, 4), [40, 44, 50, 255], dtype=np.float32) + (n1 * 5.0)[..., None]
    chassis[..., 3] = 255.0
    ch_img = Image.fromarray(np.clip(chassis, 0, 255).astype("uint8"), "RGBA")
    cd = ImageDraw.Draw(ch_img)
    for y in range(6, 58, 6):
        cd.line([(6, y), (57, y)], fill=(26, 29, 34, 255), width=2)
    save_tex("office_rack_chassis", ch_img, height_to_normal(n1 * 0.14, 2.0),
             make_spec(sz, np.full((sz, sz), 118.0), metal=165, porosity=12))

    # Server rack front bay faceplates: s0 green healthy, s1 amber warn, s2 dark unpowered
    for s_idx in range(3):
        face = Image.new("RGBA", (sz, sz), (24, 28, 34, 255))
        fd = ImageDraw.Draw(face)
        em = np.zeros((sz, sz), dtype=np.int32)
        srng = np.random.default_rng(5510 + s_idx)
        for u in range(4, 60, 8):
            fd.rectangle([4, u, 59, u + 6], fill=(38, 42, 48, 255), outline=(18, 20, 24, 255), width=1)
            # drive bays
            for bx in range(7, 42, 6):
                fd.rectangle([bx, u + 2, bx + 4, u + 4], fill=(54, 58, 66, 255))
            if s_idx == 0:
                for lx in (45, 49, 53):
                    col = (64, 232, 128) if srng.random() < 0.78 else (72, 196, 236)
                    fd.rectangle([lx, u + 2, lx + 2, u + 4], fill=col + (255,))
                    em[u + 2:u + 5, lx:lx + 3] = 205
            elif s_idx == 1:
                col = (242, 152, 42) if srng.random() < 0.7 else (228, 64, 52)
                fd.rectangle([47, u + 2, 50, u + 4], fill=col + (255,))
                em[u + 2:u + 5, 47:51] = 190
            else:
                fd.rectangle([47, u + 2, 51, u + 4], fill=(56, 36, 36, 255))
        save_tex(f"office_server_face_s{s_idx}", face, height_to_normal(n1 * 0.14, 2.0),
                 make_spec(sz, np.full((sz, sz), 112.0), metal=140, porosity=12, emissive=em))

    rack_variants = {}
    for s_idx in range(3):
        for upper in (False, True):
            tag = "upper" if upper else "lower"
            m_name = f"office_server_rack_{tag}_s{s_idx}"
            elems = [
                make_box_element(1.0, 0.0, 1.0, 15.0, 16.0, 15.0, "#chassis", faces={"north": {"texture": "#face"}}),
            ]
            if upper:
                elems.append(make_box_element(2.5, 15.2, 2.5, 13.5, 16.0, 13.5, "#chrome"))
            else:
                elems.append(make_box_element(1.5, 0.0, 1.5, 14.5, 1.2, 14.5, "#chrome"))
            write_json(MODELS / f"{m_name}.json", {
                "parent": "minecraft:block/block",
                "textures": {
                    "particle": f"{NS}office_rack_chassis",
                    "chassis": f"{NS}office_rack_chassis",
                    "face": f"{NS}office_server_face_s{s_idx}",
                    "chrome": f"{NS}office_metal_leg",
                },
                "elements": elems,
            })
    for style_prop in range(4):
        mapped_s = 2 if style_prop >= 2 else style_prop
        for upper in (False, True):
            tag = "upper" if upper else "lower"
            m_name = f"office_server_rack_{tag}_s{mapped_s}"
            u_str = "true" if upper else "false"
            for d, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
                rack_variants[f"facing={d},style={style_prop},upper={u_str}"] = {
                    "model": f"{NS}{m_name}", **({"y": rot} if rot else {})
                }
    write_json(BLOCKSTATES / "office_server_rack.json", {"variants": rack_variants})
    flat_item_and_loot("office_server_rack", f"{NS}office_server_rack_lower_s0")

    # Overhead Cable Tray (AXIS x / z)
    cab = Image.new("RGBA", (sz, sz), (48, 78, 128, 255))
    cbd = ImageDraw.Draw(cab)
    for x in range(4, 60, 8):
        col = (46, 112, 186, 255) if (x // 8) % 3 != 1 else (206, 118, 42, 255)
        cbd.rectangle([x, 0, x + 4, 63], fill=col)
    save_tex("office_cable_bundle", cab, height_to_normal(n1 * 0.24, 2.5),
             make_spec(sz, np.full((sz, sz), 96.0), metal=12, porosity=24))
    write_json(MODELS / "office_cable_tray.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}office_metal_leg",
            "rail": f"{NS}office_metal_leg",
            "cables": f"{NS}office_cable_bundle",
        },
        "elements": [
            make_box_element(2.0, 13.0, 0.0, 3.2, 16.0, 16.0, "#rail"),
            make_box_element(12.8, 13.0, 0.0, 14.0, 16.0, 16.0, "#rail"),
            make_box_element(3.2, 13.0, 2.0, 12.8, 13.8, 3.2, "#rail"),
            make_box_element(3.2, 13.0, 7.4, 12.8, 13.8, 8.6, "#rail"),
            make_box_element(3.2, 13.0, 12.8, 12.8, 13.8, 14.0, "#rail"),
            make_box_element(3.8, 13.8, 0.0, 12.2, 15.4, 16.0, "#cables"),
        ],
    })
    write_json(BLOCKSTATES / "office_cable_tray.json", {
        "variants": {
            "axis=z": {"model": f"{NS}office_cable_tray"},
            "axis=x": {"model": f"{NS}office_cable_tray", "y": 90},
        }
    })
    flat_item_and_loot("office_cable_tray")

    # UPS Battery Tower (style 0 green OK, style 1..3 amber warning)
    for s_idx in range(2):
        ups = Image.new("RGBA", (sz, sz), (46, 50, 56, 255))
        ud = ImageDraw.Draw(ups)
        em = np.zeros((sz, sz), dtype=np.int32)
        ud.rectangle([8, 8, 55, 22], fill=(24, 30, 34, 255))
        lcd_col = (72, 226, 138) if s_idx == 0 else (244, 154, 48)
        ud.rectangle([12, 12, 34, 18], fill=lcd_col + (255,))
        em[12:19, 12:35] = 200
        for vy in range(28, 56, 5):
            ud.rectangle([10, vy, 53, vy + 2], fill=(24, 26, 30, 255))
        save_tex(f"office_ups_front_s{s_idx}", ups, height_to_normal(n1 * 0.14, 1.8),
                 make_spec(sz, np.full((sz, sz), 116.0), metal=120, porosity=12, emissive=em))
        write_json(MODELS / f"office_ups_unit_s{s_idx}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}office_rack_chassis",
                "chassis": f"{NS}office_rack_chassis",
                "front": f"{NS}office_ups_front_s{s_idx}",
            },
            "elements": [
                make_box_element(2.5, 0.0, 2.5, 13.5, 15.0, 13.5, "#chassis", faces={"north": {"texture": "#front"}}),
            ],
        })
    ups_variants = {}
    for style_prop in range(4):
        m_name = f"office_ups_unit_s{0 if style_prop == 0 else 1}"
        for d, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            ups_variants[f"facing={d},style={style_prop}"] = {"model": f"{NS}{m_name}", **({"y": rot} if rot else {})}
    write_json(BLOCKSTATES / "office_ups_unit.json", {"variants": ups_variants})
    flat_item_and_loot("office_ups_unit", f"{NS}office_ups_unit_s0")

    # Patch Diagnostic Console
    scr = Image.new("RGBA", (sz, sz), (24, 34, 38, 255))
    sd = ImageDraw.Draw(scr)
    em = np.zeros((sz, sz), dtype=np.int32)
    sd.rectangle([4, 4, 59, 59], outline=(62, 70, 76, 255), width=4)
    for ly, w in ((12, 42), (18, 34), (24, 46), (32, 28), (38, 40), (44, 24)):
        col = (84, 232, 168) if ly < 30 else (112, 204, 242)
        sd.rectangle([10, ly, 10 + w, ly + 3], fill=col + (255,))
        em[ly:ly + 4, 10:11 + w] = 195
    save_tex("office_console_screen", scr, height_to_normal(n1 * 0.06, 1.0),
             make_spec(sz, np.full((sz, sz), 210.0), metal=8, porosity=0, emissive=em))
    write_json(MODELS / "office_patch_console.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}office_rack_chassis",
            "chassis": f"{NS}office_rack_chassis",
            "chrome": f"{NS}office_metal_leg",
            "screen": f"{NS}office_console_screen",
        },
        "elements": [
            make_box_element(2.0, 0.0, 2.0, 14.0, 9.5, 14.0, "#chassis"),
            make_box_element(1.5, 9.5, 1.5, 14.5, 10.6, 14.5, "#chrome"),
            make_box_element(2.5, 10.6, 7.5, 13.5, 16.0, 12.5, "#chassis", faces={"north": {"texture": "#screen"}}),
            make_box_element(3.0, 10.6, 2.5, 13.0, 11.4, 7.0, "#chrome"),
        ],
    })
    write_json(BLOCKSTATES / "office_patch_console.json", {"variants": facing_variants(f"{NS}office_patch_console")})
    flat_item_and_loot("office_patch_console")


# ---------------------------------------------------------------------------
# 4. Janitor Closet props (mop sink, janitor cart, utility shelf, JANITOR sign)
# ---------------------------------------------------------------------------
def build_janitor_props():
    sz = 64
    n1 = fbm_noise(5601, sz)

    # Mop basin terrazzo rim
    mop_rim = np.full((sz, sz, 4), [206, 206, 202, 255], dtype=np.float32) + (n1 * 9.0)[..., None]
    mop_rim[..., 3] = 255.0
    save_tex("office_mop_basin", Image.fromarray(np.clip(mop_rim, 0, 255).astype("uint8"), "RGBA"),
             height_to_normal(n1 * 0.18, 2.0), make_spec(sz, np.full((sz, sz), 146.0), metal=6, porosity=18))

    for running in (False, True):
        elems = [
            make_box_element(1.0, 0.0, 1.0, 15.0, 3.0, 15.0, "#basin"),
            make_box_element(1.0, 3.0, 1.0, 15.0, 8.5, 2.8, "#basin"),
            make_box_element(1.0, 3.0, 13.2, 15.0, 8.5, 15.0, "#basin"),
            make_box_element(1.0, 3.0, 2.8, 2.8, 8.5, 13.2, "#basin"),
            make_box_element(13.2, 3.0, 2.8, 15.0, 8.5, 13.2, "#basin"),
            make_box_element(5.5, 3.0, 5.5, 10.5, 3.4, 10.5, "#chrome"),
            # Wall-mounted dual valve spigot + hanger
            make_box_element(6.0, 11.5, 14.0, 10.0, 14.5, 16.0, "#chrome"),
            make_box_element(7.2, 9.8, 11.0, 8.8, 13.2, 14.5, "#chrome"),
        ]
        tex = {
            "particle": f"{NS}office_mop_basin",
            "basin": f"{NS}office_mop_basin",
            "chrome": f"{NS}office_chrome",
        }
        if running:
            tex["water"] = f"{NS}office_tap_water"
            elems.append(make_box_element(2.8, 5.4, 2.8, 13.2, 5.8, 13.2, "#water"))
            elems.append(make_box_element(7.4, 5.4, 11.1, 8.6, 10.0, 12.2, "#water"))
        m_name = f"office_mop_sink_{'on' if running else 'off'}"
        write_json(MODELS / f"{m_name}.json", {"parent": "minecraft:block/block", "textures": tex, "elements": elems})

    ms_variants = {}
    for running in (False, True):
        m_name = f"office_mop_sink_{'on' if running else 'off'}"
        r_str = "true" if running else "false"
        for d, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            ms_variants[f"facing={d},running={r_str}"] = {"model": f"{NS}{m_name}", **({"y": rot} if rot else {})}
    write_json(BLOCKSTATES / "office_mop_sink.json", {"variants": ms_variants})
    flat_item_and_loot("office_mop_sink", f"{NS}office_mop_sink_off")

    # Janitor Cart (yellow commercial mop bucket + handle + blue spray bottles)
    yel = np.full((sz, sz, 4), [224, 182, 42, 255], dtype=np.float32) + (n1 * 7.0)[..., None]
    yel[..., 3] = 255.0
    y_img = Image.fromarray(np.clip(yel, 0, 255).astype("uint8"), "RGBA")
    yd = ImageDraw.Draw(y_img)
    yd.rectangle([6, 40, 57, 46], fill=(42, 46, 52, 255))
    save_tex("office_janitor_yellow", y_img, height_to_normal(n1 * 0.14, 1.8),
             make_spec(sz, np.full((sz, sz), 156.0), metal=8, porosity=10))
    write_json(MODELS / "office_janitor_cart.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}office_janitor_yellow",
            "yellow": f"{NS}office_janitor_yellow",
            "frame": f"{NS}office_metal_leg",
            "water": f"{NS}office_tap_water",
            "wood": f"{NS}office_mahogany_wood",
        },
        "elements": [
            # Wheels & lower chassis
            make_box_element(2.5, 0.0, 2.0, 4.0, 1.8, 4.0, "#frame"),
            make_box_element(12.0, 0.0, 2.0, 13.5, 1.8, 4.0, "#frame"),
            make_box_element(2.5, 0.0, 12.0, 4.0, 1.8, 14.0, "#frame"),
            make_box_element(12.0, 0.0, 12.0, 13.5, 1.8, 14.0, "#frame"),
            make_box_element(2.2, 1.8, 2.0, 13.8, 3.0, 14.0, "#frame"),
            # Front mop bucket & wringer
            make_box_element(3.2, 3.0, 2.5, 12.8, 9.2, 9.5, "#yellow"),
            make_box_element(4.2, 8.2, 3.5, 11.8, 8.6, 8.5, "#water"),
            make_box_element(4.2, 9.2, 6.2, 11.8, 12.6, 9.5, "#yellow"),
            # Rear handle posts + push bar + mop handle
            make_box_element(2.5, 3.0, 12.6, 3.5, 13.8, 13.8, "#frame"),
            make_box_element(12.5, 3.0, 12.6, 13.5, 13.8, 13.8, "#frame"),
            make_box_element(2.5, 12.8, 12.6, 13.5, 13.8, 13.8, "#frame"),
            make_box_element(7.4, 3.2, 10.6, 8.4, 15.5, 11.6, "#wood"),
        ],
    })
    write_json(BLOCKSTATES / "office_janitor_cart.json", {"variants": facing_variants(f"{NS}office_janitor_cart")})
    flat_item_and_loot("office_janitor_cart")

    # Utility Shelf supplies textures (STYLE 0..3 x UPPER)
    sup_configs = [
        [(62, 136, 206), (222, 224, 226), (228, 186, 48)],   # bleach jugs & paper rolls
        [(72, 168, 108), (196, 202, 208), (218, 112, 56)],   # detergent bottles & canisters
        [(142, 146, 150), (192, 184, 166), (92, 106, 116)],  # spare buckets, rags & boxes
    ]
    for s_idx, cols in enumerate(sup_configs):
        sup = Image.new("RGBA", (sz, sz), (42, 46, 52, 255))
        sd = ImageDraw.Draw(sup)
        urng = np.random.default_rng(5620 + s_idx)
        for row_y in (4, 34):
            x = 4
            while x < 54:
                bw = int(urng.integers(6, 11))
                bh = int(urng.integers(14, 23))
                col = cols[int(urng.integers(0, len(cols)))]
                sd.rectangle([x, row_y + (24 - bh), min(58, x + bw), row_y + 23], fill=col + (255,), outline=(30, 34, 38, 255), width=1)
                x += bw + 3
        save_tex(f"office_utility_fill_s{s_idx}", sup, height_to_normal(n1 * 0.18, 2.0),
                 make_spec(sz, np.full((sz, sz), 118.0), metal=20, porosity=22))

    us_variants = {}
    for s_idx in range(3):
        for upper in (False, True):
            tag = "upper" if upper else "lower"
            m_name = f"office_utility_shelf_{tag}_s{s_idx}"
            elems = [
                make_box_element(0.5, 0.0, 2.0, 1.7, 16.0, 3.2, "#steel"),
                make_box_element(14.3, 0.0, 2.0, 15.5, 16.0, 3.2, "#steel"),
                make_box_element(0.5, 0.0, 14.0, 1.7, 16.0, 15.2, "#steel"),
                make_box_element(14.3, 0.0, 14.0, 15.5, 16.0, 15.2, "#steel"),
                make_box_element(0.8, 0.5, 2.2, 15.2, 1.5, 15.0, "#steel"),
                make_box_element(0.8, 8.0, 2.2, 15.2, 9.0, 15.0, "#steel"),
                make_box_element(2.0, 1.5, 3.2, 14.0, 7.2, 13.8, "#fill"),
                make_box_element(2.0, 9.0, 3.2, 14.0, 14.6, 13.8, "#fill"),
            ]
            if upper:
                elems.append(make_box_element(0.8, 15.0, 2.2, 15.2, 16.0, 15.0, "#steel"))
            write_json(MODELS / f"{m_name}.json", {
                "parent": "minecraft:block/block",
                "textures": {
                    "particle": f"{NS}office_archive_steel",
                    "steel": f"{NS}office_archive_steel",
                    "fill": f"{NS}office_utility_fill_s{s_idx}",
                },
                "elements": elems,
            })
    for style_prop in range(4):
        mapped_s = 2 if style_prop >= 2 else style_prop
        for upper in (False, True):
            tag = "upper" if upper else "lower"
            m_name = f"office_utility_shelf_{tag}_s{mapped_s}"
            u_str = "true" if upper else "false"
            for d, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
                us_variants[f"facing={d},style={style_prop},upper={u_str}"] = {
                    "model": f"{NS}{m_name}", **({"y": rot} if rot else {})
                }
    write_json(BLOCKSTATES / "office_utility_shelf.json", {"variants": us_variants})
    flat_item_and_loot("office_utility_shelf", f"{NS}office_utility_shelf_lower_s0")

    # JANITOR room sign texture + model + blockstate update
    sign = Image.new("RGBA", (sz, sz), (46, 52, 60, 255))
    sgd = ImageDraw.Draw(sign)
    sgd.rectangle([2, 16, 61, 47], fill=(56, 64, 72, 255), outline=(176, 182, 190, 255), width=2)
    # Minimal mop/bucket icon on left + clean nameplate line on right
    sgd.rectangle([8, 28, 18, 41], fill=(224, 182, 48, 255))
    sgd.line([(13, 21), (13, 31)], fill=(216, 222, 228, 255), width=2)
    sgd.rectangle([24, 27, 54, 31], fill=(232, 236, 240, 255))
    sgd.rectangle([24, 35, 44, 38], fill=(168, 176, 184, 255))
    save_tex("office_room_sign_janitor", sign, height_to_normal(n1 * 0.08, 1.4),
             make_spec(sz, np.full((sz, sz), 152.0), metal=145, porosity=8))
    write_json(MODELS / "office_room_sign_janitor.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}office_room_sign_janitor",
            "tex": f"{NS}office_room_sign_janitor",
        },
        "elements": [{
            "from": [2, 5, 15.1],
            "to": [14, 11, 16],
            "faces": {
                "north": {"uv": [0, 4, 16, 12], "texture": "#tex"},
                "south": {"uv": [0, 4, 16, 12], "texture": "#tex"},
                "east": {"uv": [14, 4, 16, 12], "texture": "#tex"},
                "west": {"uv": [0, 4, 2, 12], "texture": "#tex"},
                "up": {"uv": [0, 4, 16, 6], "texture": "#tex"},
                "down": {"uv": [0, 10, 16, 12], "texture": "#tex"},
            },
        }],
    })
    bs_path = BLOCKSTATES / "office_room_sign.json"
    bs = json.loads(bs_path.read_text(encoding="utf-8"))
    for d, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        entry = {"model": f"{NS}office_room_sign_janitor"}
        if rot:
            entry["y"] = rot
        bs["variants"][f"facing={d},kind=janitor"] = entry
    write_json(bs_path, bs)


def main():
    build_phase3_surfaces()
    build_manager_props()
    build_server_props()
    build_janitor_props()
    print("Generated Level 4 Phase 3 textures, models, blockstates, items, and loot tables.")


if __name__ == "__main__":
    main()
