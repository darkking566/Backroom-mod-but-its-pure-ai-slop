"""Level 11's ladder texture: two side rails and rungs cut out of its metal, see-through between (the block's model is a
cutout plane). Before this the texture was a solid metal plate, so ladders drew as grey slabs (W05's A-frame, roof hatches).

Re-runnable: it only clears the gaps' alpha, so running it again changes nothing.
shortcut: make_level11_assets.py still writes the ladder as a plain plate; re-run this after it, until that case cuts the
gaps itself.
"""
from pathlib import Path

import numpy as np
from PIL import Image

RES = Path(__file__).resolve().parent.parent / "src/main/resources"
# the base texture and the realistic pack's (the one the game draws); its _n/_s maps stay as they are
PNGS = [RES / "assets/noclip_backrooms/textures/block/level11/l11_ladder.png",
        RES / "resourcepacks/realistic/assets/noclip_backrooms/textures/block/level11/l11_ladder.png"]


def mask(size=128):
    y, x = np.mgrid[0:size, 0:size]
    # the model's face spans u 1..15 of 16: texture x 8..120
    rails = ((x >= 10) & (x < 22)) | ((x >= 106) & (x < 118))
    rungs = (x >= 10) & (x < 118) & ((y % 32) >= 12) & ((y % 32) < 20)
    return rails | rungs


def main():
    for png in PNGS:
        a = np.array(Image.open(png).convert("RGBA"))
        m = mask(a.shape[0])
        a[..., 3] = np.where(m, 255, 0).astype(np.uint8)
        Image.fromarray(a, "RGBA").save(png)
        assert (np.array(Image.open(png))[..., 3] > 0).sum() == m.sum()
        print(png, "rails+rungs", int(m.sum()), "of", m.size, "px")


if __name__ == "__main__":
    main()
