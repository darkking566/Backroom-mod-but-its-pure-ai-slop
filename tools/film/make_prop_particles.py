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


def sheets():
    """Gemini's 3D blocks (chests, stations, furniture) paint several materials on one sheet, 4 x 4 cells of 16 UV
    units / 4. Their particle was the whole sheet, so crumbs came out as bits of every material at once (wood, metal, a
    glowing screen...). The particle becomes the cell the model's faces cover most, which is the block's body."""
    OUT.mkdir(parents=True, exist_ok=True)
    done = 0
    for model in sorted((ASSETS / "models/block").rglob("*.json")):
        data = json.loads(model.read_text(encoding="utf8"))
        tex = data.get("textures", {})
        particle = tex.get("particle", "")
        sheet = particle
        if particle.startswith("noclip_backrooms:block/prop_particle/sheet_"):
            sheet = "noclip_backrooms:block/crafting3d/" + particle.rsplit("sheet_", 1)[1]
        if not sheet.startswith("noclip_backrooms:block/crafting3d/"):
            continue
        sheet_path = ASSETS / "textures" / (sheet.split(":", 1)[1] + ".png")
        if not sheet_path.exists():
            continue
        names = {"#" + k for k, v in tex.items() if v == sheet}
        # Weighted by each part's volume, so the chest's body wins over its many thin brass trims.
        area = {}
        for element in data.get("elements", []):
            cells = {}
            for face in element.get("faces", {}).values():
                if face.get("texture") not in names or "uv" not in face:
                    continue
                u0, v0, u1, v1 = face["uv"]
                cell = (int(min(u0, u1) // 4), int(min(v0, v1) // 4))
                cells[cell] = cells.get(cell, 0) + 1
            if not cells:
                continue
            f, t = element["from"], element["to"]
            volume = abs(t[0] - f[0]) * abs(t[1] - f[1]) * abs(t[2] - f[2])
            cell = max(cells, key=cells.get)
            area[cell] = area.get(cell, 0) + volume
        if not area:
            continue
        cu, cv = max(area, key=area.get)
        sheet = Image.open(sheet_path).convert("RGBA")
        w, h = sheet.size
        cw, ch = w // 4, h // 4
        crop = sheet.crop((cu * cw, cv * ch, (cu + 1) * cw, (cv + 1) * ch))
        name = "sheet_" + sheet_path.stem
        crop.resize((16, 16), Image.BOX).convert("RGB").save(OUT / f"{name}.png")
        # Only the particle line changes; the rest of the file keeps its layout.
        text = model.read_text(encoding="utf8")
        old_line = f'"particle": "{particle}"'
        assert text.count(old_line) == 1, model
        model.write_text(text.replace(old_line, f'"particle": "noclip_backrooms:block/prop_particle/{name}"'), encoding="utf8")
        done += 1
    print(f"{done} sheet-textured models given a single-material particle")


if __name__ == "__main__":
    run()
    sheets()
