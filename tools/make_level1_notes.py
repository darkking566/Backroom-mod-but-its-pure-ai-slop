"""Level 1 landing notes (level1/LandingNotes, docs/1-遊戲玩法/README.md "Level 1 落點附近的紙條").

Draws two 64 px prop textures with labPBR _n/_s, and writes their models and the landing_note blockstate:
  landing_note_exit   a page torn out of a ruled notebook, ink scrawl and a sketch of stairs going down
  landing_note_rumor  a yellowed sheet folded in four, pencil scrawl and a ringed mark
Safe to rerun: it only touches these files.

Run from the repository root:  py -I tools/make_level1_notes.py
"""
import json
import math
import os
import random

from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src/main/resources/assets/noclip_backrooms")
TEX = os.path.join(ASSETS, "textures/block/level1")
MODELS = os.path.join(ASSETS, "models/block/level1")
SIZE = 64


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    for attempt in range(5):  # Windows now and then answers Errno 22
        try:
            with open(path, "w", encoding="utf-8", newline="\n") as f:
                json.dump(data, f, ensure_ascii=False, indent=2)
                f.write("\n")
            return
        except OSError:
            if attempt == 4:
                raise


def save(img, name):
    for attempt in range(5):
        try:
            img.save(os.path.join(TEX, name + ".png"))
            return
        except OSError:
            if attempt == 4:
                raise


def scrawl(draw, rng, x0, x1, y, colour, jitter=1):
    """One line of handwriting: short strokes of varying height along y."""
    x = x0
    while x < x1:
        w = rng.randint(2, 5)
        if rng.random() < 0.15:
            x += w + 2  # a gap between words
            continue
        pts = [(x + i, y + rng.randint(-jitter, jitter) - (rng.random() < 0.2) * 2) for i in range(w)]
        draw.line(pts, fill=colour, width=1)
        x += w


def heights(rng, torn_top, folds):
    """A height map: gentle crumple, a fold crease or two, the torn edge thinner."""
    h = Image.new("L", (SIZE, SIZE), 200)
    px = h.load()
    for y in range(SIZE):
        for x in range(SIZE):
            v = 200 + rng.randint(-6, 6)
            v += int(10 * math.sin(x * 0.21 + y * 0.13) + 8 * math.sin(y * 0.29 - x * 0.07))
            for axis, at in folds:
                d = abs((x if axis == "x" else y) - at)
                if d < 3:
                    v -= (3 - d) * 14
            px[x, y] = max(0, min(255, v))
    if torn_top:
        for x in range(SIZE):
            for y in range(3):
                px[x, y] = max(0, px[x, y] - 50)
    return h.filter(ImageFilter.GaussianBlur(0.8))


def pbr(name, colour, height, smooth, porosity):
    """labPBR maps from a height map: normal in RG, ambient occlusion in B, height in A; and the specular map."""
    hp = height.load()
    n = Image.new("RGBA", (SIZE, SIZE))
    s = Image.new("RGBA", (SIZE, SIZE))
    cp = colour.load()
    for y in range(SIZE):
        for x in range(SIZE):
            dx = (hp[(x + 1) % SIZE, y] - hp[(x - 1) % SIZE, y]) / 255.0 * 2.5
            dy = (hp[x, (y + 1) % SIZE] - hp[x, (y - 1) % SIZE]) / 255.0 * 2.5
            length = math.sqrt(dx * dx + dy * dy + 1)
            nx, ny = -dx / length, -dy / length
            ao = 255 - max(0, 190 - hp[x, y]) // 2
            n.putpixel((x, y), (int((nx * 0.5 + 0.5) * 255), int((ny * 0.5 + 0.5) * 255), ao, hp[x, y]))
            # ink is a touch glossier than the paper
            inked = sum(cp[x, y][:3]) < 330
            s.putpixel((x, y), (smooth + (40 if inked else 0), 10, porosity, 255))
    save(n, name + "_n")
    save(s, name + "_s")


def paper(rng, base, spread):
    img = Image.new("RGBA", (SIZE, SIZE))
    for y in range(SIZE):
        for x in range(SIZE):
            d = rng.randint(-spread, spread)
            img.putpixel((x, y), tuple(max(0, min(255, c + d)) for c in base) + (255,))
    return img


def exit_note():
    rng = random.Random(1101)
    img = paper(rng, (226, 222, 206), 5)
    draw = ImageDraw.Draw(img)
    # ruled lines and the red margin
    for y in range(9, SIZE, 6):
        draw.line((0, y, SIZE, y), fill=(150, 170, 200, 255))
    draw.line((9, 0, 9, SIZE), fill=(196, 110, 104, 255))
    # torn top: ragged bites out of the edge, darker where it frayed
    for x in range(SIZE):
        depth = rng.randint(0, 2)
        for y in range(depth):
            img.putpixel((x, y), (190, 184, 166, 255))
    # damp stain in a corner
    for y in range(SIZE):
        for x in range(SIZE):
            d = math.hypot(x - 52, y - 54)
            if d < 13:
                r, g, b, a = img.getpixel((x, y))
                k = (13 - d) / 13 * 0.18
                img.putpixel((x, y), (int(r * (1 - k)), int(g * (1 - k)), int(b * (1 - k * 1.4)), a))
    ink = (34, 38, 70, 255)
    for i, y in enumerate((14, 20, 26)):
        scrawl(draw, rng, 12, 58 - i * 6, y, ink)
    # a sketch of stairs going down into a hole, and an arrow
    sx, sy = 16, 34
    for step in range(4):
        draw.line((sx + step * 6, sy + step * 5, sx + step * 6 + 6, sy + step * 5), fill=ink)
        draw.line((sx + step * 6 + 6, sy + step * 5, sx + step * 6 + 6, sy + step * 5 + 5), fill=ink)
    draw.rectangle((40, 52, 50, 56), fill=(20, 20, 26, 255))
    draw.line((50, 32, 50, 44), fill=(150, 40, 36, 255), width=2)
    draw.polygon([(46, 42), (54, 42), (50, 48)], fill=(150, 40, 36, 255))
    scrawl(draw, rng, 12, 36, 58, ink)
    save(img, "landing_note_exit")
    pbr("landing_note_exit", img, heights(rng, True, []), 46, 50)


def rumor_note():
    rng = random.Random(1102)
    img = paper(rng, (204, 188, 146), 7)
    draw = ImageDraw.Draw(img)
    # folded in four: creases a shade darker, the quarters a little different in tone
    for qx in (0, 1):
        for qy in (0, 1):
            k = rng.uniform(-0.05, 0.05)
            for y in range(qy * 32, qy * 32 + 32):
                for x in range(qx * 32, qx * 32 + 32):
                    r, g, b, a = img.getpixel((x, y))
                    img.putpixel((x, y), (int(r * (1 + k)), int(g * (1 + k)), int(b * (1 + k)), a))
    draw.line((32, 0, 32, SIZE), fill=(160, 144, 106, 255))
    draw.line((0, 32, SIZE, 32), fill=(166, 150, 112, 255))
    # brown edges, as if it had been carried a long time
    for y in range(SIZE):
        for x in range(SIZE):
            edge = min(x, y, SIZE - 1 - x, SIZE - 1 - y)
            if edge < 4:
                r, g, b, a = img.getpixel((x, y))
                k = (4 - edge) * 0.06
                img.putpixel((x, y), (int(r * (1 - k)), int(g * (1 - k * 1.3)), int(b * (1 - k * 1.8)), a))
    pencil = (78, 74, 70, 255)
    for y in (8, 14, 20, 26, 38, 44, 50):
        scrawl(draw, rng, 6, 58 - rng.randint(0, 14), y, pencil)
    # a ringed mark, gone over twice
    draw.ellipse((40, 47, 56, 61), outline=(150, 46, 40, 255))
    draw.ellipse((41, 48, 57, 60), outline=(150, 46, 40, 255))
    save(img, "landing_note_rumor")
    pbr("landing_note_rumor", img, heights(rng, False, [("x", 32), ("y", 32)]), 34, 58)


def model(name, texture, rotation):
    face = {"texture": "#paper", "uv": [0, 0, 16, 16]}
    edge = {"texture": "#paper", "uv": [0, 0, 16, 1]}
    element = {"from": [3, 0, 3], "to": [13, 0.25, 13],
               "faces": {"up": face, "down": face, "north": edge, "south": edge, "east": edge, "west": edge}}
    if rotation:
        element["rotation"] = {"angle": rotation, "axis": "y", "origin": [8, 0, 8]}
    write_json(os.path.join(MODELS, name + ".json"), {
        "parent": "minecraft:block/block",
        "textures": {"particle": "noclip_backrooms:block/level1/" + texture, "paper": "noclip_backrooms:block/level1/" + texture},
        "elements": [element]})


def blockstate():
    variants = {}
    turns = {"north": 0, "east": 90, "south": 180, "west": 270}
    for kind in ("exit", "rumor"):
        for variant in (0, 1):
            for facing, y in turns.items():
                entry = {"model": "noclip_backrooms:block/level1/landing_note_" + kind + ("_askew" if variant else "")}
                if y:
                    entry["y"] = y
                variants["facing=%s,kind=%s,variant=%d" % (facing, kind, variant)] = entry
    write_json(os.path.join(ASSETS, "blockstates/landing_note.json"), {"variants": variants})


def main():
    os.makedirs(TEX, exist_ok=True)
    exit_note()
    rumor_note()
    for kind in ("exit", "rumor"):
        model("landing_note_" + kind, "landing_note_" + kind, 0)
        model("landing_note_" + kind + "_askew", "landing_note_" + kind, 22.5)
    blockstate()
    print("landing notes written")


if __name__ == "__main__":
    main()
