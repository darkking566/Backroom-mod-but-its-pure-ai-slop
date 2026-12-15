"""Level 11 QC comparison sheets (附件〈場景對照〉第一節): the wiki photo | in game without shaders | in game with shaders,
side by side, so a person can tick the five likeness checks.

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


def sheet(scene, plain=None, shaders=None):
    fandom = scene.upper().startswith("F")
    ref = (REF_F if fandom else REF_W) / f"{scene.upper()}.jpg"
    parts = [panel(ref, f"{scene.upper()} reference"),
             panel(plain or find_shot(SHOTS, scene), "in game"),
             panel(shaders or find_shot(SHADER_SHOTS, scene), "in game, shaders")]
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
