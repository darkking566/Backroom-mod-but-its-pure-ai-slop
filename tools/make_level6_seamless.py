"""Level 6 natural surfaces without block seams (2026-12-03).

The B08-B15 generators build noise with a plain bicubic resize, so a texture's left edge never matches
its right edge, and some formulas tie features to the tile (rime bands along the edges, a dark vignette in
the middle, straight crack lattices). Natural ground then shows a hard grid line on every block.

This tool regenerates only the natural textures with the same colours and recipes, but:
- every noise field wraps around (tileable), and coordinate terms use whole periods;
- blocks with several variants or random Y rotation share one rotation-symmetric edge band, so any
  variant next to any other, in any rotation, meets with identical pixels;
- stripe/crack textures (strata, ice veins, drips, basalt seams) lose their random rotation, because a
  rotated stripe can never line up with its neighbour.
Overrides the matching parts of make_level6_b08/b09/b10/b11/b12/b15; do not rerun those whole.

Run from repo root (rerunnable, deterministic):
  py -I tools/make_level6_seamless.py
"""
import json
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
REAL = ROOT / "src/main/resources/resourcepacks/realistic/assets/noclip_backrooms"
TEX_BASE = ASSETS / "textures/block/level6"
TEX_REAL = REAL / "textures/block/level6"
STATES = ASSETS / "blockstates"
TAU = 2.0 * np.pi


def pfbm(size: int, seed: int, octaves: int = 4, grids: tuple | None = None) -> np.ndarray:
    """Same look as the old fbm, but periodic: upsample a 3x3 tiled grid and keep the middle tile.
    As in the old fbm, fewer octaves means only the finest grids; pass `grids` for smooth large shapes."""
    rng = np.random.default_rng(seed)
    acc = np.zeros((size, size), dtype=np.float32)
    amp, norm = 0.5, 0.0
    grids = grids or tuple(max(4, size >> (octaves - o)) for o in range(octaves))
    for grid in grids:
        base = np.tile(rng.random((grid, grid), dtype=np.float32), (3, 3))
        img = Image.fromarray(base, mode="F").resize((size * 3, size * 3), Image.Resampling.BICUBIC)
        acc += np.asarray(img, dtype=np.float32)[size:2 * size, size:2 * size] * amp
        norm += amp
        amp *= 0.5
    return np.clip(acc / norm, 0.0, 1.0)


def edge_weight(size: int, band: float) -> np.ndarray:
    """0 on the outermost pixel ring, 1 deeper than `band` pixels; symmetric under 90 degree turns."""
    i = np.arange(size, dtype=np.float32)
    d = np.minimum(i, size - 1 - i)
    d2 = np.minimum(d[:, None], d[None, :])
    t = np.clip(d2 / band, 0.0, 1.0)
    return t * t * (3.0 - 2.0 * t)


_FLAT: dict = {}


def flattening(size: int) -> np.ndarray:
    """Per-pixel contrast left after averaging 4 rotations (lower mid-edge than at the centre)."""
    if size not in _FLAT:
        samples = np.stack([pfbm(size, 90000 + i, 4) for i in range(48)])
        sym = sum(np.rot90(samples, k, axes=(1, 2)) for k in range(4)) / 4.0
        _FLAT[size] = np.maximum(sym.std(axis=0) / samples.std(), 0.25)
    return _FLAT[size]


def share_edges(fields: list[np.ndarray], band: float) -> list[np.ndarray]:
    """Blend each variant into one common, rotation-symmetric border so all variants/rotations meet cleanly."""
    ref = fields[0]
    sym = sum(np.rot90(ref, k) for k in range(4)) / 4.0
    w = edge_weight(ref.shape[0], band)
    # the rotation average is flatter and its local mean drifts near the wrap lines: match the band to the field
    inner = w < 0.6
    sym = (sym - sym[inner].mean()) / flattening(ref.shape[0])
    sym = (sym - sym[inner].mean()) * (ref.std() / max(sym[inner].std(), 1e-6)) + ref.mean()
    return [np.clip(sym + (f - sym) * w, 0.0, 1.0) for f in fields]


def save_pbr(name: str, rgb, height, smooth, f0) -> None:
    h, w, _ = rgb.shape
    u8 = np.clip(rgb, 0, 255).astype(np.uint8)
    Image.fromarray(u8, mode="RGB").save(TEX_BASE / f"{name}.png")
    Image.fromarray(u8, mode="RGB").save(TEX_REAL / f"{name}.png")
    hf = np.clip(height, 0.0, 1.0).astype(np.float32)
    dx = (np.roll(hf, -1, axis=1) - np.roll(hf, 1, axis=1)) * 2.4
    dy = (np.roll(hf, -1, axis=0) - np.roll(hf, 1, axis=0)) * 2.4
    inv = 1.0 / np.sqrt(dx * dx + dy * dy + 1.0)
    n_img = np.dstack([
        np.clip((-dx * inv * 0.5 + 0.5) * 255, 0, 255).astype(np.uint8),
        np.clip((-dy * inv * 0.5 + 0.5) * 255, 0, 255).astype(np.uint8),
        np.clip((0.72 + 0.28 * hf) * 255, 0, 255).astype(np.uint8),
        np.clip(hf * 255, 1, 255).astype(np.uint8),
    ])
    Image.fromarray(n_img, mode="RGBA").save(TEX_REAL / f"{name}_n.png")
    s_img = np.dstack([
        np.clip(np.broadcast_to(smooth, (h, w)) * 255, 0, 255).astype(np.uint8),
        np.clip(np.broadcast_to(f0, (h, w)) * 255, 0, 255).astype(np.uint8),
        np.full((h, w), 28, dtype=np.uint8),
        np.zeros((h, w), dtype=np.uint8),
    ])
    Image.fromarray(s_img, mode="RGBA").save(TEX_REAL / f"{name}_s.png")


def colour(chans, f) -> np.ndarray:
    return np.dstack([f(c, v) for c, v in enumerate(chans)])


def single_state(name: str) -> None:
    (STATES / f"{name}.json").write_text(json.dumps(
        {"variants": {"": {"model": f"noclip_backrooms:block/level6/{name}"}}}, indent=2) + "\n", encoding="utf-8")


def ridge(n: np.ndarray, width: float) -> np.ndarray:
    """Thin organic line where a noise field crosses its middle value (cracks that wrap with the tile)."""
    return np.exp(-((n - 0.5) / width) ** 2)


def main() -> None:
    S, P = 128, 64
    yy, xx = np.mgrid[0:S, 0:S].astype(np.float32)
    band = S * 0.16

    # Frost concrete (3 variants): rime now follows noise, not the tile edges; no painted slab lines.
    names = ["l6_frost_concrete", "l6_frost_concrete_1", "l6_frost_concrete_2"]
    n1s = share_edges([pfbm(S, 1501 + i * 7, 4) for i in range(3)], band)
    n2s = share_edges([pfbm(S, 1502 + i * 7, 5) for i in range(3)], band)
    for nm, n1, n2 in zip(names, n1s, n2s):
        rime = np.clip((n2 - 0.50) * 1.9, 0.0, 1.0)
        rgb = colour(((48, 138), (54, 154), (62, 168)),
                     lambda c, v: (v[0] * (0.84 + 0.30 * n1)) * (1.0 - 0.58 * rime) + v[1] * 0.58 * rime)
        save_pbr(nm, rgb, 0.65 + 0.16 * n1 + 0.14 * rime, 0.35 + 0.45 * rime, 0.06)

    # Permafrost turf (3 variants x 4 rotations, keeps its blockstate).
    names = ["l6_permafrost_turf", "l6_permafrost_turf_1", "l6_permafrost_turf_2"]
    n1s = share_edges([pfbm(S, 1550 + i * 9, 4) for i in range(3)], band)
    n2s = share_edges([pfbm(S, 1551 + i * 9, 5) for i in range(3)], band)
    for nm, n1, n2 in zip(names, n1s, n2s):
        rime = np.clip((n2 - 0.62) * 2.0, 0.0, 1.0)
        # soft steps instead of hard (n > x) cuts, so the shared edge band blends without pixel jumps
        dark = np.clip((n2 - 0.34) * 8.0, 0.0, 1.0)
        grit = np.clip((0.39 - n1) * 8.0, 0.0, 1.0)
        rgb = colour(((52, 40, 146), (48, 44, 154), (44, 48, 160)),
                     lambda c, v: (v[0] * (0.76 + 0.42 * n1) * (0.7 + 0.3 * dark) + v[1] * 0.2 * grit)
                     * (1.0 - 0.38 * rime) + v[2] * 0.38 * rime)
        save_pbr(nm, rgb, 0.48 + 0.34 * n1 + 0.10 * rime, 0.22 + 0.32 * rime, 0.04)

    # Cavern mold wall (one texture, 4 rotations): shared edge band against its own turns.
    n1, = share_edges([pfbm(S, 1103, 4)], band)
    n2, = share_edges([pfbm(S, 1104, 4)], band)
    mold = np.clip((n2 - 0.40) * 3.0, 0.0, 1.0)
    rgb = colour(((38, 34), (42, 52), (46, 36)),
                 lambda c, v: v[0] * (1.0 - mold) * (0.76 + 0.36 * n1) + v[1] * mold * (0.75 + 0.45 * n2))
    save_pbr("l6_cavern_mold_wall", rgb, 0.50 + 0.25 * n1 + 0.20 * mold, 0.62 - 0.32 * mold, 0.05)

    # Striped textures: whole periods, no rotation.
    n1 = pfbm(S, 903, 5)
    strata = np.sin(yy * (TAU * 5 / S) + n1 * 5.0) * 0.5 + 0.5
    rgb = colour((38, 43, 49), lambda c, v: v * (0.72 + 0.36 * strata) * (0.84 + 0.28 * n1))
    save_pbr("l6_permafrost_rock", rgb, 0.40 + 0.35 * strata + 0.20 * n1, 0.20, 0.04)
    single_state("l6_permafrost_rock")

    n1 = pfbm(S, 921, 4)
    vein = np.exp(-(np.sin(xx * (TAU * 2 / S) + yy * (TAU / S) + n1 * 4.0) ** 2) * 24.0)
    rgb = colour((142, 152, 154), lambda c, v: v * (0.86 + 0.20 * n1) + vein * (36 - c * 4))
    save_pbr("l6_almond_ice_thick", rgb, 0.75 + 0.15 * n1 - 0.10 * vein, 0.90, 0.08)
    single_state("l6_almond_ice_thick")

    n1, n2 = pfbm(S, 1101, 4), pfbm(S, 1102, 5)
    drip = np.exp(-(np.sin(xx * (TAU * 3 / S) + n1 * 3.0) ** 2) * 18.0) * (0.4 + 0.6 * n2)
    rgb = colour((38, 42, 46), lambda c, v: v * (0.72 + 0.44 * n1) - drip * 10.0 + np.clip((n2 - 0.72) * 10, 0, 1) * 8.0)
    save_pbr("l6_cavern_wet_rock", rgb, 0.55 + 0.35 * n1 - 0.12 * drip, 0.55 + 0.30 * drip, 0.06)
    single_state("l6_cavern_wet_rock")

    # Basalt: irregular fracture lines from noise instead of a 64 px square lattice.
    n1, n2 = pfbm(S, 1001, 4), pfbm(S, 1002, 5)
    seam = np.clip(ridge(pfbm(S, 1007, grids=(4, 8)), 0.024) + 0.7 * ridge(pfbm(S, 1008, grids=(4, 8, 16)), 0.016), 0.0, 1.0)
    rgb = colour((30, 32, 38), lambda c, v: v * (0.78 + 0.36 * n1) - seam * 12.0 + (n2 > 0.78) * 9.0)
    save_pbr("l6_monolith_basalt", rgb, 0.72 + 0.16 * n1 - 0.35 * seam, 0.42, 0.05)
    single_state("l6_monolith_basalt")

    # Fragile crust: organic crack web instead of the same X-and-bar lattice on every block.
    n1 = pfbm(S, 904, 4)
    crack = np.clip(ridge(pfbm(S, 9041, grids=(4, 8, 16)), 0.020) + 0.8 * ridge(pfbm(S, 9042, grids=(4, 8, 32)), 0.014), 0.0, 1.0)
    rgb = colour((52, 54, 58), lambda c, v: v * (0.80 + 0.30 * n1) * (1 - 0.78 * crack))
    save_pbr("l6_fragile_crust", rgb, 0.60 + 0.15 * n1 - 0.55 * crack, 0.18, 0.04)

    # Rift portal wall: the per-block dark vignette becomes wandering voids.
    n1 = pfbm(S, 1203, 4)
    void_core = np.clip((pfbm(S, 1209, 3) - 0.45) * 2.6, 0.0, 1.0)
    rgb = colour((26, 28, 32), lambda c, v: v * (0.45 + 0.55 * n1) * (1.0 - 0.78 * void_core))
    save_pbr("l6_cave_rift_portal", rgb, 0.50 - 0.42 * void_core + 0.15 * n1, 0.35, 0.04)

    # Plain noise recipes, now tileable.
    n1, n2 = pfbm(S, 1201, 4), pfbm(S, 1202, 5)
    algae = np.clip((n1 - 0.50) * 3.0, 0.0, 1.0)
    barnacle = (pfbm(S, 1210, 3) > 0.66).astype(np.float32)  # finer field: scattered clusters, not a dot grid
    rgb = colour(((56, 36, 168), (64, 68, 166), (68, 52, 154)),
                 lambda c, v: (v[0] * (1.0 - 0.55 * algae) + v[1] * 0.55 * algae) * (0.80 + 0.32 * n1)
                 * (1.0 - 0.75 * barnacle) + v[2] * 0.75 * barnacle)
    save_pbr("l6_barnacle_wet_stone", rgb, 0.55 + 0.20 * n1 + 0.25 * barnacle, 0.78 - 0.40 * barnacle, 0.06)

    n1 = pfbm(P, 905, 3)
    rgb = colour((154, 168, 182), lambda c, v: v * (0.86 + 0.22 * n1))
    save_pbr("l6_patchy_snow", rgb, 0.60 + 0.25 * n1, 0.42, 0.05)

    n1, n2 = pfbm(P, 1105, 3), pfbm(P, 1106, 4)
    spots = (n2 > 0.72).astype(np.float32)
    rgb = colour(((46, 98), (38, 114), (56, 72)),
                 lambda c, v: v[0] * (0.75 + 0.45 * n1) * (1.0 - 0.5 * spots) + v[1] * spots * 0.6)
    save_pbr("l6_abyssal_mold_cap", rgb, 0.60 + 0.25 * n1 + 0.12 * spots, 0.35, 0.04)

    n1 = pfbm(P, 1205, 4)
    foam = np.clip((n1 - 0.46) * 2.8, 0.0, 1.0)
    rgb = colour(((46, 215), (108, 232), (138, 240)), lambda c, v: v[0] * (1.0 - foam) + v[1] * foam)
    save_pbr("l6_ocean_foam", rgb, 0.60 + 0.22 * foam, 0.92, 0.08)

    # self-check: within a shared group, every variant's every side (any rotation) has the same edge pixels
    groups = (["l6_frost_concrete", "l6_frost_concrete_1", "l6_frost_concrete_2"],
              ["l6_permafrost_turf", "l6_permafrost_turf_1", "l6_permafrost_turf_2"], ["l6_cavern_mold_wall"])
    for group in groups:
        rows = [np.rot90(np.asarray(Image.open(TEX_BASE / f"{nm}.png"), dtype=np.float32), k)[0]
                for nm in group for k in range(4)]
        assert max(np.abs(r - rows[0]).max() for r in rows) <= 2.0, group
    print("Level 6 natural textures regenerated seamless.")


if __name__ == "__main__":
    main()
