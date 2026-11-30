"""Level 2's points of interest (docs/5-樓層/007-Level2-廢棄維修通道（興趣點）.md, batches 1 and 2).

Writes the textures, block models, blockstates, item definitions, self-drop loot tables and pickaxe tag entries of
the blocks in BLOCKS. Models face north: the wall they
stand against is at z=16. Run from the repository root:  py -I tools/make_level2_poi.py
Then:  py -I tools/make_level_block_drops.py
"""
import json
import os
import random

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "noclip_backrooms")
DATA = os.path.join(ROOT, "src", "main", "resources", "data")
TEX = os.path.join(ASSETS, "textures", "block", "level2")
MODELS = os.path.join(ASSETS, "models", "block", "level2")
NS = "noclip_backrooms:block/level2/"
BLOCKS = ["parts_trolley", "folding_ladder", "flashlight_crate", "labelled_drum", "stripped_wiring",
          "tunnel_map", "tunnel_map_feather", "cot_frame", "supply_notice", "pipe_pile", "rail_sleepers",
          "packing_crate_07", "packing_crate_12", "packing_crate_31", "shipping_list", "nook_terminal", "nook_terminal_lit",
          "void_rope", "chalk_tally"]
# Blocks drawn with one of several models, picked by position.
VARIANTS = {"labelled_drum": 3, "tunnel_map": 3}
FONT = "C:/Windows/Fonts/msjhbd.ttc"


def write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")


def paper(base, seed):
    rng = random.Random(seed)
    img = Image.new("RGBA", (64, 64))
    for y in range(64):
        for x in range(64):
            d = rng.randint(-9, 9)
            img.putpixel((x, y), tuple(max(0, min(255, c + d)) for c in base) + (255,))
    return img


def save(img, name, smooth, metal=10):
    """The colour map and flat labPBR maps: a level normal, one smoothness and F0 all over."""
    img.save(os.path.join(TEX, name + ".png"))
    Image.new("RGBA", img.size, (128, 128, 255, 255)).save(os.path.join(TEX, name + "_n.png"))
    Image.new("RGBA", img.size, (smooth, metal, 0, 255)).save(os.path.join(TEX, name + "_s.png"))


def label(name, base, lines, seed):
    img = paper(base, seed)
    draw = ImageDraw.Draw(img)
    for text, size, y, colour, struck in lines:
        font = ImageFont.truetype(FONT, size)
        w = draw.textlength(text, font=font)
        draw.text(((64 - w) / 2, y), text, font=font, fill=colour)
        if struck:
            draw.line(((64 - w) / 2 - 3, y + size * 0.7, (64 + w) / 2 + 3, y + size * 0.45), fill=(150, 30, 24), width=3)
    save(img, name, 30)


def textures():
    ink, red = (34, 30, 28), (150, 30, 24)
    label("poi_crate_label", (214, 204, 170), [("停電用", 15, 8, ink, False), ("一人一支", 15, 34, red, False)], 11)
    label("poi_drum_label_0", (206, 198, 176), [("飲用水", 18, 6, ink, True), ("別喝！", 18, 34, red, False)], 12)
    label("poi_drum_label_1", (190, 186, 168), [("酸", 28, 0, red, True), ("杏仁水", 17, 36, ink, False)], 13)
    label("poi_drum_label_2", (212, 190, 130), [("沒問題", 17, 8, ink, False), ("大概？", 17, 34, ink, False)], 14)
    save(paper((30, 29, 28), 31), "poi_rubber", 50)
    save(paper((104, 88, 72), 32), "poi_gear", 120, 230)
    # An irregular wet patch, cut out round the edge.
    rng = random.Random(21)
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)
    for _ in range(22):
        x, y, r = rng.randint(18, 46), rng.randint(18, 46), rng.randint(6, 16)
        draw.ellipse((x - r, y - r, x + r, y + r), fill=(38, 44, 40, 255))
    save(img, "poi_puddle", 220)


def box(a, b, texture, rotation=None, faces=("north", "south", "east", "west", "up", "down")):
    element = {"from": [round(v, 2) for v in a], "to": [round(v, 2) for v in b],
               "faces": {f: {"texture": "#" + texture, "uv": [0, 0, 16, 16]} for f in faces}}
    if rotation:
        element["rotation"] = rotation
    return element


def model(name, textures_, elements):
    textures_ = {k: NS + v for k, v in textures_.items()}
    textures_.setdefault("particle", next(iter(textures_.values())))
    write(os.path.join(MODELS, name + ".json"), {"parent": "minecraft:block/block", "textures": textures_, "elements": elements})


def trolley():
    e = [box((1, 5, 4), (15, 6.5, 15), "tray"),
         box((1, 6.5, 4), (15, 8, 4.8), "frame"), box((1, 6.5, 14.2), (15, 8, 15), "frame"),
         box((1, 6.5, 4.8), (1.8, 8, 14.2), "frame")]
    for x in (1.5, 12.5):
        for z in (4, 13):
            e.append(box((x, 0, z), (x + 2, 3, z + 2), "tyre"))
            e.append(box((x + 0.5, 3, z + 0.5), (x + 1.5, 5, z + 1.5), "frame"))
    # push handle
    e += [box((14.5, 6.5, 5), (15.3, 14, 5.8), "frame"), box((14.5, 6.5, 13.2), (15.3, 14, 14), "frame"),
          box((14.5, 13.2, 5.8), (15.3, 14, 13.2), "frame")]
    # two gears: a round body (squares turned an eighth against each other), eight teeth and a hub with its hole
    for x, y, z, r in ((4.5, 6.5, 7.8, 2.0), (6.4, 7.6, 11.4, 1.5)):
        eighth = {"origin": [x, y, z], "axis": "y", "angle": 45}
        e.append(box((x - r, y, z - r), (x + r, y + 0.9, z + r), "gear"))
        e.append(box((x - r, y + 0.05, z - r), (x + r, y + 0.95, z + r), "gear", eighth))
        for turn in (None, eighth):
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                cx, cz = x + dx * (r + 0.4), z + dz * (r + 0.4)
                e.append(box((cx - 0.45, y + 0.1, cz - 0.45), (cx + 0.45, y + 0.8, cz + 0.45), "gear", turn))
        e.append(box((x - 0.8, y + 0.95, z - 0.8), (x + 0.8, y + 1.3, z + 0.8), "frame"))
        e.append(box((x - 0.35, y + 1.3, z - 0.35), (x + 0.35, y + 1.36, z + 0.35), "tyre", faces=("up",)))
    # short pipes, and the oil can with its spout
    e += [box((8, 6.5, 5.5), (14, 7.8, 6.8), "pipe"), box((8.5, 6.5, 7.3), (13, 7.8, 8.6), "pipe"),
          box((8.2, 7.8, 6.2), (12.5, 9.1, 7.5), "pipe"),
          box((10, 6.5, 10), (13.5, 11.5, 13.5), "can"), box((11, 11.5, 11), (12.5, 12.3, 12.5), "frame"),
          box((8.4, 10.5, 11.4), (10, 11.2, 12.1), "frame")]
    model("parts_trolley", {"tray": "machine_side", "frame": "toolbox_metal", "tyre": "poi_rubber", "gear": "poi_gear",
                            "pipe": "pipe_copper", "can": "drum_side"}, e)


def ladder():
    e = []
    # Two leaning pairs of rails meeting at the top (22.5 degrees is the steepest a model element may turn).
    top, hinge = 20.0, 8.0
    for angle in (22.5, -22.5):
        turn = {"origin": [8, top, hinge], "axis": "x", "angle": angle}
        for x in (3.5, 11.5):
            e.append(box((x, top - 21.6, hinge - 0.5), (x + 1, top, hinge + 0.5), "metal", turn))
    for y in (4, 8.5, 13, 17.5):
        z = hinge - (top - y) * 0.4142
        e.append(box((4.5, y, z - 1.1), (11.5, y + 0.7, z + 1.1), "step"))
    e.append(box((3.2, top - 0.4, hinge - 2), (12.8, top + 0.8, hinge + 2), "step"))
    # the extension lead: along the floor and coiled
    e += [box((0, 0, 1), (9, 0.6, 1.8), "lead"), box((9, 0, 1), (9.8, 0.6, 5), "lead"),
          box((11.5, 0, 1), (15.5, 1.2, 2), "lead"), box((11.5, 0, 4), (15.5, 1.2, 5), "lead"),
          box((11.5, 0, 2), (12.5, 1.2, 4), "lead"), box((14.5, 0, 2), (15.5, 1.2, 4), "lead")]
    model("folding_ladder", {"metal": "pipe_steel", "step": "toolbox_metal", "lead": "pipe_red"}, e)


def crate():
    e = [box((2, 0, 3), (14, 1, 15), "wood"),
         box((2, 1, 3), (14, 9, 4), "wood"), box((2, 1, 14), (14, 9, 15), "wood"),
         box((2, 1, 4), (3, 9, 14), "wood"), box((13, 1, 4), (14, 9, 14), "wood")]
    # dividers of the empty slots, and the few torches left standing in them
    for x in (5.4, 8.1, 10.8):
        e.append(box((x - 0.2, 1, 4), (x + 0.2, 6, 14), "wood"))
    e.append(box((3, 1, 8.8), (13, 6, 9.2), "wood"))
    for x, z in ((4, 11), (9.3, 6)):
        e += [box((x - 0.7, 1, z - 0.7), (x + 0.7, 8, z + 0.7), "torch"),
              box((x - 1, 8, z - 1), (x + 1, 9.5, z + 1), "torch")]
    # the lid leaning against the back
    e.append(box((2.5, 1, 15.2), (13.5, 12, 15.9), "wood"))
    e.append(box((3.5, 2, 2.9), (12.5, 8.5, 3), "label", faces=("north",)))
    model("flashlight_crate", {"wood": "crate_side", "torch": "toolbox_metal", "label": "poi_crate_label"}, e)


def drum():
    for i in range(3):
        e = [box((4, 0, 3), (12, 14, 13), "side"), box((3, 0, 4), (4, 14, 12), "side"),
             box((12, 0, 4), (13, 14, 12), "side"),
             box((4, 14, 4), (12, 14.3, 12), "lid"),
             box((3.7, 4, 2.8), (12.3, 4.7, 3), "rim"), box((3.7, 12, 2.8), (12.3, 12.7, 3), "rim"),
             box((4.5, 5, 2.9), (11.5, 11.5, 3), "label", faces=("north",))]
        # the wet patch spreads out onto the walkway
        e.append(box((0, 0.05, -5), (16, 0.06, 9), "wet", faces=("up",)))
        model("labelled_drum_%d" % i, {"side": "drum_side", "lid": "drum_top", "rim": "toolbox_metal",
                                      "label": "poi_drum_label_%d" % i, "wet": "poi_puddle"}, e)


def wiring():
    e = [box((3, 2, 15), (13, 14, 16), "inside"),
         box((3, 2, 13), (4, 14, 15), "edge"), box((12, 2, 13), (13, 14, 15), "edge"),
         box((4, 13, 13), (12, 14, 15), "edge"), box((4, 2, 13), (12, 3, 15), "edge"),
         # the door, swung out on its hinge
         box((13, 2, 6), (13.7, 14, 13), "door"),
         # what is left of the wires: stubs inside, one run hanging down the wall
         box((5, 9, 14.4), (5.6, 13, 15), "copper"), box((8, 10.5, 14.4), (8.6, 13, 15), "copper"),
         box((10, 6, 14.4), (10.6, 13, 15), "lead"),
         box((6.4, -5, 14.4), (7.4, 6, 15.4), "copper"), box((6.4, -5, 14.4), (9.5, -4, 15.4), "copper"),
         box((9, -6.5, 14.8), (9.5, -5, 15.4), "copper")]
    model("stripped_wiring", {"inside": "machine_vents", "edge": "toolbox_metal", "door": "breaker_box",
                              "copper": "pipe_copper", "lead": "pipe_wrap"}, e)


# ---- batch 2 ----

def drawn(name, background, paint, smooth=20, metal=10):
    img = paper(background, len(name) * 7 + sum(map(ord, name))) if background else Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    paint(ImageDraw.Draw(img))
    save(img, name, smooth, metal)


def text(draw, words, size, y, colour):
    font = ImageFont.truetype(FONT, size)
    draw.text(((64 - draw.textlength(words, font=font)) / 2, y), words, font=font, fill=colour)


def textures2():
    ink, red, blue = (44, 36, 30), (150, 30, 24), (30, 92, 176)

    def tunnels(seed, feather):
        def paint(draw):
            rng = random.Random(seed)
            # runs of tunnel on a grid, meeting the edges at the same places so panels join into one wall
            for line in (8, 24, 40, 56):
                draw.line((0, line, 63, line), fill=ink, width=1)
                draw.line((line, 0, line, 63), fill=ink, width=1)
            for _ in range(14):
                x, y = rng.randrange(8, 57, 16), rng.randrange(8, 57, 16)
                if rng.random() < 0.5:
                    draw.rectangle((x - 3, y - 3, x + 3, y + 3), outline=ink)
                else:
                    draw.line((x, y, min(63, x + 16), y), fill=ink, width=3)
            for _ in range(3):
                x, y = rng.randrange(8, 57, 16), rng.randrange(8, 57, 16)
                draw.line((x - 3, y - 3, x + 3, y + 3), fill=red, width=2)
                draw.line((x - 3, y + 3, x + 3, y - 3), fill=red, width=2)
            if feather:
                draw.line((38, 60, 58, 30), fill=blue, width=2)
                for k in range(8):
                    x, y = 40 + k * 2.2, 57 - k * 3.3
                    draw.line((x, y, x - 8 + k * 0.4, y - 5), fill=blue, width=2)
                    draw.line((x, y, x + 6, y + 2 - k * 0.2), fill=blue, width=2)
        return paint

    for i in range(3):
        drawn("poi_map_%d" % i, (192, 182, 158), tunnels(100 + i, False))
    drawn("poi_map_feather", (192, 182, 158), tunnels(103, True))

    def notice(draw):
        draw.rectangle((3, 3, 60, 60), outline=ink)
        text(draw, "M.E.G.", 13, 6, blue)
        text(draw, "物資線中止", 11, 24, red)
        text(draw, "全員移往", 10, 38, ink)
        text(draw, "Level 3", 10, 49, ink)

    drawn("poi_notice", (214, 208, 188), notice)

    def shipping(draw):
        text(draw, "出貨清單", 12, 3, ink)
        for y in (22, 30, 38, 46, 54):
            draw.line((8, y, 44, y), fill=ink)
            draw.rectangle((48, y - 4, 54, y), outline=ink)
        draw.line((48, 34, 51, 38, 58, 28), fill=red, width=2)

    drawn("poi_list", (216, 206, 172), shipping)
    for number in ("07", "12", "31"):
        drawn("poi_number_" + number, (170, 134, 86), lambda d, n=number: text(d, n, 38, 8, (40, 26, 16)))

    def chalk(draw):
        white = (226, 226, 218, 255)
        text(draw, "進去的", 12, 2, white)
        for group in range(2):
            x = 8 + group * 28
            for k in range(4 if group == 0 else 3):
                draw.line((x + k * 5, 22, x + k * 5 - 1, 42), fill=white, width=2)
            if group == 0:
                draw.line((x - 3, 38, x + 19, 26), fill=white, width=2)
        text(draw, "出來 0", 12, 46, white)

    drawn("poi_chalk", None, chalk)

    def screen(draw):
        for k, width in enumerate((40, 28, 46, 18, 36, 8)):
            draw.line((8, 10 + k * 8, 8 + width, 10 + k * 8), fill=(88, 232, 112), width=3)

    drawn("poi_screen_on", (10, 34, 18), screen, 200)

    def rope(draw):
        for k in range(-64, 64, 8):
            draw.line((k, 0, k + 32, 64), fill=(112, 88, 54), width=3)

    drawn("poi_rope", (164, 134, 88), rope)


def panel(name, texture, a=(0, 0, 15.9), b=(16, 16, 16)):
    """Something flat on the wall behind, seen from the front."""
    face = {"texture": "#sheet", "uv": [0, 0, 16, 16]}
    model(name, {"sheet": texture}, [{"from": list(a), "to": list(b), "faces": {"north": face}}])


def blocks2():
    for i in range(3):
        panel("tunnel_map_%d" % i, "poi_map_%d" % i)
    panel("tunnel_map_feather", "poi_map_feather")
    panel("supply_notice", "poi_notice", (2, 1, 15.8), (14, 15, 16))
    panel("chalk_tally", "poi_chalk", (1, 2, 15.9), (15, 14, 16))
    model("shipping_list", {"sheet": "poi_list", "board": "lumber", "clip": "toolbox_metal"},
          [box((3, 1, 15.4), (13, 15, 16), "board"), box((3.5, 1.5, 15.3), (12.5, 14, 15.4), "sheet", faces=("north",)),
           box((6, 13.5, 15), (10, 15, 15.4), "clip")])
    # a bed frame with nothing on it: legs, side rails, slats and the ends
    e = [box((x, 0, z), (x + 1, 4 if z < 8 else 7, z + 1), "metal") for x in (0, 15) for z in (3, 15)]
    e += [box((0, 3, 3), (16, 4, 4), "metal"), box((0, 3, 15), (16, 4, 16), "metal"), box((0, 6, 15), (16, 7, 16), "metal")]
    e += [box((x, 3.2, 4), (x + 1.4, 3.8, 15), "slat") for x in (2, 5.5, 9, 12.5)]
    model("cot_frame", {"metal": "pipe_steel", "slat": "toolbox_metal"}, e)
    # pipes taken down and stacked
    e = []
    for y, zs in ((0, (3, 6.4, 9.8, 13)), (2.7, (4.7, 8.1, 11.4)), (5.4, (6.4, 9.8))):
        for k, z in enumerate(zs):
            e.append(box((0.3 * k, y, z), (16 - 0.4 * (len(zs) - k), y + 2.7, z + 2.7), ("a", "b", "c")[(k + int(y)) % 3]))
    model("pipe_pile", {"a": "pipe_steel", "b": "pipe_copper", "c": "pipe_grey"}, e)
    model("rail_sleepers", {"wood": "lumber"}, [box((x, 0, 1), (x + 2.5, 1.2, 15), "wood") for x in (0.7, 4.8, 8.9, 13)])
    for number in ("07", "12", "31"):
        e = [box((1, 0, 1), (15, 14, 15), "wood"), box((4, 3, 0.9), (12, 11, 1), "label", faces=("north",)),
             box((0.8, 12.5, 0.8), (15.2, 14.2, 15.2), "lid")]
        model("packing_crate_" + number, {"wood": "crate_side", "lid": "crate_top", "label": "poi_number_" + number}, e)
    # the Level 1 computer's shape, with this level's screen
    with open(os.path.join(ASSETS, "models", "block", "level1", "old_computer.json"), encoding="utf-8") as f:
        computer = json.load(f)
    write(os.path.join(MODELS, "nook_terminal.json"), computer)
    lit = json.loads(json.dumps(computer))
    lit["textures"]["screen"] = NS + "poi_screen_on"
    write(os.path.join(MODELS, "nook_terminal_lit.json"), lit)
    # a rope from a peg by the door, snaking along the floor into the room (south)
    e = [box((7, 0, 3), (9, 4, 5), "peg"), box((7.4, 2, 5), (8.6, 3, 7), "rope"), box((7.4, 0, 6.5), (8.6, 3, 7.7), "rope"),
         box((7.4, 0, 7.7), (8.6, 1.2, 11), "rope"), box((5.4, 0, 10), (8.6, 1.2, 11.2), "rope"),
         box((5.4, 0, 11.2), (6.6, 1.2, 16), "rope")]
    e += [box((x, 0, 1), (x + 0.9, 0.9, 3), "rope") for x in (4.5, 11)] + [box((4.5, 0, 1), (11.9, 0.9, 1.9), "rope")]
    model("void_rope", {"rope": "poi_rope", "peg": "toolbox_metal"}, e)


def block_files():
    turns = (("north", 0), ("east", 90), ("south", 180), ("west", 270))
    for name in BLOCKS:
        names = ["%s_%d" % (name, i) for i in range(VARIANTS[name])] if name in VARIANTS else [name]
        variants = {}
        for facing, y in turns:
            list_ = [dict({"model": NS + n}, **({"y": y} if y else {})) for n in names]
            variants["facing=" + facing] = list_[0] if len(list_) == 1 else list_
        write(os.path.join(ASSETS, "blockstates", name + ".json"), {"variants": variants})
        write(os.path.join(ASSETS, "items", name + ".json"), {"model": {"type": "minecraft:model", "model": NS + names[0]}})
        loot = os.path.join(DATA, "noclip_backrooms", "loot_table", "blocks", name + ".json")
        if not os.path.exists(loot):
            write(loot, {"type": "minecraft:block", "pools": [{"rolls": 1.0,
                         "conditions": [{"condition": "minecraft:survives_explosion"}],
                         "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:" + name}]}],
                         "random_sequence": "noclip_backrooms:blocks/" + name})
    tag = os.path.join(DATA, "minecraft", "tags", "block", "mineable", "pickaxe.json")
    with open(tag, "rb") as f:
        text = f.read().decode("utf-8")
    values = json.loads(text)["values"]
    missing = ["noclip_backrooms:" + n for n in BLOCKS if "noclip_backrooms:" + n not in values]
    if missing:
        nl = "\r\n" if "\r\n" in text else "\n"
        last = '"%s"' % values[-1]
        at = text.rindex(last) + len(last)
        text = text[:at] + "".join(',%s    "%s"' % (nl, m) for m in missing) + text[at:]
        with open(tag, "wb") as f:
            f.write(text.encode("utf-8"))


if __name__ == "__main__":
    textures()
    trolley()
    ladder()
    crate()
    drum()
    wiring()
    textures2()
    blocks2()
    block_files()
    print("ok")
