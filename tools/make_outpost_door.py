"""The outposts' doors to the headquarters (headquarters/OutpostDoorBlock, docs/1-遊戲玩法/組織與總部維度.md).

Draws a steel door two blocks high (64 px each half, with labPBR _n/_s), writes the lower and upper models and the
blockstate for every organisation (property org = its place in Headquarters.ORGS; one look for all for now).
Safe to rerun: it only touches these files.

Run from the repository root:  py -I tools/make_outpost_door.py
"""
import json
import math
import os
import random

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src/main/resources/assets/noclip_backrooms")
TEX = os.path.join(ASSETS, "textures/block/headquarters")
MODELS = os.path.join(ASSETS, "models/block/headquarters")
ORGS = 15
S = 64


def retry(fn):
    for attempt in range(5):  # Windows now and then answers Errno 22
        try:
            return fn()
        except OSError:
            if attempt == 4:
                raise


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)

    def go():
        with open(path, "w", encoding="utf-8", newline="\n") as f:
            json.dump(data, f, ensure_ascii=False, indent=2)
            f.write("\n")
    retry(go)


def save(img, name):
    retry(lambda: img.save(os.path.join(TEX, name + ".png")))


def steel(rng):
    img = Image.new("RGBA", (S, S))
    for y in range(S):
        for x in range(S):
            d = rng.randint(-6, 6) + int(3 * math.sin(y * 0.9))  # brushed
            img.putpixel((x, y), (92 + d, 98 + d, 104 + d, 255))
    return img


def frame(draw):
    """The frame round the leaf: darker steel, two pixels wide at the sides."""
    draw.rectangle((0, 0, 3, S - 1), fill=(54, 58, 62, 255))
    draw.rectangle((S - 4, 0, S - 1, S - 1), fill=(54, 58, 62, 255))


def lower():
    rng = random.Random(501)
    img = steel(rng)
    d = ImageDraw.Draw(img)
    frame(d)
    # a kick plate with hazard stripes, and the panel above it
    for x in range(4, S - 4):
        for y in range(52, S):
            img.putpixel((x, y), (214, 176, 40, 255) if (x + y) // 5 % 2 == 0 else (30, 30, 30, 255))
    d.rectangle((8, 6, S - 9, 46), outline=(70, 74, 80, 255))
    # the handle bar
    d.rectangle((S - 16, 2, S - 12, 18), fill=(170, 172, 176, 255))
    for x in (6, S - 7):
        for y in (8, 28, 44):
            d.point((x, y), fill=(150, 152, 156, 255))
    return img


def upper():
    rng = random.Random(502)
    img = steel(rng)
    d = ImageDraw.Draw(img)
    frame(d)
    # a wired glass window, and the organisation's plate over the door
    d.rectangle((18, 22, S - 19, 46), fill=(40, 56, 64, 255), outline=(60, 64, 70, 255))
    for x in range(20, S - 19, 6):
        d.line((x, 23, x, 45), fill=(70, 84, 90, 255))
    for y in range(24, 46, 6):
        d.line((19, y, S - 20, y), fill=(70, 84, 90, 255))
    d.rectangle((8, 4, S - 9, 14), fill=(28, 70, 120, 255), outline=(200, 200, 200, 255))
    d.rectangle((12, 8, S - 13, 10), fill=(220, 224, 230, 255))
    for x in (6, S - 7):
        for y in (20, 40, 58):
            d.point((x, y), fill=(150, 152, 156, 255))
    return img


def pbr(name, img):
    """Flat normal with a little height for the panel edges; steel is smooth and metallic (F0 in G)."""
    n = Image.new("RGBA", (S, S))
    s = Image.new("RGBA", (S, S))
    px = img.load()
    for y in range(S):
        for x in range(S):
            r, g, b, _ = px[x, y]
            light = (r + g + b) / 3
            n.putpixel((x, y), (128, 128, 255, int(150 + light / 3)))
            painted = abs(r - b) > 40  # stripes and the plate are paint, not bare steel
            s.putpixel((x, y), (120 if painted else 170, 40 if painted else 230, 0, 255))
    save(n, name + "_n")
    save(s, name + "_s")


def model(half):
    tex = "noclip_backrooms:block/headquarters/outpost_door_" + half
    face = {"texture": "#door", "uv": [0, 0, 16, 16]}
    edge = {"texture": "#door", "uv": [0, 0, 1, 16]}
    top = {"texture": "#door", "uv": [0, 0, 16, 1]}
    write_json(os.path.join(MODELS, "outpost_door_" + half + ".json"), {
        "parent": "minecraft:block/block",
        "textures": {"particle": tex, "door": tex},
        "elements": [{"from": [0, 0, 6], "to": [16, 16, 10],
                      "faces": {"north": face, "south": face, "east": edge, "west": edge, "up": top, "down": top}}]})


def blockstate():
    variants = {}
    for org in range(ORGS):
        for half in ("lower", "upper"):
            for axis, y in (("x", 0), ("z", 90)):
                entry = {"model": "noclip_backrooms:block/headquarters/outpost_door_" + half}
                if y:
                    entry["y"] = y
                variants["axis=%s,half=%s,org=%d" % (axis, half, org)] = entry
    write_json(os.path.join(ASSETS, "blockstates/outpost_door.json"), {"variants": variants})


def main():
    os.makedirs(TEX, exist_ok=True)
    for name, img in (("outpost_door_lower", lower()), ("outpost_door_upper", upper())):
        save(img, name)
        pbr(name, img)
    model("lower")
    model("upper")
    blockstate()
    print("outpost door written")


if __name__ == "__main__":
    main()
