"""Dedicated asset generator for Level 5 realistic hotel spaces (Step 1).

Generates:
  - 10 new 128x128 labPBR architectural textures (diffuse + _n + _s) in textures/block/level5/
  - Blockstates, block models, item models, and loot tables for the 10 architectural blocks
  - Blockstates (using big_empty for Blender BER), inventory item models, and part=0 loot tables
    for the 9 new Blender 3D Level 5 hotel prop blocks.

Run with: py -I tools/make_level5_hotel_spaces.py (or ~/miniconda3/python)
"""

import json
import math
import random
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
DATA = ROOT / "src/main/resources/data/noclip_backrooms"
TEX = ASSETS / "textures/block/level5"
MODELS = ASSETS / "models/block/level5"
BLOCKSTATES = ASSETS / "blockstates"
ITEMS = ASSETS / "items"
LOOT = DATA / "loot_table/blocks"
NS = "noclip_backrooms:block/level5/"


def write_json(path: Path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def clamp(v, lo=0, hi=255):
    return max(lo, min(hi, int(round(v))))


def save_pbr(name: str, diff: Image.Image, height: list[list[float]], smooth: list[list[int]],
             metal: list[list[int]] | None = None, ao: list[list[int]] | None = None,
             emit: list[list[int]] | None = None, strength: float = 2.4):
    """Save 128x128 diffuse, labPBR normal (_n), and labPBR specular (_s)."""
    TEX.mkdir(parents=True, exist_ok=True)
    w, h = diff.size
    diff.save(TEX / f"{name}.png")

    norm = Image.new("RGBA", (w, h))
    npx = norm.load()
    for y in range(h):
        ym = (y - 1) % h
        yp = (y + 1) % h
        for x in range(w):
            xm = (x - 1) % w
            xp = (x + 1) % w
            dx = (height[y][xp] - height[y][xm]) * strength
            dy = (height[yp][x] - height[ym][x]) * strength
            nx, ny, nz = -dx, -dy, 1.0
            ln = math.sqrt(nx * nx + ny * ny + nz * nz)
            nx, ny, nz = nx / ln, ny / ln, nz / ln
            a = ao[y][x] if ao is not None else 255
            # labPBR normal: R=X, G=Y, B=AO, A=height (opaque 255 for standard height)
            npx[x, y] = (clamp(nx * 127.5 + 127.5), clamp(ny * 127.5 + 127.5), clamp(a), 255)
    norm.save(TEX / f"{name}_n.png")

    spec = Image.new("RGBA", (w, h))
    spx = spec.load()
    for y in range(h):
        for x in range(w):
            r = clamp(smooth[y][x])
            g = clamp(metal[y][x]) if metal is not None else 10
            e = clamp(emit[y][x]) if emit is not None else 255
            spx[x, y] = (r, g, 0, e)
    spec.save(TEX / f"{name}_s.png")


def make_grid(val=0.0):
    return [[val] * 128 for _ in range(128)]


def tex_tile_white():
    """1. Vintage glossy white subway tile (128x128 labPBR)."""
    rng = random.Random(5101)
    img = Image.new("RGB", (128, 128))
    px = img.load()
    h = make_grid(0.8)
    s = make_grid(205)
    ao = make_grid(255)

    row_h = 16
    col_w = 32
    for y in range(128):
        row = y // row_h
        ry = y % row_h
        x_off = (col_w // 2) if (row % 2 == 1) else 0
        for x in range(128):
            rx = (x + x_off) % col_w
            is_grout = (ry == 0 or ry == row_h - 1 or rx == 0 or rx == col_w - 1)
            is_bevel = (ry == 1 or ry == row_h - 2 or rx == 1 or rx == col_w - 2)
            noise = rng.uniform(-3.0, 3.0)
            if is_grout:
                c = 178 + noise
                px[x, y] = (clamp(c), clamp(c - 2), clamp(c - 6))
                h[y][x] = 0.0
                s[y][x] = 40
                ao[y][x] = 175
            else:
                tile_tint = ((row * 17 + ((x + x_off) // col_w) * 31) % 7) - 3
                base = 236 + tile_tint + noise * 0.5
                if is_bevel:
                    base -= 6
                    h[y][x] = 0.48
                    s[y][x] = 170
                else:
                    h[y][x] = 0.85
                    s[y][x] = 215
                px[x, y] = (clamp(base), clamp(base - 2), clamp(base - 7))
    save_pbr("hotel_tile_white", img, h, s, ao=ao, strength=2.6)


def tex_tile_wainscot():
    """2. Vintage white ceramic wall tile with emerald-green trim band & cream dado."""
    rng = random.Random(5102)
    img = Image.new("RGB", (128, 128))
    px = img.load()
    h = make_grid(0.8)
    s = make_grid(205)
    ao = make_grid(255)

    for y in range(128):
        for x in range(128):
            noise = rng.uniform(-2.5, 2.5)
            # Upper white subway tiles (y < 48)
            if y < 48:
                row = y // 16
                ry = y % 16
                rx = (x + (16 if row % 2 else 0)) % 32
                if ry == 0 or ry == 15 or rx == 0 or rx == 31:
                    c = 174 + noise
                    px[x, y] = (clamp(c), clamp(c - 2), clamp(c - 5))
                    h[y][x] = 0.0
                    s[y][x] = 40
                    ao[y][x] = 180
                else:
                    b = 234 + noise * 0.6
                    px[x, y] = (clamp(b), clamp(b - 2), clamp(b - 7))
                    h[y][x] = 0.85 if (1 < ry < 14 and 1 < rx < 30) else 0.5
                    s[y][x] = 215
            # Deep emerald-green molded trim band (48 <= y < 60)
            elif y < 60:
                ty = y - 48
                rx = x % 16
                curve = math.sin((ty / 11.0) * math.pi)
                if rx == 0 or ty == 0 or ty == 11:
                    px[x, y] = (clamp(18 + noise), clamp(52 + noise), clamp(38 + noise))
                    h[y][x] = 0.35
                    s[y][x] = 110
                    ao[y][x] = 170
                else:
                    px[x, y] = (
                        clamp(22 + curve * 18 + noise),
                        clamp(78 + curve * 28 + noise),
                        clamp(56 + curve * 20 + noise),
                    )
                    h[y][x] = 0.8 + curve * 0.45
                    s[y][x] = 230
            # Lower dark-sage / cream square tiles (60 <= y < 118)
            elif y < 118:
                ry = (y - 60) % 16
                rx = x % 16
                if ry == 0 or rx == 0:
                    c = 148 + noise
                    px[x, y] = (clamp(c), clamp(c + 4), clamp(c - 2))
                    h[y][x] = 0.05
                    s[y][x] = 50
                    ao[y][x] = 180
                else:
                    px[x, y] = (clamp(206 + noise), clamp(212 + noise), clamp(198 + noise))
                    h[y][x] = 0.78
                    s[y][x] = 195
            # Black ceramic baseboard (y >= 118)
            else:
                ty = y - 118
                px[x, y] = (clamp(32 + noise), clamp(36 + noise), clamp(34 + noise))
                h[y][x] = 1.05 if ty > 1 else 0.7
                s[y][x] = 210
    save_pbr("hotel_tile_wainscot", img, h, s, ao=ao, strength=2.6)


def tex_kitchen_floor():
    """3. Deep terracotta-red non-slip quarry kitchen floor tiles."""
    rng = random.Random(5103)
    img = Image.new("RGB", (128, 128))
    px = img.load()
    h = make_grid(0.75)
    s = make_grid(115)
    ao = make_grid(255)

    for y in range(128):
        ry = y % 32
        ty = y // 32
        for x in range(128):
            rx = x % 32
            tx = x // 32
            noise = rng.uniform(-5.0, 5.0)
            if ry <= 1 or rx <= 1:
                c = 62 + noise * 0.6
                px[x, y] = (clamp(c), clamp(c - 2), clamp(c - 4))
                h[y][x] = 0.0
                s[y][x] = 35
                ao[y][x] = 165
            else:
                tint = ((tx * 13 + ty * 29) % 11) - 5
                # Subtle anti-slip diamond dimples
                dimple = ((rx % 6 == 3) and (ry % 6 == 3))
                r = 128 + tint + noise + (6 if dimple else 0)
                g = 56 + tint * 0.6 + noise * 0.5 + (3 if dimple else 0)
                b = 42 + tint * 0.4 + noise * 0.4
                px[x, y] = (clamp(r), clamp(g), clamp(b))
                h[y][x] = 0.92 if dimple else 0.72
                s[y][x] = 125
    save_pbr("hotel_kitchen_floor", img, h, s, ao=ao, strength=2.3)


def tex_service_wall():
    """4. Back-of-house two-tone painted plaster wall (warm cream top, slate grey bottom)."""
    rng = random.Random(5104)
    img = Image.new("RGB", (128, 128))
    px = img.load()
    h = make_grid(0.5)
    s = make_grid(65)
    ao = make_grid(255)

    for y in range(128):
        for x in range(128):
            grain = rng.uniform(-3.5, 3.5) + math.sin(x * 0.25) * 1.2
            if y < 62:
                # Warm institutional cream plaster
                px[x, y] = (clamp(212 + grain), clamp(206 + grain), clamp(190 + grain))
                h[y][x] = 0.5 + grain * 0.015
                s[y][x] = 55
            elif y < 67:
                # Dark forest-slate chair rail stripe
                px[x, y] = (clamp(58 + grain * 0.5), clamp(66 + grain * 0.5), clamp(64 + grain * 0.5))
                h[y][x] = 0.85
                s[y][x] = 120
                ao[y][x] = 215
            elif y < 120:
                # Slate-grey scrubbable lower dado paint
                px[x, y] = (clamp(124 + grain), clamp(130 + grain), clamp(128 + grain))
                h[y][x] = 0.52 + grain * 0.012
                s[y][x] = 85
            else:
                # Dark rubber/wood mopboard
                px[x, y] = (clamp(44 + grain * 0.4), clamp(46 + grain * 0.4), clamp(48 + grain * 0.4))
                h[y][x] = 0.95
                s[y][x] = 110
    save_pbr("hotel_service_wall", img, h, s, ao=ao, strength=1.8)


def tex_terrazzo_floor():
    """5. Speckled grey-cream terrazzo floor for service corridors & laundry."""
    rng = random.Random(5105)
    img = Image.new("RGB", (128, 128))
    draw = ImageDraw.Draw(img)
    draw.rectangle([0, 0, 127, 127], fill=(168, 166, 158))
    h = make_grid(0.6)
    s = make_grid(150)

    # Scatter marble aggregate chips
    chip_colors = [
        (218, 214, 202), (118, 120, 118), (92, 86, 78),
        (188, 178, 162), (72, 76, 74), (205, 198, 184),
    ]
    for _ in range(520):
        cx = rng.randint(0, 127)
        cy = rng.randint(0, 127)
        rx = rng.randint(1, 3)
        ry = rng.randint(1, 3)
        col = rng.choice(chip_colors)
        draw.polygon([(cx, cy - ry), (cx + rx, cy), (cx, cy + ry), (cx - rx, cy)], fill=col)

    px = img.load()
    # Brass divider strips at edges (classic 1920s terrazzo)
    for i in range(128):
        for k in (0, 64):
            px[k, i] = (176, 152, 92)
            px[i, k] = (176, 152, 92)
            h[i][k] = 0.45
            h[k][i] = 0.45
            s[i][k] = 220
            s[k][i] = 220
    save_pbr("hotel_terrazzo_floor", img, h, s, strength=1.6)


def tex_freezer_wall():
    """6. Brushed galvanized metal walk-in freezer panels with frost along seams."""
    rng = random.Random(5106)
    img = Image.new("RGB", (128, 128))
    px = img.load()
    h = make_grid(0.65)
    s = make_grid(165)
    m = make_grid(195)
    ao = make_grid(255)

    for y in range(128):
        for x in range(128):
            brush = math.sin(y * 1.4) * 3.5 + rng.uniform(-3.0, 3.0)
            seam = (x % 64 <= 1) or (y % 64 <= 1)
            near_seam = (x % 64 <= 6 or x % 64 >= 58 or y % 64 <= 5 or y % 64 >= 59)
            if seam:
                px[x, y] = (clamp(98 + brush), clamp(114 + brush), clamp(128 + brush))
                h[y][x] = 0.1
                s[y][x] = 80
                m[y][x] = 160
                ao[y][x] = 170
            else:
                frost = 0.0
                if near_seam and rng.random() < 0.65:
                    frost = rng.uniform(0.35, 0.85)
                r = 164 + brush + frost * 62
                g = 178 + brush + frost * 58
                b = 190 + brush + frost * 55
                px[x, y] = (clamp(r), clamp(g), clamp(b))
                h[y][x] = 0.68 + frost * 0.18
                s[y][x] = clamp(175 - frost * 75)
                m[y][x] = clamp(205 - frost * 160)
    # Corner rivets
    for py in (6, 58, 70, 122):
        for px0 in (6, 58, 70, 122):
            for dy in (-1, 0, 1):
                for dx in (-1, 0, 1):
                    px[px0 + dx, py + dy] = (140, 152, 162)
                    h[py + dy][px0 + dx] = 1.0
    save_pbr("hotel_freezer_wall", img, h, s, metal=m, ao=ao, strength=2.4)


def tex_hanging_sheet():
    """7. Draped white hotel bedsheet curtain (soft vertical fabric folds, opaque top hem)."""
    rng = random.Random(5107)
    img = Image.new("RGBA", (128, 128), (240, 238, 230, 255))
    px = img.load()
    h = make_grid(0.5)
    s = make_grid(25)
    ao = make_grid(255)

    for y in range(128):
        for x in range(128):
            fold = math.sin(x * 0.19) * 0.55 + math.sin(x * 0.43 + 1.1) * 0.25
            weave = ((x + y) % 2) * 2.0 + rng.uniform(-1.5, 1.5)
            # Subtle bottom hem shadow & top brass grommet/rod hem
            if y < 6:
                # Top curtain rod / clip band
                px[x, y] = (clamp(165 + fold * 14), clamp(150 + fold * 12), clamp(115 + fold * 8), 255)
                h[y][x] = 0.9
                s[y][x] = 160
            elif y > 122:
                # Bottom stitched hem
                b = 224 + fold * 14 + weave
                px[x, y] = (clamp(b), clamp(b - 2), clamp(b - 6), 255)
                h[y][x] = 0.72 + fold * 0.22
            else:
                b = 236 + fold * 16 + weave
                px[x, y] = (clamp(b), clamp(b - 2), clamp(b - 7), 255)
                h[y][x] = 0.55 + fold * 0.35
                ao[y][x] = clamp(235 + fold * 20)
    save_pbr("hotel_hanging_sheet", img, h, s, ao=ao, strength=2.2)


def tex_key_rack():
    """8. Mahogany hotel room key & mail cubby wall with brass keys."""
    rng = random.Random(5108)
    img = Image.new("RGB", (128, 128), (74, 40, 24))
    px = img.load()
    h = make_grid(0.85)
    s = make_grid(125)
    m = make_grid(15)
    ao = make_grid(255)

    # 4x4 grid of cubbies (each 32x32)
    for cy in range(4):
        for cx in range(4):
            x0, y0 = cx * 32, cy * 32
            has_key = ((cx * 7 + cy * 13) % 3 != 0)
            has_letter = ((cx * 5 + cy * 11) % 4 == 1)
            for dy in range(32):
                for dx in range(32):
                    x, y = x0 + dx, y0 + dy
                    grain = rng.uniform(-3.0, 3.0)
                    # Outer mahogany divider frame
                    if dx < 3 or dx >= 29 or dy < 3 or dy >= 29:
                        px[x, y] = (clamp(76 + grain), clamp(42 + grain * 0.6), clamp(24 + grain * 0.5))
                        h[y][x] = 0.95
                        s[y][x] = 135
                    # Brass room number plaque along top of cubby
                    elif 3 <= dy < 8 and 9 <= dx < 23:
                        px[x, y] = (clamp(198 + grain), clamp(164 + grain), clamp(78 + grain))
                        h[y][x] = 0.92
                        s[y][x] = 225
                        m[y][x] = 230
                    else:
                        # Recessed dark shadow interior
                        px[x, y] = (clamp(28 + grain * 0.5), clamp(16 + grain * 0.4), clamp(11 + grain * 0.3))
                        h[y][x] = 0.1
                        s[y][x] = 30
                        ao[y][x] = 120
                        # Hanging brass key & diamond tag
                        if has_key and 13 <= dx <= 18 and 10 <= dy <= 24:
                            if dy <= 15 or (15 <= dx <= 16):
                                px[x, y] = (212, 176, 82)
                                h[y][x] = 0.65
                                s[y][x] = 235
                                m[y][x] = 235
                                ao[y][x] = 235
                        # Folded cream envelope tucked at bottom
                        if has_letter and 5 <= dx <= 26 and 21 <= dy <= 27:
                            px[x, y] = (224, 214, 190)
                            h[y][x] = 0.45
                            s[y][x] = 45
                            ao[y][x] = 210
    save_pbr("hotel_key_rack", img, h, s, metal=m, ao=ao, strength=2.6)


def tex_staff_sign():
    """9. Brass-framed dark enamel 'STAFF ONLY' plaque."""
    img = Image.new("RGB", (128, 128), (24, 34, 30))
    draw = ImageDraw.Draw(img)
    # Brass outer frame & inner trim
    draw.rectangle([0, 0, 127, 127], outline=(196, 162, 78), width=8)
    draw.rectangle([12, 12, 115, 115], outline=(172, 138, 66), width=2)
    # Crisp pixel-art block lettering: "STAFF" / "ONLY" in gold
    gold = (224, 192, 104)
    # Simple geometric strokes for crisp readability at 128px
    letters_top = [
        # S
        [(20, 30, 34, 34), (20, 30, 24, 44), (20, 42, 34, 46), (30, 42, 34, 56), (20, 52, 34, 56)],
        # T
        [(38, 30, 54, 34), (44, 30, 48, 56)],
        # A
        [(58, 30, 72, 34), (58, 30, 62, 56), (68, 30, 72, 56), (58, 42, 72, 46)],
        # F
        [(76, 30, 90, 34), (76, 30, 80, 56), (76, 42, 87, 46)],
        # F
        [(94, 30, 108, 34), (94, 30, 98, 56), (94, 42, 105, 46)],
    ]
    letters_bot = [
        # O
        [(28, 70, 42, 74), (28, 92, 42, 96), (28, 70, 32, 96), (38, 70, 42, 96)],
        # N
        [(48, 70, 52, 96), (60, 70, 64, 96), (52, 74, 56, 82), (56, 82, 60, 90)],
        # L
        [(70, 70, 74, 96), (70, 92, 84, 96)],
        # Y
        [(88, 70, 92, 82), (98, 70, 102, 82), (92, 80, 98, 84), (93, 82, 97, 96)],
    ]
    for group in (letters_top, letters_bot):
        for rects in group:
            for r in rects:
                draw.rectangle(r, fill=gold)

    h = make_grid(0.5)
    s = make_grid(185)
    m = make_grid(30)
    px = img.load()
    for y in range(128):
        for x in range(128):
            r, g, b = px[x, y]
            if r > 140:
                h[y][x] = 0.92
                s[y][x] = 230
                m[y][x] = 235
    save_pbr("hotel_staff_sign", img, h, s, metal=m, strength=2.2)


def tex_bulkhead_lamp():
    """10. Warm brass-caged frosted glass industrial bulkhead wall lamp."""
    img = Image.new("RGB", (128, 128), (64, 56, 44))
    px = img.load()
    h = make_grid(0.5)
    s = make_grid(160)
    m = make_grid(180)
    emit = make_grid(255)
    for y in range(128):
        for x in range(128):
            dx = (x - 63.5) / 52.0
            dy = (y - 63.5) / 52.0
            d2 = dx * dx + dy * dy
            if d2 < 0.72:
                # Warm frosted glass globe
                glow = max(0.0, 1.0 - d2)
                px[x, y] = (clamp(235 + glow * 20), clamp(210 + glow * 35), clamp(150 + glow * 45))
                h[y][x] = 0.8 + glow * 0.35
                s[y][x] = 225
                m[y][x] = 10
                emit[y][x] = clamp(180 + glow * 65)
            elif d2 < 0.95:
                # Brass rim ring
                px[x, y] = (158, 130, 72)
                h[y][x] = 0.95
                s[y][x] = 215
                m[y][x] = 230
            else:
                px[x, y] = (54, 52, 48)
                h[y][x] = 0.3
                s[y][x] = 90
                m[y][x] = 190
            # Crossed brass wire cage bars
            if d2 < 0.85 and (abs(x - 64) <= 3 or abs(y - 64) <= 3):
                px[x, y] = (112, 92, 54)
                h[y][x] = 1.0
                s[y][x] = 200
                m[y][x] = 225
                emit[y][x] = 255
    save_pbr("hotel_bulkhead_lamp", img, h, s, metal=m, emit=emit, strength=2.4)


def write_default_loot(name: str, part0_only: bool = False):
    conds = [{"condition": "minecraft:survives_explosion"}]
    if part0_only:
        conds.append({"condition": "minecraft:block_state_property", "block": f"noclip_backrooms:{name}", "properties": {"part": "0"}})
    write_json(LOOT / f"{name}.json", {
        "type": "minecraft:block",
        "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"noclip_backrooms:{name}"}], "conditions": conds}],
        "random_sequence": f"noclip_backrooms:blocks/{name}",
    })


def write_cube_block(name: str):
    write_json(MODELS / f"{name}.json", {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": NS + name},
    })
    write_json(BLOCKSTATES / f"{name}.json", {
        "variants": {"": {"model": NS + name}},
    })
    write_json(ITEMS / f"{name}.json", {
        "model": {"type": "minecraft:model", "model": NS + name},
    })
    write_default_loot(name)


def write_facing_thin(name: str, x0, y0, z0, x1, y1, z1, tex_name: str, back_tex: str | None = None):
    textures = {"front": NS + tex_name, "particle": NS + tex_name}
    if back_tex:
        textures["back"] = NS + back_tex
    side = "#back" if back_tex else "#front"
    write_json(MODELS / f"{name}.json", {
        "parent": "minecraft:block/block",
        "textures": textures,
        "elements": [{
            "from": [x0, y0, z0],
            "to": [x1, y1, z1],
            "faces": {
                "north": {"texture": "#front"},
                "south": {"texture": side},
                "east": {"texture": side},
                "west": {"texture": side},
                "up": {"texture": side},
                "down": {"texture": side},
            },
        }],
    })
    write_json(BLOCKSTATES / f"{name}.json", {
        "variants": {
            "facing=north": {"model": NS + name},
            "facing=east": {"model": NS + name, "y": 90},
            "facing=south": {"model": NS + name, "y": 180},
            "facing=west": {"model": NS + name, "y": 270},
        },
    })
    write_json(ITEMS / f"{name}.json", {
        "model": {"type": "minecraft:model", "model": NS + name},
    })
    write_default_loot(name)


def write_blender_prop_assets(name: str, icon_tex: str, boxes: list[tuple], keep_loot: bool = True):
    """Blockstate uses big_empty (rendered by Level5PropRenderer from Blender .obj).
    Item model uses a clean miniature model for inventory/hand display."""
    variants = {}
    for part in range(6):
        for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            variants[f"facing={facing},part={part}"] = {"model": NS + "big_empty", **({"y": y} if y else {})}
    write_json(BLOCKSTATES / f"{name}.json", {"variants": variants})

    # Clean inventory item model
    textures = {"particle": NS + icon_tex, "main": NS + icon_tex}
    elems = []
    for x0, y0, z0, x1, y1, z1, t in boxes:
        if t not in textures:
            textures[t] = NS + t
        elems.append({
            "from": [x0, y0, z0],
            "to": [x1, y1, z1],
            "faces": {f: {"texture": "#" + t} for f in ("north", "south", "east", "west", "up", "down")},
        })
    write_json(MODELS / f"{name}.json", {
        "parent": "minecraft:block/block",
        "textures": textures,
        "elements": elems,
        "display": {
            "gui": {"rotation": [30, 225, 0], "scale": [0.62, 0.62, 0.62]},
            "ground": {"translation": [0, 3, 0], "scale": [0.35, 0.35, 0.35]},
            "fixed": {"scale": [0.65, 0.65, 0.65]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.4, 0.4, 0.4]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [0.45, 0.45, 0.45]},
        },
    })
    write_json(ITEMS / f"{name}.json", {
        "model": {"type": "minecraft:model", "model": NS + name},
    })

    write_default_loot(name, part0_only=True)


def main():
    # 1. Generate 10 new 128x128 labPBR architectural textures
    tex_tile_white()
    tex_tile_wainscot()
    tex_kitchen_floor()
    tex_service_wall()
    tex_terrazzo_floor()
    tex_freezer_wall()
    tex_hanging_sheet()
    tex_key_rack()
    tex_staff_sign()
    tex_bulkhead_lamp()

    # 2. Architectural blockstates / models / items
    for cube in (
        "hotel_tile_white",
        "hotel_tile_wainscot",
        "hotel_kitchen_floor",
        "hotel_service_wall",
        "hotel_terrazzo_floor",
        "hotel_freezer_wall",
    ):
        write_cube_block(cube)

    # Hanging sheet curtain (thin double-sided vertical drape in center of block)
    write_facing_thin("hotel_hanging_sheet", 0, 0, 7, 16, 16, 9, "hotel_hanging_sheet")
    # Key rack (wall-mounted mahogany cubbies)
    write_facing_thin("hotel_key_rack", 0, 0, 11, 16, 16, 16, "hotel_key_rack", "hotel_wainscot")
    # Staff Only plaque (wall-mounted)
    write_facing_thin("hotel_staff_sign", 2, 4, 14.5, 14, 12, 16, "hotel_staff_sign", "hotel_gilded_molding")
    # Industrial bulkhead wall lamp (wall-mounted)
    write_facing_thin("hotel_bulkhead_lamp", 4, 4, 11, 12, 12, 16, "hotel_bulkhead_lamp", "boiler_riveted_plate")

    # 3. 9 Blender 3D prop blocks (rendered in world via Level5PropRenderer, miniature icon in inventory)
    write_blender_prop_assets("hotel_housekeeping_cart", "hotel_wainscot", [
        (2, 1, 1, 14, 12, 15, "hotel_wainscot"),
        (3, 12, 2, 13, 15, 14, "hotel_hanging_sheet"),
    ], keep_loot=True)
    write_blender_prop_assets("hotel_linen_shelf", "hotel_wainscot", [
        (1, 0, 3, 15, 16, 13, "hotel_wainscot"),
        (2, 3, 4, 14, 14, 12, "hotel_hanging_sheet"),
    ], keep_loot=True)
    write_blender_prop_assets("hotel_kitchen_stove", "boiler_riveted_plate", [
        (1, 0, 2, 15, 12, 14, "boiler_riveted_plate"),
        (3, 12, 4, 10, 16, 11, "hotel_gilded_molding"),
    ], keep_loot=True)
    write_blender_prop_assets("hotel_prep_island", "hotel_freezer_wall", [
        (1, 0, 2, 15, 11, 14, "hotel_freezer_wall"),
        (0, 11, 1, 16, 13, 15, "hotel_walnut_floor"),
    ], keep_loot=True)
    write_blender_prop_assets("hotel_dumbwaiter", "hotel_wainscot", [
        (1, 0, 2, 15, 16, 15, "hotel_wainscot"),
        (3, 2, 1, 13, 14, 3, "hotel_gilded_molding"),
    ], keep_loot=False)
    write_blender_prop_assets("hotel_vintage_washer", "hotel_porcelain", [
        (2, 0, 3, 14, 13, 13, "hotel_porcelain"),
        (4, 13, 5, 12, 16, 11, "hotel_gilded_molding"),
    ], keep_loot=True)
    write_blender_prop_assets("hotel_vanity_sink", "hotel_marble_white", [
        (1, 9, 2, 15, 12, 14, "hotel_marble_white"),
        (6, 12, 10, 10, 16, 13, "hotel_gilded_molding"),
    ], keep_loot=True)
    write_blender_prop_assets("hotel_vintage_toilet", "hotel_porcelain", [
        (4, 0, 3, 12, 8, 12, "hotel_porcelain"),
        (3, 8, 10, 13, 16, 15, "hotel_wainscot"),
    ], keep_loot=True)
    write_blender_prop_assets("hotel_switchboard", "hotel_wainscot", [
        (1, 0, 3, 15, 10, 14, "hotel_wainscot"),
        (1, 10, 8, 15, 16, 14, "hotel_key_rack"),
    ], keep_loot=True)

    print("Generated 10 labPBR textures + block/item assets for 19 new Level 5 blocks.")


if __name__ == "__main__":
    main()
