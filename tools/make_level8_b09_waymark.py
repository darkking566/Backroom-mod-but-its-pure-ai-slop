"""Level 8 B09: the Ninth Avenue marker l8_waymark (docs/5-樓層/015-Level8-洞穴系統.md 四.5).

A 64px prop: the M.E.G. falcon over an arrow, in faintly glowing yellow-green paint (#C9E05A) with worn, chipped edges,
on a transparent plate (the rock behind shows through). Writes the texture (mod + realistic pack, _n/_s with the paint
emissive), the two models (arrow right, arrow left: the same texture mirrored) and the blockstate. Generated only, so
no item. B12 adds three faded looks (fade=1..3: paint flaking away, the glow dimming) for stretches the Empty Nest's
crew has not repainted; fade=0 is the B09 look unchanged. Rerunnable; touches only l8_waymark files.  Run from repo root:  py -I tools/make_level8_b09_waymark.py
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
REAL = ROOT / "src/main/resources/resourcepacks/realistic/assets/noclip_backrooms"
S = 64
PAINT = np.array([0xC9, 0xE0, 0x5A], np.float32)
Y, X = np.mgrid[0:S, 0:S].astype(np.float32)


def shape():
    """1 where there is paint: a falcon (spread wings, head, tail) above a right-pointing arrow."""
    cx = S / 2
    m = np.zeros((S, S), bool)
    # wings: two swept bands rising from the body
    for side in (-1, 1):
        dx = (X - cx) * side
        wing = (dx > 2) & (dx < 24) & (np.abs((Y - 18) + dx * 0.35) < 3.2 - dx * 0.07)
        tips = (dx > 14) & (dx < 24) & (np.abs((Y - 13) + (dx - 14) * 0.6) < 1.6)
        m |= wing | tips
    body = ((X - cx) / 3.5) ** 2 + ((Y - 21) / 8.0) ** 2 < 1
    head = ((X - cx) ** 2 + (Y - 11.5) ** 2) < 9
    beak = (X > cx + 1) & (X < cx + 6) & (np.abs(Y - 12) < 1.2 - (X - cx - 1) * 0.2)
    tail = (Y > 27) & (Y < 33) & (np.abs(X - cx) < 2 + (Y - 27) * 0.6)
    m |= body | head | beak | tail
    # arrow
    shaft = (X > 12) & (X < 44) & (np.abs(Y - 46) < 3)
    headA = (X >= 42) & (X < 54) & (np.abs(Y - 46) < (54 - X) * 0.75)
    m |= shaft | headA
    return m


def main():
    rng = np.random.default_rng(809)
    m = shape().astype(np.float32)
    wear = rng.random((S, S)).astype(np.float32)
    # worn paint: speckled gaps inside, ragged at the edges
    edge = m - np.minimum.reduce([np.roll(m, 1, 0), np.roll(m, -1, 0), np.roll(m, 1, 1), np.roll(m, -1, 1)])
    alpha = m * np.where(wear < 0.12 + edge * 0.35, 0.0, 1.0)
    shade = 0.82 + 0.18 * rng.random((S, S)).astype(np.float32)
    rgb = PAINT[None, None, :] * shade[..., None]
    rgba = np.dstack([np.clip(rgb, 0, 255), alpha * 235]).astype(np.uint8)
    for d in (ASSETS / "textures/block/level8", REAL / "textures/block/level8"):
        d.mkdir(parents=True, exist_ok=True)
        Image.fromarray(rgba, "RGBA").save(d / "l8_waymark.png")
    real = REAL / "textures/block/level8"
    n = np.dstack([np.full((S, S), 128), np.full((S, S), 128), np.full((S, S), 255), np.full((S, S), 255)]).astype(np.uint8)
    Image.fromarray(n, "RGBA").save(real / "l8_waymark_n.png")
    # labPBR _s: low smoothness, dielectric, emissive where painted (the faint glow)
    s = np.dstack([np.full((S, S), 60), np.full((S, S), 10), np.zeros((S, S)), alpha * 120]).astype(np.uint8)
    Image.fromarray(s, "RGBA").save(real / "l8_waymark_s.png")
    # Faded looks: more of the paint gone and what is left duller, its glow weaker (the base stays as it was).
    names = {0: "l8_waymark"}
    for fade in (1, 2, 3):
        name = f"l8_waymark_fade{fade}"
        names[fade] = name
        gone = np.where(wear < 0.12 + edge * 0.35 + fade * 0.2, 0.0, 1.0)
        a2 = m * gone * (1.0 - 0.18 * fade)
        dull = rgb * (1.0 - 0.15 * fade) + np.array([90, 90, 80], np.float32) * 0.15 * fade
        img = np.dstack([np.clip(dull, 0, 255), a2 * 235]).astype(np.uint8)
        for d in (ASSETS / "textures/block/level8", real):
            Image.fromarray(img, "RGBA").save(d / f"{name}.png")
        Image.fromarray(n, "RGBA").save(real / f"{name}_n.png")
        s2 = np.dstack([np.full((S, S), 60), np.full((S, S), 10), np.zeros((S, S)), a2 * 120 * (1 - fade / 3.5)]).astype(np.uint8)
        Image.fromarray(s2, "RGBA").save(real / f"{name}_s.png")
    models = ASSETS / "models/block/level8"
    models.mkdir(parents=True, exist_ok=True)
    glow = {0: 12, 1: 8, 2: 4, 3: 1}
    for fade, base in names.items():
        tex = f"noclip_backrooms:block/level8/{base}"
        for suffix, uv in (("", [0, 0, 16, 16]), ("_left", [16, 0, 0, 16])):
            model = {"parent": "minecraft:block/block", "ambientocclusion": False, "render_type": "minecraft:cutout",
                     "textures": {"paint": tex, "particle": tex},
                     "elements": [{"from": [0, 0, 15.9], "to": [16, 16, 15.9], "shade": False, "light_emission": glow[fade],
                                   "faces": {"north": {"uv": uv, "texture": "#paint"}}}]}
            (models / f"{base}{suffix}.json").write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")
    rot = {"north": 0, "east": 90, "south": 180, "west": 270}
    variants = {}
    for f, y in rot.items():
        for left in ("false", "true"):
            for fade, base in names.items():
                v = {"model": f"noclip_backrooms:block/level8/{base}{'_left' if left == 'true' else ''}"}
                if y:
                    v["y"] = y
                variants[f"facing={f},fade={fade},left={left}"] = v
    (ASSETS / "blockstates/l8_waymark.json").write_text(json.dumps({"variants": variants}, indent=2) + "\n", encoding="utf-8")
    assert alpha.sum() > 300, "the falcon and arrow came out empty"
    print("wrote l8_waymark")


if __name__ == "__main__":
    main()
