"""Generate 4 player-UV-aligned uncanny face overlay textures (64x64 RGBA PNG)
for Level 7's Mirror Sea Reflection entity into
src/main/resources/assets/noclip_backrooms/textures/entity/level7/.

Player skin head front UV: x=8..15, y=8..15
Player skin hat  front UV: x=40..47, y=8..15

Run from repo root:
  C:/Users/dark/miniconda3/python.exe tools/make_level7_mirror_faces.py
"""
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "src/main/resources/assets/noclip_backrooms/textures/entity/level7"


def new_canvas() -> Image.Image:
    return Image.new("RGBA", (64, 64), (0, 0, 0, 0))


def put(img: Image.Image, x: int, y: int, rgba: tuple[int, int, int, int]) -> None:
    if 0 <= x < 64 and 0 <= y < 64:
        img.putpixel((x, y), rgba)


def paint_both_layers(
    img: Image.Image,
    pixels: dict[tuple[int, int], tuple[int, int, int, int]],
    hat_glow_only: bool = False,
) -> None:
    """Paints local 8x8 face coordinates (fx=0..7, fy=0..7) onto Head front (8..15,8..15)
    and optionally echoes bright highlights onto Hat front (40..47,8..15).
    """
    for (fx, fy), col in pixels.items():
        if not (0 <= fx < 8 and 0 <= fy < 8):
            continue
        put(img, 8 + fx, 8 + fy, col)
        r, g, b, a = col
        is_bright = (r + g + b) >= 480
        if not hat_glow_only or is_bright:
            hat_col = (r, g, b, min(255, int(a * (0.9 if is_bright else 0.35))))
            put(img, 40 + fx, 8 + fy, hat_col)


def make_face_0_wide_smile() -> Image.Image:
    """0: Wide Unnatural Smile — sunken dark eye hollows, cold-white pinprick pupils, cheek-to-cheek toothy grin."""
    img = new_canvas()
    void = (5, 9, 13, 225)
    void_soft = (10, 18, 24, 155)
    pupil = (228, 252, 255, 255)
    halo = (158, 226, 236, 185)
    teeth = (224, 246, 248, 245)
    gum_dark = (4, 10, 14, 235)
    px: dict[tuple[int, int], tuple[int, int, int, int]] = {}

    # Hollow dark sockets (x=1..2, 5..6; y=2..3) + pinprick pupils
    for x in (1, 2, 5, 6):
        px[(x, 2)] = void
        px[(x, 3)] = void
        px[(x, 1)] = void_soft
    px[(1, 3)] = pupil
    px[(6, 3)] = pupil
    px[(2, 3)] = halo
    px[(5, 3)] = halo

    # Cheek-to-cheek curved toothy grin (y=5..7)
    px[(0, 5)] = teeth
    px[(7, 5)] = teeth
    px[(1, 6)] = teeth
    px[(6, 6)] = teeth
    for x in range(1, 7):
        px[(x, 5)] = gum_dark
        px[(x, 7)] = gum_dark if x in (2, 3, 4, 5) else void_soft
    for x in range(2, 6):
        px[(x, 6)] = teeth if (x % 2 == 0) else (196, 234, 238, 240)
    px[(1, 5)] = teeth
    px[(6, 5)] = teeth
    px[(2, 7)] = teeth
    px[(5, 7)] = teeth

    paint_both_layers(img, px, hat_glow_only=True)
    return img


def make_face_1_hollow_weeping() -> Image.Image:
    """1: Hollow Weeping Stare — elongated dark eye voids streaking down cheeks + sharp cyan-white pinpricks."""
    img = new_canvas()
    void = (4, 8, 12, 235)
    streak = (14, 26, 34, 180)
    pupil = (210, 250, 255, 255)
    tear_glint = (145, 218, 230, 195)
    mouth = (5, 9, 13, 215)
    px: dict[tuple[int, int], tuple[int, int, int, int]] = {}

    for x in (1, 2, 5, 6):
        px[(x, 1)] = streak
        px[(x, 2)] = void
        px[(x, 3)] = void
        px[(x, 4)] = void
    for y in (5, 6, 7):
        px[(1, y)] = streak
        px[(6, y)] = streak
    px[(1, 5)] = tear_glint
    px[(6, 6)] = tear_glint

    # Pinpricks staring intently
    px[(2, 3)] = pupil
    px[(5, 3)] = pupil
    px[(1, 3)] = tear_glint
    px[(6, 3)] = tear_glint

    # Tight trembling pale-edged frown
    for x in (3, 4):
        px[(x, 6)] = mouth
    px[(2, 7)] = streak
    px[(5, 7)] = streak

    paint_both_layers(img, px, hat_glow_only=True)
    return img


def make_face_2_tilted_wave() -> Image.Image:
    """2: Tilted Smiling Wave — uncanny asymmetric smirk, mismatched pinprick glare, pale tear glint."""
    img = new_canvas()
    void = (6, 11, 16, 225)
    pupil = (232, 252, 255, 255)
    glow = (165, 230, 240, 200)
    teeth = (218, 245, 248, 240)
    px: dict[tuple[int, int], tuple[int, int, int, int]] = {}

    # Wide-open unblinking eye voids (asymmetric focus)
    for x in (1, 2):
        px[(x, 2)] = void
        px[(x, 3)] = void
    for x in (5, 6):
        px[(x, 2)] = void
        px[(x, 3)] = void
    px[(2, 2)] = pupil
    px[(5, 3)] = pupil
    px[(1, 2)] = glow
    px[(6, 3)] = glow
    px[(1, 4)] = glow  # cold tear glint under left eye

    # Crooked lopsided smile rising sharply toward right cheek
    px[(1, 6)] = void
    px[(2, 6)] = teeth
    px[(3, 6)] = void
    px[(4, 6)] = teeth
    px[(5, 5)] = teeth
    px[(6, 5)] = pupil
    px[(6, 4)] = glow
    px[(3, 7)] = void
    px[(4, 7)] = teeth

    paint_both_layers(img, px, hat_glow_only=True)
    return img


def make_face_3_abyssal_scream() -> Image.Image:
    """3: Silent Abyssal Scream — vertically stretched black maw with pale rim + wide staring pinpricks."""
    img = new_canvas()
    void = (2, 5, 8, 245)
    pupil = (236, 255, 255, 255)
    rim = (176, 228, 238, 215)
    soft = (12, 24, 30, 160)
    px: dict[tuple[int, int], tuple[int, int, int, int]] = {}

    for x in (1, 2, 5, 6):
        px[(x, 1)] = soft
        px[(x, 2)] = void
        px[(x, 3)] = void
    px[(1, 2)] = pupil
    px[(6, 2)] = pupil
    px[(2, 2)] = rim
    px[(5, 2)] = rim

    # Gaping vertical jaw (x=2..5, y=4..7)
    for y in (4, 5, 6, 7):
        px[(3, y)] = void
        px[(4, y)] = void
        px[(2, y)] = rim if y in (5, 6) else soft
        px[(5, y)] = rim if y in (5, 6) else soft
    px[(3, 4)] = rim
    px[(4, 4)] = rim
    px[(3, 7)] = rim
    px[(4, 7)] = rim

    paint_both_layers(img, px, hat_glow_only=True)
    return img


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    makers = [
        ("l7_mirror_face_0.png", make_face_0_wide_smile),
        ("l7_mirror_face_1.png", make_face_1_hollow_weeping),
        ("l7_mirror_face_2.png", make_face_2_tilted_wave),
        ("l7_mirror_face_3.png", make_face_3_abyssal_scream),
    ]
    for name, fn in makers:
        img = fn()
        assert img.size == (64, 64) and img.mode == "RGBA"
        dst = OUT / name
        img.save(dst)
        print(f"wrote {dst.relative_to(ROOT)} ({dst.stat().st_size} B)")


if __name__ == "__main__":
    main()
