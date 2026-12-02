"""Dedicated asset generator for Level 5 Phase 3 multi-block machines & iconic props.

Upgrades boiler_horizontal (3x1x2) and boiler_furnace (2x1x2) to Level5BigBlock multi-part models,
and creates hotel_grand_piano (2x2x1), hotel_billiard_table (2x3x1), hotel_clawfoot_tub (1x2x1),
plus hotel_damask_face (128x128 labPBR face-in-wallpaper block).
"""

import json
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


def box_el(x0, y0, z0, x1, y1, z1, tex_ref):
    return {
        "from": [round(x0, 2), round(y0, 2), round(z0, 2)],
        "to": [round(x1, 2), round(y1, 2), round(z1, 2)],
        "faces": {f: {"texture": tex_ref} for f in ("north", "south", "east", "west", "up", "down")},
    }


def write_big(name, width, depth, boxes, textures):
    tex = {"particle": NS + next(iter(textures.values()))}
    tex.update({k: NS + v for k, v in textures.items()})
    height = int(max(b[4] for b in boxes) + 15) // 16
    count = width * depth * height
    variants = {}
    for part in range(6):
        model = "big_empty"
        if part < count:
            model = f"{name}_{part}"
            ox, oz, oy = part % width * 16, part // width % depth * 16, part // (width * depth) * 16
            elems = [
                box_el(
                    max(x0 - ox, 0),
                    max(y0 - oy, 0),
                    max(z0 - oz, 0),
                    min(x1 - ox, 16),
                    min(y1 - oy, 16),
                    min(z1 - oz, 16),
                    "#" + t,
                )
                for x0, y0, z0, x1, y1, z1, t in boxes
                if x0 < ox + 16 and x1 > ox and y0 < oy + 16 and y1 > oy and z0 < oz + 16 and z1 > oz
            ]
            write_json(MODELS / f"{model}.json", {"parent": "minecraft:block/block", "textures": tex, "elements": elems})
        for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            variants[f"facing={facing},part={part}"] = {"model": NS + model, **({"y": y} if y else {})}
    write_json(BLOCKSTATES / f"{name}.json", {"variants": variants})

    dx, dy, dz = width * 8 - 8, max(height * 8 - 8, 0), depth * 8 - 8
    scale = round(0.8 / max(width, depth, height, 1.4), 3)
    write_json(
        MODELS / f"{name}.json",
        {
            "parent": "minecraft:block/block",
            "textures": tex,
            "elements": [box_el(x0 - dx, y0 - dy, z0 - dz, x1 - dx, y1 - dy, z1 - dz, "#" + t) for x0, y0, z0, x1, y1, z1, t in boxes],
            "display": {
                "gui": {"rotation": [30, 225, 0], "scale": [scale] * 3},
                "ground": {"translation": [0, 3, 0], "scale": [scale * 0.55] * 3},
                "fixed": {"scale": [scale * 1.1] * 3},
                "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [scale * 0.67] * 3},
                "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [scale * 0.74] * 3},
            },
        },
    )
    write_json(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": NS + name}})

    loot = LOOT / f"{name}.json"
    table = (
        json.loads(loot.read_text(encoding="utf-8"))
        if loot.exists()
        else {
            "type": "minecraft:block",
            "pools": [
                {
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": f"noclip_backrooms:{name}"}],
                    "conditions": [{"condition": "minecraft:survives_explosion"}],
                }
            ],
            "random_sequence": f"noclip_backrooms:blocks/{name}",
        }
    )
    first = {"condition": "minecraft:block_state_property", "block": f"noclip_backrooms:{name}", "properties": {"part": "0"}}
    for pool in table["pools"]:
        if first not in pool.setdefault("conditions", []):
            pool["conditions"].append(first)
    write_json(loot, table)


def make_textures():
    # 1. hotel_damask_face (128x128 opaque RGB + subtle embossed face in damask + matching labPBR normal)
    src = TEX / "hotel_damask_red.png"
    base = Image.open(src).convert("RGB").resize((128, 128), Image.NEAREST) if src.exists() else Image.new("RGB", (128, 128), (112, 24, 28))
    px = base.load()

    # Build a smooth heightfield h in [-1, 1] for a face pressing softly from behind the wallpaper
    import math
    height = [[0.0] * 128 for _ in range(128)]
    for y in range(128):
        for x in range(128):
            # Soft oval head pressing outward
            hx = (x - 63.5) / 26.0
            hy = (y - 62.0) / 36.0
            hd = hx * hx + hy * hy
            h = max(0.0, 1.0 - hd) ** 1.5 * 0.55 if hd < 1.0 else 0.0

            # Brow ridge highlight
            bx = (x - 63.5) / 20.0
            by = (y - 45.0) / 6.0
            bd = bx * bx + by * by
            if bd < 1.0:
                h += (1.0 - bd) * 0.22

            # Sunken eye sockets
            for ex_c in (50.0, 77.0):
                ex = (x - ex_c) / 8.5
                ey = (y - 54.0) / 6.0
                ed = ex * ex + ey * ey
                if ed < 1.0:
                    h -= (1.0 - ed) ** 1.4 * 0.85

            # Narrow nose bridge
            nx = (x - 63.5) / 4.2
            ny = (y - 66.0) / 11.0
            nd = nx * nx + ny * ny
            if nd < 1.0:
                h += (1.0 - nd) * 0.35

            # Hollow slightly parted mouth
            mx = (x - 63.5) / 11.0
            my = (y - 84.0) / 6.5
            md = mx * mx + my * my
            if md < 1.0:
                h -= (1.0 - md) ** 1.3 * 0.78

            height[y][x] = max(-1.0, min(1.0, h))

    # Apply subtle shading & pale tint directly onto the wallpaper pixels (fully opaque RGB)
    for y in range(128):
        for x in range(128):
            h = height[y][x]
            if abs(h) < 0.01:
                continue
            r, g, b = px[x, y]
            # Directional lighting from upper-left to give cloth-stretched relief
            gx = height[y][min(127, x + 1)] - height[y][max(0, x - 1)]
            gy = height[min(127, y + 1)][x] - height[max(0, y - 1)][x]
            relief = (-gx * 0.65 - gy * 0.85) * 42.0
            if h >= 0.0:
                # Slightly stretched/faded velvet over raised features
                nr = r + h * 34.0 + relief
                ng = g + h * 18.0 + relief * 0.6
                nb = b + h * 16.0 + relief * 0.6
            else:
                # Dark recessed sockets/mouth (keep fabric texture faintly visible)
                darken = 1.0 + h * 0.72  # down to ~0.28x brightness
                nr = r * darken + relief * 0.4
                ng = g * darken + relief * 0.3
                nb = b * darken + relief * 0.3
            px[x, y] = (
                max(0, min(255, int(nr))),
                max(0, min(255, int(ng))),
                max(0, min(255, int(nb))),
            )

    base.save(TEX / "hotel_damask_face.png")

    # labPBR normal map: blend face relief slopes into damask normal map
    ref_n = TEX / "hotel_damask_red_n.png"
    norm = Image.open(ref_n).convert("RGBA").resize((128, 128), Image.NEAREST) if ref_n.exists() else Image.new("RGBA", (128, 128), (128, 128, 255, 255))
    npx = norm.load()
    for y in range(128):
        for x in range(128):
            gx = height[y][min(127, x + 1)] - height[y][max(0, x - 1)]
            gy = height[min(127, y + 1)][x] - height[max(0, y - 1)][x]
            if abs(gx) < 0.002 and abs(gy) < 0.002:
                continue
            r, g, b, a = npx[x, y]
            nx_v = max(0, min(255, int(r - gx * 160.0)))
            ny_v = max(0, min(255, int(g - gy * 160.0)))
            npx[x, y] = (nx_v, ny_v, b, a)
    norm.save(TEX / "hotel_damask_face_n.png")

    ref_s = TEX / "hotel_damask_red_s.png"
    if ref_s.exists():
        Image.open(ref_s).convert("RGBA").resize((128, 128), Image.NEAREST).save(TEX / "hotel_damask_face_s.png")
    else:
        Image.new("RGBA", (128, 128), (24, 0, 0, 255)).save(TEX / "hotel_damask_face_s.png")

    # 2. hotel_piano_keys (64x64 opaque RGB)
    keys = Image.new("RGB", (64, 64), (236, 230, 214))
    kd = ImageDraw.Draw(keys)
    for x in range(0, 64, 8):
        kd.line([(x, 0), (x, 63)], fill=(120, 112, 100), width=1)
        if (x // 8) % 7 not in (2, 6):
            kd.rectangle((x + 5, 0, x + 9, 36), fill=(24, 20, 22))
    keys.save(TEX / "hotel_piano_keys.png")

    # 3. hotel_billiard_felt (128x128 opaque RGB)
    felt = Image.new("RGB", (128, 128), (22, 102, 58))
    fd = ImageDraw.Draw(felt)
    for y in range(0, 128, 4):
        for x in range(0, 128, 4):
            shade = ((x * 7 + y * 13) % 11) - 5
            fd.rectangle((x, y, x + 3, y + 3), fill=(22 + shade, 102 + shade, 58 + shade))
    fd.line([(20, 0), (20, 127)], fill=(115, 165, 130), width=1)
    felt.save(TEX / "hotel_billiard_felt.png")

    # 4. hotel_porcelain (128x128 opaque RGB)
    porc = Image.new("RGB", (128, 128), (235, 232, 224))
    pd = ImageDraw.Draw(porc)
    for y in range(0, 128, 8):
        shade = 232 + (y % 16) // 4
        pd.rectangle((0, y, 127, y + 7), fill=(shade, shade - 2, shade - 8))
    porc.save(TEX / "hotel_porcelain.png")


def make_models():
    # 1. boiler_horizontal (2x1x2 = 4 parts, 32 x 30 x 16 — leaves 7x7 center walkway open)
    write_big(
        "boiler_horizontal",
        2,
        1,
        [
            # Heavy steel cradle supports
            (3, 0, 2, 8, 5, 14, "iron"),
            (24, 0, 2, 29, 5, 14, "iron"),
            # Main horizontal drum body (octagonal profile)
            (1, 5, 2, 31, 25, 14, "drum"),
            (1, 8, 0, 31, 22, 16, "drum"),
            (1, 25, 4, 31, 27, 12, "drum"),
            # Riveted brass pressure bands
            (8, 4.5, 0, 10, 26.5, 16, "brass"),
            (22, 4.5, 0, 24, 26.5, 16, "brass"),
            # Top steam dome & exhaust stack collar
            (12, 26, 4, 20, 30, 12, "iron"),
            # Front firebox hatch
            (30, 9, 4, 32, 20, 12, "front"),
        ],
        {"drum": "boiler_riveted_plate", "iron": "boiler_iron", "brass": "hotel_brass", "front": "boiler_furnace_front"},
    )

    # 2. boiler_furnace (2x1x2 = 4 parts, 32 x 30 x 16)
    write_big(
        "boiler_furnace",
        2,
        1,
        [
            # Heavy brick & iron base
            (0, 0, 1, 32, 4, 15, "brick"),
            # Main twin-chamber furnace housing
            (1, 4, 1, 31, 26, 15, "iron"),
            # Glowing firebox doors on front (-Z)
            (4, 6, 0, 14, 19, 2, "front"),
            (18, 6, 0, 28, 19, 2, "front"),
            # Upper exhaust hood & flue
            (6, 26, 3, 26, 30, 13, "iron"),
            (13, 24, 0, 19, 26, 2, "brass"),
        ],
        {"front": "boiler_furnace_front", "iron": "boiler_iron", "brick": "boiler_brick", "brass": "hotel_brass"},
    )

    # 3. hotel_grand_piano (2x2x1 = 4 parts, 32 x 16 x 32)
    write_big(
        "hotel_grand_piano",
        2,
        2,
        [
            # Three tapered mahogany legs + pedal lyre
            (3, 0, 3, 6, 9, 6, "wood"),
            (26, 0, 3, 29, 9, 6, "wood"),
            (14, 0, 25, 18, 9, 28, "wood"),
            (13, 1, 5, 19, 9, 7, "brass"),
            # Main soundboard body (asymmetric grand curve)
            (2, 9, 4, 30, 14, 18, "wood"),
            (4, 9, 18, 28, 14, 26, "wood"),
            (8, 9, 26, 24, 14, 30, "wood"),
            # Ivory keyboard deck at front (-Z)
            (4, 9.5, 1, 28, 11.5, 4.5, "keys"),
            # Propped lid & brass stick
            (3, 14, 5, 29, 15.8, 25, "wood"),
            (26, 14, 10, 27, 16, 11, "brass"),
        ],
        {"wood": "hotel_wood_panel", "keys": "hotel_piano_keys", "brass": "hotel_brass"},
    )

    # 4. hotel_billiard_table (2x3x1 = 6 parts, 32 x 14 x 48)
    write_big(
        "hotel_billiard_table",
        2,
        3,
        [
            # Four carved mahogany legs
            (2, 0, 2, 6, 9, 6, "wood"),
            (26, 0, 2, 30, 9, 6, "wood"),
            (2, 0, 42, 6, 9, 46, "wood"),
            (26, 0, 42, 30, 9, 46, "wood"),
            # Apron & slate bed
            (2, 9, 2, 30, 12, 46, "wood"),
            (4, 12, 4, 28, 13, 44, "felt"),
            # Raised mahogany cushion rails
            (2, 12, 2, 30, 14, 4, "wood"),
            (2, 12, 44, 30, 14, 46, "wood"),
            (2, 12, 4, 4, 14, 44, "wood"),
            (28, 12, 4, 30, 14, 44, "wood"),
            # Brass corner & side pocket trim
            (1.8, 12.2, 1.8, 4.5, 14.2, 4.5, "brass"),
            (27.5, 12.2, 1.8, 30.2, 14.2, 4.5, "brass"),
            (1.8, 12.2, 43.5, 4.5, 14.2, 46.2, "brass"),
            (27.5, 12.2, 43.5, 30.2, 14.2, 46.2, "brass"),
            (1.8, 12.2, 22.5, 4.2, 14.2, 25.5, "brass"),
            (27.8, 12.2, 22.5, 30.2, 14.2, 25.5, "brass"),
        ],
        {"felt": "hotel_billiard_felt", "wood": "hotel_mahogany", "brass": "hotel_brass"},
    )

    # 5. hotel_clawfoot_tub (1x2x1 = 2 parts, 16 x 13 x 32)
    write_big(
        "hotel_clawfoot_tub",
        1,
        2,
        [
            # Four brass claw feet
            (2, 0, 3, 4.5, 3, 5.5, "brass"),
            (11.5, 0, 3, 14, 3, 5.5, "brass"),
            (2, 0, 26.5, 4.5, 3, 29, "brass"),
            (11.5, 0, 26.5, 14, 3, 29, "brass"),
            # Porcelain tub bottom & walls (hollow basin)
            (1.5, 3, 2, 14.5, 5, 30, "porcelain"),
            (1.5, 5, 2, 14.5, 12.5, 4, "porcelain"),
            (1.5, 5, 28, 14.5, 12.5, 30, "porcelain"),
            (1.5, 5, 4, 3.5, 12.5, 28, "porcelain"),
            (12.5, 5, 4, 14.5, 12.5, 28, "porcelain"),
            # Brass faucet at foot end
            (7, 11, 2, 9, 13, 5, "brass"),
        ],
        {"porcelain": "hotel_porcelain", "brass": "hotel_brass"},
    )

    # 6. hotel_damask_face (1x1x1 full cube)
    write_json(MODELS / "hotel_damask_face.json", {"parent": "minecraft:block/cube_all", "textures": {"all": NS + "hotel_damask_face"}})
    write_json(BLOCKSTATES / "hotel_damask_face.json", {"variants": {"": {"model": NS + "hotel_damask_face"}}})
    write_json(ITEMS / "hotel_damask_face.json", {"model": {"type": "minecraft:model", "model": NS + "hotel_damask_face"}})


def update_lang():
    zh_add = {
        "block.noclip_backrooms.hotel_damask_face": "人臉錦緞壁紙",
        "block.noclip_backrooms.hotel_grand_piano": "旅館三角鋼琴",
        "block.noclip_backrooms.hotel_billiard_table": "復古撞球桌",
        "block.noclip_backrooms.hotel_clawfoot_tub": "獅爪瓷浴缸",
        "message.noclip_backrooms.level5.micro.piano_play": "你輕觸泛黃的象牙琴鍵，低沉的爵士和弦在空蕩的大廳裡緩緩迴盪。",
        "message.noclip_backrooms.level5.micro.face_wallpaper": "暗紅花紋裡那張模糊的臉似乎眨了一下眼……別盯著壁紙太久。",
        "message.noclip_backrooms.level5.micro.tub_fill": "你從微溫的獅爪浴缸裡裝滿了一瓶清澈的杏仁水。",
        "message.noclip_backrooms.level5.micro.tub_stale": "浴缸裡的積水已經混濁發涼，只留下一圈水漬。",
    }
    en_add = {
        "block.noclip_backrooms.hotel_damask_face": "Face-in-Damask Wallpaper",
        "block.noclip_backrooms.hotel_grand_piano": "Hotel Grand Piano",
        "block.noclip_backrooms.hotel_billiard_table": "Vintage Billiard Table",
        "block.noclip_backrooms.hotel_clawfoot_tub": "Clawfoot Porcelain Tub",
        "message.noclip_backrooms.level5.micro.piano_play": "You press the yellowed ivory keys; a melancholy jazz chord echoes down the empty hall.",
        "message.noclip_backrooms.level5.micro.face_wallpaper": "The faint face woven into the crimson damask just blinked... don't stare at the wallpaper.",
        "message.noclip_backrooms.level5.micro.tub_fill": "You fill a glass bottle with clear Almond Water from the warm clawfoot tub.",
        "message.noclip_backrooms.level5.micro.tub_stale": "Only lukewarm, cloudy water remains in the porcelain basin.",
    }
    for path, add in [
        (ASSETS / "lang/zh_tw.json", zh_add),
        (ASSETS / "lang/en_us.json", en_add),
    ]:
        data = json.loads(path.read_text(encoding="utf-8"))
        data.update(add)
        path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    make_textures()
    make_models()
    update_lang()
    print("Generated Level 5 Phase 3 textures, multi-block models, and lang keys.")
