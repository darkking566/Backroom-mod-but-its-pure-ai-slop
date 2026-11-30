"""The reality anchor cores (core/anchor/AnchorCores): three item icons drawn here (16x16, our own), the pedestal's block
state and models (vanilla deepslate, lodestone and froglight textures, so no level's texture atlas needs them), the
items' definitions, and the names and lines in both language files (added only where missing).

Run: py -I tools/make_anchor_cores.py   (safe to run again)
"""
import json
import math
import time
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
NS = "noclip_backrooms"

# id, pedestal glow texture, icon colours (core light, core dark, glow)
CORES = [
    ("anchor_core_zenith", "minecraft:block/pearlescent_froglight_side", (236, 226, 255), (120, 104, 196), (190, 170, 255)),
    ("anchor_core_garage", "minecraft:block/ochre_froglight_side", (255, 236, 160), (196, 128, 40), (255, 200, 90)),
    ("anchor_core_tunnels", "minecraft:block/shroomlight", (255, 196, 150), (180, 60, 30), (255, 120, 70)),
]

LANG = {
    "block.noclip_backrooms.anchor_pedestal": ("核心台座", "Core Pedestal"),
    "item.noclip_backrooms.anchor_core_zenith": ("現實錨定核心（天頂站）", "Reality Anchor Core (Zenith Station)"),
    "item.noclip_backrooms.anchor_core_garage": ("現實錨定核心（停車場）", "Reality Anchor Core (Parking Garage)"),
    "item.noclip_backrooms.anchor_core_tunnels": ("現實錨定核心（維修通道）", "Reality Anchor Core (Maintenance Tunnels)"),
    "message.noclip_backrooms.anchor.hint.0.1": ("站的正中間，那顆不是星星的東西旁邊，有什麼在跟著你的心跳嗡嗡作響。",
                                                "In the very middle of the station, beside the thing that is not a star, something hums along with your heartbeat."),
    "message.noclip_backrooms.anchor.hint.1": ("遠處有什麼在低聲嗡鳴，像在叫你過去。在%1$s邊，比這裡更低的地方，大概 %2$s 步。",
                                              "Far off something hums low, as if calling you over. %1$s, somewhere lower than here, about %2$s steps."),
    "message.noclip_backrooms.anchor.hint.2": ("管子的悶響裡混著一個不屬於這裡的嗡鳴，從%1$s邊更深的地方傳來，大概 %2$s 步。",
                                              "Under the pipes' groaning there is a hum that does not belong here, from deeper down, %1$s, about %2$s steps."),
    "message.noclip_backrooms.anchor.taken": ("你拿起了現實錨定核心。四周的空氣突然變得很重。", "You lift the reality anchor core. The air around you turns heavy."),
    "message.noclip_backrooms.anchor.empty": ("台座是空的。", "The pedestal is empty."),
    "message.noclip_backrooms.anchor.calm": ("核心安靜下來了。", "The core falls quiet."),
    "message.noclip_backrooms.anchor.away": ("核心的嗡鳴遠去了。", "The core's hum fades behind you."),
    "message.noclip_backrooms.anchor.not_enough": ("門的另一邊在拉扯你身上的核心，但還不夠。（%s / %s）",
                                                  "Something beyond the door pulls at the cores you carry, but it is not enough. (%s / %s)"),
    "message.noclip_backrooms.anchor.ending": ("%s 帶著三顆現實錨定核心穿過了出口。裂縫闔上了。",
                                              "%s carried three reality anchor cores through the exit. The rift has closed."),
    "title.noclip_backrooms.anchor_alarm": ("警報", "ALARM"),
    "title.noclip_backrooms.anchor_alarm.subtitle": ("有人拿走了現實錨定核心", "Someone has taken a reality anchor core"),
    "bossbar.noclip_backrooms.anchor": ("核心不穩定：撐住 %s 秒", "The core is unstable: hold out %s s"),
    "ending.noclip_backrooms.anchor.title": ("回家了", "Home At Last"),
    "ending.noclip_backrooms.anchor.subtitle": ("三顆核心把裂縫縫了起來。門外是真正的陽光。",
                                                "Three cores stitched the rift shut. Outside the door is real sunlight."),
}


def write(path: Path, obj) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    text = json.dumps(obj, indent=2, ensure_ascii=False) + "\n"
    for attempt in range(5):
        try:
            path.write_text(text, encoding="utf-8")
            return
        except OSError:
            time.sleep(0.2 * (attempt + 1))
    path.write_text(text, encoding="utf-8")


def icon(light, dark, glow) -> Image.Image:
    """A faceted core in a thin dark cage, glowing at the middle."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    cx = cy = 7.5
    for y in range(16):
        for x in range(16):
            dx, dy = x - cx, y - cy
            d = abs(dx) + abs(dy) * 0.85  # a diamond, a little taller than wide
            r = math.hypot(dx, dy)
            if d <= 5.2:
                t = max(0.0, min(1.0, d / 5.2))
                # Lit from the upper left; brighter towards the middle.
                shade = 1.0 - t * 0.75 + (-dx - dy) * 0.03
                shade = max(0.0, min(1.0, shade))
                c = tuple(int(dark[i] + (light[i] - dark[i]) * shade) for i in range(3))
                # Facet lines.
                if abs(dx) < 0.6 or abs(dy) < 0.6:
                    c = tuple(min(255, int(v * 1.12)) for v in c)
                px[x, y] = c + (255,)
            elif d <= 6.4 and r <= 7.4:
                a = int(150 * (1 - (d - 5.2) / 1.2))
                px[x, y] = glow + (max(0, a),)
    # The cage: four dark brackets at the corners of the diamond.
    cage = (46, 44, 52, 255)
    for x, y in [(7, 1), (8, 1), (7, 14), (8, 14), (1, 7), (1, 8), (14, 7), (14, 8),
                 (6, 0), (9, 0), (6, 15), (9, 15), (0, 6), (0, 9), (15, 6), (15, 9)]:
        px[x, y] = cage
    return img


def pedestal_model(core_texture):
    textures = {
        "particle": "minecraft:block/polished_deepslate",
        "base": "minecraft:block/polished_deepslate",
        "column": "minecraft:block/deepslate_tiles",
        "top": "minecraft:block/lodestone_top",
        "side": "minecraft:block/lodestone_side",
    }
    elements = [
        {"from": [2, 0, 2], "to": [14, 2, 14], "faces": {f: {"texture": "#base"} for f in ("north", "south", "east", "west", "up", "down")}},
        {"from": [4, 2, 4], "to": [12, 9, 12], "faces": {f: {"texture": "#column"} for f in ("north", "south", "east", "west")}},
        {"from": [3, 9, 3], "to": [13, 11, 13], "faces": {**{f: {"texture": "#side"} for f in ("north", "south", "east", "west")},
                                                          "up": {"texture": "#top"}, "down": {"texture": "#base"}}},
    ]
    if core_texture:
        textures["core"] = core_texture
        elements.append({"from": [6, 12, 6], "to": [10, 16, 10], "shade": False,
                         "faces": {f: {"texture": "#core"} for f in ("north", "south", "east", "west", "up", "down")}})
    return {"parent": "minecraft:block/block", "textures": textures, "elements": elements}


def main() -> None:
    variants = {}
    write(ASSETS / "models/block/core/anchor_pedestal_empty.json", pedestal_model(None))
    for site, (cid, glow_texture, light, dark, glow) in enumerate(CORES):
        name = cid.replace("anchor_core_", "anchor_pedestal_")
        write(ASSETS / f"models/block/core/{name}.json", pedestal_model(glow_texture))
        variants[f"core=true,site={site}"] = {"model": f"{NS}:block/core/{name}"}
        variants[f"core=false,site={site}"] = {"model": f"{NS}:block/core/anchor_pedestal_empty"}
        path = ASSETS / f"textures/item/core/{cid}.png"
        path.parent.mkdir(parents=True, exist_ok=True)
        icon(light, dark, glow).save(path)
        write(ASSETS / f"models/item/core/{cid}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/core/{cid}"}})
        write(ASSETS / f"items/{cid}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/core/{cid}"}})
    write(ASSETS / "blockstates/anchor_pedestal.json", {"variants": variants})
    add_lang()
    print("anchor cores: 3 icons, pedestal models, items and language lines")


def add_lang() -> None:
    for file, which in (("zh_tw.json", 0), ("en_us.json", 1)):
        path = ASSETS / "lang" / file
        raw = path.read_bytes().decode("utf-8")
        have = json.loads(raw)
        new = {k: v[which] for k, v in LANG.items() if k not in have}
        if not new:
            continue
        nl = "\r\n" if "\r\n" in raw else "\n"
        body = raw.rstrip()
        assert body.endswith("}")
        body = body[:-1].rstrip()
        lines = [f"  {json.dumps(k, ensure_ascii=False)}: {json.dumps(v, ensure_ascii=False)}" for k, v in new.items()]
        text = body + "," + nl + ("," + nl).join(lines) + nl + "}" + nl
        json.loads(text)
        path.write_bytes(text.encode("utf-8"))


if __name__ == "__main__":
    main()
