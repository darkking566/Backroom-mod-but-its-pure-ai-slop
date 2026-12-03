"""Shadow Secretary: export skeletal clips from the .blend into shadow_secretary_anims.json.

Run in a background Blender (never the user's open one):
  blender -b art/monsters/shadow_secretary/shadow_secretary.blend --python tools/shadow_secretary_clips.py -- verify
  blender -b ... --python tools/shadow_secretary_clips.py -- affection   # builds + appends the affection clips

Format (matches ShadowSecretaryMesh): MC (x, y, z) = Blender (x, z, -y); per bone `h` = posed head in armature
space, `q` = rotation of (posed matrix @ rest matrix^-1) with the vector part remapped the same way.
Only the clip names this script owns are replaced; the other clips in the JSON are left untouched.
"""
import json
import math
import os
import struct
import sys

import bpy
from mathutils import Euler, Matrix, Quaternion, Vector

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src/main/resources/assets/noclip_backrooms/monsters")
MESH = os.path.join(RES, "shadow_secretary_mesh.bin")
ANIMS = os.path.join(RES, "shadow_secretary_anims.json")
FPS = 24
STEP = 4


def bone_names():
    with open(MESH, "rb") as f:
        data = f.read()
    assert data[:4] == b"SSKM"
    (count,) = struct.unpack(">i", data[8:12])
    names, o = [], 12
    for _ in range(count):
        (n,) = struct.unpack(">H", data[o:o + 2]); o += 2
        names.append(data[o:o + n].decode()); o += n + 12
    return names


def rig():
    arm = bpy.data.objects["ShadowSecretary_Rig"]
    assert arm.matrix_world == Matrix.Identity(4), "armature transform must be identity"
    # the saved .blend has an un-keyed Root offset left over from editing; the shipped clips assume Root at rest
    arm.pose.bones["Root"].matrix_basis.identity()
    return arm


def set_action(arm, action):
    ad = arm.animation_data or arm.animation_data_create()
    ad.action = action
    if hasattr(ad, "action_slot") and action.slots:
        ad.action_slot = action.slots[0]


def sample(arm, names, frame):
    bpy.context.scene.frame_set(int(frame))
    arm.pose.bones["Root"].matrix_basis.identity()  # shipped clips carry no root motion
    bpy.context.view_layer.update()
    hs, qs = [], []
    for n in names:
        pb = arm.pose.bones[n]
        h = pb.head
        q = (pb.matrix @ pb.bone.matrix_local.inverted()).to_quaternion()
        hs.append([round(h.x, 5), round(h.z, 5), round(-h.y, 5)])
        qs.append([round(q.x, 5), round(q.z, 5), round(-q.y, 5), round(q.w, 5)])
    return hs, qs


def export_action(arm, names, action, loop, step=STEP):
    set_action(arm, action)
    start, end = (int(x) for x in action.frame_range)
    frames = list(range(start, end + 1, step))
    if frames[-1] != end:
        frames.append(end)
    out = []
    for f in frames:
        h, q = sample(arm, names, f)
        out.append({"t": round((f - start) / FPS, 4), "h": h, "q": q})
    return {"loop": loop, "length": round((end - start) / FPS, 4), "frames": out}


def verify():
    arm, names = rig(), bone_names()
    shipped = json.load(open(ANIMS, encoding="utf-8"))["clips"]
    for action in bpy.data.actions:
        key = action.name.split("_", 1)[1]
        if key not in shipped:
            print("VERIFY skip", action.name); continue
        n = len(shipped[key]["frames"])
        span = int(action.frame_range[1] - action.frame_range[0])
        step = next((s for s in range(1, 9) if len(range(0, span + 1, s)) + (span % s != 0) == n), STEP)
        mine = export_action(arm, names, action, shipped[key]["loop"], step)
        a, b = mine["frames"], shipped[key]["frames"]
        worst, where = 0.0, None
        if len(a) != len(b):
            print("VERIFY", key, "frame count", len(a), "vs", len(b)); continue
        for fa, fb in zip(a, b):
            worst = max(worst, abs(fa["t"] - fb["t"]))
            for k in ("h", "q"):
                for va, vb in zip(fa[k], fb[k]):
                    sgn = 1.0
                    if k == "q" and sum(x * y for x, y in zip(va, vb)) < 0: sgn = -1.0
                    dd = max(abs(x * sgn - y) for x, y in zip(va, vb))
                    if dd > 0.01 and dd >= worst:
                        where = (k, names[fa[k].index(va)], fa["t"], va, vb)
                    worst = max(worst, dd)
        print("VERIFY", key, "len", mine["length"], shipped[key]["length"], "max diff %.5f" % worst, where or "")


if __name__ == "__main__":
    argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    mode = argv[0] if argv else "verify"
    if mode == "verify":
        arm = rig()
        for pb in arm.pose.bones:
            if pb.constraints or pb.rotation_mode != "QUATERNION":
                print("BONEINFO", pb.name, pb.rotation_mode, [c.type for c in pb.constraints])
        verify()
    else:
        import importlib.util
        spec = importlib.util.spec_from_file_location("aff", os.path.join(ROOT, "tools/shadow_secretary_affection.py"))
        mod = importlib.util.module_from_spec(spec); spec.loader.exec_module(mod)
        mod.run(sys.modules[__name__], argv[1:])
