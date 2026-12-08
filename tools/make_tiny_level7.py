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
# Every cube gets its own patch of the sheet (packed below), painted by its material.
JOINTS = ["Body", "Head", "Jaw", "ShellL", "ShellR", "ArmL", "ForearmL", "ArmR", "ForearmR", "Spear",
          "LegL", "ShinL", "LegR", "ShinR", "Skin"]
_cubes = []


def cube(origin, size, mat):
    c = {"origin_mc": origin, "size_mc": size, "uv_region": None, "_mat": mat}
    _cubes.append(c)
    return c


def part(name, parent, pivot, cubes):
    return {"name": name, "parent": parent, "pivot_mc": pivot, "rest_rot_rad_mc": [0, 0, 0], "cubes": cubes}


def limb_side(s):
    """s = +1 for the left side (+x), -1 for the right."""
    arm = "ArmL" if s > 0 else "ArmR"
    fore = "ForearmL" if s > 0 else "ForearmR"
    leg = "LegL" if s > 0 else "LegR"
    shin = "ShinL" if s > 0 else "ShinR"
    claws = [cube([-1.6 + k * 1.1, 13.5, -0.4], [0.6, 2.5, 0.6], "claw") for k in range(3)]
    return [
        # long gaunt arms: tarred upper arm, bare hide forearm, a webbed hand with three hooked claws
        part(arm, "Body", [6.5 * s, -12, 0], [cube([-1.5, -1, -1.5], [3, 10, 3], "tar"),
                                              cube([-2, -1.5, -2], [4, 3, 4], "tar")]),
        part(fore, arm, [0, 9, 0], [cube([-1.25, 0, -1.25], [2.5, 9, 2.5], "hide"),
                                    cube([-2, 9, -0.5], [4, 4.5, 1], "web")] + claws),
        # legs: tarred thigh, lean shin, a long flat webbed foot with a fin along it
        part(leg, "Body", [2.6 * s, 0, 0], [cube([-2, 0, -2], [4, 9, 4], "tar")]),
        part(shin, leg, [0, 9, 0], [cube([-1.5, 0, -1.5], [3, 7, 3], "hide"),
                                    cube([-2, 7, -6], [4, 1, 7.5], "web"), cube([-0.5, 5.5, 0.5], [1, 2, 2.5], "fin")]),
    ]


def rig():
    _cubes.clear()
    parts = [
        part("Body", "root", [0, 7, 0], [
            cube([-4.5, -3, -2.5], [9, 3, 5], "tar"),            # pelvis
            cube([-3.5, -8, -2.5], [7, 5, 5], "hide"),           # pinched waist, tar worn off
            cube([-5.5, -13, -3.5], [11, 6, 7], "tar"),          # ribcage
            cube([-7, -13.5, -3], [14, 3, 6], "tar"),            # hunched shoulders
            cube([-0.5, -14.5, 2.5], [1, 11, 3], "fin"),         # ragged dorsal fin down the spine
            cube([2.5, -6, -3.2], [2, 3, 1], "tarlump"), cube([-5, -11, -4.2], [3, 2, 1], "tarlump"),
        ]),
        part("Head", "Body", [0, -13, -1.5], [
            cube([-2, -2.5, -2], [4, 3, 4], "hide"),             # neck
            cube([-3.5, -8.5, -3.5], [7, 6, 8], "tar"),          # long low skull
            cube([-0.5, -10, -2], [1, 2, 7], "fin"),             # crest
            cube([-3, -7.5, -4.4], [6, 5, 1], "maw"),            # mouth, hidden behind the shell
        ]),
        part("Jaw", "Head", [0, -3, -1], [cube([-3, 0, -3.8], [6, 1.5, 4.5], "jaw")]),
        # the hard shell face in two plates that meet in a beak; each opens on its outer hinge
        part("ShellL", "Head", [3.5, -5.5, -4], [cube([-3.5, -3.5, -1.5], [3.5, 7, 1.5], "shell"),
                                                cube([-2, -1.5, -2.5], [2, 4, 1], "shell")]),
        part("ShellR", "Head", [-3.5, -5.5, -4], [cube([0, -3.5, -1.5], [3.5, 7, 1.5], "shell"),
                                                 cube([0, -1.5, -2.5], [2, 4, 1], "shell")]),
    ]
    left, right = limb_side(1), limb_side(-1)
    parts += left + right
    parts.insert(parts.index(right[1]) + 1, part("Spear", "ForearmR", [0, 11, 0], [
        cube([-0.5, -0.5, -22], [1, 1, 38], "bone"),            # shaft of one long bone
        cube([-0.75, -0.75, -23.5], [1.5, 1.5, 2.5], "sinew"),  # sinew binding
        cube([-1, -0.25, -29], [2, 0.5, 5.5], "tooth"),         # a flat tooth blade
        cube([-1.6, -0.25, -24.5], [3.2, 0.5, 1], "tooth"),     # barbs
        cube([-0.75, -0.75, 15.5], [1.5, 1.5, 1.5], "sinew"),   # butt knot
    ]))
    parts.append(part("Skin", "Body", [0, -13, 3.5], [
        cube([-3.5, -1, 0], [7, 3, 2.5], "fishhead"),            # the dried fish's head, tied over the shoulder
        cube([-4, 2, 0.5], [8, 14, 1], "fishskin"),
        cube([-5, 16, 0.5], [10, 3, 1], "fishfin"),              # its tail fin, hanging past the hips
    ]))
    return parts


def pack():
    """Shelf-pack every cube's box-UV patch onto the sheet."""
    x = y = row = 0
    for c in sorted(_cubes, key=lambda c: -(_dims(c)[2] + _dims(c)[1])):
        w, h, d = _dims(c)
        pw, ph = 2 * (w + d), d + h
        if x + pw > W:
            x, y, row = 0, y + row, 0
        c["uv_region"] = [x, y]
        x, row = x + pw, max(row, ph)
    assert y + row <= H, f"sheet too small: {y + row}"


def _dims(c):
    return tuple(int(-(-v // 1)) for v in c["size_mc"])


BASE = {"Body": [0.3, 0, 0], "Head": [-0.35, 0, 0], "Spear": [1.45, 0, 0], "ArmL": [-0.25, 0, -0.25],
        "ArmR": [-0.45, 0, 0.2], "ForearmL": [-0.45, 0, 0], "ForearmR": [-0.7, 0, 0], "LegL": [-0.3, 0, 0],
        "LegR": [-0.3, 0, 0], "ShinL": [0.45, 0, 0], "ShinR": [0.45, 0, 0], "Skin": [0.15, 0, 0]}


def pose(**rot):
    return {j: {"rot_rad_mc": list(rot.get(j, BASE.get(j, [0, 0, 0])))} for j in JOINTS}


def clip(frames, loop=True):
    return {"loop": loop, "keyframes": [{"time_sec": t, "joints": j} for t, j in frames]}


def anims():
    def tr(k):  # treading water: legs kick out of phase, the free arm sculls, the cape drifts
        return pose(LegL=[-0.3 - 0.35 * k, 0, 0], ShinL=[0.45 + 0.35 * k, 0, 0], LegR=[-0.3 + 0.35 * k, 0, 0],
                    ShinR=[0.45 - 0.35 * k, 0, 0], ArmL=[-0.25, 0, -0.25 - 0.2 * k], ForearmL=[-0.45 - 0.25 * k, 0, 0],
                    Body=[0.3 + 0.04 * k, 0, 0], Skin=[0.15 + 0.12 * k, 0, 0.05 * k])
    tread = clip([(0, tr(1)), (1.0, tr(-1)), (2.0, tr(1))])

    def sw(k):  # swimming flat out: legs and webbed feet whip, arms swept back along the body, spear held forward
        return pose(Body=[1.35, 0, 0.06 * k], Head=[-1.15, 0, 0], LegL=[0.45 * k, 0, 0], ShinL=[0.3 + 0.3 * k, 0, 0],
                    LegR=[-0.45 * k, 0, 0], ShinR=[0.3 - 0.3 * k, 0, 0], ArmL=[0.3, 0, -0.15], ForearmL=[0.1, 0, 0],
                    ArmR=[-2.4, 0, 0.1], ForearmR=[-0.2, 0, 0], Skin=[0.9, 0, 0.1 * k])
    swim = clip([(0, sw(1)), (0.4, sw(-1)), (0.8, sw(1))])
    thrust = clip([(0, pose()), (0.2, pose(ArmR=[0.15, 0, 0.2], ForearmR=[-1.2, 0, 0], Body=[0.3, 0.3, 0])),
                   (0.35, pose(ArmR=[-1.55, 0, 0], ForearmR=[0, 0, 0], Body=[0.45, -0.35, 0])), (0.7, pose())], loop=False)
    tar = clip([(0, pose()), (0.25, pose(ArmL=[0, 0, -1.4], ArmR=[0, 0, 1.2], ForearmL=[-0.3, 0, 0], Body=[0.3, 0, 0.15])),
                (0.5, pose(ArmL=[0, 0, -1.2], ArmR=[0, 0, 1.0], ForearmR=[-0.3, 0, 0], Body=[0.3, 0, -0.15])), (1.0, pose())],
               loop=False)
    opened = clip([(0, pose(ShellL=[0, -1.35, 0], ShellR=[0, 1.35, 0], Head=[-0.55, 0, 0], Jaw=[0.55, 0, 0])),
                   (1.0, pose(ShellL=[0, -1.45, 0], ShellR=[0, 1.45, 0], Head=[-0.6, 0, 0], Jaw=[0.65, 0, 0]))])
    return {"tread": tread, "swim": swim, "thrust": thrust, "tar": tar, "open": opened}


def box_faces(u, v, w, h, d):
    """Pixel rectangles (x, y, w, h) of a cube's six faces on the sheet, vanilla box-UV layout."""
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "east": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "west": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


MATS = {"tar": ((14, 14, 13), 5), "tarlump": ((7, 7, 7), 3), "hide": ((50, 62, 55), 9), "web": ((60, 70, 62), 8),
        "fin": ((38, 46, 44), 7), "claw": ((40, 34, 28), 6), "shell": ((92, 86, 72), 10), "maw": ((74, 14, 18), 7),
        "jaw": ((56, 50, 44), 8), "bone": ((190, 180, 152), 10), "tooth": ((222, 214, 188), 8), "sinew": ((70, 50, 40), 6),
        "fishhead": ((118, 108, 82), 12), "fishskin": ((128, 118, 90), 14), "fishfin": ((104, 96, 76), 10)}


def textures():
    rng = np.random.default_rng(720)
    img = np.zeros((H, W, 4), np.uint8)
    glow = np.zeros((H, W, 4), np.uint8)
    for c in _cubes:
        u, v = c["uv_region"]
        w, h, d = _dims(c)
        pw, ph = 2 * (w + d), d + h
        rgb, jit = MATS[c["_mat"]]
        n = rng.integers(-jit, jit + 1, (ph, pw, 1))
        patch = np.clip(np.array(rgb)[None, None, :] + n, 0, 255).astype(np.int32)
        yy, xx = np.mgrid[0:ph, 0:pw]
        mat = c["_mat"]
        if mat == "tar":  # wet sheen streaks running down, and worn holes showing glowing hide
            patch += ((xx * 7 + yy // 3) % 11 == 0)[..., None] * 18
            for _ in range(pw * ph // 45):
                x0, y0 = rng.integers(0, pw), rng.integers(0, ph)
                patch[y0, x0] = (52, 66, 58)
                if rng.random() < 0.45:
                    patch[y0, x0] = (70, 200, 176)
                    glow[v + y0, u + x0] = (40, 130, 115, 255)
        if mat in ("hide", "web"):  # rubbery mottling, tar dribbling down, glow spots in rows
            patch -= ((yy * 3 + xx * 5) % 13 < 3)[..., None] * 10
            drip = rng.random(pw) < 0.3
            patch[:, drip] = np.where(yy[:, drip, None] < rng.integers(1, ph + 1, drip.sum())[None, :, None] * 0.6, (16, 16, 15), patch[:, drip])
            for x0 in range(1, pw, 3):
                y0 = int(rng.integers(0, ph))
                if rng.random() < 0.5:
                    patch[y0, x0] = (90, 230, 200)
                    glow[v + y0, u + x0] = (50, 150, 130, 255)
        if mat == "shell":  # ridged growth lines
            patch -= ((yy % 3) == 0)[..., None] * 14
        if mat in ("fishskin", "fishhead", "fishfin"):  # faded scales, cracked and torn
            patch += (((xx + (yy // 2) % 2) % 2 == 0) & (yy % 2 == 0))[..., None] * 14
            patch -= (rng.random((ph, pw)) < 0.06)[..., None] * 40
        if mat == "fishfin":
            patch -= ((xx % 2) == 0)[..., None] * 16
        if mat == "bone":
            patch -= ((rng.random((ph, pw)) < 0.08))[..., None] * 30
        img[v:v + ph, u:u + pw, :3] = np.clip(patch, 0, 255)
        img[v:v + ph, u:u + pw, 3] = 255
        f = box_faces(u, v, w, h, d)
        if mat == "maw":  # two rows of needle teeth
            fx, fy, fw, fh = f["front"]
            img[fy:fy + 2, fx:fx + fw:2, :3] = (226, 220, 196)
            img[fy + fh - 1:fy + fh, fx + 1:fx + fw:2, :3] = (226, 220, 196)
        if mat == "jaw":
            fx, fy, fw, fh = f["top"]
            img[fy + fh - 2:fy + fh, fx:fx + fw:2, :3] = (226, 220, 196)
        if mat == "fishhead":  # a dull dead eye on each side
            for side in ("east", "west"):
                fx, fy, fw, fh = f[side]
                img[fy + 1, fx + 1, :3] = (190, 186, 150)
    # the eyes: a slit on the big plate of each shell half, by the beak (the plates are the first shell cube of each)
    shells = [c for c in _cubes if c["_mat"] == "shell" and c["size_mc"][1] == 7]
    for c, inner in zip(shells, ("left", "right")):
        fx, fy, fw, fh = box_faces(*c["uv_region"], *_dims(c))["front"]
        ex = fx if inner == "left" else fx + fw - 3
        img[fy + 2, ex:ex + 3, :3] = (230, 236, 196)
        glow[fy + 2, ex:ex + 3] = (235, 245, 205, 255)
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
    parts = rig()
    pack()
    img, glow, dim = textures()
    for c in _cubes:
        del c["_mat"]
    spec = {"texture_atlas": {"width": W, "height": H}, "parts": parts, "animations": anims()}
    write_json(ASSETS / "monsters/tiny_level7.json", spec)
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
