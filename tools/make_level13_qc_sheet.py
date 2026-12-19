"""Level 13 QC comparison sheets (019b-Level13-溫水煮青蛙（場景對照）.md):
wiki reference | in game (plain) | in game (shaders) | 50% overlay alignment, cropped to the reference aspect ratio.

    ~/miniconda3/python.exe -I tools/make_level13_qc_sheet.py S00 S01 S02 S03 S04 S05 S06
"""
import argparse
import glob
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
REF_DIR = ROOT / "docs/5-樓層/圖片/Level13-溫水煮青蛙"
PLAIN_SHOTS = ROOT / "tools/.cache/level13_plain"
FALLBACK_SHOTS = ROOT / "build/run/clientGameTest/screenshots"
SHADER_SHOTS = ROOT / "tools/.cache/level13_shaders"
OUT_DIR = ROOT / "docs/6-畫面規範/圖片/實機畫面/level13"
H = 360

REF_FILES = {
    "S00": "S00_13background2.jpg",
    "S01": "S01_13vertical.jpg",
    "S02": "S02_13room.jpg",
    "S03": "S03_13resident.jpg",
    "S04": "S04_13bntgroom.jpg",
    "S05": "S05_13fridge.jpg",
    "S06": "S06_re_alliance.png",
}


def find_shot(folder, fallback, scene):
    for d in (folder, fallback):
        if d is None or not d.exists():
            continue
        hits = sorted(glob.glob(str(d / f"*l13_scene_{scene.lower()}_play.png")))
        if hits:
            return Path(hits[-1])
    return None


def crop_to(im, aspect):
    if im.width / im.height > aspect:
        w = round(im.height * aspect)
        return im.crop(((im.width - w) // 2, 0, (im.width + w) // 2, im.height))
    h = round(im.width / aspect)
    return im.crop((0, (im.height - h) // 2, im.width, (im.height + h) // 2))


def panel(path, label):
    if path is None or not Path(path).exists():
        im = Image.new("RGB", (H * 16 // 9, H), (40, 40, 40))
        ImageDraw.Draw(im).text((12, H // 2), f"{label}: not shot yet", fill=(220, 220, 220))
        return im
    im = Image.open(path).convert("RGB")
    im = im.resize((round(im.width * H / im.height), H))
    ImageDraw.Draw(im).text((8, 6), label, fill=(255, 255, 0))
    return im


def shot_panel(path, label, aspect):
    if path is None or not Path(path).exists():
        return panel(None, label)
    im = crop_to(Image.open(path).convert("RGB"), aspect)
    im = im.resize((round(im.width * H / im.height), H))
    ImageDraw.Draw(im).text((8, 6), label, fill=(255, 255, 0))
    return im


def overlay(ref, path, aspect):
    if path is None or not Path(path).exists():
        return panel(None, "overlay")
    im = crop_to(Image.open(path).convert("RGB"), aspect)
    im = im.resize((round(im.width * H / im.height), H))
    r = Image.open(ref).convert("RGB").resize(im.size)
    out = Image.blend(im, r, 0.5)
    ImageDraw.Draw(out).text((8, 6), "overlay 50%", fill=(255, 255, 0))
    return out


def sheet(scene, plain=None, shaders=None):
    key = scene.upper()
    if key not in REF_FILES:
        raise ValueError(f"Unknown Level 13 scene {scene!r} (expected one of {sorted(REF_FILES)})")
    ref = REF_DIR / REF_FILES[key]
    with Image.open(ref) as r:
        aspect = r.width / r.height
    plain_path = Path(plain) if plain else find_shot(PLAIN_SHOTS, FALLBACK_SHOTS, key)
    shader_path = Path(shaders) if shaders else find_shot(SHADER_SHOTS, None, key)
    parts = [
        panel(ref, f"{key} reference"),
        shot_panel(plain_path, "in game (plain)", aspect),
        shot_panel(shader_path, "in game (shaders)", aspect),
        overlay(ref, plain_path, aspect),
    ]
    out = Image.new("RGB", (sum(p.width for p in parts) + 8 * (len(parts) - 1), H), (0, 0, 0))
    x = 0
    for p in parts:
        out.paste(p, (x, 0))
        x += p.width + 8
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    dest = OUT_DIR / f"qc_{key}.jpg"
    out.save(dest, quality=88)
    return dest


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("scenes", nargs="+")
    ap.add_argument("--plain")
    ap.add_argument("--shaders")
    args = ap.parse_args()
    for s in args.scenes:
        print(sheet(s, args.plain, args.shaders))


if __name__ == "__main__":
    main()
