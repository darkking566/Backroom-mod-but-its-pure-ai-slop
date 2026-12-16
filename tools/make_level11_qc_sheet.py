"""Level 11 QC comparison sheets (附件〈場景對照〉第一節、第六節): the wiki photo | in game without shaders | in game with
shaders | the photo at half strength over the plain shot, side by side, the shots cut to the photo's shape, so a person can
tick the five likeness checks.

Rerunnable; writes only its own sheets. Wikidot scenes (W01..W20) go to docs/6-畫面規範/圖片/實機畫面/level11/qc_<id>.jpg;
Fandom ones (F01..F07) have no licence, so their sheets stay in tools/.cache/level11_ref/ (not in git).

    ~/miniconda3/python -I tools/make_level11_qc_sheet.py W01 [--plain shot.png] [--shaders shot.png]

Without --plain/--shaders it looks for the client test's shots named l11_scene_<id>_play (plain run) and
l11_scene_<id>_play from a -Pshaders run saved under tools/.cache/level11_shaders/.
"""
import argparse
import glob
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
REF_W = ROOT / "docs/5-樓層/圖片/Level11-無盡城市"
REF_F = ROOT / "tools/.cache/level11_ref"
SHOTS = ROOT / "build/run/clientGameTest/screenshots"
SHADER_SHOTS = ROOT / "tools/.cache/level11_shaders"
OUT_W = ROOT / "docs/6-畫面規範/圖片/實機畫面/level11"
OUT_F = REF_F
H = 360


def find_shot(folder, scene):
    hits = sorted(glob.glob(str(folder / f"*l11_scene_{scene.lower()}_play.png")))
    if not hits and scene.upper() == "W07":
        hits = sorted(glob.glob(str(folder / "*l11_scene_w07_1966_play.png")))
    return Path(hits[-1]) if hits else None


def panel(path, label):
    if path is None or not Path(path).exists():
        im = Image.new("RGB", (H * 16 // 9, H), (40, 40, 40))
        ImageDraw.Draw(im).text((12, H // 2), f"{label}: not shot yet", fill=(220, 220, 220))
        return im
    im = Image.open(path).convert("RGB")
    im = im.resize((round(im.width * H / im.height), H))
    ImageDraw.Draw(im).text((8, 6), label, fill=(255, 255, 0))
    return im


def crop_to(im, aspect):
    """The middle of a shot cut to the reference's shape (the scene's FOV is set for this cut)."""
    if im.width / im.height > aspect:
        w = round(im.height * aspect)
        return im.crop(((im.width - w) // 2, 0, (im.width + w) // 2, im.height))
    h = round(im.width / aspect)
    return im.crop((0, (im.height - h) // 2, im.width, (im.height + h) // 2))


def load_shot(path, aspect):
    """A shot cut to the reference's shape; W07's reference is three photos stacked (one per era), so its three era
    shots are stacked the same way instead of one shot cut to a tall strip."""
    path = Path(path)
    if "_w07_" not in path.name:
        return crop_to(Image.open(path).convert("RGB"), aspect)
    eras = []
    for era in ("1921", "1966", "2011"):
        hits = sorted(glob.glob(str(path.parent / f"*l11_scene_w07_{era}_play.png")))
        if hits:
            eras.append(crop_to(Image.open(hits[-1]).convert("RGB"), aspect * 3))
    out = Image.new("RGB", (eras[0].width, sum(e.height for e in eras)))
    y = 0
    for e in eras:
        out.paste(e.resize((out.width, e.height)), (0, y))
        y += e.height
    return out


def shot_panel(path, label, aspect):
    if path is None or not Path(path).exists():
        return panel(None, label)
    im = load_shot(path, aspect)
    im = im.resize((round(im.width * H / im.height), H))
    ImageDraw.Draw(im).text((8, 6), label, fill=(255, 255, 0))
    return im


def overlay(ref, path, aspect):
    """The reference at half strength over the plain shot: lines up the horizon and the buildings' edges."""
    if path is None or not Path(path).exists():
        return panel(None, "overlay")
    im = load_shot(path, aspect)
    im = im.resize((round(im.width * H / im.height), H))
    r = Image.open(ref).convert("RGB").resize(im.size)
    out = Image.blend(im, r, 0.5)
    ImageDraw.Draw(out).text((8, 6), "overlay", fill=(255, 255, 0))
    return out


def sheet(scene, plain=None, shaders=None):
    fandom = scene.upper().startswith("F")
    ref = (REF_F if fandom else REF_W) / f"{scene.upper()}.jpg"
    with Image.open(ref) as r:
        aspect = r.width / r.height
    plain = plain or find_shot(SHOTS, scene)
    parts = [panel(ref, f"{scene.upper()} reference"),
             shot_panel(plain, "in game", aspect),
             shot_panel(shaders or find_shot(SHADER_SHOTS, scene), "in game, shaders", aspect),
             overlay(ref, plain, aspect)]
    out = Image.new("RGB", (sum(p.width for p in parts) + 8 * (len(parts) - 1), H), (0, 0, 0))
    x = 0
    for p in parts:
        out.paste(p, (x, 0))
        x += p.width + 8
    folder = OUT_F if fandom else OUT_W
    folder.mkdir(parents=True, exist_ok=True)
    dest = folder / f"qc_{scene.upper()}.jpg"
    out.save(dest, quality=88)
    return dest


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("scenes", nargs="+")
    ap.add_argument("--plain")
    ap.add_argument("--shaders")
    a = ap.parse_args()
    for s in a.scenes:
        print(sheet(s, a.plain, a.shaders))


if __name__ == "__main__":
    main()
