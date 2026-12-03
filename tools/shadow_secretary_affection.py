"""Shadow Secretary affection clips, posed procedurally (base clip + FK offsets + arm IK reach) and sampled straight
into shadow_secretary_anims.json. Nothing is written back to the .blend.

Run through tools/shadow_secretary_clips.py:
  blender -b art/monsters/shadow_secretary/shadow_secretary.blend --python tools/shadow_secretary_clips.py -- affection [preview DIR]

Blender space: she faces -Y, +Z up; the player stands D metres in front of her at (0, -D, 0).
The distances D must match ShadowSecretary.java (PAT_DISTANCE, CHEEK_DISTANCE, HUG_DISTANCE).
"""
import math
import os

import bpy
from mathutils import Euler, Matrix, Quaternion, Vector

PAT_D = 0.9
CHEEK_D = 0.95
HUG_D = 0.45
OWNED = ("head_pat", "cheek_touch", "gift_offer", "back_hug", "pickup_hold_pat", "carry_walk")

ARMS = {"R": "Forearm_R", "L": "Forearm_L"}
LOWER = {"Pelvis", "Thigh_L", "Shin_L", "Foot_L", "Toe_L", "Thigh_R", "Shin_R", "Foot_R", "Toe_R"}


def smooth(a):
    a = max(0.0, min(1.0, a))
    return a * a * (3.0 - 2.0 * a)


def lerp(a, b, t):
    return a + (b - a) * t


class Poser:
    def __init__(self, arm):
        self.arm = arm
        self.cache = {}
        self.targets, self.ik = {}, {}
        for bone in ARMS.values():
            t = bpy.data.objects.new("aff_t_" + bone, None)
            p = bpy.data.objects.new("aff_p_" + bone, None)
            bpy.context.scene.collection.objects.link(t)
            bpy.context.scene.collection.objects.link(p)
            c = arm.pose.bones[bone].constraints.new("IK")
            c.target, c.pole_target, c.chain_count, c.influence = t, p, 2, 0.0
            c.pole_angle = -math.pi / 2
            self.targets[bone], self.ik[bone] = (t, p), c

    def base(self, action, frame):
        key = (action, frame)
        if key not in self.cache:
            ad = self.arm.animation_data
            ad.action = bpy.data.actions[action]
            ad.action_slot = ad.action.slots[0]
            bpy.context.scene.frame_set(frame)
            self.cache[key] = {pb.name: pb.matrix_basis.copy() for pb in self.arm.pose.bones}
            self.cache[key]["Root"] = Matrix.Identity(4)  # no root motion, like the shipped clips
            ad.action = None
        return self.cache[key]

    def apply(self, st):
        """st: base (action, frame), upper (action, frame) or None, rot {bone: deg xyz},
        ik {bone: (target, pole, influence)}."""
        mats = self.base(*st["base"])
        upper = self.base(*st["upper"]) if st.get("upper") else None
        for pb in self.arm.pose.bones:
            m = (upper[pb.name] if upper and pb.name not in LOWER and pb.name != "Root" else mats[pb.name]).copy()
            r = st["rot"].get(pb.name)
            if r:
                m = m @ Euler([math.radians(x) for x in r]).to_matrix().to_4x4()
            pb.matrix_basis = m
        for bone, c in self.ik.items():
            spec = st["ik"].get(bone)
            if spec and spec[2] > 0.0:
                t, p = self.targets[bone]
                t.location, p.location, c.influence = spec[0], spec[1], spec[2]
            else:
                c.influence = 0.0
        bpy.context.view_layer.update()

    def cleanup(self):
        for bone, c in self.ik.items():
            self.arm.pose.bones[bone].constraints.remove(c)
        for t, p in self.targets.values():
            bpy.data.objects.remove(t)
            bpy.data.objects.remove(p)


def blend_state(keys, f):
    """keys: list of (frame, state) sorted; interpolates rot and ik with smoothstep."""
    if f <= keys[0][0]:
        a, b, t = keys[0][1], keys[0][1], 0.0
    elif f >= keys[-1][0]:
        a, b, t = keys[-1][1], keys[-1][1], 0.0
    else:
        i = max(k for k in range(len(keys)) if keys[k][0] <= f)
        (fa, a), (fb, b) = keys[i], keys[i + 1]
        t = smooth((f - fa) / (fb - fa))
    rot = {}
    for bone in set(a.get("rot", {})) | set(b.get("rot", {})):
        ra, rb = a.get("rot", {}).get(bone, (0, 0, 0)), b.get("rot", {}).get(bone, (0, 0, 0))
        rot[bone] = tuple(lerp(x, y, t) for x, y in zip(ra, rb))
    ik = {}
    for bone in set(a.get("ik", {})) | set(b.get("ik", {})):
        sa, sb = a.get("ik", {}).get(bone), b.get("ik", {}).get(bone)
        if sa is None and sb is None:
            continue
        ta, pa = (sa[0], sa[1]) if sa else (sb[0], sb[1])
        tb, pb = (sb[0], sb[1]) if sb else (sa[0], sa[1])
        wa, wb = (sa[2] if sa else 0.0), (sb[2] if sb else 0.0)
        ik[bone] = (Vector(ta).lerp(Vector(tb), t), Vector(pa).lerp(Vector(pb), t), lerp(wa, wb, t))
    return {"rot": rot, "ik": ik}


# ---------------------------------------------------------------- clip specs

def head_pat(poser):
    # Hand_R tilted so the palm lies flat on the head with fingers forward (at 0 the wrist hung and fingertips poked down)
    reach = {"Chest": (14, 0, 0), "Spine": (6, 0, 0), "Neck": (8, 0, 0), "Head": (16, 0, -12), "Hand_R": (30, 0, -35)}
    pole = (-0.95, 0.25, 1.7)

    def hand(z, y=-0.76):
        # -0.13: with the palm flat the wrist sits that much lower to rest on a 1.8 m player's head
        return {"Forearm_R": ((-0.05, y, z - 0.13), pole, 1.0)}

    keys = [
        (1, {}),
        (24, {"rot": dict(reach), "ik": hand(2.08, -0.66)}),
        (34, {"rot": dict(reach), "ik": hand(2.0)}),
    ]
    f = 34
    for z in (1.96, 2.0, 1.96, 2.0, 1.96, 1.99):
        f += 7
        keys.append((f, {"rot": dict(reach), "ik": hand(z)}))
    keys += [(f + 12, {"rot": dict(reach), "ik": hand(1.99)}),
             (f + 30, {"rot": {"Head": (4, 0, -6)}, "ik": {"Forearm_R": ((-0.25, -0.3, 1.7), pole, 0.0)}}),
             (f + 40, {})]
    return keys, ("01_idle_observe", None, None), False


def crouch_frame(down_end, up_start, up_end):
    """crouch_inspect: frames 1-37 go down, 37-61 hold, 61-84 rise; retimed to this clip."""
    def fn(f):
        if f <= down_end:
            return 1 + round(36 * (f - 1) / (down_end - 1))
        if up_start is None or f < up_start:
            return 37
        return min(84, 61 + round(23 * (f - up_start) / (up_end - up_start)))
    return fn


LOW = {"Chest": (14, 0, 0), "Spine": (6, 0, 0), "Neck": (2, 0, 0), "Head": (4, 0, 8)}


def cheek_touch(poser):
    rot = LOW
    pole = (0.0, -1.0, 0.8)  # with the -90 pole angle this drops the elbow down by her side (0.95,0.2,1.3 raised it to shoulder height)

    def hand(x, y, z, w=1.0):
        return {"Forearm_L": ((x, y, z), pole, w)}

    keys = [
        (1, {}),
        (30, {"rot": rot}),
        (40, {"rot": rot, "ik": hand(0.3, -0.55, 1.45, 1.0)}),
        (58, {"rot": dict(rot, Head=(4, 0, 14), Hand_L=(0, 0, 45)), "ik": hand(0.33, -0.7, 1.6)}),
        (72, {"rot": dict(rot, Head=(4, 0, 16), Hand_L=(0, 0, 50)), "ik": hand(0.32, -0.71, 1.55)}),
        (84, {"rot": dict(rot, Head=(4, 0, 14), Hand_L=(0, 0, 45)), "ik": hand(0.33, -0.7, 1.59)}),
        (100, {"rot": rot, "ik": hand(0.3, -0.45, 1.3, 0.0)}),
        (128, {}),
    ]
    return keys, ("04_crouch_inspect", crouch_frame(30, 100, 128), None), False


def gift_offer(poser):
    rot = dict(LOW, Chest=(18, 0, 0), Head=(12, 0, 6))
    held = dict(rot, Hand_R=(0, 0, -55), Hand_L=(0, 0, 55))  # fingers forward, palms cupped toward the player
    cup = {"Forearm_R": ((-0.1, -0.74, 1.12), (-0.9, 0.0, 1.0), 1.0),
           "Forearm_L": ((0.1, -0.74, 1.12), (0.9, 0.0, 1.0), 1.0)}
    keys = [
        (1, {}),
        (30, {"rot": rot}),
        (52, {"rot": held, "ik": cup}),
        (60, {"rot": held, "ik": cup}),
    ]
    return keys, ("04_crouch_inspect", crouch_frame(30, None, None), None), False


def back_hug(poser):
    def pose(breath):
        rot = {"Spine": (20, 0, 0), "Chest": (28 + breath, 0, 0), "Neck": (2, 0, 0), "Head": (14, 0, 6)}
        ik = {"Forearm_R": ((-0.22, -0.66, 1.3 + breath * 0.006), (-1.0, -0.1, 1.9), 1.0),
              "Forearm_L": ((0.22, -0.66, 1.28 + breath * 0.006), (1.0, -0.1, 1.9), 1.0)}
        return {"rot": rot, "ik": ik}
    keys = [(1, pose(0.0)), (37, pose(1.5)), (73, pose(0.0))]
    return keys, ("01_idle_observe", None, None), True


def pickup_hold_pat(poser):
    def pat(a):
        return {"rot": {"Hand_R": (0, 0, -28 * a), "Forearm_R": (0, 0, -10 * a)}}
    keys = [(1, pat(0)), (12, pat(1)), (18, pat(0)), (26, pat(1)), (32, pat(0)), (73, pat(0))]
    return keys, ("08_pickup_hold", None, None), True


def carry_walk(poser):
    return [(1, {}), (49, {})], ("05_walk_graceful", None, ("08_pickup_hold", 1)), True


CLIPS = {"head_pat": head_pat, "cheek_touch": cheek_touch, "gift_offer": gift_offer,
         "back_hug": back_hug, "pickup_hold_pat": pickup_hold_pat, "carry_walk": carry_walk}
PLAYER_D = {"head_pat": PAT_D, "cheek_touch": CHEEK_D, "gift_offer": 1.25, "back_hug": HUG_D}


def build(clips_mod, poser, name):
    keys, (base_action, frame_fn, upper), loop = CLIPS[name](poser)
    first, last = keys[0][0], keys[-1][0]
    base_len = int(bpy.data.actions[base_action].frame_range[1])
    names = clips_mod.bone_names()
    frames = list(range(first, last + 1, 3))
    if frames[-1] != last:
        frames.append(last)
    out = []
    for f in frames:
        st = blend_state(keys, f)
        bf = frame_fn(f) if frame_fn else 1 + (f - 1) % (base_len - 1)
        st["base"] = (base_action, bf)
        st["upper"] = upper
        poser.apply(st)
        h, q = sample_now(poser.arm, names)
        out.append({"t": round((f - first) / clips_mod.FPS, 4), "h": h, "q": q})
    return {"loop": loop, "length": round((last - first) / clips_mod.FPS, 4), "frames": out}, keys


def sample_now(arm, names):
    hs, qs = [], []
    for n in names:
        pb = arm.pose.bones[n]
        h = pb.head
        q = (pb.matrix @ pb.bone.matrix_local.inverted()).to_quaternion()
        hs.append([round(h.x, 5), round(h.z, 5), round(-h.y, 5)])
        qs.append([round(q.x, 5), round(q.z, 5), round(-q.y, 5), round(q.w, 5)])
    return hs, qs


def report(poser, name, f):
    pb = poser.arm.pose.bones
    P = lambda v: "(%.2f %.2f %.2f)" % tuple(v)
    print("POSE", name, f, "head", P(pb["Head"].head), "top", P(pb["Head"].tail), "pelvis", P(pb["Pelvis"].head),
          "wristR", P(pb["Hand_R"].head), "fingerR", P(pb["Hand_R"].tail),
          "wristL", P(pb["Hand_L"].head), "fingerL", P(pb["Hand_L"].tail),
          "kneeR", P(pb["Shin_R"].head), "footR", P(pb["Foot_R"].head))


def place(pl, d):
    import mathutils
    c = sum((mathutils.Vector(v) for v in pl.bound_box), mathutils.Vector()) / 8.0
    pl.location = (-c.x, -d - c.y, 0.0)  # the reference box mesh is not centred on its origin


def preview(poser, name, keys, outdir):
    scene = bpy.context.scene
    scene.render.engine = "BLENDER_WORKBENCH"
    scene.render.resolution_x = scene.render.resolution_y = 420
    player = bpy.data.objects["Ref_Player_1m8"]
    d = PLAYER_D.get(name)
    if d is None:
        player.hide_render = True
    else:
        player.hide_render = False
        place(player, d)
    for o in bpy.data.objects:
        if o.name.startswith("Ref_Door") or o.name.startswith("Ref_Block") or o.name == "ShadowSecretary_HighPoly":
            o.hide_render = True
    cam = bpy.data.objects["Camera"]
    picks = [keys[len(keys) // 2][0], keys[-2][0] if len(keys) > 2 else keys[-1][0]]
    _, (base_action, frame_fn, upper), _ = CLIPS[name](poser)
    for f in picks:
        st = blend_state(keys, f)
        st["base"], st["upper"] = (base_action, frame_fn(f) if frame_fn else 1), upper
        poser.apply(st)
        report(poser, name, f)
        for view, loc, rot in (("side", (4.4, -0.45, 1.5), (90, 0, 90)), ("front", (2.6, -3.6, 1.9), (82, 0, 36))):
            cam.location, cam.rotation_euler = loc, Euler([math.radians(x) for x in rot])
            scene.render.filepath = os.path.join(outdir, "%s_%03d_%s.png" % (name, f, view))
            bpy.ops.render.render(write_still=True)


def run(clips_mod, args):
    import json
    arm = clips_mod.rig()
    poser = Poser(arm)
    data = json.load(open(clips_mod.ANIMS, encoding="utf-8"))
    built = {}
    for name in OWNED:
        clip, keys = build(clips_mod, poser, name)
        data["clips"][name] = clip
        built[name] = keys
        for f, _ in keys:
            st = blend_state(keys, f)
            _, (ba, fn, up), _ = CLIPS[name](poser)
            st["base"], st["upper"] = (ba, fn(f) if fn else 1), up
            poser.apply(st)
            report(poser, name, f)
    if args and args[0] == "preview":
        outdir = args[1]
        os.makedirs(outdir, exist_ok=True)
        for name in OWNED:
            if name in PLAYER_D:
                preview(poser, name, built[name], outdir)
    poser.cleanup()
    with open(clips_mod.ANIMS, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, separators=(",", ":"))
    print("WROTE", clips_mod.ANIMS, sorted(data["clips"]))
