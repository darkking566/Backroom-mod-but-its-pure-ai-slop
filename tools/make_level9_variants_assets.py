"""Generate Level 9 variant entity textures from existing BoxRig entity atlases.

Outputs:
  - src/main/resources/assets/noclip_backrooms/textures/entity/partygoer_bandaged.png
  - src/main/resources/assets/noclip_backrooms/textures/entity/faceling_hostile.png
  - src/main/resources/assets/noclip_backrooms/textures/entity/window_entity_warm_eyes.png
"""
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
TEX_DIR = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "textures" / "entity"


def make_partygoer_bandaged():
    base = Image.open(TEX_DIR / "partygoer.png").convert("RGBA")
    overlay = Image.new("RGBA", base.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(overlay)
    rng = np.random.default_rng(9067)

    # Regions: skin_yellow=(8,8,152,152), skin_fold=(180,8,152,152)
    for (ox, oy) in [(8, 8), (180, 8)]:
        # Diagonal yellow cloth bandage strips with dark frayed seams and blood seepage
        strips = [
            (0, 26, 152, 48, 12),
            (0, 72, 152, 92, -16),
            (0, 114, 152, 136, 10),
        ]
        for x0, y0, x1, y1, dy in strips:
            poly = [(ox + x0, oy + y0), (ox + x1, oy + y0 + dy), (ox + x1, oy + y1 + dy), (ox + x0, oy + y1)]
            # Dark shadow border
            draw.polygon(poly, fill=(176, 148, 62, 235), outline=(88, 66, 28, 245))
            # Inner weave highlight
            inner = [(ox + x0, oy + y0 + 4), (ox + x1, oy + y0 + dy + 4), (ox + x1, oy + y1 + dy - 4), (ox + x0, oy + y1 - 4)]
            draw.polygon(inner, fill=(198, 168, 76, 225))
            # Dark rust/blood spots soaked into cloth
            for _ in range(5):
                bx = ox + int(rng.integers(14, 138))
                by = oy + int(rng.integers(y0 + 3, max(y0 + 5, y1 - 3))) + int(dy * (bx - ox) / 152.0)
                r = int(rng.integers(3, 8))
                draw.ellipse((bx - r, by - r // 2, bx + r, by + r // 2), fill=(112, 34, 24, 155))

    # Add subtle fabric grain to overlay
    arr = np.array(overlay)
    mask = arr[..., 3] > 0
    grain = rng.integers(-12, 13, size=(512, 512, 1), dtype=np.int16)
    for c in range(3):
        ch = arr[..., c].astype(np.int16) + grain[..., 0]
        arr[..., c] = np.where(mask, np.clip(ch, 0, 255), arr[..., c]).astype(np.uint8)
    overlay = Image.fromarray(arr, "RGBA")

    out = Image.alpha_composite(base, overlay)
    # Darken hat/trim slightly for grime
    out_arr = np.array(out)
    hx, hy, hw, hh = 180, 352, 152, 152
    patch = out_arr[hy:hy + hh, hx:hx + hw].astype(np.float32)
    patch[..., :3] *= 0.72
    out_arr[hy:hy + hh, hx:hx + hw] = np.clip(patch, 0, 255).astype(np.uint8)
    Image.fromarray(out_arr, "RGBA").save(TEX_DIR / "partygoer_bandaged.png")


def make_faceling_hostile():
    base = Image.open(TEX_DIR / "faceling.png").convert("RGBA")
    arr = np.array(base).astype(np.float32)
    rng = np.random.default_rng(9009)

    # Darken workwear/suit regions and add soot grime for armed Level 9 hostile Facelings
    # shirt=(8,180), shirt_stain=(180,180), jacket=(352,180), pants=(8,352), tie_belt=(180,352)
    targets = [
        (8, 180, 152, 152, (0.62, 0.60, 0.58)),
        (180, 180, 152, 152, (0.55, 0.52, 0.48)),
        (352, 180, 152, 152, (0.48, 0.48, 0.52)),
        (8, 352, 152, 152, (0.45, 0.45, 0.48)),
        (180, 352, 152, 152, (0.50, 0.35, 0.35)),
    ]
    for ox, oy, w, h, tint in targets:
        sub = arr[oy:oy + h, ox:ox + w]
        for c in range(3):
            sub[..., c] = sub[..., c] * tint[c]
        grime = rng.normal(0.0, 10.0, size=(h, w, 1))
        sub[..., :3] = np.clip(sub[..., :3] + grime, 0, 255)

    # Blood/soot smudge on hands/shade region (180, 8, 152, 152)
    hx, hy, hw, hh = 180, 8, 152, 152
    hsub = arr[hy:hy + hh, hx:hx + hw]
    hsub[..., 0] = np.clip(hsub[..., 0] * 0.85, 0, 255)
    hsub[..., 1] = np.clip(hsub[..., 1] * 0.68, 0, 255)
    hsub[..., 2] = np.clip(hsub[..., 2] * 0.65, 0, 255)

    Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGBA").save(TEX_DIR / "faceling_hostile.png")


def make_window_warm_eyes():
    eyes = Image.open(TEX_DIR / "window_entity_eyes.png").convert("RGBA")
    arr = np.array(eyes).astype(np.float32)
    # Shift any existing eye glow toward warm sodium-amber / pale-white
    alpha = arr[..., 3] > 8
    arr[alpha, 0] = np.clip(arr[alpha, 0] * 1.15 + 45, 0, 255)
    arr[alpha, 1] = np.clip(arr[alpha, 1] * 1.05 + 28, 0, 255)
    arr[alpha, 2] = np.clip(arr[alpha, 2] * 0.65, 0, 255)

    warm = Image.fromarray(arr.astype(np.uint8), "RGBA")
    glow = Image.new("RGBA", warm.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(glow)

    # Subtle warm backlit silhouette in hollow_face=(180,180), eye=(352,180), pale_palm=(8,180)
    draw.rectangle((180, 180, 180 + 151, 180 + 151), fill=(255, 212, 128, 95))
    draw.rectangle((352, 180, 352 + 151, 180 + 151), fill=(255, 232, 170, 210))
    draw.rectangle((8, 180, 8 + 151, 180 + 151), fill=(255, 218, 142, 85))
    glow = glow.filter(ImageFilter.GaussianBlur(radius=3))

    out = Image.alpha_composite(glow, warm)
    out.save(TEX_DIR / "window_entity_warm_eyes.png")


def main():
    make_partygoer_bandaged()
    make_faceling_hostile()
    make_window_warm_eyes()
    for name in ["partygoer_bandaged.png", "faceling_hostile.png", "window_entity_warm_eyes.png"]:
        p = TEX_DIR / name
        im = Image.open(p)
        print(f"Generated {name}: {im.size} {im.mode}")


if __name__ == "__main__":
    main()
