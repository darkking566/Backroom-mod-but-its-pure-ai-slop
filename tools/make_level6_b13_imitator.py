"""Generates Level 6 Batch B13 The Imitators (模仿者) 64x64 humanoid skin & eerie eye-glint overlay.

Run from repo root:
  py -I tools/make_level6_b13_imitator.py
"""
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ENT_TEX = ROOT / "src/main/resources/assets/noclip_backrooms/textures/entity/level6"


def make_imitator_textures() -> None:
    ENT_TEX.mkdir(parents=True, exist_ok=True)
    rng = np.random.default_rng(1306)

    # 64x64 standard Minecraft humanoid UV layout
    img = np.zeros((64, 64, 4), dtype=np.uint8)
    noise = rng.integers(-6, 7, size=(64, 64, 1))

    def fill(x0, y0, x1, y1, r, g, b, a=255):
        region = np.zeros((y1 - y0, x1 - x0, 4), dtype=np.int16)
        region[..., 0] = r + noise[y0:y1, x0:x1, 0]
        region[..., 1] = g + noise[y0:y1, x0:x1, 0]
        region[..., 2] = b + noise[y0:y1, x0:x1, 0]
        region[..., 3] = a
        img[y0:y1, x0:x1] = np.clip(region, 0, 255).astype(np.uint8)

    # Head (0..32, 0..16): dark shadowed hood + pale sunken face at (8..16, 8..16)
    fill(0, 0, 32, 16, 26, 28, 32)
    fill(8, 8, 16, 16, 78, 76, 74)
    # Hollow dark eye sockets & uncanny faint shadow grin
    fill(9, 10, 11, 12, 14, 14, 18)
    fill(13, 10, 15, 12, 14, 14, 18)
    fill(10, 14, 14, 15, 34, 30, 32)
    # Tattered parka hood overlay (32..64, 0..16)
    fill(32, 0, 64, 16, 20, 22, 26, 235)
    img[9:15, 41:47, 3] = 0  # open face slot in hood

    # Torso (16..40, 16..32): tattered dark-charcoal M.E.G. cold-weather parka + smeared tar
    fill(16, 16, 40, 32, 32, 35, 40)
    fill(22, 20, 26, 30, 22, 24, 28)  # zipper & chest straps
    fill(20, 28, 28, 31, 46, 36, 28)  # torn leather belt

    # Legs (0..16, 16..32 & 16..32, 48..64): dark tar-stained winter trousers & boots
    fill(0, 16, 16, 32, 24, 26, 30)
    fill(16, 48, 32, 64, 24, 26, 30)
    fill(0, 28, 16, 32, 16, 16, 18)
    fill(16, 60, 32, 64, 16, 16, 18)

    # Arms (40..56, 16..32 & 32..48, 48..64): dark parka sleeves + faded dirty M.E.G. armband
    fill(40, 16, 56, 32, 30, 33, 38)
    fill(32, 48, 48, 64, 30, 33, 38)
    fill(40, 22, 56, 24, 88, 74, 46)  # faded ochre M.E.G. armband on right arm
    fill(40, 29, 56, 32, 66, 64, 62)  # pale gaunt fingers
    fill(32, 61, 48, 64, 66, 64, 62)

    Image.fromarray(img, mode="RGBA").save(ENT_TEX / "imitator.png")

    # Eerie faint pinprick eye glint overlay (only visible up close in pitch darkness)
    eyes = np.zeros((64, 64, 4), dtype=np.uint8)
    eyes[11, 10] = (175, 195, 205, 190)
    eyes[11, 14] = (175, 195, 205, 190)
    Image.fromarray(eyes, mode="RGBA").save(ENT_TEX / "imitator_eyes.png")
    print("B13 Imitator textures generated successfully.")


if __name__ == "__main__":
    make_imitator_textures()
