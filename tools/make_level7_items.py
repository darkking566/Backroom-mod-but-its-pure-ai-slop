"""Generate 16x16 pixel-art item icons, item models, and MC 26.2 items/*.json for Level 7 gear.

Run from repo root:
  C:/Users/dark/miniconda3/python.exe tools/make_level7_items.py
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"


def write_json(path: Path, data: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def register_item_asset(name: str, img: np.ndarray, parent: str = "minecraft:item/generated") -> None:
    tex = ASSETS / f"textures/item/{name}.png"
    tex.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(img, mode="RGBA").save(tex)
    write_json(
        ASSETS / f"models/item/{name}.json",
        {"parent": parent, "textures": {"layer0": f"noclip_backrooms:item/{name}"}},
    )
    write_json(
        ASSETS / f"items/{name}.json",
        {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:item/{name}"}},
    )


def make_thermal_pack() -> np.ndarray:
    img = np.zeros((16, 16, 4), np.uint8)
    # Sealed orange thermal pouch with charcoal crimp top & warm glowing core mark
    img[2:14, 3:13] = (48, 44, 42, 255)
    img[3:13, 4:12] = (196, 82, 28, 255)
    img[3, 4:12] = (232, 118, 46, 255)
    img[12, 4:12] = (138, 50, 16, 255)
    img[4:12, 4] = (224, 108, 40, 255)
    img[4:12, 11] = (150, 56, 18, 255)
    # Top crimp bar + tear notch
    img[2:4, 4:12] = (68, 64, 62, 255)
    img[2, 5:11] = (96, 90, 86, 255)
    # Amber heat wave emblem in center
    img[6:11, 6:10] = (242, 174, 52, 255)
    img[5, 7:9] = (255, 220, 110, 255)
    img[7:10, 7:9] = (255, 232, 148, 255)
    return img


def make_ballast_weight() -> np.ndarray:
    img = np.zeros((16, 16, 4), np.uint8)
    # Brass top handle ring
    img[2:4, 6:10] = (196, 152, 62, 255)
    img[3:6, 5:7] = (176, 134, 52, 255)
    img[3:6, 9:11] = (158, 118, 44, 255)
    # Cast lead block (trapezoidal weight)
    img[5:7, 4:12] = (74, 80, 92, 255)
    img[7:13, 3:13] = (54, 58, 68, 255)
    img[13, 4:12] = (32, 34, 40, 255)
    # Bevel highlights & recessed belly groove
    img[6, 5:11] = (98, 106, 120, 255)
    img[7:13, 3] = (82, 88, 100, 255)
    img[7:13, 12] = (34, 38, 44, 255)
    img[9:11, 5:11] = (38, 42, 48, 255)
    img[9, 6:10] = (46, 50, 58, 255)
    return img


def make_diving_helmet() -> np.ndarray:
    img = np.zeros((16, 16, 4), np.uint8)
    # Heavy bronze/copper diving helmet + collar + cyan glass faceplate
    img[2:4, 5:11] = (164, 110, 56, 255)
    img[4:11, 3:13] = (146, 96, 48, 255)
    img[11:14, 2:14] = (108, 76, 44, 255)
    # Verdigris tarnish & highlight
    img[3, 5:10] = (198, 140, 74, 255)
    img[4:10, 3] = (176, 122, 64, 255)
    img[12, 3:13] = (76, 116, 104, 255)
    img[12, 4:12:2] = (196, 166, 96, 255)  # collar rivets
    # Glass viewport + cross guard bars
    img[5:10, 5:11] = (68, 152, 168, 255)
    img[6:9, 6:10] = (118, 204, 214, 255)
    img[6, 6] = (206, 246, 248, 255)
    img[7, 5:11] = (92, 64, 34, 255)
    img[5:10, 7:9] = (92, 64, 34, 255)
    img[7, 7:9] = (122, 86, 46, 255)
    return img


def make_wet_photo() -> np.ndarray:
    img = np.zeros((16, 16, 4), np.uint8)
    # Cream Polaroid card with dark teal-blue murky depth print & damp water stains
    img[2:14, 3:13] = (212, 210, 198, 255)
    img[2:14, 12] = (148, 164, 170, 255)
    img[12:14, 4:13] = (164, 178, 182, 255)
    img[3:10, 4:12] = (22, 40, 52, 255)
    img[4:8, 5:11] = (34, 62, 76, 255)
    # Faint pale mist & shadowy outline inside photo
    img[5, 6:10] = (74, 104, 116, 255)
    img[6:9, 7:9] = (14, 24, 32, 255)
    # Water droplet glint on bottom corner
    img[11, 10] = (112, 164, 182, 255)
    img[12, 10:12] = (92, 138, 154, 255)
    return img


def main() -> None:
    register_item_asset("l7_thermal_pack", make_thermal_pack())
    register_item_asset("l7_ballast_weight", make_ballast_weight())
    register_item_asset("l7_diving_helmet", make_diving_helmet())
    register_item_asset("l7_wet_photo", make_wet_photo())
    print("wrote 4 Level 7 item textures and models")


if __name__ == "__main__":
    main()
