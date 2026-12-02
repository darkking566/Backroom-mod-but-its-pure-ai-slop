"""The codex's frames and the memorial in the headquarters (headquarters/Codex, CodexFrameBlock, Memorial).

Draws 64 px textures with labPBR _n/_s (dark oak for the frame's rails, black felt for its backing, a granite plinth and
a polished black stele with engraved rows for the memorial) and writes their models and blockstates.
Safe to rerun: it only touches these files.

Run from the repository root:  py -I tools/make_codex.py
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
S = 64
NS = "noclip_backrooms:block/headquarters/"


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


def save(img, name, smooth, f0, porosity):
    retry(lambda: img.save(os.path.join(TEX, name + ".png")))
    px = img.load()
    n = Image.new("RGBA", (S, S))
    s = Image.new("RGBA", (S, S))
    for y in range(S):
        for x in range(S):
            light = sum(px[x, y][:3]) / 3
            dx = (sum(px[(x + 1) % S, y][:3]) - sum(px[(x - 1) % S, y][:3])) / 765 * 1.5
            dy = (sum(px[x, (y + 1) % S][:3]) - sum(px[x, (y - 1) % S][:3])) / 765 * 1.5
            length = math.sqrt(dx * dx + dy * dy + 1)
            n.putpixel((x, y), (int((-dx / length * 0.5 + 0.5) * 255), int((-dy / length * 0.5 + 0.5) * 255), 255, int(160 + light / 3)))
            s.putpixel((x, y), (smooth, f0, porosity, 255))
    retry(lambda: n.save(os.path.join(TEX, name + "_n.png")))
    retry(lambda: s.save(os.path.join(TEX, name + "_s.png")))


def noise(rng, base, spread):
    img = Image.new("RGBA", (S, S))
    for y in range(S):
        for x in range(S):
            d = rng.randint(-spread, spread)
            img.putpixel((x, y), tuple(max(0, min(255, c + d)) for c in base) + (255,))
    return img


def wood():
    rng = random.Random(701)
    img = Image.new("RGBA", (S, S))
    for y in range(S):
        for x in range(S):
            grain = 10 * math.sin(y * 0.55 + 2.0 * math.sin(x * 0.11)) + rng.randint(-5, 5)
            img.putpixel((x, y), (int(74 + grain), int(50 + grain * 0.7), int(32 + grain * 0.5), 255))
    save(img, "codex_frame_wood", 120, 10, 30)


def felt():
    rng = random.Random(702)
    save(noise(rng, (26, 26, 30), 4), "codex_frame_backing", 20, 10, 60)


def plinth():
    rng = random.Random(703)
    img = noise(rng, (112, 108, 104), 14)
    d = ImageDraw.Draw(img)
    for _ in range(40):
        x, y = rng.randrange(S), rng.randrange(S)
        d.point((x, y), fill=(60, 58, 56, 255))
    save(img, "memorial_plinth", 60, 10, 20)


def stele():
    rng = random.Random(704)
    img = noise(rng, (28, 30, 32), 3)
    d = ImageDraw.Draw(img)
    # an engraved title, then rows of names, cut pale into the polished black
    d.rectangle((14, 6, 50, 9), fill=(150, 146, 136, 255))
    for row in range(8):
        y = 16 + row * 6
        length = rng.randint(22, 40)
        x0 = 12 + rng.randint(0, 4)
        for x in range(x0, x0 + length):
            if rng.random() < 0.82:
                d.point((x, y), fill=(120, 118, 112, 255))
                if rng.random() < 0.4:
                    d.point((x, y + 1), fill=(96, 94, 90, 255))
    save(img, "memorial_stele", 200, 30, 0)


def box(frm, to, tex, uv_full=True):
    faces = {}
    for face in ("north", "south", "east", "west", "up", "down"):
        faces[face] = {"texture": "#" + tex}
    return {"from": frm, "to": to, "faces": faces}


def models():
    write_json(os.path.join(MODELS, "codex_frame.json"), {
        "parent": "minecraft:block/block",
        "textures": {"particle": NS + "codex_frame_wood", "wood": NS + "codex_frame_wood", "felt": NS + "codex_frame_backing"},
        "elements": [
            box([1.5, 2.5, 0], [14.5, 13.5, 0.6], "felt"),
            box([1, 2, 0], [2, 14, 1], "wood"),
            box([14, 2, 0], [15, 14, 1], "wood"),
            box([2, 13, 0], [14, 14, 1], "wood"),
            box([2, 2, 0], [14, 4, 1], "wood"),
        ]})
    write_json(os.path.join(MODELS, "memorial_stone.json"), {
        "parent": "minecraft:block/block",
        "textures": {"particle": NS + "memorial_plinth", "plinth": NS + "memorial_plinth", "stele": NS + "memorial_stele"},
        "elements": [
            box([1, 0, 1], [15, 3, 15], "plinth"),
            box([3, 3, 5], [13, 16, 11], "stele"),
        ]})
    write_json(os.path.join(ASSETS, "blockstates/memorial_stone.json"), {"variants": {"": {"model": NS + "memorial_stone"}}})
    variants = {}
    for facing, y in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
        entry = {"model": NS + "codex_frame"}
        if y:
            entry["y"] = y
        variants["facing=" + facing] = entry
    write_json(os.path.join(ASSETS, "blockstates/codex_frame.json"), {"variants": variants})


def main():
    os.makedirs(TEX, exist_ok=True)
    wood()
    felt()
    plinth()
    stele()
    models()
    print("codex written")


if __name__ == "__main__":
    main()
