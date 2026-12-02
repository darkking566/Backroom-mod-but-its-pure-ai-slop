"""Builds the settlements' people: one box rig (assets/noclip_backrooms/monsters/people.json, the same format as the
hound's, read by BoxRig), one 512 px texture per look (textures/entity/people/NAME.png) and the Blender source
(art/people/people.blend plus preview renders, made by tools/blender_people.py).

Units are Minecraft model pixels (16 = one block), y down with the feet at y = 24, the figure facing -z.
Textures are drawn at 4 texels to a model pixel, so a face is 32 px across instead of vanilla's 8.
"""
import json
import math
import subprocess
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
SCALE = 4  # texels per model pixel: the file is drawn 4x finer than the units the model's UVs use
UNITS = 160  # the atlas in model pixels (UVs are given in these); the PNG is UNITS * SCALE wide
ATLAS = UNITS * SCALE

# part name: (parent, pivot relative to parent, [cubes]); a cube is (material, origin, size)
PARTS = {
    "Body": ("root", (0, 0, 0), [("shirt", (-4, 0, -2), (8, 8, 4)), ("pants", (-3.8, 8, -1.8), (7.6, 4, 3.6)), ("belt", (-4.1, 7.2, -2.1), (8.2, 1.2, 4.2))]),
    "Head": ("Body", (0, 0, 0), [("skin", (-4, -8, -4), (8, 8, 8)), ("hair", (-4.25, -8.25, -4.25), (8.5, 2.5, 8.5)), ("hair", (-4.25, -6, 1.8), (8.5, 6, 2.45)),
                                  ("skin", (-1, -3.2, -5), (2, 2.6, 1)), ("skin", (-4.7, -4.5, -1.2), (0.7, 2, 2)), ("skin", (4, -4.5, -1.2), (0.7, 2, 2))]),
    "ArmR": ("Body", (-5, 2, 0), [("shirt", (-3, -2, -2), (4, 6, 4))]),
    "ForeR": ("ArmR", (-1, 4, 0), [("shirt", (-2, 0, -2), (4, 4.5, 4)), ("skin", (-1.6, 4.5, -1.6), (3.2, 2.5, 3.2))]),
    "ArmL": ("Body", (5, 2, 0), [("shirt", (-1, -2, -2), (4, 6, 4))]),
    "ForeL": ("ArmL", (1, 4, 0), [("shirt", (-2, 0, -2), (4, 4.5, 4)), ("skin", (-1.6, 4.5, -1.6), (3.2, 2.5, 3.2))]),
    "LegR": ("Body", (-1.9, 12, 0), [("pants", (-2, 0, -2), (4, 6, 4))]),
    "ShinR": ("LegR", (0, 6, 0), [("pants", (-2, 0, -2), (4, 4.6, 4)), ("shoe", (-2.2, 4.6, -3.2), (4.4, 1.4, 5.4))]),
    "LegL": ("Body", (1.9, 12, 0), [("pants", (-2, 0, -2), (4, 6, 4))]),
    "ShinL": ("LegL", (0, 6, 0), [("pants", (-2, 0, -2), (4, 4.6, 4)), ("shoe", (-2.2, 4.6, -3.2), (4.4, 1.4, 5.4))]),
    # accessories, shown per look
    "Cap": ("Head", (0, 0, 0), [("cap", (-4.4, -9, -4.4), (8.8, 2.4, 8.8)), ("cap", (-4.4, -7.4, -7), (8.8, 0.8, 2.8))]),
    "Beanie": ("Head", (0, 0, 0), [("cap", (-4.5, -9.2, -4.5), (9, 3.4, 9)), ("cap", (-1, -10.4, -1), (2, 1.4, 2))]),
    "ChefHat": ("Head", (0, 0, 0), [("white", (-4.4, -9, -4.4), (8.8, 1.8, 8.8)), ("white", (-4.9, -15, -4.9), (9.8, 6.2, 9.8))]),
    "WideHat": ("Head", (0, 0, 0), [("cap", (-7, -8.6, -7), (14, 0.8, 14)), ("cap", (-4.4, -12, -4.4), (8.8, 3.6, 8.8))]),
    "Goggles": ("Head", (0, 0, 0), [("trim", (-4.4, -6.8, -4.4), (8.8, 1.6, 1)), ("lens", (-3.6, -7.2, -5.2), (3, 2.4, 0.8)), ("lens", (0.6, -7.2, -5.2), (3, 2.4, 0.8))]),
    "LongHair": ("Head", (0, 0, 0), [("hair", (-4.5, -2, 2.2), (9, 12, 2.3))]),
    "Backpack": ("Body", (0, 0, 0), [("pack", (-3.2, 0.6, 2), (6.4, 8.4, 3.4)), ("trim", (-3.4, 0.2, 2.2), (6.8, 1.2, 3.2))]),
    "Coat": ("Body", (0, 0, 0), [("coat", (-4.35, -0.1, -2.35), (8.7, 14.5, 4.7))]),
    "Apron": ("Body", (0, 0, 0), [("white", (-3.4, 1.5, -2.5), (6.8, 11, 0.6))]),
    "Scarf": ("Body", (0, 0, 0), [("cloth", (-4.5, -1.2, -2.5), (9, 2.6, 5)), ("cloth", (-3, 1, -2.7), (2.2, 4, 0.8))]),
    "Vest": ("Body", (0, 0, 0), [("vest", (-4.3, 0, -2.3), (8.6, 9, 4.6))]),
    "Tool": ("ForeR", (0, 6.5, 0), [("wood", (-0.5, -7.5, -1), (1, 11, 1)), ("metal", (-1, -8, -2.5), (2, 2.2, 5))]),
    "Clipboard": ("ForeL", (0, 6.5, 0), [("wood", (-0.6, -2, -2.5), (0.8, 6, 5)), ("white", (-1, -1.4, -2), (0.4, 5, 4))]),
    # appended last: pack() lays the atlas out in this order, so the earlier parts keep their places
    "TopHat": ("Head", (0, 0, 0), [("cap", (-5.6, -8.8, -5.6), (11.2, 0.8, 11.2)), ("cap", (-4.2, -14.5, -4.2), (8.4, 5.7, 8.4))]),
    "Skirt": ("Body", (0, 0, 0), [("pants", (-4.4, 10.5, -2.6), (8.8, 7.5, 5.2))]),
    "Feathers": ("Head", (0, 0, 0), [("trim", (-0.6, -13, -1), (1.2, 4.8, 0.8)), ("trim", (-2.8, -12, 0), (1.2, 3.8, 0.8)), ("trim", (1.6, -12, 0), (1.2, 3.8, 0.8))]),
    # held only during the seated card-game activity (PersonModel toggles visibility)
    "Cards": ("ForeL", (-1.0, 5.8, -1.0), [
        ("white", (0.0, -1.0, -3.2), (0.24, 2.0, 3.0), (-0.28, -0.45, 0.0), (-0.28, 0.05, 0.0)),
        ("white", (0.0, -1.0, -3.2), (0.24, 2.0, 3.0), (0.0, 0.0, 0.0), (0.0, 0.0, 0.0)),
        ("white", (0.0, -1.0, -3.2), (0.24, 2.0, 3.0), (0.28, 0.45, 0.0), (0.28, -0.05, 0.0)),
    ]),
    "CardR": ("ForeR", (0.0, 5.8, -0.4), [("white", (-1.0, 0.0, -0.12), (2.0, 3.0, 0.24))]),
}

# palette: skin, hair, shirt, pants, shoe, belt, cap, trim, accessory cloth, vest, pack
LOOKS = {
    "meg_patrol": dict(skin="d9b090", hair="2b2420", shirt="4d5a3d", pants="39422f", shoe="231f1a", belt="1e1b18", cap="3b4630", trim="8a8f76", cloth="6a7358", vest="2e3326", pack="4a4a3c",
                       white="d8d8cc", metal="8a8d92", wood="5a4630", lens="4f6c7a", parts=["Cap", "Backpack", "Vest"], face="stern"),
    "colonist": dict(skin="c89a78", hair="4a3a2a", shirt="7a6a55", pants="4a443d", shoe="2e2923", belt="2a241f", cap="5c4b3a", trim="3a342d", cloth="8a4a38", vest="5e5446", pack="5a4a38",
                     white="d8d2c4", metal="8a8d92", wood="5a4630", lens="4f6c7a", parts=["Beanie", "Scarf"], face="tired"),
    "trader": dict(skin="e0b896", hair="6b5a48", shirt="6b4a2f", pants="3f3a35", shoe="2a2018", belt="1e1a16", cap="5a3c24", trim="a8873a", cloth="8a6a3a", vest="5a4128", pack="7a5a36",
                   white="d8d2c4", metal="8a8d92", wood="5a4630", lens="4f6c7a", parts=["WideHat", "Backpack"], face="smile"),
    "medic": dict(skin="d9b090", hair="3a2c22", shirt="b8d2cc", pants="9db4b0", shoe="d0d0d0", belt="808c8a", cap="e8e8e4", trim="c03030", cloth="e0e0dc", vest="b0c4c0", pack="808c8a",
                  white="ecece6", metal="8a8d92", wood="5a4630", lens="4f6c7a", parts=["Coat", "Clipboard"], face="calm", cross=True),
    "tom": dict(skin="cfa07c", hair="30241c", shirt="7a2f2a", pants="3a3a42", shoe="241e1a", belt="1e1a16", cap="e8e8e4", trim="c0c0b8", cloth="e0e0dc", vest="a03a30", pack="5a4a38",
                white="ecece6", metal="8a8d92", wood="5a4630", lens="4f6c7a", parts=["ChefHat", "Apron"], face="smile"),
    "aiko": dict(skin="e6c4a6", hair="1c1816", shirt="2f4a5a", pants="343a44", shoe="241e1a", belt="1e1a16", cap="b03a3a", trim="d0d0c8", cloth="e0e0dc", vest="a03a30", pack="5a4a38",
                 white="ecece6", metal="8a8d92", wood="5a4630", lens="4f6c7a", parts=["LongHair", "Apron"], face="calm"),
    "speednoclipper": dict(skin="c4906c", hair="1e1a18", shirt="2f6ab0", pants="23262e", shoe="e8e8e4", belt="d8d8d0", cap="2f6ab0", trim="f0f0ea", cloth="e0e0dc", vest="d8a020", pack="2a2d34",
                           white="ecece6", metal="8a8d92", wood="5a4630", lens="e0a030", parts=["Goggles", "Backpack"], face="grin"),
    # Shadows in work clothes: near-black all over, faceless, with a dull orange reflective vest.
    "shadow_worker": dict(skin="14141a", hair="0c0c10", shirt="17171d", pants="101015", shoe="0a0a0d", belt="0d0d11", cap="1a1a20", trim="26262e", cloth="17171d", vest="231a12", pack="14141a",
                          white="17171d", metal="2a2c34", wood="1c1814", lens="000000", parts=["Cap", "Vest", "Tool"], face="void", stripes=True),
}


def person(face, parts, **changes):
    """A look as the colonist with some colours (and marks drawn by detail) changed."""
    return dict(LOOKS["colonist"], face=face, parts=parts, **changes)


LOOKS.update({
    # The Originals of Level 5's Beverly Room, dressed for their own decades.
    "earhart": person("smile", ["Cap", "Goggles", "Scarf"], skin="e0b896", hair="8a5a32", shirt="6e4526", pants="8a7a58", shoe="3a2818", cap="5a381e", trim="3a2818", cloth="e8e4d8", lens="9ab4bc"),
    "astor": person("stern", ["TopHat"], skin="dcb494", hair="3a2a1e", shirt="1c1c22", pants="2a2a30", shoe="0e0e10", cap="141418", suit="101014", mustache=True),
    "smith": person("calm", ["Cap"], skin="d4ac90", hair="d8d6d0", shirt="1a2238", pants="1a2238", shoe="101014", cap="e8e8e2", trim="c8a040", beard=True, buttons=True),
    "guggenheim": person("calm", [], skin="d8b090", hair="4a4038", shirt="4a4a52", pants="3a3a42", shoe="141416", suit="6a2430"),
    "christie": person("calm", ["Beanie", "Skirt"], skin="e6c2a6", hair="7a5a3c", shirt="6a3a58", pants="52304a", shoe="2a1c20", cap="42263a", pearls=True),
    "bierce": person("stern", [], skin="d6ae92", hair="e0dcd2", shirt="5a4634", pants="3a3028", shoe="1e1812", suit="2a2420", mustache=True),
    "fawcett": person("stern", ["WideHat", "Backpack"], skin="b88a66", hair="5a4430", shirt="a8946a", pants="7a6a48", shoe="3a2a1a", cap="8a7850", pack="5a5038", beard=True, buttons=True),
    "arnold": person("smile", ["WideHat", "LongHair", "Skirt"], skin="e8c8ac", hair="3a241a", shirt="3a5a8a", pants="2c466e", shoe="1c1a22", cap="24344e", pearls=True),
    # Staff, and plain people so that the cook is only ever a cook.
    "bellhop": person("smile", ["Cap"], skin="d9b090", hair="2a1e16", shirt="8a1e28", pants="1e1c22", shoe="121014", cap="8a1e28", trim="d0a83c", buttons=True),
    "archivist": person("tired", ["Vest", "Clipboard"], skin="d4aa8a", hair="8a8480", shirt="c8c0ac", pants="4a4238", vest="3e4a3a", glasses=True),
    "drifter": person("tired", ["Backpack"], skin="b8896a", hair="2a2420", shirt="4a5660", pants="38342e", pack="6a5a40"),
    "wanderer": person("calm", ["LongHair", "Backpack", "Scarf"], skin="e2bc9c", hair="5a2e1c", shirt="55684a", pants="3a3c44", cloth="b89048", pack="4a3a30"),
    # The organizations, dressed after their descriptions in the language files.
    "uec": person("stern", ["Cap", "Vest", "Backpack"], skin="c89a78", shirt="5a3030", pants="2e2a28", shoe="141210", cap="4a2224", vest="2a2a26", pack="3a342a"),
    "official": person("calm", [], skin="d9b090", hair="1e1a18", shirt="22242a", pants="22242a", shoe="0e0e10", suit="33405a", glasses=True),
    "remodeler": person("eyes", ["Beanie", "Coat", "Apron"], skin="d8d4cc", hair="4a5a6e", shirt="56687e", pants="3a4654", shoe="1e2228", cap="2e3a4a", coat="647890", trim="c89a48", epaulettes="a82828"),
    "technician": person("calm", ["Goggles", "Clipboard"], skin="e0b896", hair="3a2c22", shirt="e4e8ec", pants="3a6a9a", shoe="d0d0d0", trim="3a6a9a", lens="60c0e0", buttons=True),
    "repository": person("mask", ["LongHair", "Skirt"], hair="14101c", shirt="332444", pants="281c38", shoe="141018", mask="d8d2c0"),
    "maiden": person("mask", ["LongHair", "Skirt"], hair="241418", shirt="6a1820", pants="4c1018", shoe="1a0c0e", mask="eceae4", paint="b02830", pearls=True),
    "argos": person("stern", ["WideHat", "Scarf"], skin="b8896a", shirt="2c3450", pants="262a38", cap="1e2436", cloth="b8943c"),
    "jerry": person("smile", ["Skirt", "Feathers"], skin="d9b090", shirt="2860b8", pants="204e98", shoe="5a4430", belt="e0c040", trim="f0d040"),
    "curator": person("calm", [], skin="d9b090", hair="6a6460", shirt="6a4a32", pants="4a3426", shoe="241a12", suit="1e4038", mustache=True),
    "ironfist": person("stern", ["Vest"], skin="b88a66", hair="241c16", shirt="3a3a3e", pants="2a2a2e", shoe="141414", vest="7a4030", beard=True, buttons=True, trim="a8a8b0"),
    "lost": person("tired", ["Skirt", "Scarf"], skin="b07e5c", hair="3a281a", shirt="8a6844", pants="6a4c30", shoe="4a3422", cloth="5a3a24", beard=True),
    # Settlements.
    "mason": person("stern", ["Cap", "Goggles", "Vest", "Tool"], skin="c89a78", shirt="5a5a52", pants="3e3e38", cap="b08a20", vest="7a6420", lens="8aa8a0", trim="2a2a2a", respirator=True),
    "cultivator": person("smile", ["WideHat", "Skirt", "Apron"], skin="d4aa8a", shirt="5a7a48", pants="48643a", cap="b09858"),
    "elder": person("calm", ["Skirt"], skin="d0a484", hair="dcd8d0", shirt="48405a", pants="3a3448", belt="b8943c", beard=True),
    "girl": person("smile", ["LongHair", "Skirt"], skin="eccab0", hair="5a3418", shirt="d8a038", pants="b04848", shoe="8a2a2a"),
    # More plain people, so a crowd is not the same few over and over.
    "clerk": person("tired", [], skin="e2bc9c", hair="241c16", shirt="d8dce0", pants="2e3038", shoe="141416", suit="7a2a2a"),
    "student": person("calm", ["Beanie", "Backpack"], skin="d4a884", shirt="7a3a6a", pants="3a4a6a", shoe="d8d8d4", cap="2a6a6a", pack="c07830"),
    "granny": person("smile", ["LongHair", "Skirt", "Scarf"], skin="dcb496", hair="c8c4bc", shirt="8a6a78", pants="5a5468", cloth="a8b0a0", glasses=True),
    "mechanic": person("grin", ["Cap", "Vest", "Tool"], skin="9a6a4a", hair="141210", shirt="3a5070", pants="2e4058", cap="a03a28", vest="4a4a48"),
    "tourist": person("grin", ["WideHat", "Backpack"], skin="e6bea0", hair="b88a48", shirt="2a9a98", pants="c8b488", shoe="e8e4d8", cap="d8cca8", pack="b04838", mustache=True),
    "commuter": person("stern", ["LongHair", "Coat"], skin="a87454", hair="16100e", shirt="3a3a3e", pants="26262a", coat="b09468"),
    "cultivator2": person("calm", ["LongHair", "Skirt", "Apron"], skin="b8896a", hair="2a1a12", shirt="6a8450", pants="506a3a"),
    "cultivator3": person("tired", ["Skirt", "Apron"], skin="c89a78", hair="5a4a3a", shirt="4e6a44", pants="3e5636", beard=True),
})
for colors in LOOKS.values():
    colors.setdefault("coat", colors["white"])


# The looks that ever lie down to sleep get a second texture with the eyes shut (the same list: People.SLEEPERS).
SLEEPERS = ("trader", "mechanic", "clerk", "medic", "colonist", "wanderer")


def hexrgb(text):
    return np.array([int(text[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float32)


def pack():
    """Gives every cube a corner in the atlas; the standard box unwrap, scaled."""
    cubes = []
    for name, (parent, pivot, boxes) in PARTS.items():
        for i, box in enumerate(boxes):
            material, origin, size = box[:3]
            sub = (box[3], box[4]) if len(box) == 5 else None
            cubes.append(dict(part=name, index=i, material=material, origin=origin, size=size, sub=sub))
    x = y = shelf = 0
    for cube in cubes:
        w, h, d = cube["size"]
        cw, ch = int(math.ceil(2 * (d + w))) + 1, int(math.ceil(d + h)) + 1
        if x + cw > UNITS:
            x, y, shelf = 0, y + shelf + 1, 0
        cube["uv"] = (x, y)
        cube["extent"] = (cw, ch)
        x += cw
        shelf = max(shelf, ch)
    assert y + shelf <= UNITS, "atlas too small"
    return cubes


def faces(cube):
    """Pixel rects (x0, y0, x1, y1) of the six faces in the atlas, in the vanilla unwrap."""
    w, h, d = cube["size"]
    u, v = cube["uv"][0] * SCALE, cube["uv"][1] * SCALE
    s = SCALE
    r = lambda a, b, c, e: (u + int(a * s), v + int(b * s), u + int(round((a + c) * s)), v + int(round((b + e) * s)))
    return {"top": r(d, 0, w, d), "bottom": r(d + w, 0, w, d), "left": r(0, d, d, h), "front": r(d, d, w, h), "right": r(d + w, d, d, h), "back": r(d + w + d, d, w, h)}


def paint(look, cubes, asleep=False):
    colors = LOOKS[look]
    rng = np.random.default_rng(sum(map(ord, look)))
    img = np.zeros((ATLAS, ATLAS, 4), dtype=np.float32)
    for cube in cubes:
        base = hexrgb(colors[cube["material"]])
        for face, (x0, y0, x1, y1) in faces(cube).items():
            w, h = x1 - x0, y1 - y0
            if w <= 0 or h <= 0:
                continue
            yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
            noise = rng.normal(0, 1, (h, w)).astype(np.float32)
            coarse = np.kron(rng.normal(0, 1, (max(h // 8, 1) + 1, max(w // 8, 1) + 1)), np.ones((8, 8)))[:h, :w].astype(np.float32)
            tone = 1 + noise * 0.025 + coarse * 0.04
            # cloth weave on clothes, softer on skin
            if cube["material"] in ("shirt", "pants", "cloth", "vest", "cap", "pack", "white", "coat"):
                tone *= 1 + 0.03 * (np.sin(xx * 1.6) * np.sin(yy * 1.6))
            # shade towards the edges of every face, and by facing
            edge = np.minimum.reduce([xx, yy, w - 1 - xx, h - 1 - yy]) / max(min(w, h) / 2, 1)
            tone *= 0.82 + 0.18 * np.clip(edge * 3, 0, 1)
            tone *= {"top": 1.12, "bottom": 0.7, "left": 0.9, "right": 0.9, "front": 1.0, "back": 0.94}[face]
            patch = np.clip(base[None, None, :] * tone[..., None], 0, 255)
            img[y0:y1, x0:x1, :3] = patch
            img[y0:y1, x0:x1, 3] = 255
    pil = Image.fromarray(img.astype(np.uint8), "RGBA")
    draw = ImageDraw.Draw(pil)
    by = {(c["part"], c["index"]): c for c in cubes}
    detail(draw, look, colors, by, asleep)
    return pil


def detail(draw, look, colors, by, asleep):
    ink = lambda key: tuple(int(v) for v in hexrgb(colors[key])) + (255,)
    # the face
    head = by[("Head", 0)]
    x0, y0, x1, y1 = faces(head)["front"]
    w, h = x1 - x0, y1 - y0
    face = colors["face"]
    eye = (24, 22, 26, 255)
    if face == "void":
        # no features at all: a shade with only a faint pale smear where eyes would be
        draw.rectangle((x0 + w * 0.22, y0 + h * 0.4, x0 + w * 0.40, y0 + h * 0.46), fill=(48, 48, 58, 255))
        draw.rectangle((x0 + w * 0.60, y0 + h * 0.4, x0 + w * 0.78, y0 + h * 0.46), fill=(48, 48, 58, 255))
    elif face == "eyes":
        # nothing but two big white eyes
        for ex in (0.14, 0.56):
            draw.ellipse((x0 + w * ex, y0 + h * 0.36, x0 + w * (ex + 0.3), y0 + h * 0.68), fill=(250, 250, 250, 255))
    elif face == "mask":
        draw.rectangle((x0 + w * 0.08, y0 + h * 0.28, x0 + w * 0.92, y0 + h * 0.96), fill=ink("mask"))
        for ex in (0.22, 0.6):
            draw.rectangle((x0 + w * ex, y0 + h * (0.52 if asleep else 0.46), x0 + w * (ex + 0.18), y0 + h * 0.54), fill=eye)
        if "paint" in colors:
            draw.line((x0 + w * 0.5, y0 + h * 0.3, x0 + w * 0.5, y0 + h * 0.62), fill=ink("paint"), width=3)
            draw.rectangle((x0 + w * 0.36, y0 + h * 0.76, x0 + w * 0.64, y0 + h * 0.82), fill=ink("paint"))
    else:
        for ex in (0.2, 0.62):
            if asleep:
                draw.rectangle((x0 + w * ex, y0 + h * 0.51, x0 + w * (ex + 0.18), y0 + h * 0.55), fill=(72, 44, 38, 255))
                continue
            draw.rectangle((x0 + w * ex, y0 + h * 0.42, x0 + w * (ex + 0.18), y0 + h * 0.58), fill=(240, 240, 240, 255))
            draw.rectangle((x0 + w * (ex + 0.05 if ex < 0.5 else ex + 0.08), y0 + h * 0.44, x0 + w * (ex + 0.13), y0 + h * 0.58), fill=eye)
        brow_drop = {"stern": 0.06, "tired": 0.04, "calm": 0.0, "smile": -0.01, "grin": -0.01}[face]
        hair = ink("hair")
        for ex in (0.17, 0.6):
            draw.rectangle((x0 + w * ex, y0 + h * (0.34 + brow_drop), x0 + w * (ex + 0.23), y0 + h * (0.4 + brow_drop)), fill=hair)
        mouth = (120, 66, 62, 255)
        if face in ("smile", "grin"):
            draw.rectangle((x0 + w * 0.3, y0 + h * 0.78, x0 + w * 0.7, y0 + h * 0.83), fill=mouth)
            draw.rectangle((x0 + w * 0.26, y0 + h * 0.75, x0 + w * 0.3, y0 + h * 0.78), fill=mouth)
            draw.rectangle((x0 + w * 0.7, y0 + h * 0.75, x0 + w * 0.74, y0 + h * 0.78), fill=mouth)
        else:
            draw.rectangle((x0 + w * 0.34, y0 + h * 0.8, x0 + w * 0.66, y0 + h * 0.84), fill=mouth)
        if face == "tired":
            for ex in (0.2, 0.62):
                draw.rectangle((x0 + w * ex, y0 + h * 0.6, x0 + w * (ex + 0.18), y0 + h * 0.64), fill=(150, 110, 100, 255))
    # hair fringe on the front of the head
    hx0, hy0, hx1, hy1 = faces(by[("Head", 1)])["front"]
    # shirt: buttons / seams and the looks' own marks
    bx0, by0, bx1, by1 = faces(by[("Body", 0)])["front"]
    bw, bh = bx1 - bx0, by1 - by0
    if look == "medic":
        cx, cy = faces(by[("Coat", 0)])["front"][0:2]
        cw, ch = faces(by[("Coat", 0)])["front"][2] - cx, faces(by[("Coat", 0)])["front"][3] - cy
        draw.rectangle((cx + cw * 0.64, cy + ch * 0.1, cx + cw * 0.86, cy + ch * 0.16), fill=ink("trim"))
        draw.rectangle((cx + cw * 0.72, cy + ch * 0.05, cx + cw * 0.78, cy + ch * 0.21), fill=ink("trim"))
        draw.line((cx + cw // 2, cy, cx + cw // 2, cy + ch), fill=(150, 150, 146, 255), width=2)
    if look == "meg_patrol":
        vx0, vy0, vx1, vy1 = faces(by[("Vest", 0)])["front"]
        for k in range(3):
            draw.rectangle((vx0 + 4, vy0 + 6 + k * 16, vx0 + 18, vy0 + 16 + k * 16), outline=ink("trim"), width=1)
            draw.rectangle((vx1 - 18, vy0 + 6 + k * 16, vx1 - 4, vy0 + 16 + k * 16), outline=ink("trim"), width=1)
        draw.rectangle((vx0 + (vx1 - vx0) // 2 - 2, vy0, vx0 + (vx1 - vx0) // 2 + 2, vy1), fill=ink("trim"))
    if look == "speednoclipper":
        draw.rectangle((bx0 + bw * 0.46, by0, bx0 + bw * 0.54, by1), fill=ink("trim"))
        for part in ("ArmR", "ArmL"):
            for i in (0,):
                for face, (a, b, c, d) in faces(by[(part, i)]).items():
                    if face in ("front", "back", "left", "right"):
                        draw.rectangle((a + (c - a) * 0.4, b, a + (c - a) * 0.6, d), fill=ink("trim"))
    if look == "shadow_worker":
        vx0, vy0, vx1, vy1 = faces(by[("Vest", 0)])["front"]
        for k in (0.35, 0.65):
            draw.rectangle((vx0, vy0 + (vy1 - vy0) * k, vx1, vy0 + (vy1 - vy0) * k + 5), fill=(120, 76, 30, 255))
        for k in (0.16, 0.8):
            draw.rectangle((vx0 + (vx1 - vx0) * k, vy0, vx0 + (vx1 - vx0) * k + 5, vy1), fill=(104, 66, 26, 255))
        vb = faces(by[("Vest", 0)])["back"]
        for k in (0.35, 0.65):
            draw.rectangle((vb[0], vb[1] + (vb[3] - vb[1]) * k, vb[2], vb[1] + (vb[3] - vb[1]) * k + 5), fill=(120, 76, 30, 255))
    if look in ("tom", "aiko"):
        ax0, ay0, ax1, ay1 = faces(by[("Apron", 0)])["front"]
        draw.rectangle((ax0 + 4, ay0 + (ay1 - ay0) * 0.55, ax1 - 4, ay0 + (ay1 - ay0) * 0.8), outline=(190, 188, 180, 255), width=2)
        draw.rectangle((ax0, ay0, ax1, ay0 + 4), fill=(190, 188, 180, 255))
    if look == "trader":
        px = faces(by[("Backpack", 1)])["back"]
        draw.rectangle((px[0] + 3, px[1] + 2, px[2] - 3, px[3] - 2), outline=ink("trim"), width=2)
    # belt buckle
    belt = faces(by[("Body", 2)])["front"]
    draw.rectangle((belt[0] + (belt[2] - belt[0]) * 0.45, belt[1], belt[0] + (belt[2] - belt[0]) * 0.55, belt[3]), fill=(170, 150, 80, 255) if look != "shadow_worker" else (40, 40, 48, 255))
    # marks of the later looks, drawn from their flags
    white = (232, 230, 222, 255)
    fx0, fy0 = faces(head)["front"][:2]
    at = lambda a, b, c, d: (fx0 + w * a, fy0 + h * b, fx0 + w * c, fy0 + h * d)
    if colors.get("beard"):
        draw.rectangle(at(0, 0.7, 0.97, 0.97), fill=ink("hair"))
        draw.rectangle(at(0.36, 0.78, 0.64, 0.84), fill=(120, 66, 62, 255))
    if colors.get("mustache") or colors.get("beard"):
        draw.rectangle(at(0.24, 0.68, 0.76, 0.76), fill=ink("hair"))
    if colors.get("glasses"):
        for ex in (0.16, 0.58):
            draw.rectangle(at(ex, 0.39, ex + 0.26, 0.62), outline=(28, 24, 20, 255), width=2)
        draw.line(at(0.42, 0.48, 0.58, 0.48), fill=(28, 24, 20, 255), width=2)
    mid = bx0 + bw // 2
    if "suit" in colors:
        draw.polygon([(mid - bw * 0.22, by0), (mid + bw * 0.22, by0), (mid, by0 + bh * 0.65)], fill=white)
        draw.polygon([(mid - 2, by0 + 3), (mid + 2, by0 + 3), (mid + 3, by0 + bh * 0.5), (mid, by0 + bh * 0.58), (mid - 3, by0 + bh * 0.5)], fill=ink("suit"))
    if colors.get("buttons"):
        for k in range(4):
            for side in (-0.16, 0.16):
                x, y = mid + bw * side, by0 + bh * (0.14 + k * 0.22)
                draw.rectangle((x - 1, y - 1, x + 1, y + 1), fill=ink("trim"))
    if colors.get("pearls"):
        for k in range(-4, 5):
            x, y = mid + k * bw * 0.055, by0 + 3 + (4 - abs(k)) * 2
            draw.rectangle((x - 1, y - 1, x + 1, y + 1), fill=white)
    if face == "mask":  # the nose is under the mask too
        for rect in faces(by[("Head", 3)]).values():
            draw.rectangle((rect[0], rect[1], rect[2] - 1, rect[3] - 1), fill=ink("mask"))
    if colors.get("respirator"):
        draw.rectangle(at(0.2, 0.64, 0.8, 0.96), fill=(52, 54, 52, 255))
        for cx in (0.3, 0.7):
            draw.ellipse(at(cx - 0.14, 0.7, cx + 0.14, 0.98), fill=(110, 112, 104, 255), outline=(30, 30, 30, 255))
    if "epaulettes" in colors:
        for part in ("ArmR", "ArmL"):
            for side, (a, b, c, d) in faces(by[(part, 0)]).items():
                if side in ("front", "back", "left", "right"):
                    draw.rectangle((a, b, c - 1, b + 5), fill=ink("epaulettes"))
            draw.rectangle(faces(by[(part, 0)])["top"], fill=ink("epaulettes"))
    # goggle lenses catch light
    if "Goggles" in colors["parts"]:
        for i in (1, 2):
            x0, y0, x1, y1 = faces(by[("Goggles", i)])["front"]
            draw.rectangle((x0 + 3, y0 + 3, x0 + (x1 - x0) // 2, y0 + 6), fill=(255, 240, 200, 255))
    # 1920s playing cards: ivory stock, crimson-and-gold backs, red/black suit pips on the faces
    ivory, back_red, gold = (242, 237, 224, 255), (138, 28, 36, 255), (214, 174, 78, 255)
    pip_red, pip_black = (196, 38, 42, 255), (28, 28, 36, 255)
    for idx in range(3):
        c = by[("Cards", idx)]
        u, v = c["uv"][0] * SCALE, c["uv"][1] * SCALE
        cw, ch = c["extent"][0] * SCALE, c["extent"][1] * SCALE
        draw.rectangle((u, v, u + cw - 1, v + ch - 1), fill=ivory)
        # ModelPart.Cube uses integer (w=0, h=2, d=3): +X [0..12, 12..20] faces the holder's eyes, -X [12..24, 12..20] faces across the table
        pip = pip_black if idx == 1 else pip_red
        draw.rectangle((u + 1, v + 13, u + 2, v + 14), fill=pip)
        draw.rectangle((u + 5, v + 15, u + 7, v + 17), fill=pip)
        draw.rectangle((u + 9, v + 17, u + 10, v + 18), fill=pip)
        draw.rectangle((u + 13, v + 13, u + 22, v + 18), fill=back_red, outline=gold, width=1)
        draw.rectangle((u + 16, v + 15, u + 19, v + 16), fill=gold)
    cr = by[("CardR", 0)]
    u, v = cr["uv"][0] * SCALE, cr["uv"][1] * SCALE
    cw, ch = cr["extent"][0] * SCALE, cr["extent"][1] * SCALE
    draw.rectangle((u, v, u + cw - 1, v + ch - 1), fill=ivory)
    # ModelPart.Cube uses integer (w=2, h=3, d=0): -Z top back is [0..8, 0..12], +Z underside face is [8..16, 0..12]
    draw.rectangle((u + 1, v + 1, u + 6, v + 10), fill=back_red, outline=gold, width=1)
    draw.rectangle((u + 3, v + 4, u + 4, v + 7), fill=gold)
    draw.rectangle((u + 9, v + 2, u + 10, v + 3), fill=pip_red)
    draw.rectangle((u + 11, v + 5, u + 13, v + 7), fill=pip_red)
    draw.rectangle((u + 14, v + 9, u + 15, v + 10), fill=pip_red)


def animations():
    """Idle, walk and work clips as keyframes of absolute joint angles."""
    def pose(**kw):
        joints = {}
        for name in ("Body", "Head", "ArmR", "ForeR", "ArmL", "ForeL", "LegR", "ShinR", "LegL", "ShinL"):
            joints[name] = {"rot_rad_mc": [0.0, 0.0, 0.0]}
        joints["Body"]["pos_mc"] = [0.0, 0.0, 0.0]
        for key, value in kw.items():
            if key == "bob":
                joints["Body"]["pos_mc"][1] = value
            else:
                joints[key]["rot_rad_mc"] = [round(float(v), 4) for v in value]
        return joints

    clips = {}
    keys = []
    for i in range(8):
        t = i / 8
        s = math.sin(t * 2 * math.pi)
        keys.append({"time_sec": round(t * 3.2, 3), "joints": pose(bob=0.18 * s, Head=(0.03 * -s, 0.05 * math.sin(t * 4 * math.pi), 0), ArmR=(0.04 * s, 0, 0.06), ArmL=(-0.04 * s, 0, -0.06),
                                                                  ForeR=(-0.08 + 0.02 * s, 0, 0), ForeL=(-0.08 - 0.02 * s, 0, 0))})
    clips["idle"] = {"loop": True, "keyframes": keys}
    keys = []
    for i in range(8):
        t = i / 8
        a = math.sin(t * 2 * math.pi)
        b = math.sin(t * 2 * math.pi + math.pi)
        knee = lambda p: max(0.0, math.sin(p + math.pi / 2 + 0.4)) * 0.9
        keys.append({"time_sec": round(t * 1.0, 3), "joints": pose(
            bob=-0.5 * abs(math.cos(t * 2 * math.pi)),
            Head=(0.02, 0, 0),
            LegR=(0.7 * a, 0, 0), LegL=(0.7 * b, 0, 0),
            ShinR=(knee(t * 2 * math.pi) if a < 0 else 0.1, 0, 0), ShinL=(knee(t * 2 * math.pi + math.pi) if b < 0 else 0.1, 0, 0),
            ArmR=(-0.6 * a, 0, 0.05), ArmL=(-0.6 * b, 0, -0.05), ForeR=(-0.25 - 0.2 * max(0, -a), 0, 0), ForeL=(-0.25 - 0.2 * max(0, -b), 0, 0))})
    clips["walk"] = {"loop": True, "keyframes": keys}
    keys = []
    for i, (arm, fore, lean) in enumerate([(-0.2, -0.3, 0.0), (-2.5, -0.5, -0.08), (-2.7, -0.2, -0.1), (-0.6, -1.0, 0.1), (-0.2, -0.3, 0.0)]):
        keys.append({"time_sec": round(i * 0.12, 3), "joints": pose(ArmR=(arm, 0, 0.05), ForeR=(fore, 0, 0), Body=(lean, 0, 0))})
    clips["work"] = {"loop": False, "keyframes": keys}

    # Activities at furniture (core/people/Activity): only head and arms, so the legs and breathing carry on.
    # Each key: time, head pitch (+ looks down), right (arm pitch, arm turn, forearm), left (the same).
    down = (0.0, 0.0, -0.1)

    def clip(loop, *keys):
        frames = []
        for t, head, right, left in keys:
            joints = {"Head": (head, 0, 0), "ArmR": (right[0], right[1], 0.05), "ForeR": (right[2], 0, 0),
                      "ArmL": (left[0], left[1], -0.05), "ForeL": (left[2], 0, 0)}
            frames.append({"time_sec": t, "joints": {name: {"rot_rad_mc": [round(float(v), 4) for v in rot]} for name, rot in joints.items()}})
        return {"loop": loop, "keyframes": frames}

    chest = (-0.35, -0.15, -1.35)
    # The furniture is waist high, so the hand goes down to it.
    reach, mouth = (-0.75, -0.1, -0.15), (-1.4, -0.7, -1.2)
    clips["locker"] = clip(False, (0.0, 0.0, down, down), (0.5, 0.4, reach, down), (0.9, 0.45, reach, down), (1.5, 0.35, chest, down),
                           (2.2, 0.35, chest, down), (2.8, -0.15, mouth, down), (3.2, -0.35, mouth, down), (3.8, -0.35, mouth, down),
                           (4.4, 0.1, chest, down), (5.0, 0.0, down, down))
    low, set_down = (-0.45, -0.2, -1.2), (-0.65, -0.1, -0.2)
    clips["count"] = clip(True, (0.0, 0.4, chest, low), (0.6, 0.4, chest, low), (1.0, 0.45, set_down, low), (1.4, 0.45, set_down, low),
                          (2.0, 0.4, chest, low), (2.4, 0.4, chest, set_down), (2.8, 0.4, chest, low))
    page, page_l, turn = (-0.5, -0.3, -1.3), (-0.5, 0.3, -1.3), (-0.55, 0.65, -1.25)
    clips["read"] = clip(True, (0.0, 0.45, page, page_l), (1.6, 0.5, page, page_l), (3.0, 0.45, page, page_l), (3.5, 0.4, page, turn),
                         (4.0, 0.45, page, page_l))
    up, hit = (-0.4, -0.12, -1.3), (-0.4, -0.12, -1.12)
    up_l, hit_l = (-0.4, 0.12, -1.3), (-0.4, 0.12, -1.12)
    clips["type"] = clip(True, (0.0, 0.25, up, hit_l), (0.12, 0.25, hit, up_l), (0.24, 0.27, up, hit_l), (0.36, 0.25, hit, up_l),
                         (0.48, 0.25, up, hit_l), (0.62, 0.2, up, up_l), (0.85, 0.2, up, up_l), (0.96, 0.25, up, hit_l))
    clips["post"] = clip(False, (0.0, 0.2, chest, down), (0.6, 0.3, chest, down), (1.1, 0.45, set_down, down), (1.4, 0.45, set_down, down),
                         (2.0, 0.0, down, down))
    clips["eat"] = clips["locker"]
    low_r, low_l = (-0.6, -0.2, -0.2), (-0.6, 0.2, -0.2)
    clips["search"] = clip(True, (0.0, 0.55, low_r, chest), (0.35, 0.6, chest, low_l), (0.7, 0.5, low_r, low_l),
                           (1.05, 0.6, chest, chest), (1.4, 0.55, low_r, chest))
    clips["stow"] = clips["post"]
    clips["sleep"] = clip(True, (0.0, 0.1, down, down), (2.0, 0.14, down, down), (4.0, 0.1, down, down))

    # Seated 1920s card game (Beverly Room Originals): cushion top is 8.6 px above floor, tabletop is 14 px.
    # Left hand holds a 3-card fan; right hand reaches out to draw, brings the card to the fan, deliberates, and plays a card onto the felt.
    def seated_card_frame(t, lean, body_yaw, head, arm_r, fore_r, arm_l, fore_l, card_fan, shin_r=1.32, shin_l=1.32):
        skirt_rot = -0.95
        waist_y = 11.2
        skirt_pos = [0.0, round(waist_y * (1.0 - math.cos(skirt_rot)), 4), round(-waist_y * math.sin(skirt_rot), 4)]
        # Hip stays anchored on the velvet cushion as torso leans forward/back
        hip_z = 1.35
        body_z = round(hip_z - 12.0 * math.sin(lean), 4)
        body_y = round(15.55 - 12.0 * math.cos(lean), 4)
        leg_x = round(-1.30 - lean, 4)
        joints = {
            "Body": {"pos_mc": [0.0, body_y, body_z], "rot_rad_mc": [round(lean, 4), round(body_yaw, 4), 0.0]},
            "Head": {"rot_rad_mc": [round(float(v), 4) for v in head]},
            "ArmR": {"rot_rad_mc": [round(float(v), 4) for v in arm_r]},
            "ForeR": {"rot_rad_mc": [round(float(v), 4) for v in fore_r]},
            "ArmL": {"rot_rad_mc": [round(float(v), 4) for v in arm_l]},
            "ForeL": {"rot_rad_mc": [round(float(v), 4) for v in fore_l]},
            "Cards": {"rot_rad_mc": [round(float(v), 4) for v in card_fan]},
            "LegR": {"rot_rad_mc": [leg_x, 0.08, 0.0]},
            "ShinR": {"rot_rad_mc": [round(shin_r, 4), 0.0, 0.0]},
            "LegL": {"rot_rad_mc": [leg_x, -0.08, 0.0]},
            "ShinL": {"rot_rad_mc": [round(shin_l, 4), 0.0, 0.0]},
            "Skirt": {"pos_mc": skirt_pos, "rot_rad_mc": [skirt_rot, 0.0, 0.0]},
        }
        return {"time_sec": round(t, 3), "joints": joints}

    fan_hold_l = (-0.56, 0.36, -0.08)
    fan_fore_l = (-1.12, 0.0, 0.0)
    fan_tilt = (0.0, 0.28, 0.12)
    rest_r, rest_fore_r = (-0.62, -0.22, 0.06), (-0.95, 0.0, 0.0)
    clips["cards"] = {
        "loop": True,
        "keyframes": [
            # 0.0s - 1.4s: study own hand, subtle glance left & right around the table
            seated_card_frame(0.0, 0.08, 0.00, (0.26, 0.00, 0.00), rest_r, rest_fore_r, fan_hold_l, fan_fore_l, fan_tilt),
            seated_card_frame(0.8, 0.07, -0.02, (0.14, -0.18, -0.02), rest_r, rest_fore_r, (-0.54, 0.34, -0.08), (-1.15, 0.0, 0.0), fan_tilt),
            seated_card_frame(1.4, 0.09, 0.02, (0.18, 0.14, 0.02), (-0.68, -0.20, 0.06), (-0.88, 0.0, 0.0), fan_hold_l, fan_fore_l, fan_tilt),
            # 1.4s - 2.7s: lean forward & reach across the linen tabletop to draw a card from the deck
            seated_card_frame(2.1, 0.22, -0.04, (0.34, -0.05, 0.00), (-1.12, -0.16, 0.05), (-0.42, 0.0, 0.0), (-0.50, 0.32, -0.08), (-1.08, 0.0, 0.0), fan_tilt),
            seated_card_frame(2.5, 0.18, -0.03, (0.30, -0.04, 0.00), (-0.98, -0.22, 0.05), (-0.75, 0.0, 0.0), fan_hold_l, fan_fore_l, fan_tilt),
            # 2.7s - 4.6s: bring drawn card up to the left-hand fan, tilt head & tap foot while thinking
            seated_card_frame(3.2, 0.09, 0.00, (0.32, 0.04, 0.05), (-0.60, -0.38, 0.06), (-1.34, 0.0, 0.0), (-0.58, 0.40, -0.08), (-1.18, 0.0, 0.0), (0.05, 0.24, 0.15)),
            seated_card_frame(3.9, 0.08, 0.01, (0.35, -0.03, -0.04), (-0.58, -0.35, 0.06), (-1.30, 0.0, 0.0), (-0.58, 0.38, -0.08), (-1.16, 0.0, 0.0), (0.05, 0.26, 0.14), shin_r=1.18),
            seated_card_frame(4.5, 0.10, 0.00, (0.24, 0.00, 0.00), (-0.64, -0.30, 0.06), (-1.18, 0.0, 0.0), fan_hold_l, fan_fore_l, fan_tilt, shin_r=1.32),
            # 4.6s - 6.0s: decisive nod, lean in & slide the chosen card onto the table
            seated_card_frame(5.2, 0.24, -0.03, (0.34, -0.02, 0.00), (-1.08, -0.12, 0.05), (-0.46, 0.0, 0.0), (-0.52, 0.34, -0.08), (-1.06, 0.0, 0.0), fan_tilt),
            seated_card_frame(5.6, 0.21, -0.02, (0.31, -0.02, 0.00), (-1.04, -0.14, 0.05), (-0.50, 0.0, 0.0), (-0.53, 0.34, -0.08), (-1.08, 0.0, 0.0), fan_tilt),
            # 6.0s - 8.0s: settle back into the chair & glance across at the other players
            seated_card_frame(6.5, 0.06, 0.02, (0.08, 0.12, 0.00), rest_r, rest_fore_r, (-0.55, 0.35, -0.08), (-1.10, 0.0, 0.0), fan_tilt),
            seated_card_frame(7.3, 0.07, -0.01, (0.12, -0.10, 0.00), rest_r, rest_fore_r, fan_hold_l, fan_fore_l, fan_tilt),
            seated_card_frame(8.0, 0.08, 0.00, (0.26, 0.00, 0.00), rest_r, rest_fore_r, fan_hold_l, fan_fore_l, fan_tilt),
        ],
    }
    return clips


def cube_spec(c):
    entry = {"origin_mc": list(c["origin"]), "size_mc": list(c["size"]), "uv_region": list(c["uv"]), "material": c["material"]}
    if c["sub"] is not None:
        entry["needs_subpart"] = True
        entry["subpart_offset_mc"] = list(c["sub"][0])
        entry["subpart_rot_rad_mc"] = list(c["sub"][1])
    return entry


def main():
    cubes = pack()
    parts = []
    for name, (parent, pivot, boxes) in PARTS.items():
        parts.append({"name": name, "parent": parent, "pivot_mc": list(pivot), "rest_rot_rad_mc": [0, 0, 0],
                      "cubes": [cube_spec(c) for c in cubes if c["part"] == name]})
    spec = {"entity_id": "noclip_backrooms:people", "texture_atlas": {"width": UNITS, "height": UNITS},
            "looks": {look: colors["parts"] for look, colors in LOOKS.items()}, "parts": parts, "animations": animations()}
    out = ROOT / "src/main/resources/assets/noclip_backrooms/monsters/people.json"
    out.write_text(json.dumps(spec, indent=1) + "\n", encoding="utf8")
    tex = ROOT / "src/main/resources/assets/noclip_backrooms/textures/entity/people"
    tex.mkdir(parents=True, exist_ok=True)
    art = ROOT / "art/people"
    art.mkdir(parents=True, exist_ok=True)
    def save_png(img, path):
        import time
        for attempt in range(5):
            try:
                img.save(path)
                return
            except OSError:
                if attempt == 4:
                    raise
                time.sleep(0.15)

    for look in LOOKS:
        save_png(paint(look, cubes), tex / f"{look}.png")
        if look in SLEEPERS:
            save_png(paint(look, cubes, asleep=True), tex / f"{look}_asleep.png")
    (art / "people_spec.json").write_text(json.dumps(spec, indent=1) + "\n", encoding="utf8")
    print("wrote", out, len(cubes), "boxes,", len(LOOKS), "looks")


if __name__ == "__main__":
    main()
