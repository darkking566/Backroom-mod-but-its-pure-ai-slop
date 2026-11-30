"""The three Level 2 exits added on 2026-11-30 (batch G): textures, models, blockstates and item models.

  dawn_door       a tunnel door with sand drifted under it and warm light in the gap (Level 101)
  piano_door      a piano-black door with a brass plate scratched with a note (Level 126)
  dugout_passage  a ragged hole dug through the tunnel wall, dark inside (Level 902), one block high

Draws with tools/make_level2.py's door functions (that tool is not rerun: it would redraw everything), then the
realistic pack's versions with tools/make_level2_realistic.py's photo composite, brought to 128 px with
resize_realistic.resize (only these files). Safe to rerun.

Run from the repository root:  py -I tools/make_level2_new_exits.py [--no-realistic]
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image

TOOLS = Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS))
import make_level2 as m2  # noqa: E402
import make_textures as mt  # noqa: E402
from make_textures import SIZE, X, Y, box, clouds, flat, noise, paint, step, tint  # noqa: E402

EXITS = {"dawn_door": 2, "piano_door": 2, "dugout_passage": 1}


def gap_light(m, color, strength):
    """Light coming through the gap under the door."""
    line = box(8, SIZE - 4, SIZE - 8, SIZE, 1)
    paint(m, line, color, glow=strength, smooth=0.1)


def dawn_door(top):
    """An ordinary tunnel door, but sun-bleached, salt-crusted, and with sand drifted under it."""
    m = m2.door_base((214, 208, 190), top, 760 + top)
    salt = step(0.45, 0.75, clouds(770 + top, 6)) * step(0.55, 0.9, noise(771 + top, 64) * 0.5 + 0.5)
    paint(m, salt * 0.7, (236, 234, 226), height=0.4, smooth=0.1)
    if top:
        return m
    m = m2.handle(m, top)
    # A drift of sand against the bottom, higher in the middle, with a ragged top edge.
    rise = 18 + 8 * np.exp(-((X - 64) / 40) ** 2) + noise(772, 16, 1) * 4
    sand = step(SIZE - rise - 2, SIZE - rise + 2, Y)
    grains = noise(773, 128) * 0.5 + 0.5
    paint(m, sand, (200, 178, 128), height=1.5, smooth=0.05, f0=10, porosity=60)
    tint(m, sand * grains, (0.9, 0.88, 0.84))
    gap_light(m, (255, 222, 164), 0.55)
    return m


def piano_door(top):
    """A door in piano black, the lacquer worn at the edges; on the top half a small brass plate scratched with a note."""
    m = m2.door_base((46, 42, 40), top, 780 + top)
    paint(m, np.ones((SIZE, SIZE)), smooth=0.75)
    if top:
        plate = box(46, 40, 82, 66, 1)
        paint(m, plate, (176, 140, 70), height=1.2, smooth=0.6, f0=230)
        note = m2.text_mask("♪", 22, (64, 53), "seguisym.ttf")
        paint(m, note * plate, (96, 70, 34), height=0.6)
        return m
    m = m2.handle(m, top)
    gap_light(m, (255, 236, 200), 0.35)
    return m


def dugout_passage(_top):
    """
    A ragged hole dug through the concrete: broken rim, a stub of rebar, darkness and a copper glint inside. Drawn as
    an overlay (see HOLE_ALPHA): the model lays it over the tunnel's own wall texture, so it matches the wall round it.
    """
    m = flat((128, 128, 124), 0.15, 10, 40)
    angle = np.arctan2(Y - 70, X - 64)
    ragged = 1 + 0.12 * noise(790, 12, 1)[0][((angle + np.pi) / (2 * np.pi) * 11).astype(int) % 12] + 0.05 * noise(791, 64)
    r = np.hypot((X - 64) / 46, (Y - 70) / 50) / ragged
    hole = 1 - step(0.92, 1.0, r)
    rim = step(0.85, 1.0, r) * (1 - step(1.0, 1.22, r))
    paint(m, rim, (150, 146, 136), height=3.0, porosity=70)
    tint(m, rim * (0.5 + 0.5 * clouds(792, 6)), (0.82, 0.8, 0.76))
    # Inside: dark, deeper towards the middle, with the faint ribs of a copper tunnel far in.
    depth = 1 - step(0.0, 0.95, r)
    ribs = (np.sin(Y * 0.45) * 0.5 + 0.5) * depth * 0.35
    paint(m, hole, (22, 18, 14), height=-8, smooth=0.1, f0=10, porosity=20)
    paint(m, hole * ribs, (96, 58, 30), smooth=0.4, f0=200)
    # A stub of rebar sticking out of the rim, top right.
    bar = step(1.5, 0, np.abs((Y - 34) + (X - 92) * 0.35)) * box(84, 22, 108, 44, 1)
    paint(m, bar, (84, 52, 34), height=4, smooth=0.3, f0=120)
    # Dust and grit kicked out across the bottom of the wall.
    grit = step(100, 128, Y) * (1 - hole) * step(0.4, 0.8, noise(793, 96) * 0.5 + 0.5)
    paint(m, grit * 0.6, (120, 112, 98), height=0.5)
    global HOLE_ALPHA
    HOLE_ALPHA = np.maximum.reduce([hole, rim, bar, (grit > 0.5) * 1.0]) > 0.5
    return m


HOLE_ALPHA = None


def dugout_model():
    """The tunnel wall, with the hole laid over each side a hair out from it (only the side facing the tunnel shows)."""
    sides = ("north", "south", "east", "west")
    wall = {f: {"texture": "#wall", "uv": [0, 0, 16, 16], "cullface": f} for f in sides + ("up", "down")}
    hole = {f: {"texture": "#hole", "uv": [0, 0, 16, 16]} for f in sides}
    return {"parent": "minecraft:block/block",
            "textures": {"particle": m2.NS + "utility_wall", "wall": m2.NS + "utility_wall", "hole": m2.NS + "dugout_passage_bottom"},
            "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": wall},
                         {"from": [-0.02, 0, -0.02], "to": [16.02, 16, 16.02], "faces": hole}]}


def add_alpha(path, alpha):
    """Makes the drawn texture (and its _n and _s) see-through outside the hole."""
    for suffix in ("", "_n", "_s"):
        f = path.parent / f"{path.name}{suffix}.png"
        image = np.asarray(Image.open(f).convert("RGBA")).copy()
        if suffix == "":
            image[..., 3] = np.where(alpha, 255, 0)
        Image.fromarray(image, "RGBA").save(f, optimize=True)


DRAW = {"dawn_door": dawn_door, "piano_door": piano_door, "dugout_passage": dugout_passage}


def textures():
    out = {}
    for name, height in EXITS.items():
        for part in range(height):
            out[f"{name}_{'bottom' if part == 0 else 'top'}"] = DRAW[name](part == 1)
    return out


def main(realistic=True):
    mt.OUT = m2.TEXTURES
    drawn = textures()
    for name, material in drawn.items():
        mt.save(name, material)
    add_alpha(m2.TEXTURES / "dugout_passage_bottom", HOLE_ALPHA)
    for name, height in EXITS.items():
        for part in range(height):
            texture = f"{name}_{'bottom' if part == 0 else 'top'}"
            model = dugout_model() if name == "dugout_passage" else m2.cube(texture)
            m2.write_json(m2.MODELS / f"{name}_{part}.json", model)
        m2.write_json(m2.ASSETS / f"blockstates/{name}.json", m2.exit_state(name, height))
        m2.write_json(m2.ASSETS / f"items/{name}.json",
                      {"model": {"type": "minecraft:model", "model": m2.NS + f"{name}_0"}})
    print(f"{len(drawn)} textures, {sum(EXITS.values())} models, {len(EXITS)} blocks")
    if realistic:
        import make_level2_realistic as r2
        clean = r2.blur(r2.load(r2.source("Wallpaper002A")["Color"], gray=True), 1)
        water = r2.smoothstep(0.03, 0.22, clean - r2.blur(r2.load(r2.source("Wallpaper002B")["Color"], gray=True), 1))
        mould = r2.smoothstep(0.05, 0.35, clean - r2.blur(r2.load(r2.source("Wallpaper002C")["Color"], gray=True), 1))
        _, *substrates = r2.build_authored_textures(water, mould)
        for name in drawn:
            r2.save(name, r2.composite_from_base(name, substrates))
        # Only these: resize_realistic.main() would also shrink other levels' textures still at 512.
        import resize_realistic
        for name in drawn:
            for suffix in ("", "_n", "_s"):
                resize_realistic.resize(r2.OUT / f"{name}{suffix}.png", resize_realistic.SURFACE, False)
        # Shrinking averages the hole's edge into half-see-through pixels; keep it a clean cut-out.
        f = r2.OUT / "dugout_passage_bottom.png"
        image = np.asarray(Image.open(f).convert("RGBA")).copy()
        image[..., 3] = np.where(image[..., 3] >= 128, 255, 0)
        Image.fromarray(image, "RGBA").save(f, optimize=True)
        print(f"{len(drawn)} realistic textures")


if __name__ == "__main__":
    main(realistic="--no-realistic" not in sys.argv)
