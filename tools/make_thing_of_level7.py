"""Level 7 B16: the Thing of Level 7 (Entity 20) as a BoxRig, built here because this machine has no Blender.

A black serpent body of 16 joints (2.5 blocks each, tapering, 40+ blocks long), offset scales and misplaced gills
(Fandom: organs out of place where the gravities meet), a skull with a hinged jaw: closed, it has no face; open, the
mouth is a third of it and full of long teeth. Clips: swim (slow travelling wave), surge (fast, wide), bite (jaw).
Writes assets/noclip_backrooms/monsters/thing_of_level7.json, textures/entity/thing_of_level7.png (painted here)
and the spawn egg's icon, model and item file.

Run from repo root (rerunnable): ~/miniconda3/python tools/make_thing_of_level7.py
"""
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
W, H = 512, 256
SEGMENTS, SEG_LEN = 16, 40
UV = {"body": (0, 0), "scale": (180, 0), "gill": (180, 16), "skull": (0, 90), "jaw": (200, 90), "tooth": (380, 90), "maw": (400, 90)}


def cube(origin, size, uv):
    return {"origin_mc": [round(v, 3) for v in origin], "size_mc": [round(v, 3) for v in size], "uv_region": list(UV[uv])}


def part(name, parent, pivot, cubes):
    return {"name": name, "parent": parent, "pivot_mc": pivot, "rest_rot_rad_mc": [0, 0, 0], "cubes": cubes}


def rig():
    parts = []
    head = [cube([-26, -22, -40], [52, 30, 44], "skull"),
            cube([-20, 6, -36], [40, 2, 34], "maw")]                                   # the mouth's roof, seen only when open
    head += [cube([x, 8, -37 + (i % 3) * 3], [2, 12 if i % 2 else 8, 2], "tooth") for i, x in enumerate(range(-22, 22, 4))]
    parts.append(part("Head", "root", [0, -2, 0], head))
    jaw = [cube([-24, 0, -38], [48, 10, 40], "jaw"), cube([-20, -1, -34], [40, 1, 30], "maw")]
    jaw += [cube([x, -12 if i % 2 else -8, -36 + (i % 3) * 3], [2, 12 if i % 2 else 8, 2], "tooth") for i, x in enumerate(range(-21, 21, 4))]
    parts.append(part("Jaw", "Head", [0, 8, 2], jaw))
    parent = "Head"
    for i in range(SEGMENTS):
        t = i / (SEGMENTS - 1)
        w, h = 44 - 30 * t ** 1.3, 40 - 28 * t ** 1.3
        c = [cube([-w / 2, -h / 2, 0], [w, h, SEG_LEN + 2], "body")]
        # scales knocked out of line, gills where gills should not be
        side = 1 if (i * 7) % 3 else -1
        c.append(cube([side * w * 0.12 - w * 0.2, -h / 2 - 2, 6 + (i * 5) % 14], [w * 0.4, 2, 10], "scale"))
        if i % 4 == 1:
            c += [cube([w / 2 - 0.5, -h / 4 + k * 4, 10 + k * 3], [1, h / 3, 6], "gill") for k in range(2)]
        if i % 5 == 3:
            c.append(cube([-w / 2 - 0.5, -h / 5, 18], [1, h / 2.5, 7], "gill"))
        name = f"Seg_{i}"
        parts.append(part(name, parent, [0, 0, 4 if i == 0 else SEG_LEN], c))
        parent = name
    return parts


def wave(length, amp, phase_step, keys=8, jaw=0.0):
    frames = []
    for k in range(keys + 1):
        t = length * k / keys
        joints = {"Head": {"rot_rad_mc": [0, round(amp * 0.4 * math.sin(2 * math.pi * k / keys), 4), 0]},
                  "Jaw": {"rot_rad_mc": [jaw, 0, 0]}}
        for i in range(SEGMENTS):
            a = amp * (0.5 + i / SEGMENTS) * math.sin(2 * math.pi * k / keys - (i + 1) * phase_step)
            joints[f"Seg_{i}"] = {"rot_rad_mc": [round(0.03 * math.cos(2 * math.pi * k / keys - i * 0.4), 4), round(a, 4), 0]}
        frames.append({"time_sec": round(t, 4), "joints": joints})
    return {"loop": True, "keyframes": frames}


def bite():
    keys = []
    for t, j, hx in ((0, 0, 0), (0.15, 1.05, -0.25), (0.45, 1.1, -0.3), (0.6, 0.2, 0.05), (0.8, 0, 0)):
        keys.append({"time_sec": t, "joints": {"Jaw": {"rot_rad_mc": [j, 0, 0]}, "Head": {"rot_rad_mc": [hx, 0, 0]}}})
    return {"loop": False, "keyframes": keys}


def texture():
    rng = np.random.default_rng(2007)
    img = np.zeros((H, W, 4), np.uint8)
    yy, xx = np.mgrid[0:H, 0:W]
    n = rng.random((H // 4 + 1, W // 4 + 1))
    n = np.kron(n, np.ones((4, 4)))[:H, :W]
    tar = np.clip(np.sin(xx * 0.21 + n * 4) * 0.5 + 0.5, 0, 1) ** 8   # glossy tar runs
    base = 14 + 14 * n + 36 * tar
    def fill(u, v, w, h, rgb):
        reg = (slice(v, v + h), slice(u, u + w))
        img[reg + (slice(0, 3),)] = np.clip(np.dstack([base[reg] * rgb[0], base[reg] * rgb[1], base[reg] * rgb[2]]), 0, 255)
        img[reg + (3,)] = 255
    fill(*UV["body"], 172, 82, (1.0, 1.02, 1.1))
    fill(*UV["skull"], 192, 74, (1.0, 1.0, 1.08))
    fill(*UV["jaw"], 176, 50, (1.0, 1.0, 1.08))
    fill(*UV["scale"], 56, 12, (1.6, 1.7, 1.9))       # duller, greyer plates
    fill(*UV["gill"], 18, 28, (3.2, 0.7, 0.6))        # raw red slits
    u, v = UV["tooth"]
    img[v:v + 16, u:u + 8] = (196, 184, 150, 255)
    u, v = UV["maw"]
    img[v:v + 40, u:u + 100] = (70, 14, 18, 255)
    return img


def egg():
    img = np.zeros((16, 16, 4), np.uint8)
    yy, xx = np.mgrid[0:16, 0:16]
    shell = ((xx - 7.5) / 5.5) ** 2 + ((yy - 8.5) / 7.0) ** 2 <= 1.0
    img[shell] = (22, 22, 28, 255)
    img[shell & ((xx * 5 + yy * 3) % 7 == 0)] = (120, 26, 22, 255)     # gill slits
    img[shell & (yy == 12) & (xx > 3) & (xx < 12)] = (196, 184, 150, 255)  # a row of teeth
    return img


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def main():
    spec = {"texture_atlas": {"width": W, "height": H}, "parts": rig(),
            "animations": {"swim": wave(2.4, 0.16, 0.55), "surge": wave(1.0, 0.32, 0.6), "bite": bite(),
                           "gape": wave(2.4, 0.12, 0.55, jaw=0.95)}}
    out = ASSETS / "monsters/thing_of_level7.json"
    out.write_text(json.dumps(spec, indent=1) + "\n", encoding="utf-8")
    (ASSETS / "textures/entity").mkdir(parents=True, exist_ok=True)
    Image.fromarray(texture(), mode="RGBA").save(ASSETS / "textures/entity/thing_of_level7.png")
    name = "thing_of_level7_spawn_egg"
    (ASSETS / "textures/item/monsters").mkdir(parents=True, exist_ok=True)
    Image.fromarray(egg(), mode="RGBA").save(ASSETS / f"textures/item/monsters/{name}.png")
    write_json(ASSETS / f"models/item/monsters/{name}.json", {"parent": "minecraft:item/generated",
                                                              "textures": {"layer0": f"noclip_backrooms:item/monsters/{name}"}})
    write_json(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:item/monsters/{name}"}})
    assert len(spec["parts"]) == SEGMENTS + 2 and all(p["cubes"] for p in spec["parts"])
    print("wrote thing_of_level7 rig:", len(spec["parts"]), "joints,", sum(len(p["cubes"]) for p in spec["parts"]), "boxes")


if __name__ == "__main__":
    main()
