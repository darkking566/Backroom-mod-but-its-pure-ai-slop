"""Sounds for the Entity 89 ant colony, from CC0 Freesound recordings (same pipeline as make_moth_audio.py).

Run: py -3 tools/make_ant_audio.py
"""
from make_moth_audio import ASSETS, ROOT, append_json, fetch, render

NEST, BANANA, SQUITCH, CRUNCH = 855325, 439592, 233343, 528962

# event: (layers [(source, start s, pitch)], length s, loudness gain dB)
SOUNDS = {
    "ambient": ([(NEST, 12.0, 1.0)], 2.5, -12),
    "swarm": ([(NEST, 40.0, 1.5), (NEST, 75.0, 1.9)], 1.4, -4),
    "bite": ([(CRUNCH, 0.0, 1.8)], 0.3, -8),
    "hurt": ([(SQUITCH, 0.0, 1.2)], 0.3, -4),
    "death": ([(BANANA, 2.0, 1.3), (NEST, 90.0, 1.7)], 1.2, -4),
}


def credits(used):
    path = ROOT / "CREDITS.md"
    text = path.read_bytes().decode("utf8")
    if "Entity 89 ant colony" in text:
        return
    nl = "\r\n" if "\r\n" in text else "\n"
    lines = ["", "## Entity 89 ant colony", "",
             "Creature concept: [Entity 89 蚂蚁](https://backrooms-wiki-cn.wikidot.com/trimmed:entity-89), by ratscrapz,",
             "Chinese translation by LandOfTheDead, CC BY-SA 3.0. Model, texture and behaviour are our own adaptation;",
             "no images from the page are used.", "",
             "All files in `sounds/monsters/ant_colony/` are cut and re-pitched from these **CC0 1.0** recordings on",
             "Freesound.org (`tools/make_ant_audio.py`):", ""]
    for sid in sorted(used):
        meta = fetch(sid)[1]
        lines.append(f"- \"{meta['title']}\" by {meta['author']}: {meta['url']}")
    path.write_bytes((text.rstrip() + nl + nl.join(lines) + nl).encode("utf8"))


def main():
    entries, used = {}, set()
    for event, (layers, length, gain) in SOUNDS.items():
        render(layers, length, gain, ASSETS / f"sounds/monsters/ant_colony/{event}.ogg")
        used |= {layer[0] for layer in layers}
        entries[f"ant_colony.{event}"] = {
            "subtitle": f"subtitles.noclip_backrooms.ant_colony.{event}",
            "sounds": [{"name": f"noclip_backrooms:monsters/ant_colony/{event}", "attenuation_distance": 10}],
        }
    append_json(ASSETS / "sounds.json", entries)
    credits(used)
    for sid in sorted(used):
        meta = fetch(sid)[1]
        print(f"  {sid} {meta['title']} / {meta['author']} / {meta['bytes'] // 1024} KB")


if __name__ == "__main__":
    main()
