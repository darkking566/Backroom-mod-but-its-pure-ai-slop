"""Level 7 B12: looks for the two vehicles (3A) and their items.

The textures are painted here from scratch; only the cut-out layout (which pixels of the 128x64 sheet the model
uses) is read from the vanilla boat / raft texture in the local Loom cache, so the paint lands on the right faces.
No vanilla pixels are copied.
  - l7_inflatable_raft (boat model): faded orange rubber tubes, grey patches, a black rope line.
  - l7_wooden_raft (raft model): sea-bleached planks lashed with tarred rope.
Item icons are 16px, drawn here. Also writes the wooden raft recipe.

Run from repo root (rerunnable; needs numpy + PIL and the Loom cache for 26.2):
  ~/miniconda3/python tools/make_level7_b12_assets.py
"""
import io
import json
import zipfile
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
DATA = ROOT / "src/main/resources/data/noclip_backrooms"
LOOM = Path.home() / ".gradle/caches/fabric-loom/26.2/minecraft-client.jar"


def write_json(path: Path, data) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def layout(name: str) -> np.ndarray:
    with zipfile.ZipFile(LOOM) as z:
        img = Image.open(io.BytesIO(z.read(f"assets/minecraft/textures/entity/boat/{name}.png"))).convert("RGBA")
    return np.asarray(img)[..., 3] > 0


def noise(shape, seed, scale=6):
    rng = np.random.default_rng(seed)
    small = rng.random((shape[0] // scale + 2, shape[1] // scale + 2))
    big = np.kron(small, np.ones((scale, scale)))[: shape[0], : shape[1]]
    return 0.7 * big + 0.3 * rng.random(shape)


def inflatable() -> np.ndarray:
    mask = layout("oak")
    h, w = mask.shape
    yy, xx = np.mgrid[0:h, 0:w]
    n = noise((h, w), 1201)
    rgb = np.dstack([196 * (0.75 + 0.3 * n), 92 * (0.75 + 0.3 * n), 42 * (0.75 + 0.3 * n)])
    # sun-bleached seams every 6 px and a black grab line along the tube
    rgb[(yy % 6) == 0] *= 0.78
    rgb[(yy % 16) == 9] = (28, 26, 24)
    # grey repair patches
    rng = np.random.default_rng(1202)
    for _ in range(9):
        cx, cy = rng.integers(0, w), rng.integers(0, h)
        patch = (np.abs(xx - cx) < 3) & (np.abs(yy - cy) < 2)
        rgb[patch] = (112, 112, 106)
    return np.dstack([np.clip(rgb, 0, 255), mask * 255.0]).astype(np.uint8)


def wooden() -> np.ndarray:
    mask = layout("bamboo")
    h, w = mask.shape
    yy, xx = np.mgrid[0:h, 0:w]
    n = noise((h, w), 1211, 4)
    grain = 0.85 + 0.15 * np.sin(xx * 0.9 + n * 5)
    rgb = np.dstack([148 * grain, 142 * grain, 128 * grain]) * (0.8 + 0.3 * n[..., None])
    rgb[(xx % 5) == 0] *= 0.6  # gaps between planks
    rope = ((xx % 24) < 2)
    rgb[rope] = (40, 34, 26)
    return np.dstack([np.clip(rgb, 0, 255), mask * 255.0]).astype(np.uint8)


def icon(kind: str) -> np.ndarray:
    img = np.zeros((16, 16, 4), np.uint8)
    yy, xx = np.mgrid[0:16, 0:16]
    hull = ((xx - 7.5) / 7.0) ** 2 + ((yy - 9.0) / 4.0) ** 2 <= 1.0
    inner = ((xx - 7.5) / 5.0) ** 2 + ((yy - 8.5) / 2.2) ** 2 <= 1.0
    if kind == "inflatable":
        img[hull] = (200, 96, 44, 255)
        img[inner] = (60, 40, 30, 255)
        img[hull & (yy == 10)] = (30, 28, 26, 255)
    else:
        planks = (xx >= 1) & (xx <= 14) & (yy >= 6) & (yy <= 12)
        img[planks] = (150, 144, 128, 255)
        img[planks & (xx % 3 == 0)] = (100, 94, 82, 255)
        img[planks & ((xx == 4) | (xx == 11))] = (40, 34, 26, 255)
    return img


def main() -> None:
    tex = ASSETS / "textures/entity/boat"
    tex.mkdir(parents=True, exist_ok=True)
    Image.fromarray(inflatable(), mode="RGBA").save(tex / "l7_inflatable_raft.png")
    Image.fromarray(wooden(), mode="RGBA").save(tex / "l7_wooden_raft.png")
    for name, kind in (("l7_inflatable_raft", "inflatable"), ("l7_wooden_raft", "wooden")):
        (ASSETS / "textures/item").mkdir(parents=True, exist_ok=True)
        Image.fromarray(icon(kind), mode="RGBA").save(ASSETS / f"textures/item/{name}.png")
        write_json(ASSETS / f"models/item/{name}.json", {"parent": "minecraft:item/generated",
                                                         "textures": {"layer0": f"noclip_backrooms:item/{name}"}})
        write_json(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:item/{name}"}})
    write_json(DATA / "recipe/l7_wooden_raft.json", {
        "type": "minecraft:crafting_shaped", "category": "misc",
        "pattern": ["R R", "WWW"],
        "key": {"W": "noclip_backrooms:rotten_wood_strip", "R": "noclip_backrooms:rags"},
        "result": {"id": "noclip_backrooms:l7_wooden_raft", "count": 1}})
    a = np.asarray(Image.open(tex / "l7_inflatable_raft.png"))
    assert a.shape == (64, 128, 4) and (a[..., 3] > 0).any(), "boat sheet layout"
    print("wrote B12 raft looks, icons and recipe")


if __name__ == "__main__":
    main()
