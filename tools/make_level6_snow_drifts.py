"""Level 6 patchy snow as irregular low drifts instead of one identical white pad (2026-12-03).

The old l6_patchy_snow model was two overlapping boxes, so every snow cell on the tundra looked like
the same little mat. This writes 4 drift shapes (noise blobs, thick in the middle, thin ragged edges,
some reaching the block edge so neighbouring patches join up) x 4 Y rotations = 16 looks.

Run from repo root (rerunnable, deterministic):
  py -I tools/make_level6_snow_drifts.py
"""
import json
from pathlib import Path
import numpy as np

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
MODELS = ASSETS / "models/block/level6"
STATES = ASSETS / "blockstates"
TEX = "noclip_backrooms:block/level6/l6_patchy_snow"
LEVELS = (0.5, 1.0, 1.6, 2.3)  # layer tops in pixels; stays under the block's 2.5 px outline


def blob(seed: int, cx: float, cz: float, radius: float) -> np.ndarray:
    """Height 0..len(LEVELS) per 1x1 px cell: radial falloff broken up by coarse noise."""
    rng = np.random.default_rng(seed)
    z, x = np.mgrid[0:16, 0:16] + 0.5
    coarse = rng.random((5, 5))
    # bilinear upsample of the coarse grid to 16x16
    g = np.linspace(0, 4, 16)
    i0 = np.minimum(g.astype(int), 3)
    t = g - i0
    rows = coarse[i0] * (1 - t)[:, None] + coarse[i0 + 1] * t[:, None]
    noise = rows[:, i0] * (1 - t) + rows[:, i0 + 1] * t
    d = np.hypot((x - cx) / radius, (z - cz) / (radius * rng.uniform(0.7, 1.1)))
    v = (1.0 - d) * 1.6 + (noise - 0.5) * 1.1
    return np.clip(np.floor(v * len(LEVELS) / 1.2), 0, len(LEVELS)).astype(int)


def rects(mask: np.ndarray) -> list[tuple[int, int, int, int]]:
    """Greedy merge of a 16x16 mask into rectangles (x0, z0, x1, z1)."""
    m = mask.copy()
    out = []
    for z in range(16):
        for x in range(16):
            if not m[z, x]:
                continue
            x1 = x
            while x1 + 1 < 16 and m[z, x1 + 1]:
                x1 += 1
            z1 = z
            while z1 + 1 < 16 and m[z1 + 1, x:x1 + 1].all():
                z1 += 1
            m[z:z1 + 1, x:x1 + 1] = False
            out.append((x, z, x1 + 1, z1 + 1))
    return out


def model(h: np.ndarray) -> dict:
    elements = []
    for lvl in range(1, len(LEVELS) + 1):
        y0 = 0.0 if lvl == 1 else LEVELS[lvl - 2]
        for x0, z0, x1, z1 in rects(h >= lvl):
            faces = {f: {"texture": "#snow"} for f in ("north", "south", "east", "west")}
            faces["up"] = {"texture": "#snow", "uv": [x0, z0, x1, z1]}  # world-aligned, so layers line up
            # shade off: the 0.5 px step sides would otherwise darken into contour-map rings
            elements.append({"from": [x0, y0, z0], "to": [x1, LEVELS[lvl - 1], z1], "shade": False, "faces": faces})
    # no AO either: corner shading on every step also drew the rings
    return {"ambientocclusion": False, "textures": {"snow": TEX, "particle": TEX}, "elements": elements}


def main() -> None:
    # (seed, centre x, centre z, radius): two that spill over an edge, one centred, one wide and ragged
    shapes = [(61, 8.0, 8.0, 7.5), (62, 11.0, 6.0, 9.0), (63, 6.0, 10.5, 8.5), (64, 8.0, 7.0, 11.0)]
    entries = []
    for i, (seed, cx, cz, r) in enumerate(shapes):
        h = blob(seed, cx, cz, r)
        assert 20 < (h > 0).sum() < 256 and len(model(h)["elements"]) <= 60, (i, (h > 0).sum())
        name = "l6_patchy_snow" if i == 0 else f"l6_patchy_snow_{i}"
        (MODELS / f"{name}.json").write_text(json.dumps(model(h), indent=1) + "\n", encoding="utf-8")
        for y in (0, 90, 180, 270):
            entries.append({"model": f"noclip_backrooms:block/level6/{name}", **({"y": y} if y else {})})
    (STATES / "l6_patchy_snow.json").write_text(
        json.dumps({"variants": {"": entries}}, indent=2) + "\n", encoding="utf-8")
    print("Level 6 snow drifts written:", len(shapes), "shapes x 4 rotations")


if __name__ == "__main__":
    main()
