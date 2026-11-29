"""Break particles for the Blender props (film_, inst_, town_).

Those blocks draw nothing themselves (their mesh comes from the block entity); their block model only names the
texture the break particles use. Particles can only come from the block atlas, and the props' icons live in the item
atlas, so pointing the particle at an icon gave purple-black crumbs. This writes a small 16 px texture per prop into
textures/block/prop_particle/ (a shared folder, kept on every level by core.look.LevelAtlas): the icon's colours, with
the transparent background filled by the icon's average colour, and points the model's particle at it.

Run: py -I tools/film/make_prop_particles.py   (make_film_data.py and make_institute_data.py call it too)
"""
import json
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
SETS = ("film", "institute", "town")
OUT = ASSETS / "textures/block/prop_particle"


def particle(icon: Path, out: Path):
    image = Image.open(icon).convert("RGBA")
    pixels = [p for p in image.getdata() if p[3] > 128]
    if pixels:
        mean = tuple(sum(p[i] for p in pixels) // len(pixels) for i in range(3)) + (255,)
    else:
        mean = (110, 100, 90, 255)
    base = Image.new("RGBA", image.size, mean)
    base.alpha_composite(image)
    # Crop to what the icon actually shows, so the crumbs are the prop's colours rather than the fill.
    box = image.getchannel("A").getbbox() or (0, 0) + image.size
    base.crop(box).resize((16, 16), Image.BOX).convert("RGB").save(out)


def run(sets=SETS):
    OUT.mkdir(parents=True, exist_ok=True)
    done = 0
    for name in sets:
        for model in sorted((ASSETS / "models/block" / name).glob("*.json")):
            pid = model.stem
            icon = ASSETS / "textures/item" / name / f"{pid}.png"
            if not icon.exists():
                print(f"no icon for {name}/{pid}", file=sys.stderr)
                continue
            particle(icon, OUT / f"{pid}.png")
            data = json.loads(model.read_text(encoding="utf8"))
            data.setdefault("textures", {})["particle"] = f"noclip_backrooms:block/prop_particle/{pid}"
            model.write_text(json.dumps(data, indent=2) + "\n", encoding="utf8")
            done += 1
    print(f"{done} prop particle textures written to {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    run()
