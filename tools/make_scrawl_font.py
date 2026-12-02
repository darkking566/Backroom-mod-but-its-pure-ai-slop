"""The scrawl font: writing on Level 0's walls looks finger-painted, with runs of paint and spatter (the user, 2026-12-01).

Every character the wall writings use (lang keys graffiti.*, omen.*.wall, scrawl.*, in both languages, plus printable
ASCII) is drawn from LXGW Marker Gothic (SIL OFL 1.1, Google Fonts), then roughened: tilted, sheared, its edges smeared
and ragged, the stroke swollen here and thinned there, paint running down from the bottom of some strokes and a few
spatters. White on transparent, so the text colour tints it. Also four marks: a handprint and three sets of scratches.

Writes assets/noclip_backrooms/textures/font/scrawl.png, scrawl_marks.png and assets/noclip_backrooms/font/scrawl.json.
Characters it lacks fall back to Minecraft's own font. Safe to re-run (same characters, same shapes); re-run after
adding wall writing so the new characters get the scrawl.

Run: py -I tools/make_scrawl_font.py [path to LXGWMarkerGothic-Regular.ttf]
(default tools/.cache/fonts/LXGWMarkerGothic-Regular.ttf, from github.com/google/fonts/raw/main/ofl/lxgwmarkergothic/)
"""
import json
import math
import os
import random
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "noclip_backrooms")
LANGS = [os.path.join(ASSETS, "lang", name) for name in ("zh_tw.json", "en_us.json")]
FONT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, ".cache", "fonts", "LXGWMarkerGothic-Regular.ttf")

CELL_W, CELL_H, BODY = 40, 60, 40     # one glyph: a 40 x 40 body and 20 rows below it for the paint to run into
SS = 4                                # drawn this many times larger, then shrunk
COLUMNS = 24
HEIGHT, ASCENT = 14, 10               # in the game: glyph height and how far above the baseline it reaches
MARKS = ""    # handprint, scratches x3
MARK = 64


def wanted_chars():
    chars = set(chr(c) for c in range(33, 127))
    for path in LANGS:
        with open(path, encoding="utf-8") as f:
            data = json.load(f)
        for key, value in data.items():
            if key.startswith(("graffiti.", "scrawl.")) or (key.startswith("omen.") and key.endswith(".wall")):
                chars |= set(value)
    chars -= set(" 　\n\t")
    chars -= {c for c in chars if 0xE000 <= ord(c) <= 0xF8FF}
    return sorted(chars)


def glyph(font, ch):
    rnd = random.Random(ord(ch) * 7919 + 17)
    w, h, body = CELL_W * SS, CELL_H * SS, BODY * SS
    ink = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(ink)
    box = d.textbbox((0, 0), ch, font=font)
    gw, gh = box[2] - box[0], box[3] - box[1]
    x = (w - gw) / 2 - box[0] + rnd.uniform(-1.5, 1.5) * SS
    y = (body - gh) / 2 - box[1] + rnd.uniform(-1.5, 2.0) * SS
    d.text((x, y), ch, font=font, fill=255)
    # A hand, not a printer: tilted, sheared, a little squashed or stretched.
    angle = rnd.uniform(-9, 9)
    ink = ink.rotate(angle, resample=Image.BICUBIC, center=(w / 2, body / 2))
    shear = rnd.uniform(-0.18, 0.18)
    sy = rnd.uniform(0.92, 1.08)
    ink = ink.transform((w, h), Image.AFFINE, (1, shear, -shear * body / 2, 0, 1 / sy, (1 - 1 / sy) * body / 2), resample=Image.BICUBIC)
    # Stroke weight that swells and thins: grow it, then cut it back unevenly.
    # (Only light characters: many strokes would run together into a blot.)
    density = sum(ink.histogram()[128:]) / (w * body)
    if density < 0.14 and rnd.random() < 0.6:
        ink = ink.filter(ImageFilter.MaxFilter(5))
    elif density > 0.2:
        ink = ink.filter(ImageFilter.MinFilter(3))
    # Smeared, ragged edges: blur, add grain, threshold.
    ink = ink.filter(ImageFilter.GaussianBlur((1.4 if density < 0.2 else 0.9) * SS / 2))
    grain = Image.effect_noise((w, h), 60).filter(ImageFilter.GaussianBlur(0.8))
    ink = ImageChops.add(ink, ImageChops.subtract(grain, Image.new("L", (w, h), 128)))
    ink = ink.point(lambda v: 255 if v > 118 else 0)
    # Paint running down from the bottom of a stroke or two.
    px = ink.load()
    d = ImageDraw.Draw(ink)
    columns = [cx for cx in range(0, w, SS) if any(px[cx, cy] for cy in range(0, body, 2))]
    for _ in range(rnd.choice((0, 1, 1, 2, 2, 3))):
        if not columns:
            break
        cx = rnd.choice(columns)
        bottom = max(cy for cy in range(0, body) if px[cx, cy])
        length = rnd.uniform(5, 19) * SS
        width = rnd.uniform(1.3, 2.6) * SS
        steps = 12
        for i in range(steps):
            t0, t1 = i / steps, (i + 1) / steps
            r = width * (1 - 0.55 * t0) / 2
            wobble = math.sin((cx + i) * 0.7) * 0.4 * SS
            d.line((cx + wobble, bottom + length * t0, cx + wobble, bottom + length * t1), fill=255, width=max(1, int(r * 2)))
        end = bottom + length
        blob = width * rnd.uniform(0.6, 0.9)
        d.ellipse((cx - blob, end - blob * 0.6, cx + blob, end + blob * 1.2), fill=255)
    # A few spatters.
    for _ in range(rnd.choice((0, 0, 1, 2, 3))):
        if not columns:
            break
        sx = rnd.choice(columns) + rnd.uniform(-6, 6) * SS
        sy2 = rnd.uniform(0.1, 0.95) * body
        r = rnd.uniform(0.4, 1.2) * SS
        d.ellipse((sx - r, sy2 - r, sx + r, sy2 + r), fill=255)
    alpha = ink.resize((CELL_W, CELL_H), Image.LANCZOS)
    # Paint is never quite even.
    patch = Image.effect_noise((CELL_W, CELL_H), 40).point(lambda v: 200 + int(v * 55 / 255))
    alpha = ImageChops.multiply(alpha, patch)
    # Flush left: the game spaces letters by where their ink ends, so a narrow letter must not sit in the middle.
    box = alpha.point(lambda v: 255 if v > 40 else 0).getbbox()
    if box:
        shifted = Image.new("L", (CELL_W, CELL_H), 0)
        shifted.paste(alpha.crop((box[0], 0, CELL_W, CELL_H)), (1, 0))
        alpha = shifted
    out = Image.new("RGBA", (CELL_W, CELL_H), (255, 255, 255, 0))
    out.putalpha(alpha)
    return out


def marks():
    sheet = Image.new("RGBA", (MARK * len(MARKS), MARK), (255, 255, 255, 0))
    for i in range(len(MARKS)):
        rnd = random.Random(1000 + i)
        a = Image.new("L", (MARK * SS, MARK * SS), 0)
        d = ImageDraw.Draw(a)
        s = SS
        if i == 0:
            # A handprint pressed flat and dragged down: a palm, fingers spread and tilted, smears below.
            d.polygon([(20 * s, 30 * s), (44 * s, 28 * s), (47 * s, 40 * s), (42 * s, 52 * s), (24 * s, 53 * s), (17 * s, 42 * s)], fill=255)
            for (bx, by, tx, ty, wd) in ((22, 34, 11, 21, 5.5), (26, 30, 22, 8, 5.5), (32, 29, 32, 5, 5.8), (38, 30, 42, 9, 5.5), (44, 36, 53, 27, 5.0)):
                d.line((bx * s, by * s, tx * s, ty * s), fill=255, width=int(wd * s))
                d.ellipse(((tx - wd / 2) * s, (ty - wd / 2) * s, (tx + wd / 2) * s, (ty + wd / 2) * s), fill=255)
            for k in range(4):
                x0 = rnd.uniform(22, 42) * s
                d.line((x0, 50 * s, x0 + rnd.uniform(-1.5, 1.5) * s, rnd.uniform(56, 63) * s), fill=255, width=int(rnd.uniform(1.6, 3.0) * s))
        else:
            # Three or four gouges dragged down the wallpaper.
            n = 3 + (i % 2)
            for k in range(n):
                x0 = (14 + k * 10 + rnd.uniform(-2, 2)) * s
                pts = [(x0 + rnd.uniform(-1.5, 1.5) * s * j / 4, (4 + j * 14) * s) for j in range(5)]
                d.line(pts, fill=255, width=int(rnd.uniform(1.8, 2.8) * s))
        a = a.filter(ImageFilter.GaussianBlur(0.8 * s))
        a = a.point(lambda v: 255 if v > 100 else 0).resize((MARK, MARK), Image.LANCZOS)
        cell = Image.new("RGBA", (MARK, MARK), (255, 255, 255, 0))
        cell.putalpha(a)
        sheet.paste(cell, (i * MARK, 0))
    return sheet


def main():
    font = ImageFont.truetype(FONT, 34 * SS)
    have = font.getmask  # noqa: F841 (Pillow raises later for a bad font file)
    from fontTools.ttLib import TTFont
    cmap = TTFont(FONT).getBestCmap()
    chars = [c for c in wanted_chars() if ord(c) in cmap]
    rows = (len(chars) + COLUMNS - 1) // COLUMNS
    sheet = Image.new("RGBA", (COLUMNS * CELL_W, rows * CELL_H), (255, 255, 255, 0))
    lines = []
    for r in range(rows):
        row = chars[r * COLUMNS:(r + 1) * COLUMNS]
        row += ["\u0000"] * (COLUMNS - len(row))
        lines.append("".join(row))
        for c, ch in enumerate(row):
            if ch != "\u0000":
                sheet.paste(glyph(font, ch), (c * CELL_W, r * CELL_H))
    textures = os.path.join(ASSETS, "textures", "font")
    os.makedirs(textures, exist_ok=True)
    sheet.save(os.path.join(textures, "scrawl.png"), optimize=True)
    marks().save(os.path.join(textures, "scrawl_marks.png"), optimize=True)
    providers = [
        {"type": "bitmap", "file": "noclip_backrooms:font/scrawl.png", "height": HEIGHT, "ascent": ASCENT, "chars": lines},
        {"type": "bitmap", "file": "noclip_backrooms:font/scrawl_marks.png", "height": 24, "ascent": 18, "chars": [MARKS]},
        {"type": "reference", "id": "minecraft:default"},
    ]
    os.makedirs(os.path.join(ASSETS, "font"), exist_ok=True)
    with open(os.path.join(ASSETS, "font", "scrawl.json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump({"providers": providers}, f, ensure_ascii=True, indent=1)
        f.write("\n")
    print(f"{len(chars)} characters, {rows} rows; marks {len(MARKS)}")


if __name__ == "__main__":
    main()
