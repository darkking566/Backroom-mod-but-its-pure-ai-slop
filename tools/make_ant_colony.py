"""Entity 89 (ants) for Level 5: one model is one whole colony of small pitch-black fuzzy ants.

Writes the BoxRig spec (assets/.../monsters/ant_colony.json, copy in art/monsters/ant_colony/), the texture and the
spawn egg. The page (CC BY-SA 3.0) gives 2-6 cm; ours are about 22 cm so they can be seen. No page images are used.

Run: py -3 tools/make_ant_colony.py
     blender -b -P tools/blender_moth_brood.py -- ant_colony ant_colony
"""
import math
import random

from PIL import Image

from make_moth_brood import ASSETS, ROOT, part, spawn_egg, write_json

ART = ROOT / "art/monsters/ant_colony"
NAME, COUNT, ATLAS, SCALE = "ant_colony", 28, 32, 4


def box(origin, size, u, v):
    return {"origin_mc": list(origin), "size_mc": list(size), "region": "ant", "uv_region": [u, v]}


def ant_boxes():
    """Front is -Z, up is -Y; legs are one flat plane painted with three pairs."""
    return [box((-0.8, -0.8, 0), (1.6, 1.6, 1.6), 0, 0),  # abdomen
            box((-1.5, -1.5, -0.7), (3, 3, 3), 0, 12),  # its fuzz: a mostly see-through shell
            box((-0.5, -0.5, -1), (1, 1, 1), 8, 0),  # thorax
            box((-0.5, -0.5, -2), (1, 1, 1), 12, 0),  # head
            box((-2.5, 0.6, -1.5), (5, 0, 3), 0, 8)]


def spots():
    """A heap: (x, y, z, heading) per ant, wide at the bottom, a few piled on top."""
    rng = random.Random(89)
    out = []
    for count, radius, y in ((21, 7.0, 23.2), (6, 3.5, 21.9), (1, 0.5, 20.8)):
        for i in range(count):
            a = math.tau * i / count + rng.uniform(-0.3, 0.3)
            r = radius * math.sqrt(rng.uniform(0.15, 1.0))
            out.append((r * math.cos(a), y, r * math.sin(a), rng.uniform(-math.pi, math.pi)))
    return out


def names():
    # The renderer-side code expects nothing special; "Ant00".."Ant27".
    return [f"Ant{i:02d}" for i in range(COUNT)]


def clip(length, steps, place):
    """place(ant index, phase 0..2pi) -> ((x, y, z), (rx, ry, rz)); the last key repeats the first."""
    keys = []
    for k in range(steps + 1):
        a = math.tau * (k % steps) / steps
        joints = {}
        for i, name in enumerate(names()):
            pos, rot = place(i, a)
            joints[name] = {"rot_rad_mc": [round(v, 4) for v in rot], "pos_mc": [round(v, 3) for v in pos]}
        keys.append({"time_sec": round(length * k / steps, 4), "joints": joints})
    return {"loop": True, "keyframes": keys}


def clips(heap):
    def idle(i, a):
        x, y, z, h = heap[i]
        twitch = max(0.0, math.sin(a + i * 2.4)) ** 6
        return (x, y - 0.3 * twitch, z), (0, h + 0.35 * math.sin(a * 2 + i), 0)

    def walk(i, a):
        x, y, z, h = heap[i]
        ph = a + i * 1.7
        return ((x * 1.15 + 0.9 * math.sin(ph), y - 0.25 * abs(math.sin(ph * 2)), z * 1.15 + 0.9 * math.cos(ph)),
                (0, h + 0.6 * math.sin(ph), 0.12 * math.sin(ph * 3)))

    def cling(i, a):
        # Over a player's legs and hips: belly on an upright oval, head up, creeping round and up and down.
        turn = math.tau * (i * 0.618 % 1.0) + 0.25 * math.sin(a + i)
        height = 1.0 + 15.0 * ((i * 0.377) % 1.0) + 1.2 * math.sin(a * 2 + i * 1.9)
        nx, nz = math.sin(turn), math.cos(turn)
        return (5.2 * nx, 23.0 - height, 3.2 * nz), (-math.pi / 2, math.atan2(nx, nz), 0.35 * math.sin(a + i * 3))

    return {"idle": clip(2.4, 12, idle), "walk": clip(0.8, 12, walk), "cling": clip(2.0, 16, cling)}


def texture():
    rng = random.Random(89)
    n = ATLAS * SCALE
    img = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    px = img.load()

    def fuzz():
        v = rng.choice((4, 5, 6, 8, 10, 22))  # nearly black, the odd paler hair
        return (v, v, v + 1, 255)

    for y in range(4 * SCALE):  # the three body boxes
        for x in range(16 * SCALE):
            px[x, y] = fuzz()
    for y in range(12 * SCALE, 18 * SCALE):  # the shell: stray hairs only
        for x in range(12 * SCALE):
            if rng.random() < 0.09:
                px[x, y] = fuzz()
    # Legs: the plane is d=3 deep, w=5 wide; its two faces start at (d, v) and (d + w, v).
    for face in (3, 8):
        for row in (1, 5, 10):
            for x in range(5 * SCALE):
                kink = 1 if x < 4 or x >= 5 * SCALE - 4 else 0
                px[face * SCALE + x, 8 * SCALE + row + kink] = (14, 12, 14, 255)
    for folder in (ASSETS / "textures/entity", ART):
        folder.mkdir(parents=True, exist_ok=True)
        img.save(folder / f"{NAME}.png", optimize=True)


def main():
    heap = spots()
    parts = [part(name, "root", (x, y, z), ant_boxes(), (0, h, 0)) for name, (x, y, z, h) in zip(names(), heap)]
    low = max(y + 0.8 for _, y, _, _ in heap)  # abdomen reaches 0.8 below its joint
    assert 23.5 <= low <= 24.2, f"ants not on the ground (lowest y = {low:.2f}, ground = 24)"
    assert all(abs(x) <= 7.5 and abs(z) <= 7.5 for x, _, z, _ in heap), "heap wider than the hitbox"
    animations = clips(heap)
    texture()
    spec = {"entity_id": f"noclip_backrooms:{NAME}", "display_name_zh_tw": "蟻群", "display_name_en_us": "Ant Colony",
            "texture_atlas": {"file": f"{NAME}.png", "width": ATLAS, "height": ATLAS},
            "parts": parts, "animations": animations}
    for path in (ASSETS / f"monsters/{NAME}.json", ART / f"{NAME}_minecraft_spec.json"):
        write_json(path, spec)
    spawn_egg(NAME, (22, 20, 24), (110, 104, 112))
    print(f"{NAME}: {len(parts)} ants, clips {list(animations)}")


if __name__ == "__main__":
    main()
