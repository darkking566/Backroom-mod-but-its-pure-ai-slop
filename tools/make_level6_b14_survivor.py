"""Generates Level 6 Batch B14 Paranoid Survivor 64x64 humanoid skin (bandaged left eye, torn jacket).

Run from repo root:
  py -I tools/make_level6_b14_survivor.py
"""
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ENT_TEX = ROOT / "src/main/resources/assets/noclip_backrooms/textures/entity/level6"


def make_survivor_texture() -> None:
    ENT_TEX.mkdir(parents=True, exist_ok=True)
    rng = np.random.default_rng(1406)

    img = np.zeros((64, 64, 4), dtype=np.uint8)
    noise = rng.integers(-6, 7, size=(64, 64, 1))

    def fill(x0, y0, x1, y1, r, g, b, a=255):
        region = np.zeros((y1 - y0, x1 - x0, 4), dtype=np.int16)
        region[..., 0] = r + noise[y0:y1, x0:x1, 0]
        region[..., 1] = g + noise[y0:y1, x0:x1, 0]
        region[..., 2] = b + noise[y0:y1, x0:x1, 0]
        region[..., 3] = a
        img[y0:y1, x0:x1] = np.clip(region, 0, 255).astype(np.uint8)

    # Head: disheveled dark hair + pale stressed face + blood-stained gauze bandage over left eye!
    fill(0, 0, 32, 16, 46, 38, 34)
    fill(8, 8, 16, 16, 172, 146, 128)
    fill(9, 10, 11, 12, 30, 30, 34)      # wide panicked right eye
    fill(12, 9, 16, 13, 212, 206, 198)   # gauze bandage over injured left eye
    fill(13, 10, 15, 12, 148, 38, 38)    # crimson seep through bandage
    fill(10, 14, 14, 15, 92, 64, 60)

    # Torso: tattered olive-brown M.E.G. field jacket with soot & torn pocket
    fill(16, 16, 40, 32, 74, 78, 62)
    fill(22, 20, 26, 30, 48, 46, 42)
    fill(20, 28, 28, 31, 64, 48, 36)

    # Legs: dirty grey-blue cargo pants + scuffed boots
    fill(0, 16, 16, 32, 54, 58, 64)
    fill(16, 48, 32, 64, 54, 58, 64)
    fill(0, 28, 16, 32, 34, 30, 28)
    fill(16, 60, 32, 64, 34, 30, 28)

    # Arms: torn sleeves + bandaged forearm
    fill(40, 16, 56, 32, 70, 74, 58)
    fill(32, 48, 48, 64, 70, 74, 58)
    fill(40, 25, 56, 28, 198, 190, 182)  # wrapped bandage on arm
    fill(40, 29, 56, 32, 166, 140, 122)
    fill(32, 61, 48, 64, 166, 140, 122)

    Image.fromarray(img, mode="RGBA").save(ENT_TEX / "survivor.png")
    print("B14 Paranoid Survivor texture generated successfully.")


if __name__ == "__main__":
    make_survivor_texture()
