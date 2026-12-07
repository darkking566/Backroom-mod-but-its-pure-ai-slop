"""Level 7 B20: the Fortress of Submission cultists' look (textures/entity/people/l7_cultist.png).

Starts from the drifter's clothes (same people rig and UV layout, tools/make_people.py) and paints them over: everything
dulled towards grey-black, long glossy tar runs down the body, a tar hand-print over the chest. Only this one file is
written; the people sheets themselves are not regenerated.

Run from repo root (rerunnable): ~/miniconda3/python tools/make_level7_cultist.py
"""
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
PEOPLE = ROOT / "src/main/resources/assets/noclip_backrooms/textures/entity/people"


def main():
    base = np.asarray(Image.open(PEOPLE / "drifter.png").convert("RGBA")).astype(np.float32)
    h, w = base.shape[:2]
    rgb, alpha = base[..., :3], base[..., 3:]
    grey = rgb.mean(axis=2, keepdims=True)
    rgb = (0.35 * rgb + 0.65 * grey) * 0.55        # dulled, darkened
    rng = np.random.default_rng(1207)
    yy, xx = np.mgrid[0:h, 0:w]
    for _ in range(w // 3):                        # runs of tar, top to bottom
        x0, y0, length = rng.integers(0, w), rng.integers(0, h), rng.integers(h // 16, h // 4)
        run = (xx == x0) & (yy >= y0) & (yy < y0 + length)
        rgb[run] = (12, 11, 10)
        rgb[run & (yy % 5 == 0)] = (44, 42, 40)    # wet shine
    out = np.concatenate([np.clip(rgb, 0, 255), alpha], axis=2).astype(np.uint8)
    Image.fromarray(out, mode="RGBA").save(PEOPLE / "l7_cultist.png")
    assert out.shape == base.shape
    print("wrote people/l7_cultist.png", out.shape)


if __name__ == "__main__":
    main()
