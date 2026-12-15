"""Level 8 Phase 4 waymark visibility upgrade under Shaders (Complementary Unbound labPBR 1.3).

Standalone rerunnable generator (does NOT touch tools/make_level8_b09_waymark.py):
- Keeps falcon + arrow silhouette with a 1px dark matte stencil border so it reads clearly on pale & dark rock.
- Sets labPBR 1.3 _s.png Alpha channel emission to 248 (fade=0), 196 (fade=1), 132 (fade=2), 68 (fade=3)
  (avoiding 255 which disables emission in labPBR 1.3), and removes overly dim 120 ceiling.
- Updates models/block/level8/l8_waymark*.json light_emission (15, 11, 7, 3).

Run from repo root:
  $env:USERPROFILE\\miniconda3\\python.exe tools/make_level8_upgrade_p4.py
  $env:USERPROFILE\\miniconda3\\python.exe tools/resize_realistic.py
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import make_level8_b09_waymark as b09  # noqa: E402

ROOT = b09.ROOT
ASSETS = b09.ASSETS
REAL = b09.REAL
S = b09.S
PAINT = np.array([0xD8, 0xF5, 0x68], np.float32)
PRIMER = np.array([22, 26, 20], np.float32)


def dilate1(m: np.ndarray) -> np.ndarray:
    up = np.roll(m, 1, 0)
    dn = np.roll(m, -1, 0)
    lf = np.roll(m, 1, 1)
    rt = np.roll(m, -1, 1)
    return (m > 0.5) | (up > 0.5) | (dn > 0.5) | (lf > 0.5) | (rt > 0.5)


def write_waymarks():
    rng = np.random.default_rng(809)
    m = b09.shape().astype(np.float32)
    wear = rng.random((S, S)).astype(np.float32)
    edge = m - np.minimum.reduce([np.roll(m, 1, 0), np.roll(m, -1, 0), np.roll(m, 1, 1), np.roll(m, -1, 1)])
    border_base = dilate1(m).astype(np.float32)

    shade = 0.88 + 0.12 * rng.random((S, S)).astype(np.float32)
    paint_rgb = PAINT[None, None, :] * shade[..., None]

    # fade: (suffix, wear_offset, alpha_scale, paint_dim, labpbr_em, light_emission)
    specs = [
        ("l8_waymark", 0.00, 250, 1.00, 248, 15),
        ("l8_waymark_fade1", 0.16, 225, 0.85, 196, 11),
        ("l8_waymark_fade2", 0.34, 195, 0.70, 132, 7),
        ("l8_waymark_fade3", 0.54, 165, 0.55, 68, 3),
    ]

    norm = np.dstack([
        np.full((S, S), 128), np.full((S, S), 128),
        np.full((S, S), 255), np.full((S, S), 255),
    ]).astype(np.uint8)

    tex_base = ASSETS / "textures/block/level8"
    tex_real = REAL / "textures/block/level8"
    tex_base.mkdir(parents=True, exist_ok=True)
    tex_real.mkdir(parents=True, exist_ok=True)

    models = ASSETS / "models/block/level8"
    models.mkdir(parents=True, exist_ok=True)

    for name, w_off, a_scale, p_dim, em_val, light_lv in specs:
        paint_mask = m * np.where(wear < 0.08 + edge * 0.25 + w_off, 0.0, 1.0)
        primer_mask = np.where((border_base > 0.5) & (paint_mask < 0.5) & (wear > 0.15 + w_off), 1.0, 0.0)

        rgb = np.where(paint_mask[..., None] > 0.5,
                       paint_rgb * p_dim + np.array([50, 52, 46], np.float32) * (1.0 - p_dim),
                       PRIMER[None, None, :])
        alpha = np.where(paint_mask > 0.5, paint_mask * a_scale, primer_mask * 215.0)
        rgba = np.dstack([np.clip(rgb, 0, 255), np.clip(alpha, 0, 255)]).astype(np.uint8)

        Image.fromarray(rgba, "RGBA").save(tex_base / f"{name}.png")
        Image.fromarray(rgba, "RGBA").save(tex_real / f"{name}.png")
        Image.fromarray(norm, "RGBA").save(tex_real / f"{name}_n.png")

        # labPBR 1.3 _s: R=smoothness, G=F0, B=porosity(0), A=emission(0..254; 0 disables)
        em_chan = np.where(paint_mask > 0.5, em_val, 0).astype(np.uint8)
        s_img = np.dstack([
            np.full((S, S), 64, np.uint8),
            np.full((S, S), 10, np.uint8),
            np.zeros((S, S), np.uint8),
            em_chan,
        ]).astype(np.uint8)
        Image.fromarray(s_img, "RGBA").save(tex_real / f"{name}_s.png")

        tref = f"noclip_backrooms:block/level8/{name}"
        for suffix, uv in (("", [0, 0, 16, 16]), ("_left", [16, 0, 0, 16])):
            model = {
                "parent": "minecraft:block/block",
                "ambientocclusion": False,
                "render_type": "minecraft:cutout",
                "textures": {"paint": tref, "particle": tref},
                "elements": [{
                    "from": [0, 0, 15.9],
                    "to": [16, 16, 15.9],
                    "shade": False,
                    "light_emission": light_lv,
                    "faces": {"north": {"uv": uv, "texture": "#paint"}},
                }],
            }
            (models / f"{name}{suffix}.json").write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")

    print("Level 8 Phase 4 waymark labPBR emissive textures & models written.")


if __name__ == "__main__":
    write_waymarks()
