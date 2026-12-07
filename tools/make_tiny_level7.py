"""Level 7 B18: Tiny (Entity 720) as a BoxRig, built here because this machine has no Blender.

A 244 cm man-shape (39 px) under a thick coat of tar, rubbery amphibian hide with bioluminescent spots where the tar
has worn, a face hidden by two hard shell plates that swing open on a mouth of teeth, a long bone spear in the right
hand and an old dried fish skin hanging off the back (Wikidot trimmed:entity-720; the skin is only worn, not a disguise).
Clips: tread (upright idle), swim, thrust (spear), tar (shakes tar off), open (shell plates apart).
Writes assets/noclip_backrooms/monsters/tiny_level7.json, textures/entity/tiny_level7.png, the two glow sheets
(tiny_level7_glow = deep and dark: eyes bright; tiny_level7_glow_dim = near the surface), the spawn egg
and the l7_air_horn item icon.

Run from repo root (rerunnable): ~/miniconda3/python tools/make_tiny_level7.py
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
W, H = 128, 128
UV = {"torso": (0, 0), "head": (44, 0), "skin": (76, 0), "leg": (0, 22), "arm": (22, 22), "shell": (40, 22),
      "maw": (52, 22), "tip": (80, 22), "tar": (96, 22), "shaft": (0, 48)}
JOINTS = ["Body", "Head", "ShellL", "ShellR", "ArmL", "ArmR", "Spear", "LegL", "LegR", "Skin"]


def cube(origin, size, uv):
    return {"origin_mc": origin, "size_mc": size, "uv_region": list(UV[uv])}


def part(name, parent, pivot, cubes):
    return {"name": name, "parent": parent, "pivot_mc": pivot, "rest_rot_rad_mc": [0, 0, 0], "cubes": cubes}


def rig():
    return [
        part("Body", "root", [0, 7, 0], [cube([-7, -13, -3.5], [14, 13, 7], "torso"),
                                         cube([-6, -11, -4.5], [3, 3, 3], "tar"), cube([3, -4, 2], [3, 3, 3], "tar")]),
        part("Head", "Body", [0, -13, 0], [cube([-4, -9, -4], [8, 9, 8], "head"), cube([-4, -8, -4.3], [8, 7, 1], "maw")]),
        part("ShellL", "Head", [-4, -4.5, -4], [cube([0, -4, -1.5], [4, 8, 1], "shell")]),
        part("ShellR", "Head", [4, -4.5, -4], [cube([-4, -4, -1.5], [4, 8, 1], "shell")]),
        part("ArmL", "Body", [9, -12, 0], [cube([-2, -1, -2], [4, 15, 4], "arm")]),
        part("ArmR", "Body", [-9, -12, 0], [cube([-2, -1, -2], [4, 15, 4], "arm")]),
        part("Spear", "ArmR", [0, 13, 0], [cube([-0.5, -0.5, -22], [1, 1, 36], "shaft"), cube([-1, -1, -27], [2, 2, 5], "tip")]),
        part("LegL", "Body", [3.5, 0, 0], [cube([-2.5, 0, -2.5], [5, 17, 5], "leg")]),
        part("LegR", "Body", [-3.5, 0, 0], [cube([-2.5, 0, -2.5], [5, 17, 5], "leg"), cube([-3, 9, -3], [3, 3, 3], "tar")]),
        part("Skin", "Body", [1, -12, 3.5], [cube([-3, 0, 0], [6, 14, 1], "skin")]),
    ]


def pose(**rot):
    base = {"Spear": [1.45, 0, 0], "ArmR": [-0.35, 0, 0.1]}
    out = {}
    for j in JOINTS:
        out[j] = {"rot_rad_mc": list(rot.get(j, base.get(j, [0, 0, 0])))}
    return out


def clip(frames, loop=True):
    return {"loop": loop, "keyframes": [{"time_sec": t, "joints": j} for t, j in frames]}


def anims():
    tread = clip([(0, pose(LegL=[0.3, 0, 0], LegR=[-0.3, 0, 0], ArmL=[0, 0, -0.5])),
                  (1.0, pose(LegL=[-0.3, 0, 0], LegR=[0.3, 0, 0], ArmL=[0, 0, -0.3])),
                  (2.0, pose(LegL=[0.3, 0, 0], LegR=[-0.3, 0, 0], ArmL=[0, 0, -0.5]))])
    lie = lambda **k: pose(Body=[1.35, 0, 0], Head=[-1.1, 0, 0], **k)
    swim = clip([(0, lie(LegL=[0.4, 0, 0], LegR=[-0.4, 0, 0], ArmL=[-2.6, 0, 0], ArmR=[-0.9, 0, 0.1])),
                 (0.4, lie(LegL=[-0.4, 0, 0], LegR=[0.4, 0, 0], ArmL=[-1.2, 0, -0.6], ArmR=[-0.9, 0, 0.1])),
                 (0.8, lie(LegL=[0.4, 0, 0], LegR=[-0.4, 0, 0], ArmL=[-2.6, 0, 0], ArmR=[-0.9, 0, 0.1]))])
    thrust = clip([(0, pose(ArmR=[-0.4, 0, 0.1])), (0.2, pose(ArmR=[-0.2, 0, 0.1], Body=[0, 0.25, 0])),
                   (0.35, pose(ArmR=[-1.55, 0, 0], Body=[0.15, -0.35, 0])), (0.7, pose(ArmR=[-0.4, 0, 0.1]))], loop=False)
    tar = clip([(0, pose()), (0.25, pose(ArmL=[0, 0, -1.4], ArmR=[0, 0, 1.2], Body=[0, 0, 0.15])),
                (0.5, pose(ArmL=[0, 0, -1.2], ArmR=[0, 0, 1.0], Body=[0, 0, -0.15])), (1.0, pose())], loop=False)
    opened = clip([(0, pose(ShellL=[0, 1.35, 0], ShellR=[0, -1.35, 0], Head=[-0.2, 0, 0])),
                   (1.0, pose(ShellL=[0, 1.45, 0], ShellR=[0, -1.45, 0], Head=[-0.25, 0, 0]))])
    return {"tread": tread, "swim": swim, "thrust": thrust, "tar": tar, "open": opened}


def box_faces(u, v, w, h, d):
    """Pixel rectangles (x, y, w, h) of a cube's six faces on the sheet, vanilla box-UV layout."""
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "east": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "west": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


SIZES = {"torso": (14, 13, 7), "head": (8, 9, 8), "skin": (6, 14, 1), "leg": (5, 17, 5), "arm": (4, 15, 4),
         "shell": (4, 8, 1), "maw": (8, 7, 1), "tip": (2, 2, 5), "tar": (3, 3, 3), "shaft": (1, 1, 36)}


def textures():
    rng = np.random.default_rng(720)
    img = np.zeros((H, W, 4), np.uint8)
    glow = np.zeros((H, W, 4), np.uint8)
    def region(name):
        u, v = UV[name]
        w, h, d = SIZES[name]
        return u, v, 2 * (w + d), d + h
    def paint(name, rgb, jitter=10):
        u, v, w, h = region(name)
        n = rng.integers(-jitter, jitter + 1, (h, w, 1))
        img[v:v + h, u:u + w, :3] = np.clip(np.array(rgb)[None, None, :] + n, 0, 255)
        img[v:v + h, u:u + w, 3] = 255
    paint("torso", (18, 17, 16)); paint("leg", (18, 17, 16)); paint("arm", (20, 19, 18)); paint("head", (16, 16, 15))
    paint("tar", (8, 8, 8), 4); paint("shell", (64, 60, 52), 8); paint("maw", (72, 16, 18), 6)
    paint("skin", (122, 112, 88), 14); paint("shaft", (196, 186, 160), 10); paint("tip", (220, 212, 186), 8)
    # worn patches of rubbery grey-green hide, with spots that glow
    for name in ("torso", "leg", "arm"):
        u, v, w, h = region(name)
        for _ in range(w * h // 40):
            x, y = u + rng.integers(0, w), v + rng.integers(0, h)
            img[y, x, :3] = (52, 66, 58)
            if rng.random() < 0.5:
                img[y, x, :3] = (70, 200, 176)
                glow[y, x] = (40, 130, 115, 255)
    # teeth across the mouth's front
    fx, fy, fw, fh = box_faces(*UV["maw"], *SIZES["maw"])["front"]
    img[fy:fy + 2, fx:fx + fw:2, :3] = (220, 214, 190)
    img[fy + fh - 2:fy + fh, fx + 1:fx + fw:2, :3] = (220, 214, 190)
    # the two eyes: one on each shell plate's front (both plates share the sheet)
    fx, fy, fw, fh = box_faces(*UV["shell"], *SIZES["shell"])["front"]
    img[fy + 2:fy + 4, fx + 1:fx + 3, :3] = (230, 236, 196)
    glow[fy + 2:fy + 4, fx + 1:fx + 3] = (235, 245, 205, 255)
    dim = glow.copy()
    dim[..., :3] = (dim[..., :3] * 0.3).astype(np.uint8)
    return img, glow, dim


def egg():
    img = np.zeros((16, 16, 4), np.uint8)
    yy, xx = np.mgrid[0:16, 0:16]
    shell = ((xx - 7.5) / 5.5) ** 2 + ((yy - 8.5) / 7.0) ** 2 <= 1.0
    img[shell] = (20, 20, 19, 255)
    img[shell & ((xx * 3 + yy * 5) % 9 == 0)] = (70, 200, 176, 255)
    img[5:7, 5:7] = img[5:7, 9:11] = (235, 240, 205, 255)
    return img


def horn():
    """l7_air_horn: a red gas canister with a white flared horn on top."""
    img = np.zeros((16, 16, 4), np.uint8)
    img[7:15, 5:10] = (176, 36, 30, 255)
    img[7:15, 5] = (120, 24, 20, 255)
    img[9:11, 5:10] = (226, 222, 210, 255)
    img[5:7, 6:9] = (60, 60, 64, 255)
    for i, y in enumerate(range(1, 5)):
        img[y, 7 - i // 2: 9 + i, :] = (236, 234, 226, 255)
    img[1:5, 7, :3] = (180, 178, 170)
    return img


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8")


def main():
    spec = {"texture_atlas": {"width": W, "height": H}, "parts": rig(), "animations": anims()}
    write_json(ASSETS / "monsters/tiny_level7.json", spec)
    img, glow, dim = textures()
    tex = ASSETS / "textures/entity"
    Image.fromarray(img, mode="RGBA").save(tex / "tiny_level7.png")
    Image.fromarray(glow, mode="RGBA").save(tex / "tiny_level7_glow.png")
    Image.fromarray(dim, mode="RGBA").save(tex / "tiny_level7_glow_dim.png")
    name = "tiny_level7_spawn_egg"
    Image.fromarray(egg(), mode="RGBA").save(ASSETS / f"textures/item/monsters/{name}.png")
    write_json(ASSETS / f"models/item/monsters/{name}.json", {"parent": "minecraft:item/generated",
                                                              "textures": {"layer0": f"noclip_backrooms:item/monsters/{name}"}})
    write_json(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:item/monsters/{name}"}})
    Image.fromarray(horn(), mode="RGBA").save(ASSETS / "textures/item/l7_air_horn.png")
    write_json(ASSETS / "models/item/l7_air_horn.json", {"parent": "minecraft:item/handheld",
                                                         "textures": {"layer0": "noclip_backrooms:item/l7_air_horn"}})
    write_json(ASSETS / "items/l7_air_horn.json", {"model": {"type": "minecraft:model", "model": "noclip_backrooms:item/l7_air_horn"}})
    for c in spec["animations"].values():
        assert all(set(k["joints"]) == set(JOINTS) for k in c["keyframes"])
    for p in spec["parts"]:
        for c in p["cubes"]:
            u, v = c["uv_region"]
            w, h, d = c["size_mc"]
            assert u + 2 * (w + d) <= W and v + d + h <= H, p["name"]
    print("wrote tiny_level7 rig:", len(spec["parts"]), "joints")


if __name__ == "__main__":
    main()
