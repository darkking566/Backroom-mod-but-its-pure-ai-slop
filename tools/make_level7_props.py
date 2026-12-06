"""Level 7 furniture and props drawn as block models (props.BigPropBlock: one model per cell, rotated by facing),
plus the four-state fluorescent lamp. Each batch adds its props to PROPS / TEXTURES here; rerunning rewrites only
the l7_ prop files listed below (and writes a self-drop loot table only where none exists, which
tools/make_level_block_drops.py then turns into material drops or keeps).

64px labPBR textures (style rules: props are 64). Run from repo root:
  ~/miniconda3/python tools/make_level7_props.py   (needs numpy + PIL)
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
REAL = ROOT / "src/main/resources/resourcepacks/realistic/assets/noclip_backrooms"
TEX = ASSETS / "textures/block/level7"
TEX_REAL = REAL / "textures/block/level7"
MODELS = ASSETS / "models/block/level7"
LOOT = ROOT / "src/main/resources/data/noclip_backrooms/loot_table/blocks"
P = 64


def write_json(path: Path, data) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def fbm(seed: int, octaves: int = 4) -> np.ndarray:
    """Tileable value noise in 0..1 (wraps, so neighbouring cells of a piece have no seam)."""
    rng = np.random.default_rng(seed)
    acc = np.zeros((P, P), np.float32)
    amp, norm = 0.5, 0.0
    for o in range(octaves):
        g = 4 << o
        base = rng.random((g, g)).astype(np.float32)
        yy, xx = np.mgrid[0:P, 0:P] * (g / P)
        x0, y0 = xx.astype(int) % g, yy.astype(int) % g
        fx, fy = xx - np.floor(xx), yy - np.floor(yy)
        fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
        x1, y1 = (x0 + 1) % g, (y0 + 1) % g
        v = (base[y0, x0] * (1 - fx) + base[y0, x1] * fx) * (1 - fy) + (base[y1, x0] * (1 - fx) + base[y1, x1] * fx) * fy
        acc += v * amp
        norm += amp
        amp *= 0.5
    return acc / norm


def save(name: str, rgb: np.ndarray, height: np.ndarray, smooth: float | np.ndarray, f0: float, emissive=None) -> None:
    TEX.mkdir(parents=True, exist_ok=True)
    TEX_REAL.mkdir(parents=True, exist_ok=True)
    img = Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8), mode="RGB")
    img.save(TEX / f"{name}.png")
    img.save(TEX_REAL / f"{name}.png")
    h = np.clip(height, 0, 1).astype(np.float32)
    dx = (np.roll(h, -1, 1) - np.roll(h, 1, 1)) * 2.4
    dy = (np.roll(h, -1, 0) - np.roll(h, 1, 0)) * 2.4
    inv = 1.0 / np.sqrt(dx * dx + dy * dy + 1.0)
    n = np.dstack([(-dx * inv * 0.5 + 0.5) * 255, (-dy * inv * 0.5 + 0.5) * 255, np.full((P, P), 230.0),
                   np.clip(h * 255, 1, 255)]).astype(np.uint8)
    Image.fromarray(n, mode="RGBA").save(TEX_REAL / f"{name}_n.png")
    sm = np.broadcast_to(np.asarray(smooth, np.float32), (P, P))
    em = np.zeros((P, P)) if emissive is None else emissive
    s = np.dstack([sm * 255, np.full((P, P), f0 * 255), np.full((P, P), 40.0), np.clip(em * 254, 0, 254)]).astype(np.uint8)
    Image.fromarray(s, mode="RGBA").save(TEX_REAL / f"{name}_s.png")


# ---------------------------------------------------------------- textures

def wood(name, seed, base, dark=0.55, wet=0.0):
    yy, xx = np.mgrid[0:P, 0:P].astype(np.float32)
    n = fbm(seed)
    grain = 0.5 + 0.5 * np.sin((xx * 0.18 + n * 9.0) * 2 * np.pi / 3.2)
    tone = 0.78 + 0.22 * grain + 0.18 * (n - 0.5)
    stain = np.clip((fbm(seed + 7, 3) - 0.55) * 3.0, 0, 1) * wet  # water marks creeping up
    rgb = np.dstack([base[c] * tone * (1 - 0.35 * stain) for c in range(3)])
    save(name, rgb, 0.45 + 0.3 * grain, 0.25 + 0.3 * stain, 0.02)


def book_spines(name, seed):
    """Rows of cloth-bound spines, 16 px tall shelves; the covers sag and bleed from the damp."""
    rng = np.random.default_rng(seed)
    rgb = np.zeros((P, P, 3), np.float32)
    height = np.zeros((P, P), np.float32)
    palette = [(92, 38, 34), (40, 56, 70), (58, 72, 48), (110, 92, 58), (70, 44, 64), (128, 118, 96), (36, 36, 40)]
    n = fbm(seed + 3)
    for row in range(4):
        y0 = row * 16
        x = 0
        while x < P:
            w = min(int(rng.integers(3, 7)), P - x)
            top = y0 + int(rng.integers(1, 5))
            c = np.array(palette[int(rng.integers(len(palette)))], np.float32)
            rgb[top:y0 + 14, x:x + w] = c * (0.8 + 0.2 * rng.random())
            rgb[top + 3:top + 5, x:x + w] = c * 0.55 + 40  # faded title band
            height[top:y0 + 14, x:x + w] = 0.6
            rgb[top:y0 + 14, x + w - 1] *= 0.6  # gap between books
            x += w
        rgb[y0 + 14:y0 + 16] = (52, 38, 28)  # shelf board
        height[y0 + 14:y0 + 16] = 0.8
    mould = np.clip((fbm(seed + 9, 3) - 0.6) * 4, 0, 1)
    rgb = rgb * (0.85 + 0.3 * n[..., None]) * (1 - 0.3 * mould[..., None]) + mould[..., None] * np.array([20, 28, 18])
    save(name, rgb, height, 0.2, 0.02)


def metal(name, seed, base, rust_col=(96, 52, 34), rust=0.4, sm=0.5):
    n = fbm(seed)
    r = np.clip((fbm(seed + 11, 3) - (1 - rust)) * 3.0, 0, 1)
    rgb = np.dstack([(base[c] * (1 - r) + rust_col[c] * r) * (0.85 + 0.3 * n) for c in range(3)])
    save(name, rgb, 0.5 + 0.3 * n, sm * (1 - 0.6 * r), 0.75 * (1 - r))


def fabric(name, seed, base):
    yy, xx = np.mgrid[0:P, 0:P].astype(np.float32)
    weave = 0.9 + 0.1 * np.sin(xx * np.pi) * np.sin(yy * np.pi)
    n = fbm(seed)
    damp = np.clip((fbm(seed + 5, 3) - 0.5) * 2.5, 0, 1)
    rgb = np.dstack([base[c] * weave * (0.8 + 0.3 * n) * (1 - 0.3 * damp) for c in range(3)])
    save(name, rgb, 0.4 + 0.2 * weave, 0.1 + 0.3 * damp, 0.02)


def tube(name, col, glow):
    yy, xx = np.mgrid[0:P, 0:P].astype(np.float32)
    band = 0.85 + 0.15 * np.cos((yy / P - 0.5) * np.pi)
    grime = fbm(4242, 3)
    rgb = np.dstack([col[c] * band * (0.92 + 0.12 * grime) for c in range(3)])
    save(name, rgb, np.full((P, P), 0.5), 0.8, 0.04, emissive=np.full((P, P), glow) * band)


TEXTURES = [
    lambda: wood("l7_prop_dark_wood", 801, (78, 56, 40), wet=0.8),
    lambda: wood("l7_prop_veneer", 802, (122, 96, 66), wet=0.5),
    lambda: book_spines("l7_prop_book_spines", 803),
    lambda: fabric("l7_prop_seat_fabric", 804, (96, 86, 62)),
    lambda: metal("l7_prop_lamp_housing", 805, (150, 154, 150), rust=0.25, sm=0.55),
    lambda: tube("l7_lamp_tube_lit", (226, 240, 232), 1.0),
    lambda: tube("l7_lamp_tube_dying", (214, 190, 126), 0.55),
    lambda: tube("l7_lamp_tube_off", (120, 126, 124), 0.0),
]


# ---------------------------------------------------------------- models

def box(fr, to, tex, emit=0):
    e = {"from": fr, "to": to, "faces": {f: {"texture": f"#{tex}"} for f in ("north", "south", "east", "west", "up", "down")}}
    if emit:
        e["light_emission"] = emit
    return e


def tx(**names):
    t = {k: f"noclip_backrooms:block/level7/{v}" for k, v in names.items()}
    t.setdefault("particle", next(iter(t.values())))
    return t


def big_prop(name: str, parts: list, textures: dict, keep: bool) -> None:
    """One model per cell, the item shows cell 0. keep: the loot table drops the piece (the drop tool's KEEP list)."""
    variants = {}
    for p, elems in enumerate(parts):
        write_json(MODELS / f"{name}_p{p}.json", {"textures": textures, "elements": elems})
    for p in range(12):  # BigPropBlock.PART runs 0..11; unused parts never exist but need a model
        for facing, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            v = {"model": f"noclip_backrooms:block/level7/{name}_p{p if p < len(parts) else 0}"}
            if rot:
                v["y"] = rot
            variants[f"facing={facing},part={p}"] = v
    write_json(ASSETS / "blockstates" / f"{name}.json", {"variants": variants})
    write_json(MODELS / f"{name}.json", {"parent": f"noclip_backrooms:block/level7/{name}_p0"})
    write_json(ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:block/level7/{name}_p0"}})
    self_drop(name)


def self_drop(name: str) -> None:
    table = LOOT / f"{name}.json"
    if not table.exists():
        write_json(table, {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
            {"type": "minecraft:item", "name": f"noclip_backrooms:{name}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}],
            "random_sequence": f"noclip_backrooms:blocks/{name}"})


def house_bookcase():
    """2x2x1 against the wall, front toward -Z when facing north; four shelves of solid paper 'books'."""
    t = tx(wood="l7_prop_dark_wood", books="l7_prop_book_spines")
    def cell(left, top):
        e = [box([0, 0, 8], [16, 16, 16], "wood"),  # back board
             box([0 if left else 15, 0, 2], [1 if left else 16, 16, 16], "wood"),  # outer side
             box([1 if left else 0, 1, 4], [16 if left else 15, 15, 8], "books"),  # book rows
             box([0, 0 if not top else 15, 2], [16, 1 if not top else 16, 16], "wood"),  # bottom / top board
             box([0, 7, 2], [16, 8, 16], "wood")]  # middle shelf
        if top:
            e.append(box([2 if left else 0, 15.5, 5], [5 if left else 3, 16, 7], "books"))  # a book left lying on top
        return e
    big_prop("l7_house_bookcase", [cell(True, False), cell(False, False), cell(True, True), cell(False, True)], t, keep=False)


def coffee_table():
    """2x1x1 low table, veneer top with a swollen water ring, four legs."""
    t = tx(top="l7_prop_veneer", leg="l7_prop_dark_wood")
    def cell(left):
        lx = (1, 3) if left else (13, 15)
        return [box([0 if not left else 1, 6, 2], [16 if left else 15, 8, 14], "top"),
                box([lx[0], 0, 3], [lx[1], 6, 5], "leg"), box([lx[0], 0, 11], [lx[1], 6, 13], "leg"),
                box([0 if not left else 2, 2, 7], [16 if left else 14, 3, 9], "leg")]  # stretcher
    big_prop("l7_coffee_table", [cell(True), cell(False)], t, keep=True)


def house_chair():
    """Wooden chair with a damp fabric seat; the back is on the +Z side, so a north-facing chair faces -Z."""
    t = tx(wood="l7_prop_dark_wood", seat="l7_prop_seat_fabric")
    e = [box([3, 0, 3], [5, 8, 5], "wood"), box([11, 0, 3], [13, 8, 5], "wood"),
         box([3, 0, 11], [5, 15, 13], "wood"), box([11, 0, 11], [13, 15, 13], "wood"),
         box([2.5, 8, 2.5], [13.5, 9.5, 13.5], "seat"),
         box([5, 10, 11.5], [11, 14.5, 12.5], "wood")]
    big_prop("l7_house_chair", [e], t, keep=True)


def fluorescent_lamp():
    """Two-tube ceiling fitting hanging on short chains; the tube faces glow (light_emission) by state."""
    name = "l7_fluorescent_lamp"
    housing = "noclip_backrooms:block/level7/l7_prop_lamp_housing"
    models = {}
    for key, tubetex, emit in (("lit", "l7_lamp_tube_lit", 15), ("dying", "l7_lamp_tube_dying", 9), ("off", "l7_lamp_tube_off", 0)):
        m = f"{name}_{key}"
        write_json(MODELS / f"{m}.json", {"textures": {"housing": housing, "tube": f"noclip_backrooms:block/level7/{tubetex}",
                                                       "particle": housing}, "elements": [
            box([1, 15, 5], [15, 16, 11], "housing"),
            box([2, 13.5, 5.5], [14, 15, 10.5], "housing"),
            box([2.5, 12.5, 6], [13.5, 13.5, 7.5], "tube", emit),
            box([2.5, 12.5, 8.5], [13.5, 13.5, 10], "tube", emit)]})
        models[key] = f"noclip_backrooms:block/level7/{m}"
    variants = {}
    for mode in ("lit", "broken", "flicker", "dying"):
        for on in ("true", "false"):
            key = {"lit": "lit", "dying": "dying", "broken": "off"}.get(mode, "lit" if on == "true" else "off")
            variants[f"mode={mode},on={on}"] = {"model": models[key]}
    write_json(ASSETS / "blockstates" / f"{name}.json", {"variants": variants})
    write_json(MODELS / f"{name}.json", {"parent": models["lit"]})
    write_json(ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:model", "model": models["lit"]}})
    self_drop(name)


PROPS = [house_bookcase, coffee_table, house_chair, fluorescent_lamp]


def main() -> None:
    for make in TEXTURES:
        make()
    for make in PROPS:
        make()
    img = np.asarray(Image.open(TEX / "l7_prop_book_spines.png"))
    assert img.shape[:2] == (P, P), "props are 64"
    assert np.allclose(fbm(1)[0], fbm(1)[0]) and abs(float(fbm(1)[:, 0].mean() - fbm(1)[:, -1].mean())) < 0.08, "noise tiles"
    print("wrote", len(TEXTURES), "textures and", len(PROPS), "props")


if __name__ == "__main__":
    main()
