"""The walkie-talkie lying on the floor for newcomers (core/story/StartKit): a solid model instead of a flat picture.

Writes models/block/story/floor_pickup_walkie_talkie.json and textures/block/story/floor_pickup_walkie_talkie.png
(64 px, props size). It lies on its back, antenna toward south (+z) like the flashlight's lens. Safe to re-run.
Run: py -I tools/make_walkie_pickup.py
"""
import json
import os
import random

from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "noclip_backrooms")
MODEL = os.path.join(ROOT, "models", "block", "story", "floor_pickup_walkie_talkie.json")
TEXTURE = os.path.join(ROOT, "textures", "block", "story", "floor_pickup_walkie_talkie.png")
TEX = "noclip_backrooms:block/story/floor_pickup_walkie_talkie"
S = 4  # texture pixels per model unit (64 px over 16 units)

# Regions of the texture, in model units (u0, v0, u1, v1).
FRONT = (0, 0, 6, 10)       # the face with the display and the speaker
BACK = (6, 0, 12, 10)       # the back, battery door
SIDE = (12, 0, 16, 10)      # the long sides, moulded plastic
END = (0, 10, 6, 13)        # the two ends
RUBBER = (6, 10, 10, 14)    # the antenna
KNOB = (10, 10, 14, 14)     # the channel knob
LED = (14, 10, 16, 12)      # the red light
CLIP = (0, 13, 6, 16)       # the belt clip, steel

BODY = (60, 66, 55)


def noise(draw, box, base, spread, rng):
    x0, y0, x1, y1 = [int(round(c * S)) for c in box]
    for y in range(y0, y1):
        for x in range(x0, x1):
            d = rng.randint(-spread, spread)
            draw.point((x, y), tuple(max(0, min(255, c + d)) for c in base) + (255,))


def texture():
    rng = random.Random(7)
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    for box, base, spread in ((FRONT, BODY, 6), (BACK, BODY, 6), (SIDE, BODY, 5), (END, BODY, 5),
                              (RUBBER, (24, 24, 24), 4), (KNOB, (30, 30, 30), 4), (CLIP, (120, 122, 125), 10)):
        noise(d, box, base, spread, rng)
    # Front: the speaker grille (bottom, north) and the display and keys (top, south).
    fx, fy = FRONT[0] * S, FRONT[1] * S
    for i in range(7):
        y = fy + 3 + i * 3
        d.line((fx + 4, y, fx + 19, y), fill=(28, 30, 26, 255))
    d.rectangle((fx + 4, fy + 25, fx + 19, fy + 32), fill=(70, 92, 58, 255))
    d.rectangle((fx + 5, fy + 26, fx + 18, fy + 31), fill=(112, 140, 86, 255))
    d.text((fx + 6, fy + 25), "16", fill=(40, 52, 32, 255))
    for k in range(3):
        d.rectangle((fx + 4 + k * 6, fy + 34, fx + 7 + k * 6, fy + 37), fill=(34, 36, 32, 255))
    d.rectangle((fx + 1, fy + 0, fx + 22, fy + 0), fill=(214, 176, 40, 255))  # a yellow M.E.G. stripe
    # Back: the battery door seam.
    bx, by = BACK[0] * S, BACK[1] * S
    d.rectangle((bx + 3, by + 4, bx + 20, by + 30), outline=(40, 44, 36, 255))
    # Sides: grip ribs.
    sx, sy = SIDE[0] * S, SIDE[1] * S
    for i in range(6):
        d.line((sx + 2, sy + 10 + i * 3, sx + 13, sy + 10 + i * 3), fill=(46, 50, 42, 255))
    # Knob ribs, rubber rings, the light.
    kx, ky = KNOB[0] * S, KNOB[1] * S
    for i in range(0, 16, 2):
        d.line((kx + i, ky, kx + i, ky + 15), fill=(52, 52, 52, 255))
    rx, ry = RUBBER[0] * S, RUBBER[1] * S
    for i in range(0, 16, 4):
        d.line((rx, ry + i, rx + 15, ry + i), fill=(40, 40, 40, 255))
    lx, ly = LED[0] * S, LED[1] * S
    d.rectangle((lx, ly, lx + 7, ly + 7), fill=(150, 20, 16, 255))
    d.rectangle((lx + 2, ly + 2, lx + 5, ly + 5), fill=(230, 60, 44, 255))
    img.save(TEXTURE)


def cube(frm, to, faces):
    return {"from": list(frm), "to": list(to), "faces": {k: {"uv": list(v), "texture": "#0"} for k, v in faces.items()}}


def model():
    x0, x1, y0, y1, z0, z1 = 5.0, 11.0, 0.6, 3.4, 2.5, 12.5
    ends = (END[0], END[1], END[2], END[1] + (y1 - y0))
    side = (SIDE[0], SIDE[1], SIDE[0] + (y1 - y0), SIDE[3])
    elements = [
        # The body, face up.
        cube((x0, y0, z0), (x1, y1, z1), {"up": FRONT, "down": BACK, "north": ends, "south": ends, "east": side, "west": side}),
        # The belt clip under it, which tips it a little off the floor.
        cube((6.5, 0.0, 4.5), (9.5, 0.6, 10.5), {"down": CLIP, "north": CLIP, "south": CLIP, "east": CLIP, "west": CLIP}),
        # The push-to-talk key on the left side.
        cube((4.5, 1.4, 6.5), (5.0, 2.6, 9.5), {"up": SIDE, "north": SIDE, "south": SIDE, "west": SIDE}),
        # The antenna, rubber, off the top end.
        cube((8.6, 1.2, 12.5), (10.0, 2.6, 16.0), {"up": RUBBER, "down": RUBBER, "east": RUBBER, "west": RUBBER, "south": RUBBER}),
        # The channel knob beside it, and the light between.
        cube((5.6, 1.1, 12.5), (7.6, 3.1, 14.0), {"up": KNOB, "down": KNOB, "east": KNOB, "west": KNOB, "south": KNOB}),
        cube((7.8, 2.6, 12.5), (8.4, 3.2, 13.0), {"up": LED, "south": LED, "east": LED, "west": LED}),
    ]
    data = {"textures": {"0": TEX, "particle": TEX}, "elements": elements}
    with open(MODEL, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


if __name__ == "__main__":
    texture()
    model()
    print("wrote", MODEL, "and", TEXTURE)
