"""Generates Level 6 Batch B07 centerpiece room (#10 Quietest Room & #11 Frozen Blast Door Hall) 3D models & 64px labPBR textures.

Run from repo root:
  py -I tools/make_level6_b07_props.py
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
MODELS = ASSETS / "models/block/level6"
STATES = ASSETS / "blockstates"
ITEMS = ASSETS / "items"


def write_json(path: Path, data: dict) -> None:
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def fbm(size: int, seed: int, octaves: int = 3) -> np.ndarray:
    rng = np.random.default_rng(seed)
    acc = np.zeros((size, size), dtype=np.float32)
    amp = 0.5
    norm = 0.0
    for o in range(octaves):
        grid = max(4, size >> (octaves - o))
        base = rng.random((grid, grid), dtype=np.float32)
        up = np.array(Image.fromarray((base * 255).astype(np.uint8)).resize((size, size), Image.Resampling.BICUBIC),
                      dtype=np.float32) / 255.0
        acc += up * amp
        norm += amp
        amp *= 0.5
    return np.clip(acc / max(norm, 1e-6), 0.0, 1.0)


def save_pbr64(name: str, rgb: np.ndarray, height: np.ndarray, smooth: np.ndarray, f0: np.ndarray,
               emissive: np.ndarray | None = None) -> None:
    h, w, _ = rgb.shape
    Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8), mode="RGB").save(TEX_BASE / f"{name}.png")
    Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8), mode="RGB").save(TEX_REAL / f"{name}.png")

    h_f = np.clip(height, 0.0, 1.0).astype(np.float32)
    dx = (np.roll(h_f, -1, axis=1) - np.roll(h_f, 1, axis=1)) * 2.4
    dy = (np.roll(h_f, -1, axis=0) - np.roll(h_f, 1, axis=0)) * 2.4
    nx, ny, nz = -dx, -dy, np.ones_like(h_f)
    inv = 1.0 / np.sqrt(nx * nx + ny * ny + nz * nz)
    n_img = np.dstack([
        np.clip((nx * inv * 0.5 + 0.5) * 255, 0, 255).astype(np.uint8),
        np.clip((ny * inv * 0.5 + 0.5) * 255, 0, 255).astype(np.uint8),
        np.clip((0.75 + 0.25 * h_f) * 255, 0, 255).astype(np.uint8),
        np.clip(h_f * 255, 1, 255).astype(np.uint8),
    ])
    Image.fromarray(n_img, mode="RGBA").save(TEX_REAL / f"{name}_n.png")
    em = np.zeros((h, w), dtype=np.uint8) if emissive is None else np.clip(emissive * 255, 0, 254).astype(np.uint8)
    s_img = np.dstack([
        np.clip(smooth * 255, 0, 255).astype(np.uint8),
        np.clip(f0 * 255, 0, 255).astype(np.uint8),
        np.full((h, w), 32, dtype=np.uint8),
        em,
    ])
    Image.fromarray(s_img, mode="RGBA").save(TEX_REAL / f"{name}_s.png")


def make_textures() -> None:
    P = 64
    # 1. Frozen heavy steel door plate with frost riming
    n1 = fbm(P, 871, 4)
    frost = np.clip((fbm(P, 872, 3) - 0.36) * 2.6, 0.0, 1.0)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, (sc, fc) in enumerate(((46, 172), (56, 198), (68, 222))):
        rgb[..., c] = (sc * (1 - frost) + fc * frost) * (0.85 + 0.25 * n1)
    save_pbr64("l6_prop_frost_steel", rgb, 0.55 + 0.30 * frost, 0.52 + 0.32 * frost, np.full((P, P), 0.72) * (1 - 0.5 * frost))

    # 2. Translucent pale blue icicle ice
    n1 = fbm(P, 873, 3)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, bc in enumerate((168, 206, 232)):
        rgb[..., c] = bc * (0.86 + 0.22 * n1)
    save_pbr64("l6_prop_icicle_ice", rgb, 0.72 + 0.22 * n1, np.full((P, P), 0.92), np.full((P, P), 0.08))

    # 3. Exposed bulb glass (off vs blinding white flash)
    n1 = fbm(P, 874, 3)
    off_rgb = np.full((P, P, 3), 156.0, dtype=np.float32) * (0.9 + 0.12 * n1[..., None])
    save_pbr64("l6_prop_bulb_off", off_rgb, np.full((P, P), 0.8), np.full((P, P), 0.90), np.full((P, P), 0.08))
    lit_rgb = np.full((P, P, 3), 252.0, dtype=np.float32)
    save_pbr64("l6_prop_bulb_lit", lit_rgb, np.full((P, P), 0.9), np.full((P, P), 0.95), np.full((P, P), 0.10),
               emissive=np.full((P, P), 0.98))

    # 4. Frosted wooden supply crate
    n1 = fbm(P, 875, 4)
    frost = np.clip((fbm(P, 876, 3) - 0.50) * 2.8, 0.0, 1.0)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, (wc, fc) in enumerate(((96, 178), (76, 198), (54, 214))):
        rgb[..., c] = (wc * (1 - frost) + fc * frost) * (0.82 + 0.30 * n1)
    save_pbr64("l6_prop_frost_crate", rgb, 0.52 + 0.28 * n1, 0.18 + 0.55 * frost, np.full((P, P), 0.04))


def box(fr, to, tex, rot=None):
    elem = {
        "from": fr,
        "to": to,
        "faces": {f: {"texture": f"#{tex}"} for f in ("north", "south", "east", "west", "up", "down")},
    }
    if rot:
        elem["rotation"] = rot
    return elem


def write_big_prop(name: str, part_models: list[list[dict]], textures: dict) -> None:
    variants = {}
    for p, elems in enumerate(part_models):
        mname = f"{name}_p{p}"
        write_json(MODELS / f"{mname}.json", {"textures": textures, "elements": elems})
        for facing, yrot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            entry = {"model": f"noclip_backrooms:block/level6/{mname}"}
            if yrot:
                entry["y"] = yrot
            variants[f"facing={facing},part={p}"] = entry
    for p in range(len(part_models), 12):
        for facing, yrot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            entry = {"model": f"noclip_backrooms:block/level6/{name}_p0"}
            if yrot:
                entry["y"] = yrot
            variants[f"facing={facing},part={p}"] = entry
    write_json(STATES / f"{name}.json", {"variants": variants})
    write_json(MODELS / f"{name}.json", {"parent": f"noclip_backrooms:block/level6/{name}_p0"})
    write_json(ITEMS / f"{name}.json", {
        "model": {"type": "minecraft:model", "model": f"noclip_backrooms:block/level6/{name}_p0"}
    })


def generate_models() -> None:
    # 1. l6_quiet_bare_bulb (lit=false / lit=true)
    for lit, btex, suf in ((False, "l6_prop_bulb_off", ""), (True, "l6_prop_bulb_lit", "_lit")):
        write_json(MODELS / f"l6_quiet_bare_bulb{suf}.json", {
            "textures": {
                "cord": "noclip_backrooms:block/level6/l6_prop_cable_black",
                "bulb": f"noclip_backrooms:block/level6/{btex}",
                "particle": f"noclip_backrooms:block/level6/{btex}",
            },
            "elements": [
                box([7.4, 9, 7.4], [8.6, 16, 8.6], "cord"),
                box([6.5, 7, 6.5], [9.5, 9.5, 9.5], "cord"),
                box([5.5, 3, 5.5], [10.5, 7.2, 10.5], "bulb"),
            ],
        })
    write_json(STATES / "l6_quiet_bare_bulb.json", {
        "variants": {
            "lit=false": {"model": "noclip_backrooms:block/level6/l6_quiet_bare_bulb"},
            "lit=true": {"model": "noclip_backrooms:block/level6/l6_quiet_bare_bulb_lit"},
        }
    })
    write_json(ITEMS / "l6_quiet_bare_bulb.json", {
        "model": {"type": "minecraft:model", "model": "noclip_backrooms:block/level6/l6_quiet_bare_bulb"}
    })

    # 2. l6_occupant_nest (2x2 = 4 parts: ragged blankets, crumpled papers & empty bottles)
    nest_tex = {
        "blanket": "noclip_backrooms:block/level6/l6_prop_sleeping_bag",
        "pack": "noclip_backrooms:block/level6/l6_prop_pack_canvas",
        "paper": "noclip_backrooms:block/level6/l6_prop_map_paper",
        "glass": "noclip_backrooms:block/level6/l6_prop_bulb_off",
        "particle": "noclip_backrooms:block/level6/l6_prop_sleeping_bag",
    }
    write_big_prop("l6_occupant_nest", [
        [box([1, 0, 1], [16, 3.5, 16], "blanket"), box([3, 3.5, 4], [11, 7, 12], "pack")],
        [box([0, 0, 2], [14, 3, 15], "blanket"), box([6, 3, 6], [9, 8, 9], "glass"), box([10, 3, 4], [12.5, 7, 6.5], "glass")],
        [box([2, 0, 0], [15, 2.5, 14], "pack"), box([4, 2.5, 3], [11, 3.2, 10], "paper")],
        [box([0, 0, 0], [13, 3, 13], "blanket"), box([2, 3, 5], [7, 6, 10], "pack")],
    ], nest_tex)

    # 3. l6_fake_lamp_shrine (2x2 = 4 parts: eerie ring of empty bottles, stones & dead tubes mimicking a lamp)
    shrine_tex = {
        "glass": "noclip_backrooms:block/level6/l6_prop_bulb_off",
        "steel": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "conc": "noclip_backrooms:block/level6/l6_corridor_concrete",
        "particle": "noclip_backrooms:block/level6/l6_prop_bulb_off",
    }
    write_big_prop("l6_fake_lamp_shrine", [
        [box([4, 0, 4], [14, 2, 14], "conc"), box([6, 2, 6], [9, 9, 9], "glass")],
        [box([2, 0, 4], [12, 2, 14], "conc"), box([5, 2, 7], [8, 8, 10], "glass"), box([1, 2, 2], [6, 4, 5], "steel")],
        [box([4, 0, 2], [14, 2, 12], "conc"), box([8, 2, 4], [11, 10, 7], "glass")],
        [box([2, 0, 2], [12, 2, 12], "conc"), box([4, 2, 4], [7, 7, 7], "glass")],
    ], shrine_tex)

    # 4. l6_frozen_blast_door (3x1x4 = 12 parts: towering frost-encrusted vault double door with circular lock bolts!)
    door_tex = {
        "steel": "noclip_backrooms:block/level6/l6_prop_frost_steel",
        "dark": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "ice": "noclip_backrooms:block/level6/l6_prop_icicle_ice",
        "particle": "noclip_backrooms:block/level6/l6_prop_frost_steel",
    }
    door_parts = []
    for y in range(4):
        for x in range(3):
            elems = [box([0, 0, 4], [16, 16, 13], "steel")]
            if x == 0:
                elems.append(box([0, 0, 2], [3.5, 16, 15], "dark"))
            elif x == 2:
                elems.append(box([12.5, 0, 2], [16, 16, 15], "dark"))
            else:
                # Center vertical seam + massive circular locking wheel at y=1..2
                elems.append(box([7.2, 0, 3.2], [8.8, 16, 13.8], "dark"))
                if y == 1:
                    elems.append(box([3, 6, 1.5], [13, 16, 4], "dark"))
                    elems.append(box([5, 8, 1.0], [11, 14, 4.2], "ice"))
                elif y == 2:
                    elems.append(box([3, 0, 1.5], [13, 8, 4], "dark"))
            if y == 3:
                elems.append(box([0, 12, 2], [16, 16, 15], "dark"))
                elems.append(box([2, 4, 2], [5, 12, 4], "ice"))
            door_parts.append(elems)
    write_big_prop("l6_frozen_blast_door", door_parts, door_tex)

    # 5. l6_frozen_wheel_lock (2x1x2 = 4 parts)
    write_big_prop("l6_frozen_wheel_lock", [
        [box([1, 0, 3], [16, 16, 14], "steel"), box([4, 2, 1], [8, 16, 3.5], "ice")],
        [box([0, 0, 3], [15, 16, 14], "steel"), box([6, 4, 1], [12, 14, 3.5], "dark")],
        [box([1, 0, 4], [16, 13, 14], "steel"), box([4, 2, 1.2], [12, 10, 3.8], "dark")],
        [box([0, 0, 4], [15, 13, 14], "steel"), box([5, 4, 1.2], [11, 10, 3.8], "ice")],
    ], door_tex)

    # 6. l6_frozen_supply_crates (2x2x2 = 8 parts)
    crate_tex = {
        "crate": "noclip_backrooms:block/level6/l6_prop_frost_crate",
        "ice": "noclip_backrooms:block/level6/l6_prop_icicle_ice",
        "particle": "noclip_backrooms:block/level6/l6_prop_frost_crate",
    }
    write_big_prop("l6_frozen_supply_crates", [
        [box([1, 0, 1], [15, 16, 15], "crate"), box([0.5, 13, 0.5], [15.5, 16, 15.5], "ice")],
        [box([1, 0, 2], [14, 14, 15], "crate")],
        [box([2, 0, 1], [15, 15, 14], "crate")],
        [box([1, 0, 1], [13, 11, 13], "crate"), box([2, 11, 2], [12, 13, 12], "ice")],
        [box([3, 0, 3], [14, 11, 14], "crate", {"origin": [8, 5, 8], "axis": "y", "angle": 22.5})],
        [box([2, 0, 4], [10, 7, 12], "ice")],
        [box([4, 0, 2], [12, 9, 10], "crate")],
        [box([1, 0, 1], [6, 4, 6], "ice")],
    ], crate_tex)

    # 7. l6_icicle_stalactite (hanging 3D icicle cluster)
    write_json(MODELS / "l6_icicle_stalactite.json", {
        "textures": {"ice": "noclip_backrooms:block/level6/l6_prop_icicle_ice",
                     "particle": "noclip_backrooms:block/level6/l6_prop_icicle_ice"},
        "elements": [
            box([3, 5, 3], [6, 16, 6], "ice"),
            box([3.8, 1, 3.8], [5.2, 5, 5.2], "ice"),
            box([9, 3, 6], [12.5, 16, 9.5], "ice"),
            box([10, 0, 7], [11.5, 3, 8.5], "ice"),
            box([6, 8, 10], [8.5, 16, 12.5], "ice"),
        ],
    })
    write_json(STATES / "l6_icicle_stalactite.json", {
        "variants": {
            "facing=north": {"model": "noclip_backrooms:block/level6/l6_icicle_stalactite"},
            "facing=east": {"model": "noclip_backrooms:block/level6/l6_icicle_stalactite", "y": 90},
            "facing=south": {"model": "noclip_backrooms:block/level6/l6_icicle_stalactite", "y": 180},
            "facing=west": {"model": "noclip_backrooms:block/level6/l6_icicle_stalactite", "y": 270},
        }
    })
    write_json(ITEMS / "l6_icicle_stalactite.json", {
        "model": {"type": "minecraft:model", "model": "noclip_backrooms:block/level6/l6_icicle_stalactite"}
    })


def main() -> None:
    make_textures()
    generate_models()
    print("Generated Level 6 B07 centerpiece room assets.")


if __name__ == "__main__":
    main()
