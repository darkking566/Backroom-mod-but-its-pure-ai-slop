"""The Level 5 Housekeeping outpost sign: the Base Gamma plate re-lettered and set in hotel wood panel.

    py -I tools/make_level5_meg_sign.py
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

BLOCKS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/noclip_backrooms/textures/block"
PLATE = (16, 24, 112, 104)

for suffix in ("", "_n", "_s"):
    out = Image.open(BLOCKS / f"level5/hotel_wood_panel{suffix}.png").convert("RGBA").resize((128, 128))
    sign = Image.open(BLOCKS / f"level3/meg_sign{suffix}.png").convert("RGBA")
    out.paste(sign.crop(PLATE), PLATE[:2])
    if not suffix:
        draw = ImageDraw.Draw(out)
        draw.rectangle((18, 82, 109, 101), fill=sign.getpixel((22, 40)))
        draw.text((64, 92), "HOUSEKEEPING", font=ImageFont.truetype("arialbd.ttf", 12), fill=(232, 214, 120), anchor="mm")
    out.save(BLOCKS / f"level5/hotel_meg_sign{suffix}.png", optimize=True)
