#!/usr/bin/env python3
"""Generate all Level 13_fd ("The Illusion Greenhouse") 128/64 labPBR textures,
blockstates, block/item models, item icons, Plan C mirage vista textures, and
Greenhouse Phyllodoce entity textures.

Strictly uses CC0 textures from tools/.cache/ambientcg/ plus procedural synthesis.
Never copies any wiki image. Safely re-runnable without touching shared config files.

Usage:
    python tools/make_level13_fd_assets.py
"""
from __future__ import annotations

import json
import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
CACHE = ROOT / "tools/.cache/ambientcg"
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
LOOT_DIR = ROOT / "src/main/resources/data/noclip_backrooms/loot_table/blocks"
BLOCKS_JAVA = ROOT / "src/main/java/dev/noclip/backrooms/level13_fd/Level13FdBlocks.java"
REAL_TEX = ROOT / "src/main/resources/resourcepacks/realistic/assets/noclip_backrooms/textures/block/level13_fd"
STD_TEX = ASSETS / "textures/block/level13_fd"
ITEM_TEX = ASSETS / "textures/item"
ENTITY_TEX = ASSETS / "textures/entity/level13_fd"
ENTITY_ROOT = ASSETS / "textures/entity"
BLOCKSTATES = ASSETS / "blockstates"
MODELS_BLOCK = ASSETS / "models/block"
MODELS_ITEM = ASSETS / "models/item"
ITEMS = ASSETS / "items"

NS = "noclip_backrooms"
BLK = f"{NS}:block/level13_fd"
MOD = f"{NS}:block"


def ensure_dirs() -> None:
    for d in (REAL_TEX, STD_TEX, ITEM_TEX, ENTITY_TEX, ENTITY_ROOT, BLOCKSTATES, MODELS_BLOCK, MODELS_ITEM, ITEMS):
        d.mkdir(parents=True, exist_ok=True)


def write_json(path: Path, obj: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def find_map(name: str, suffix: str) -> Path | None:
    folder = CACHE / name
    if not folder.is_dir():
        return None
    for p in folder.rglob(f"*_{suffix}.*"):
        if p.suffix.lower() in (".jpg", ".jpeg", ".png"):
            return p
    return None


def load_cc0(name: str, size: int, tint: tuple[float, float, float] = (1.0, 1.0, 1.0),
             crop_shift: tuple[int, int] = (0, 0), bright: float = 1.0,
             sat: float = 1.0) -> tuple[np.ndarray, np.ndarray, np.ndarray]:
    col_p = find_map(name, "Color")
    nrm_p = find_map(name, "NormalGL") or find_map(name, "NormalDX")
    rgh_p = find_map(name, "Roughness")
    if col_p is None:
        rng = np.random.default_rng(abs(hash(name)) & 0xFFFFFFFF)
        base = rng.normal(0.55, 0.05, (size, size, 3)).clip(0.0, 1.0)
        nrm = np.zeros((size, size, 3), dtype=np.float32)
        nrm[..., 0] = 0.5
        nrm[..., 1] = 0.5
        nrm[..., 2] = 1.0
        rgh = np.full((size, size), 0.72, dtype=np.float32)
    else:
        col_img = Image.open(col_p).convert("RGB")
        cw, ch = col_img.size
        # Roll before resize for deterministic crop variation
        sx, sy = crop_shift
        if sx or sy:
            arr_full = np.asarray(col_img, dtype=np.float32)
            arr_full = np.roll(np.roll(arr_full, sx % cw, axis=1), sy % ch, axis=0)
            col_img = Image.fromarray(arr_full.astype(np.uint8), "RGB")
        base = np.asarray(col_img.resize((size, size), Image.Resampling.LANCZOS), dtype=np.float32) / 255.0
        if nrm_p:
            n_img = Image.open(nrm_p).convert("RGB")
            if sx or sy:
                na = np.asarray(n_img, dtype=np.uint8)
                na = np.roll(np.roll(na, sx % cw, axis=1), sy % ch, axis=0)
                n_img = Image.fromarray(na, "RGB")
            nrm = np.asarray(n_img.resize((size, size), Image.Resampling.LANCZOS), dtype=np.float32) / 255.0
        else:
            nrm = np.zeros((size, size, 3), dtype=np.float32)
            nrm[..., 0] = 0.5
            nrm[..., 1] = 0.5
            nrm[..., 2] = 1.0
        if rgh_p:
            r_img = Image.open(rgh_p).convert("L")
            if sx or sy:
                ra = np.asarray(r_img, dtype=np.uint8)
                ra = np.roll(np.roll(ra, sx % cw, axis=1), sy % ch, axis=0)
                r_img = Image.fromarray(ra, "L")
            rgh = np.asarray(r_img.resize((size, size), Image.Resampling.LANCZOS), dtype=np.float32) / 255.0
        else:
            rgh = np.full((size, size), 0.72, dtype=np.float32)

    if sat != 1.0:
        lum = base[..., 0] * 0.299 + base[..., 1] * 0.587 + base[..., 2] * 0.114
        base = lum[..., None] + (base - lum[..., None]) * sat
    base = np.clip(base * np.array(tint, dtype=np.float32) * bright, 0.0, 1.0)
    return base, nrm, rgh


def make_specular(rgh: np.ndarray, f0: float = 0.04, porosity: float = 0.18,
                  emissive: np.ndarray | None = None) -> np.ndarray:
    h, w = rgh.shape
    spec = np.zeros((h, w, 4), dtype=np.uint8)
    spec[..., 0] = np.clip((1.0 - rgh) * 255.0, 0, 255).astype(np.uint8)  # smoothness
    spec[..., 1] = np.full((h, w), int(np.clip(f0 * 255.0, 0, 255)), dtype=np.uint8)
    spec[..., 2] = np.full((h, w), int(np.clip(porosity * 255.0, 0, 255)), dtype=np.uint8)
    if emissive is not None:
        spec[..., 3] = np.clip(emissive * 255.0, 0, 254).astype(np.uint8)
    else:
        spec[..., 3] = 255  # labPBR: 255 means no emission
    return spec


def make_normal_rgba(nrm: np.ndarray, ao: float = 0.92, height: np.ndarray | None = None) -> np.ndarray:
    h, w, _ = nrm.shape
    out = np.zeros((h, w, 4), dtype=np.uint8)
    out[..., 0] = np.clip(nrm[..., 0] * 255.0, 0, 255).astype(np.uint8)
    out[..., 1] = np.clip(nrm[..., 1] * 255.0, 0, 255).astype(np.uint8)
    out[..., 2] = np.full((h, w), int(np.clip(ao * 255.0, 0, 255)), dtype=np.uint8)
    if height is not None:
        out[..., 3] = np.clip(height * 255.0, 0, 255).astype(np.uint8)
    else:
        out[..., 3] = 220
    return out


def save_pbr(name: str, rgba: np.ndarray, nrm: np.ndarray, rgh: np.ndarray,
             f0: float = 0.04, porosity: float = 0.18,
             emissive: np.ndarray | None = None, ao: float = 0.92,
             alpha_mode: bool = False) -> None:
    if rgba.dtype != np.uint8:
        arr = np.clip(rgba * 255.0, 0, 255).astype(np.uint8)
    else:
        arr = rgba
    if arr.shape[2] == 3 and not alpha_mode:
        img = Image.fromarray(arr, "RGB")
    else:
        img = Image.fromarray(arr, "RGBA")
    img.save(STD_TEX / f"{name}.png")
    img.save(REAL_TEX / f"{name}.png")
    Image.fromarray(make_normal_rgba(nrm, ao=ao), "RGBA").save(REAL_TEX / f"{name}_n.png")
    Image.fromarray(make_specular(rgh, f0=f0, porosity=porosity, emissive=emissive), "RGBA").save(REAL_TEX / f"{name}_s.png")


def add_stain(base: np.ndarray, seed: int, strength: float = 0.18, tint=(0.24, 0.27, 0.22)) -> np.ndarray:
    h, w, _ = base.shape
    rng = np.random.default_rng(seed)
    mask = np.zeros((h, w), dtype=np.float32)
    for _ in range(3):
        cx = int(rng.integers(w // 6, w - w // 6))
        cy = int(rng.integers(h // 6, h - h // 6))
        rx = float(rng.integers(w // 12, w // 5))
        ry = float(rng.integers(h // 12, h // 5))
        yy, xx = np.mgrid[0:h, 0:w]
        d = ((xx - cx) / rx) ** 2 + ((yy - cy) / ry) ** 2
        mask = np.maximum(mask, np.clip(1.0 - d, 0.0, 1.0))
    mask = mask[..., None] * strength
    return np.clip(base * (1.0 - mask) + np.array(tint, dtype=np.float32) * mask, 0.0, 1.0)


def write_simple_cube(block_id: str, tex: str | None = None, variants: list[str] | None = None,
                      render_type: str | None = None, rotatable_uv: bool = False) -> None:
    t = tex or block_id
    if variants:
        vlist = []
        for idx, v in enumerate(variants):
            model_name = block_id if idx == 0 else f"{block_id}_v{idx}"
            m = {"parent": "minecraft:block/cube_all", "textures": {"all": f"{BLK}/{v}"}}
            if render_type:
                m["render_type"] = render_type
            write_json(MODELS_BLOCK / f"{model_name}.json", m)
            if rotatable_uv:
                for yrot in (0, 90, 180, 270):
                    vlist.append({"model": f"{MOD}/{model_name}", "y": yrot})
            else:
                vlist.append({"model": f"{MOD}/{model_name}"})
        write_json(BLOCKSTATES / f"{block_id}.json", {"variants": {"": vlist}})
    else:
        m = {"parent": "minecraft:block/cube_all", "textures": {"all": f"{BLK}/{t}"}}
        if render_type:
            m["render_type"] = render_type
        write_json(MODELS_BLOCK / f"{block_id}.json", m)
        if rotatable_uv:
            write_json(BLOCKSTATES / f"{block_id}.json", {"variants": {"": [
                {"model": f"{MOD}/{block_id}", "y": r} for r in (0, 90, 180, 270)
            ]}})
        else:
            write_json(BLOCKSTATES / f"{block_id}.json", {"variants": {"": {"model": f"{MOD}/{block_id}"}}})
    write_json(MODELS_ITEM / f"{block_id}.json", {"parent": f"{MOD}/{block_id}"})
    write_json(ITEMS / f"{block_id}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/{block_id}"}})


def write_faced_block(block_id: str, model_json: dict) -> None:
    write_json(MODELS_BLOCK / f"{block_id}.json", model_json)
    write_json(BLOCKSTATES / f"{block_id}.json", {
        "variants": {
            "facing=north": {"model": f"{MOD}/{block_id}"},
            "facing=east": {"model": f"{MOD}/{block_id}", "y": 90},
            "facing=south": {"model": f"{MOD}/{block_id}", "y": 180},
            "facing=west": {"model": f"{MOD}/{block_id}", "y": 270},
        }
    })
    write_json(MODELS_ITEM / f"{block_id}.json", {"parent": f"{MOD}/{block_id}"})
    write_json(ITEMS / f"{block_id}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/{block_id}"}})


def write_lamp_block(block_id: str, lit_tex: str, dim_tex: str, off_tex: str, elements_fn) -> None:
    for suffix, tex in (("lit", lit_tex), ("dying", dim_tex), ("off", off_tex)):
        write_json(MODELS_BLOCK / f"{block_id}_{suffix}.json", elements_fn(f"{BLK}/{tex}"))
    write_json(BLOCKSTATES / f"{block_id}.json", {
        "variants": {
            "mode=lit,on=true": {"model": f"{MOD}/{block_id}_lit"},
            "mode=lit,on=false": {"model": f"{MOD}/{block_id}_lit"},
            "mode=dying,on=true": {"model": f"{MOD}/{block_id}_dying"},
            "mode=dying,on=false": {"model": f"{MOD}/{block_id}_dying"},
            "mode=flicker,on=true": {"model": f"{MOD}/{block_id}_lit"},
            "mode=flicker,on=false": {"model": f"{MOD}/{block_id}_off"},
            "mode=broken,on=true": {"model": f"{MOD}/{block_id}_off"},
            "mode=broken,on=false": {"model": f"{MOD}/{block_id}_off"},
        }
    })
    write_json(MODELS_ITEM / f"{block_id}.json", {"parent": f"{MOD}/{block_id}_lit"})
    write_json(ITEMS / f"{block_id}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/{block_id}"}})


def build_architectural() -> None:
    S = 128

    # 1. Greenhouse glass (ultra-clean transparent glass with delicate frame corners)
    g_rgba = np.zeros((S, S, 4), dtype=np.uint8)
    g_rgba[..., 0] = 212
    g_rgba[..., 1] = 234
    g_rgba[..., 2] = 228
    g_rgba[..., 3] = 44
    yy, xx = np.mgrid[0:S, 0:S]
    sheen = np.clip(1.0 - np.abs((xx + yy) - S * 0.85) / 28.0, 0.0, 1.0)
    g_rgba[..., 3] = np.clip(g_rgba[..., 3] + sheen * 22, 0, 96).astype(np.uint8)
    edge = np.minimum(np.minimum(xx, S - 1 - xx), np.minimum(yy, S - 1 - yy))
    border = edge < 2
    g_rgba[border, :3] = [232, 238, 235]
    g_rgba[border, 3] = 140
    nrm_flat = np.zeros((S, S, 3), dtype=np.float32)
    nrm_flat[..., 0] = 0.5
    nrm_flat[..., 1] = 0.5
    nrm_flat[..., 2] = 1.0
    rgh_glass = np.full((S, S), 0.08, dtype=np.float32)
    save_pbr("l13f_greenhouse_glass", g_rgba, nrm_flat, rgh_glass, f0=0.06, porosity=0.0, alpha_mode=True)
    write_simple_cube("l13f_greenhouse_glass", render_type="translucent")

    # 2. Sky bridge glass (crystal-clear reinforced observation glass so abyss vista shines through)
    bg = g_rgba.copy()
    bg[..., 0] = 190
    bg[..., 1] = 216
    bg[..., 2] = 220
    bg[..., 3] = 28
    bg[edge < 4, :3] = [212, 224, 222]
    bg[edge < 4, 3] = 185
    save_pbr("l13f_bridge_glass", bg, nrm_flat, rgh_glass, f0=0.08, porosity=0.0, alpha_mode=True)
    write_simple_cube("l13f_bridge_glass", render_type="translucent")

    # 3. Steel frame (clean white-painted greenhouse steel — use Concrete019/Metal032 desaturated, NOT red PaintedMetal004)
    sf, sf_n, sf_r = load_cc0("Metal032", S, tint=(0.95, 0.98, 0.95), bright=1.38, sat=0.08)
    sf = np.clip(sf * 0.55 + np.array([0.84, 0.87, 0.85], dtype=np.float32) * 0.45, 0.0, 1.0)
    sf[edge < 3] *= 0.84
    save_pbr("l13f_steel_frame", sf, sf_n, sf_r, f0=0.14, porosity=0.05)
    write_simple_cube("l13f_steel_frame")

    # 4. Underdeck stone
    ud, ud_n, ud_r = load_cc0("Concrete034", S, tint=(0.76, 0.80, 0.77), bright=0.88, sat=0.3)
    save_pbr("l13f_underdeck_stone", ud, ud_n, ud_r, f0=0.04, porosity=0.30)
    write_simple_cube("l13f_underdeck_stone")

    # 5. Uneven stone path (3 clean/stained variants to defeat tiling)
    for i, shift in enumerate([(0, 0), (310, 170), (620, 410)]):
        sp, sp_n, sp_r = load_cc0("Gravel022", S, tint=(0.82, 0.84, 0.79), crop_shift=shift, bright=1.02, sat=0.55)
        if i == 1:
            sp = add_stain(sp, 1301, 0.14, (0.28, 0.34, 0.27))
        elif i == 2:
            sp = add_stain(sp, 1302, 0.18, (0.23, 0.28, 0.24))
        # subtle irregular stone cracks
        img_sp = Image.fromarray((sp * 255).astype(np.uint8), "RGB")
        draw = ImageDraw.Draw(img_sp)
        if i == 0:
            draw.line([(8, 42), (58, 46), (118, 40)], fill=(70, 74, 68), width=2)
            draw.line([(62, 0), (58, 46), (66, 127)], fill=(72, 76, 70), width=2)
        else:
            draw.line([(20, 0), (26, 68), (18, 127)], fill=(72, 76, 70), width=2)
            draw.line([(26, 68), (110, 74), (127, 64)], fill=(70, 74, 68), width=2)
        sp_out = np.asarray(img_sp, dtype=np.float32) / 255.0
        vname = "l13f_stone_path" if i == 0 else f"l13f_stone_path_v{i}"
        save_pbr(vname, sp_out, sp_n, sp_r, f0=0.04, porosity=0.35)
    write_simple_cube("l13f_stone_path", variants=["l13f_stone_path", "l13f_stone_path_v1", "l13f_stone_path_v2"], rotatable_uv=True)

    # 6. Anomaly stone path (exit to Level 1: cool bluish-grey tint + crisp geometric seam crack)
    an, an_n, an_r = load_cc0("Concrete019", S, tint=(0.68, 0.80, 0.86), bright=0.95, sat=0.9)
    an_img = Image.fromarray((an * 255).astype(np.uint8), "RGB")
    ad = ImageDraw.Draw(an_img)
    ad.rectangle([6, 6, S - 7, S - 7], outline=(48, 66, 74), width=3)
    ad.line([(16, 108), (54, 62), (76, 72), (112, 22)], fill=(38, 52, 60), width=3)
    an_em = np.zeros((S, S), dtype=np.float32)
    # faint cyan-grey glint along crack
    an_em[62:66, 52:78] = 0.25
    save_pbr("l13f_stone_path_anomaly", np.asarray(an_img, np.float32) / 255.0, an_n, an_r,
             f0=0.06, porosity=0.22, emissive=an_em)
    write_simple_cube("l13f_stone_path_anomaly")

    # 7. Banquet & florist tile (soft warm ivory, no blowout glow)
    bt, bt_n, bt_r = load_cc0("Tiles107", S, tint=(0.92, 0.90, 0.85), bright=0.88, sat=0.35)
    bt = np.clip(bt * 0.65 + np.array([0.74, 0.72, 0.67], dtype=np.float32) * 0.35, 0.0, 1.0)
    save_pbr("l13f_banquet_tile", bt, bt_n, bt_r, f0=0.06, porosity=0.10)
    write_simple_cube("l13f_banquet_tile")

    # 8. Planter soil & deep planter soil (Phyllodoce habitat)
    ps, ps_n, ps_r = load_cc0("Ground054", S, tint=(0.76, 0.68, 0.60), bright=0.82, sat=0.85)
    save_pbr("l13f_planter_soil", ps, ps_n, ps_r, f0=0.03, porosity=0.65)
    write_simple_cube("l13f_planter_soil", rotatable_uv=True)

    pd, pd_n, pd_r = load_cc0("Ground054", S, tint=(0.62, 0.68, 0.56), crop_shift=(256, 512), bright=0.68, sat=0.95)
    # tiny dark burrow specks hinting Phyllodoce hides in deep soil
    pd_img = Image.fromarray((pd * 255).astype(np.uint8), "RGB")
    pdd = ImageDraw.Draw(pd_img)
    for (cx, cy, r) in [(34, 48, 6), (92, 84, 5), (68, 28, 4)]:
        pdd.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(32, 36, 26))
    save_pbr("l13f_planter_deep", np.asarray(pd_img, np.float32) / 255.0, pd_n, pd_r, f0=0.03, porosity=0.72)
    write_simple_cube("l13f_planter_deep")

    # 9. Mossy planter curb
    pc, pc_n, pc_r = load_cc0("Concrete019", S, tint=(0.56, 0.68, 0.52), bright=0.92, sat=0.85)
    pc = add_stain(pc, 1309, 0.25, (0.20, 0.30, 0.16))
    save_pbr("l13f_planter_curb", pc, pc_n, pc_r, f0=0.04, porosity=0.40)
    write_simple_cube("l13f_planter_curb")

    # 10. Sealed machine chamber wood board & metal parts
    mb, mb_n, mb_r = load_cc0("Wood049", S, tint=(0.88, 0.76, 0.60), bright=1.18, sat=0.65)
    mb = np.clip(mb * 0.72 + np.array([0.52, 0.41, 0.30], dtype=np.float32) * 0.28, 0.0, 1.0)
    save_pbr("l13f_machine_board", mb, mb_n, mb_r, f0=0.04, porosity=0.35)
    write_simple_cube("l13f_machine_board")

    mc, mc_n, mc_r = load_cc0("Metal032", S, tint=(0.74, 0.78, 0.75), bright=0.86, sat=0.40)
    save_pbr("l13f_machine_casing", mc, mc_n, mc_r, f0=0.35, porosity=0.05)
    write_simple_cube("l13f_machine_casing")

    mv = mc.copy()
    mv_img = Image.fromarray((mv * 255).astype(np.uint8), "RGB")
    mvd = ImageDraw.Draw(mv_img)
    for row in range(14, S - 12, 12):
        mvd.rectangle([16, row, S - 16, row + 6], fill=(32, 36, 34))
        mvd.line([(16, row + 7), (S - 16, row + 7)], fill=(145, 152, 148), width=1)
    save_pbr("l13f_machine_vent", np.asarray(mv_img, np.float32) / 255.0, mc_n, mc_r, f0=0.30, porosity=0.05)
    write_simple_cube("l13f_machine_vent")

    mp, mp_n, mp_r = load_cc0("Metal049A", S, tint=(0.82, 0.64, 0.48), bright=0.85, sat=0.95)
    save_pbr("l13f_machine_pipe", mp, mp_n, mp_r, f0=0.40, porosity=0.05)
    write_simple_cube("l13f_machine_pipe")

    # 11. Windowless blank flower shop wood walls & pillars (warm honey oak, readable interior)
    sw, sw_n, sw_r = load_cc0("Wood051", S, tint=(0.98, 0.86, 0.70), bright=1.45, sat=0.68)
    sw = np.clip(sw * 0.55 + np.array([0.62, 0.49, 0.36], dtype=np.float32) * 0.45, 0.0, 1.0)
    save_pbr("l13f_shop_wood_wall", sw, sw_n, sw_r, f0=0.04, porosity=0.30)
    write_simple_cube("l13f_shop_wood_wall")

    sp2, sp2_n, sp2_r = load_cc0("Wood066", S, tint=(0.92, 0.80, 0.64), bright=1.35, sat=0.65)
    sp2 = np.clip(sp2 * 0.55 + np.array([0.48, 0.37, 0.27], dtype=np.float32) * 0.45, 0.0, 1.0)
    save_pbr("l13f_shop_pillar", sp2, sp2_n, sp2_r, f0=0.04, porosity=0.30)
    write_simple_cube("l13f_shop_pillar")

    # 12. Ghost outpost concrete walls & dusty floor
    ow, ow_n, ow_r = load_cc0("Concrete034", S, tint=(0.66, 0.68, 0.67), bright=0.82, sat=0.25)
    ow = add_stain(ow, 1312, 0.16, (0.25, 0.25, 0.25))
    save_pbr("l13f_outpost_wall", ow, ow_n, ow_r, f0=0.04, porosity=0.35)
    write_simple_cube("l13f_outpost_wall")

    of, of_n, of_r = load_cc0("Concrete019", S, tint=(0.62, 0.64, 0.60), bright=0.78, sat=0.35)
    save_pbr("l13f_outpost_floor", of, of_n, of_r, f0=0.04, porosity=0.38)
    write_simple_cube("l13f_outpost_floor", rotatable_uv=True)

    # 13. Roof/wall breach (exit to -13)
    rb = np.zeros((S, S, 4), dtype=np.uint8)
    rb[..., :3] = (20, 26, 28)
    rb[..., 3] = 240
    rb_img = Image.fromarray(rb, "RGBA")
    rbd = ImageDraw.Draw(rb_img)
    rbd.polygon([(18, 12), (108, 22), (118, 96), (78, 118), (12, 86)], fill=(6, 8, 10, 255), outline=(190, 212, 206, 240), width=4)
    rb_em = np.zeros((S, S), dtype=np.float32)
    rb_em[18:24, 24:92] = 0.20
    save_pbr("l13f_roof_breach", np.asarray(rb_img, np.uint8), nrm_flat, rgh_glass, emissive=rb_em, alpha_mode=True)
    write_simple_cube("l13f_roof_breach", render_type="translucent")

    # 14. White luminous threshold (exit to 14)
    wt, wt_n, wt_r = load_cc0("Tiles107", S, tint=(1.0, 1.0, 0.99), bright=1.22, sat=0.10)
    wt_em = np.full((S, S), 0.55, dtype=np.float32)
    save_pbr("l13f_white_threshold", wt, wt_n, np.full((S, S), 0.25, np.float32), f0=0.08, porosity=0.05, emissive=wt_em)
    write_simple_cube("l13f_white_threshold")


def build_lamps_and_props() -> None:
    P = 64
    nrm_flat = np.zeros((P, P, 3), dtype=np.float32)
    nrm_flat[..., 0] = 0.5
    nrm_flat[..., 1] = 0.5
    nrm_flat[..., 2] = 1.0

    # LED string lights (colorful pastel bulbs: pink, mint, warm white, sky blue)
    for state, glow in (("lit", 0.92), ("dim", 0.35), ("off", 0.0)):
        img = Image.new("RGBA", (P, P), (0, 0, 0, 0))
        d = ImageDraw.Draw(img)
        d.line([(0, 16), (P, 16)], fill=(45, 48, 45, 255), width=2)
        em = np.zeros((P, P), dtype=np.float32)
        colors = [(255, 168, 200), (144, 255, 180), (255, 240, 190), (150, 215, 255)]
        for i, cx in enumerate((8, 24, 40, 56)):
            col = colors[i % len(colors)]
            if state == "dim":
                col = tuple(int(c * 0.55) for c in col)
            elif state == "off":
                col = (72, 76, 74)
            d.ellipse([cx - 5, 18, cx + 5, 34], fill=col + (255,))
            d.rectangle([cx - 2, 15, cx + 2, 19], fill=(55, 58, 56, 255))
            if glow > 0:
                em[18:34, cx - 5:cx + 5] = glow
        save_pbr(f"l13f_led_string_{state}", np.asarray(img, np.uint8), nrm_flat,
                 np.full((P, P), 0.2, np.float32), emissive=em if glow > 0 else None, alpha_mode=True)

    def led_model(tex: str) -> dict:
        return {
            "render_type": "cutout",
            "textures": {"tex": tex, "particle": f"{BLK}/l13f_steel_frame"},
            "elements": [
                {"from": [0, 8, 7.8], "to": [16, 16, 8.2], "faces": {
                    "north": {"uv": [0, 0, 16, 16], "texture": "#tex"},
                    "south": {"uv": [0, 0, 16, 16], "texture": "#tex"},
                }},
                {"from": [7.8, 8, 0], "to": [8.2, 16, 16], "faces": {
                    "east": {"uv": [0, 0, 16, 16], "texture": "#tex"},
                    "west": {"uv": [0, 0, 16, 16], "texture": "#tex"},
                }},
            ],
        }

    write_lamp_block("l13f_led_string", "l13f_led_string_lit", "l13f_led_string_dim", "l13f_led_string_off", led_model)

    # Greenhouse hanging pendant lamp
    for state, col, glow in (("lit", (238, 252, 228), 0.88), ("dim", (168, 178, 148), 0.30), ("off", (70, 76, 72), 0.0)):
        arr = np.zeros((P, P, 3), dtype=np.uint8)
        arr[..., :] = col
        em = np.full((P, P), glow, dtype=np.float32) if glow > 0 else None
        save_pbr(f"l13f_lamp_{state}", arr, nrm_flat, np.full((P, P), 0.25, np.float32), emissive=em)

    def lamp_model(tex: str) -> dict:
        return {
            "textures": {"bulb": tex, "metal": f"{BLK}/l13f_machine_casing", "particle": f"{BLK}/l13f_steel_frame"},
            "elements": [
                {"from": [7, 10, 7], "to": [9, 16, 9], "faces": {f: {"texture": "#metal"} for f in ("north", "south", "east", "west", "up")}},
                {"from": [4, 7, 4], "to": [12, 10, 12], "faces": {f: {"texture": "#metal"} for f in ("north", "south", "east", "west", "up", "down")}},
                {"from": [5, 5, 5], "to": [11, 7, 11], "faces": {f: {"texture": "#bulb"} for f in ("north", "south", "east", "west", "down")}},
            ],
        }

    write_lamp_block("l13f_greenhouse_lamp", "l13f_lamp_lit", "l13f_lamp_dim", "l13f_lamp_off", lamp_model)

    # Event folding chair (soft cream linen cushion)
    ch, ch_n, ch_r = load_cc0("Fabric028", P, tint=(0.96, 0.94, 0.88), bright=1.28, sat=0.15)
    ch = np.clip(ch * 0.45 + np.array([0.84, 0.82, 0.77], dtype=np.float32) * 0.55, 0.0, 1.0)
    save_pbr("l13f_chair_fabric", ch, ch_n, ch_r, f0=0.04, porosity=0.45)
    write_faced_block("l13f_event_chair", {
        "textures": {"seat": f"{BLK}/l13f_chair_fabric", "frame": f"{BLK}/l13f_steel_frame", "particle": f"{BLK}/l13f_steel_frame"},
        "elements": [
            {"from": [3, 0, 3], "to": [4.5, 8, 4.5], "faces": {f: {"texture": "#frame"} for f in ("north", "south", "east", "west", "down")}},
            {"from": [11.5, 0, 3], "to": [13, 8, 4.5], "faces": {f: {"texture": "#frame"} for f in ("north", "south", "east", "west", "down")}},
            {"from": [3, 0, 11.5], "to": [4.5, 16, 13], "faces": {f: {"texture": "#frame"} for f in ("north", "south", "east", "west", "up", "down")}},
            {"from": [11.5, 0, 11.5], "to": [13, 16, 13], "faces": {f: {"texture": "#frame"} for f in ("north", "south", "east", "west", "up", "down")}},
            {"from": [3, 7, 3], "to": [13, 8.5, 13], "faces": {f: {"texture": "#seat"} for f in ("north", "south", "east", "west", "up", "down")}},
            {"from": [3.5, 10, 11.5], "to": [12.5, 15.5, 12.8], "faces": {f: {"texture": "#seat"} for f in ("north", "south", "east", "west", "up", "down")}},
        ],
    })

    # Banquet table (crisp ivory draped cloth, NOT dark grey Fabric030)
    tb, tb_n, tb_r = load_cc0("Fabric028", P, tint=(1.0, 0.99, 0.95), bright=1.32, sat=0.08)
    tb = np.clip(tb * 0.40 + np.array([0.92, 0.90, 0.85], dtype=np.float32) * 0.60, 0.0, 1.0)
    save_pbr("l13f_table_cloth", tb, tb_n, tb_r, f0=0.04, porosity=0.50)
    write_simple_cube("l13f_banquet_table", tex="l13f_table_cloth")

    # Leftover meal plate (half-eaten toxic food on ceramic plate)
    pl_img = Image.new("RGB", (P, P), (232, 232, 224))
    pd = ImageDraw.Draw(pl_img)
    pd.ellipse([6, 6, 58, 58], fill=(246, 246, 240), outline=(180, 190, 184), width=3)
    pd.ellipse([16, 18, 42, 46], fill=(178, 126, 76))  # roast/pastry morsel
    pd.ellipse([34, 24, 50, 42], fill=(92, 146, 78))   # greens
    pd.ellipse([24, 38, 36, 48], fill=(198, 86, 72))   # berry garnish
    save_pbr("l13f_plate_top", np.asarray(pl_img, np.float32) / 255.0, nrm_flat, np.full((P, P), 0.28, np.float32))
    write_faced_block("l13f_leftover_plate", {
        "textures": {"top": f"{BLK}/l13f_plate_top", "side": f"{BLK}/l13f_steel_frame", "particle": f"{BLK}/l13f_plate_top"},
        "elements": [
            {"from": [2, 0, 2], "to": [14, 1.5, 14], "faces": {
                "up": {"texture": "#top"}, "down": {"texture": "#side"},
                "north": {"texture": "#side"}, "south": {"texture": "#side"},
                "east": {"texture": "#side"}, "west": {"texture": "#side"},
            }},
            {"from": [4, 1.5, 4], "to": [11, 3, 11], "faces": {f: {"texture": "#top"} for f in ("up", "north", "south", "east", "west")}},
        ],
    })

    # Toxic flora (vivid deceptive blossoms cross cutout)
    tf = Image.new("RGBA", (P, P), (0, 0, 0, 0))
    tfd = ImageDraw.Draw(tf)
    tfd.line([(32, 63), (30, 32), (26, 16)], fill=(54, 118, 52, 255), width=4)
    tfd.line([(32, 63), (38, 36), (44, 18)], fill=(62, 128, 58, 255), width=4)
    tfd.polygon([(30, 48), (12, 34), (24, 40)], fill=(68, 148, 66, 255))
    tfd.polygon([(36, 44), (54, 30), (42, 38)], fill=(62, 138, 60, 255))
    for (bx, by, col) in [(26, 16, (255, 120, 178)), (44, 18, (206, 132, 255)), (34, 26, (255, 224, 122))]:
        tfd.ellipse([bx - 8, by - 8, bx + 8, by + 8], fill=col + (255,))
        tfd.ellipse([bx - 3, by - 3, bx + 3, by + 3], fill=(255, 245, 210, 255))
    save_pbr("l13f_toxic_flora", np.asarray(tf, np.uint8), nrm_flat, np.full((P, P), 0.55, np.float32), alpha_mode=True)
    write_json(MODELS_BLOCK / "l13f_toxic_flora.json", {
        "parent": "minecraft:block/cross", "render_type": "cutout", "textures": {"cross": f"{BLK}/l13f_toxic_flora"}
    })
    write_json(BLOCKSTATES / "l13f_toxic_flora.json", {"variants": {"": {"model": f"{MOD}/l13f_toxic_flora"}}})
    write_json(MODELS_ITEM / "l13f_toxic_flora.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{BLK}/l13f_toxic_flora"}})
    write_json(ITEMS / "l13f_toxic_flora.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/l13f_toxic_flora"}})

    # Lush terracotta flower pot prop
    pt_c, pt_n, pt_r = load_cc0("Concrete019", P, tint=(0.76, 0.46, 0.34), bright=0.92, sat=1.10)
    save_pbr("l13f_terracotta_pot", pt_c, pt_n, pt_r, f0=0.04, porosity=0.45)
    write_faced_block("l13f_flower_pot_lush", {
        "render_type": "cutout",
        "textures": {"pot": f"{BLK}/l13f_terracotta_pot", "soil": f"{BLK}/l13f_planter_soil",
                     "flora": f"{BLK}/l13f_toxic_flora", "particle": f"{BLK}/l13f_terracotta_pot"},
        "elements": [
            {"from": [4, 0, 4], "to": [12, 7, 12], "faces": {
                "up": {"texture": "#soil"}, "down": {"texture": "#pot"},
                "north": {"texture": "#pot"}, "south": {"texture": "#pot"},
                "east": {"texture": "#pot"}, "west": {"texture": "#pot"},
            }},
            {"from": [2, 7, 8], "to": [14, 16, 8], "faces": {
                "north": {"uv": [0, 0, 16, 16], "texture": "#flora"},
                "south": {"uv": [0, 0, 16, 16], "texture": "#flora"},
            }},
            {"from": [8, 7, 2], "to": [8, 16, 14], "faces": {
                "east": {"uv": [0, 0, 16, 16], "texture": "#flora"},
                "west": {"uv": [0, 0, 16, 16], "texture": "#flora"},
            }},
        ],
    })

    # Flower shelf
    write_faced_block("l13f_flower_shelf", {
        "textures": {"wood": f"{BLK}/l13f_shop_wood_wall", "trim": f"{BLK}/l13f_shop_pillar", "particle": f"{BLK}/l13f_shop_wood_wall"},
        "elements": [
            {"from": [0, 0, 1], "to": [2, 16, 15], "faces": {f: {"texture": "#trim"} for f in ("north", "south", "east", "west", "up", "down")}},
            {"from": [14, 0, 1], "to": [16, 16, 15], "faces": {f: {"texture": "#trim"} for f in ("north", "south", "east", "west", "up", "down")}},
            {"from": [0, 6, 1], "to": [16, 8, 15], "faces": {f: {"texture": "#wood"} for f in ("north", "south", "east", "west", "up", "down")}},
            {"from": [0, 14, 1], "to": [16, 16, 15], "faces": {f: {"texture": "#wood"} for f in ("north", "south", "east", "west", "up", "down")}},
        ],
    })

    # Blank/pixelated welcome sign (Paper001 with eerie blurred blocks)
    bs, bs_n, bs_r = load_cc0("Paper001", P, tint=(0.94, 0.92, 0.86), bright=1.08, sat=0.20)
    bs_img = Image.fromarray((bs * 255).astype(np.uint8), "RGB")
    bsd = ImageDraw.Draw(bs_img)
    bsd.rectangle([2, 2, P - 3, P - 3], outline=(110, 96, 82), width=3)
    # Pixelated redacted/unreadable blotches
    for bx in range(12, 52, 8):
        shade = 175 + ((bx * 19) % 55)
        bsd.rectangle([bx, 22, bx + 7, 30], fill=(shade, shade, shade - 4))
        shade2 = 165 + ((bx * 31) % 60)
        bsd.rectangle([bx, 34, bx + 7, 42], fill=(shade2, shade2 - 2, shade2))
    save_pbr("l13f_blank_sign", np.asarray(bs_img, np.float32) / 255.0, bs_n, bs_r, f0=0.03, porosity=0.55)
    write_faced_block("l13f_blank_sign", {
        "textures": {"face": f"{BLK}/l13f_blank_sign", "back": f"{BLK}/l13f_shop_wood_wall", "particle": f"{BLK}/l13f_blank_sign"},
        "elements": [{"from": [1, 3, 14], "to": [15, 13, 16], "faces": {
            "north": {"texture": "#face"}, "south": {"texture": "#back"},
            "east": {"texture": "#back"}, "west": {"texture": "#back"},
            "up": {"texture": "#back"}, "down": {"texture": "#back"},
        }}],
    })

    # Pixel price tag
    write_faced_block("l13f_pixel_price_tag", {
        "textures": {"face": f"{BLK}/l13f_blank_sign", "particle": f"{BLK}/l13f_blank_sign"},
        "elements": [{"from": [4, 0, 5], "to": [12, 6, 11], "faces": {f: {"texture": "#face"} for f in ("north", "south", "east", "west", "up", "down")}}],
    })

    # Blank blurred painting
    bp_img = Image.new("RGB", (P, P), (146, 164, 142))
    bpd = ImageDraw.Draw(bp_img)
    bpd.rectangle([0, 0, P - 1, P - 1], outline=(98, 76, 56), width=5)
    for gy in range(8, P - 8, 8):
        for gx in range(8, P - 8, 8):
            r = 128 + ((gx * 7 + gy * 3) % 70)
            g = 152 + ((gx * 5 + gy * 11) % 65)
            b = 122 + ((gx * 3 + gy * 13) % 55)
            bpd.rectangle([gx, gy, gx + 7, gy + 7], fill=(r, g, b))
    save_pbr("l13f_blank_painting", np.asarray(bp_img, np.float32) / 255.0, nrm_flat, np.full((P, P), 0.45, np.float32))
    write_faced_block("l13f_blank_painting", {
        "textures": {"face": f"{BLK}/l13f_blank_painting", "back": f"{BLK}/l13f_shop_pillar", "particle": f"{BLK}/l13f_blank_painting"},
        "elements": [{"from": [1, 1, 14.5], "to": [15, 15, 16], "faces": {
            "north": {"texture": "#face"}, "south": {"texture": "#back"},
            "east": {"texture": "#back"}, "west": {"texture": "#back"},
            "up": {"texture": "#back"}, "down": {"texture": "#back"},
        }}],
    })

    # Outpost crate, blank board, sandbag
    oc, oc_n, oc_r = load_cc0("Metal032", P, tint=(0.64, 0.68, 0.62), bright=0.82, sat=0.45)
    save_pbr("l13f_outpost_crate", oc, oc_n, oc_r, f0=0.25, porosity=0.10)
    write_simple_cube("l13f_outpost_crate")

    write_faced_block("l13f_outpost_board", {
        "textures": {"face": f"{BLK}/l13f_blank_sign", "frame": f"{BLK}/l13f_outpost_crate", "particle": f"{BLK}/l13f_outpost_crate"},
        "elements": [{"from": [1, 2, 14.5], "to": [15, 14, 16], "faces": {
            "north": {"texture": "#face"}, "south": {"texture": "#frame"},
            "east": {"texture": "#frame"}, "west": {"texture": "#frame"},
            "up": {"texture": "#frame"}, "down": {"texture": "#frame"},
        }}],
    })

    sb, sb_n, sb_r = load_cc0("Fabric028", P, tint=(0.76, 0.72, 0.58), bright=0.86, sat=0.65)
    save_pbr("l13f_sandbag", sb, sb_n, sb_r, f0=0.03, porosity=0.65)
    write_faced_block("l13f_sandbag", {
        "textures": {"bag": f"{BLK}/l13f_sandbag", "particle": f"{BLK}/l13f_sandbag"},
        "elements": [
            {"from": [1, 0, 3], "to": [15, 6, 13], "faces": {f: {"texture": "#bag"} for f in ("north", "south", "east", "west", "up", "down")}},
            {"from": [2, 6, 4], "to": [14, 11, 12], "faces": {f: {"texture": "#bag"} for f in ("north", "south", "east", "west", "up", "down")}},
        ],
    })

    # Lore page lying on floor/table (3 variants share sheet texture)
    lp, lp_n, lp_r = load_cc0("Paper001", P, tint=(0.95, 0.90, 0.76), bright=1.05, sat=0.50)
    lp_img = Image.fromarray((lp * 255).astype(np.uint8), "RGB")
    lpd = ImageDraw.Draw(lp_img)
    for ry in (14, 22, 30, 38, 46):
        lpd.line([(12, ry), (50 - (ry % 9), ry)], fill=(78, 72, 62), width=2)
    save_pbr("l13f_lore_page", np.asarray(lp_img, np.float32) / 255.0, lp_n, lp_r, f0=0.02, porosity=0.60)
    write_json(MODELS_BLOCK / "l13f_lore_page.json", {
        "textures": {"page": f"{BLK}/l13f_lore_page", "particle": f"{BLK}/l13f_lore_page"},
        "elements": [{"from": [3, 0, 2], "to": [13, 0.8, 14], "faces": {f: {"texture": "#page"} for f in ("up", "down", "north", "south", "east", "west")}}],
    })
    write_json(BLOCKSTATES / "l13f_lore_page.json", {"variants": {
        "variant=0": {"model": f"{MOD}/l13f_lore_page"},
        "variant=1": {"model": f"{MOD}/l13f_lore_page", "y": 90},
        "variant=2": {"model": f"{MOD}/l13f_lore_page", "y": 180},
    }})
    write_json(MODELS_ITEM / "l13f_lore_page.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{BLK}/l13f_lore_page"}})
    write_json(ITEMS / "l13f_lore_page.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/l13f_lore_page"}})


def build_item_icons() -> None:
    S = 64
    # leftover meal
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.ellipse([6, 16, 58, 52], fill=(238, 238, 230, 255), outline=(156, 166, 160, 255), width=3)
    d.ellipse([16, 22, 38, 42], fill=(182, 126, 70, 255))
    d.ellipse([32, 24, 50, 40], fill=(86, 148, 72, 255))
    d.ellipse([24, 34, 34, 44], fill=(208, 78, 72, 255))
    img.save(ITEM_TEX / "l13f_leftover_meal.png")
    write_json(MODELS_ITEM / "l13f_leftover_meal.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/l13f_leftover_meal"}})
    write_json(ITEMS / "l13f_leftover_meal.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/l13f_leftover_meal"}})

    # toxic petal
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.polygon([(32, 8), (52, 28), (38, 54), (22, 52), (12, 26)], fill=(255, 128, 186, 255), outline=(168, 58, 114, 255), width=2)
    d.line([(32, 52), (32, 20)], fill=(255, 228, 166, 255), width=3)
    img.save(ITEM_TEX / "l13f_toxic_petal.png")
    write_json(MODELS_ITEM / "l13f_toxic_petal.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/l13f_toxic_petal"}})
    write_json(ITEMS / "l13f_toxic_petal.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/l13f_toxic_petal"}})

    # bottled phyllodoce
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([18, 18, 46, 56], radius=8, fill=(208, 236, 230, 190), outline=(120, 152, 146, 255), width=3)
    d.rectangle([24, 10, 40, 20], fill=(138, 96, 62, 255))
    d.arc([22, 30, 44, 52], start=10, end=270, fill=(84, 134, 62, 255), width=6)
    d.ellipse([26, 28, 36, 36], fill=(144, 255, 96, 255))
    img.save(ITEM_TEX / "l13f_bottled_phyllodoce.png")
    write_json(MODELS_ITEM / "l13f_bottled_phyllodoce.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/l13f_bottled_phyllodoce"}})
    write_json(ITEMS / "l13f_bottled_phyllodoce.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/l13f_bottled_phyllodoce"}})


def build_mirage_and_entity_textures() -> None:
    # Mirage Vista 0: Colossal Flower Sea (organic veined giant petals + arching ribbed stems + atmospheric mist)
    S = 512
    yy, xx = np.mgrid[0:S, 0:S].astype(np.float32)
    u = xx / (S - 1)
    v = yy / (S - 1)
    arr = np.zeros((S, S, 4), dtype=np.float32)
    # Atmospheric moody sage-emerald backdrop mist
    mist_wave = 0.06 * np.sin(u * 9.0 + v * 4.0) + 0.04 * np.cos(u * 17.0 - v * 6.0)
    arr[..., 0] = np.clip(0.14 + 0.16 * (1.0 - v) + mist_wave * 0.4, 0.0, 1.0)
    arr[..., 1] = np.clip(0.24 + 0.22 * (1.0 - v) + mist_wave * 0.6, 0.0, 1.0)
    arr[..., 2] = np.clip(0.17 + 0.16 * (1.0 - v) + mist_wave * 0.4, 0.0, 1.0)
    arr[..., 3] = np.clip(0.62 + 0.34 * v, 0.0, 0.96)
    img = Image.fromarray((arr * 255).astype(np.uint8), "RGBA")
    d = ImageDraw.Draw(img, "RGBA")

    # Background silhouette stalks for depth parallax
    for cx, w, sway in [(42, 26, -18), (124, 34, 22), (222, 40, -14), (334, 36, 18), (438, 30, -20), (490, 24, 10)]:
        pts = []
        for step in range(18):
            t = step / 17.0
            sy = 90 + t * (S - 80)
            sx = cx + math.sin(t * 2.2) * sway
            pts.append((sx, sy))
        for i in range(len(pts) - 1):
            x0, y0 = pts[i]
            x1, y1 = pts[i + 1]
            d.line([(x0, y0), (x1, y1)], fill=(20, 44, 26, 185), width=w)
            d.line([(x0 - w * 0.22, y0), (x1 - w * 0.22, y1)], fill=(44, 86, 48, 130), width=max(3, w // 4))

    # Foreground colossal arching ribbed stems & sweeping leaves
    def draw_leaf(bx, by, tx, ty, width, col_dark, col_lit):
        mx, my = (bx + tx) * 0.5, (by + ty) * 0.5
        dx, dy = tx - bx, ty - by
        ln = max(1.0, math.hypot(dx, dy))
        nx, ny = -dy / ln, dx / ln
        poly_l = [(bx, by), (mx + nx * width, my + ny * width), (tx, ty)]
        poly_r = [(bx, by), (tx, ty), (mx - nx * width * 0.72, my - ny * width * 0.72)]
        d.polygon(poly_l, fill=col_lit)
        d.polygon(poly_r, fill=col_dark)
        d.line([(bx, by), (tx, ty)], fill=(96, 148, 86, 200), width=3)

    fg_stems = [(88, 38, 28), (192, 52, -32), (318, 56, 26), (428, 42, -26)]
    for cx, w, sway in fg_stems:
        prev = None
        for step in range(20):
            t = step / 19.0
            sy = 140 + t * (S - 120)
            sx = cx + math.sin(t * 2.5) * sway
            if prev is not None:
                d.line([prev, (sx, sy)], fill=(18, 46, 22, 245), width=w)
                d.line([(prev[0] - w * 0.24, prev[1]), (sx - w * 0.24, sy)], fill=(48, 102, 52, 210), width=max(4, w // 4))
                d.line([(prev[0] + w * 0.28, prev[1]), (sx + w * 0.28, sy)], fill=(10, 28, 14, 210), width=max(3, w // 5))
            prev = (sx, sy)
        draw_leaf(cx, 350, cx - 122, 228, 34, (22, 58, 28, 232), (46, 102, 52, 232))
        draw_leaf(cx, 305, cx + 116, 196, 30, (20, 52, 26, 232), (52, 112, 56, 232))

    # Organic layered blossoms with tapered curved petals, shaded cup, and veins
    def draw_bloom(cx, cy, rad, outer_rgb, inner_rgb, core_rgb, count):
        for layer in (0, 1):
            l_rad = rad * (1.04 if layer == 0 else 0.72)
            l_count = count if layer == 0 else count - 1
            rot_off = 0.0 if layer == 0 else (math.pi / l_count)
            rgb = outer_rgb if layer == 0 else inner_rgb
            alpha = 215 if layer == 0 else 235
            for k in range(l_count):
                ang = k * (2.0 * math.pi / l_count) + rot_off
                ca, sa = math.cos(ang), math.sin(ang)
                px, py = -sa, ca
                tip_x = cx + ca * l_rad
                tip_y = cy + sa * l_rad
                poly = []
                for t in np.linspace(0.0, 1.0, 10):
                    # Tapered organic teardrop petal profile
                    half_w = l_rad * 0.36 * math.sin(t * math.pi) * (0.72 + 0.35 * t)
                    poly.append((cx + ca * l_rad * t + px * half_w, cy + sa * l_rad * t + py * half_w))
                for t in np.linspace(1.0, 0.0, 10):
                    half_w = l_rad * 0.36 * math.sin(t * math.pi) * (0.72 + 0.35 * t)
                    poly.append((cx + ca * l_rad * t - px * half_w, cy + sa * l_rad * t - py * half_w))
                d.polygon(poly, fill=rgb + (alpha,), outline=(44, 72, 42, 190))
                # Delicate radiating petal veins
                for voff in (-0.14, 0.0, 0.14):
                    vx = cx + ca * l_rad * 0.82 + px * l_rad * voff
                    vy = cy + sa * l_rad * 0.82 + py * l_rad * voff
                    d.line([(cx + ca * l_rad * 0.18, cy + sa * l_rad * 0.18), (vx, vy)],
                           fill=(max(0, rgb[0] - 58), max(0, rgb[1] - 54), max(0, rgb[2] - 46), 140), width=2)
        # Shaded calyx cup & softly luminous stamen center
        d.ellipse([cx - rad * 0.28, cy - rad * 0.28, cx + rad * 0.28, cy + rad * 0.28],
                  fill=(28, 60, 32, 220))
        d.ellipse([cx - rad * 0.20, cy - rad * 0.20, cx + rad * 0.20, cy + rad * 0.20],
                  fill=core_rgb + (248,))
        for st in range(12):
            sa = st * (2.0 * math.pi / 12)
            sx = cx + math.cos(sa) * rad * 0.26
            sy = cy + math.sin(sa) * rad * 0.26
            d.line([(cx, cy), (sx, sy)], fill=(235, 255, 192, 180), width=2)
            d.ellipse([sx - 3, sy - 3, sx + 3, sy + 3], fill=(168, 255, 108, 230))

    draw_bloom(138, 168, 114, (196, 232, 186), (222, 248, 206), (132, 232, 92), 8)
    draw_bloom(392, 184, 106, (182, 224, 194), (214, 244, 214), (124, 224, 98), 7)
    draw_bloom(268, 134, 138, (214, 178, 202), (240, 208, 226), (144, 252, 98), 9)
    # Soft misty bottom rim blending into greenhouse fog
    img = img.filter(ImageFilter.GaussianBlur(radius=0.5))
    img.save(ENTITY_TEX / "mirage_blooms.png")

    # Mirage Vista 1: Colossal Mother Greenhouse Dome Ribs & Hanging Vines
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # Dark teal cavernous vault haze
    for y in range(S):
        t = y / (S - 1)
        d.line([(0, y), (S, y)], fill=(18, 30, 32, int(190 * (1.0 - 0.55 * t))))
    # Converging mega-arch iron ribs
    for x0 in range(-128, S + 160, 64):
        d.line([(x0, S), (S // 2, -20)], fill=(48, 58, 54, 240), width=14)
        d.line([(x0 + 6, S), (S // 2 + 2, -20)], fill=(120, 138, 128, 180), width=3)
    for ry in (40, 110, 200, 310, 430):
        d.arc([-160, ry - 80, S + 160, ry + 180], start=180, end=360, fill=(44, 54, 50, 235), width=12)
    # Hanging skyscraper-thick vines & chains
    for vx in (52, 144, 252, 344, 456):
        vh = 260 + (vx * 7) % 210
        d.rectangle([vx - 8, 0, vx + 8, vh], fill=(22, 42, 24, 235))
        for ly in range(40, vh, 36):
            d.ellipse([vx - 20, ly - 8, vx + 20, ly + 8], fill=(34, 68, 34, 215))
    img.save(ENTITY_TEX / "mirage_dome.png")

    # Mirage Vista 2: Parted Fog Abyss (crisp deep Prussian-blue ocean swells vs sculpted amber desert dunes)
    # Sinuous shoreline splits right through the center (x ~= 256) so it reads clearly straight below the sky bridge
    yy, xx = np.mgrid[0:S, 0:S].astype(np.float32)
    coast = (S * 0.50
             + 18.0 * np.sin(yy * 0.022)
             + 9.0 * np.cos(yy * 0.055 + 0.9)
             + 5.0 * np.sin(yy * 0.11))
    dist_coast = xx - coast  # negative = ocean, positive = desert

    # Deep Prussian-blue ocean with high-contrast layered wave swells and pale foam crests
    sw1 = np.sin(yy * 0.11 + xx * 0.045 + 1.8 * np.sin(xx * 0.025))
    sw2 = np.sin(yy * 0.21 - xx * 0.07 + 1.2 * np.cos(yy * 0.04))
    wave_h = 0.62 * sw1 + 0.38 * sw2
    foam_crest = np.clip((wave_h - 0.72) / 0.24, 0.0, 1.0)
    oc_r = np.clip(10 + 18 * (wave_h * 0.5 + 0.5) + 172 * foam_crest, 0, 255)
    oc_g = np.clip(30 + 44 * (wave_h * 0.5 + 0.5) + 184 * foam_crest, 0, 255)
    oc_b = np.clip(58 + 70 * (wave_h * 0.5 + 0.5) + 162 * foam_crest, 0, 255)

    # Sculpted sunlit amber-ochre desert dunes with sharp dark leeward shadow ridges
    dune_phase = yy * 0.052 - xx * 0.038 + 1.6 * np.sin(xx * 0.018 + yy * 0.014)
    dune_ridge = np.abs(np.sin(dune_phase))
    dune_slope = np.cos(dune_phase)
    lit = np.clip(0.5 + 0.5 * dune_slope, 0.0, 1.0)
    shadow = np.clip(1.0 - dune_ridge, 0.0, 1.0)
    ds_r = np.clip(104 + 106 * lit - 38 * shadow, 0, 255)
    ds_g = np.clip(74 + 78 * lit - 32 * shadow, 0, 255)
    ds_b = np.clip(38 + 40 * lit - 20 * shadow, 0, 255)

    # Sharp shoreline chasm & bright surf line right down the middle
    land_mask = np.clip((dist_coast + 4.0) / 8.0, 0.0, 1.0)
    surf_band = np.exp(-((dist_coast + 7.0) / 7.5) ** 2) + 0.55 * np.exp(-((dist_coast + 20.0) / 4.0) ** 2)
    cliff_shadow = np.exp(-((dist_coast - 3.0) / 6.0) ** 2)
    surf_band = np.clip(surf_band, 0.0, 1.0)

    rgb_r = oc_r * (1.0 - land_mask) + ds_r * land_mask
    rgb_g = oc_g * (1.0 - land_mask) + ds_g * land_mask
    rgb_b = oc_b * (1.0 - land_mask) + ds_b * land_mask
    rgb_r = np.clip(rgb_r * (1.0 - 0.52 * cliff_shadow) + 216 * surf_band * (1.0 - land_mask), 0, 255)
    rgb_g = np.clip(rgb_g * (1.0 - 0.52 * cliff_shadow) + 232 * surf_band * (1.0 - land_mask), 0, 255)
    rgb_b = np.clip(rgb_b * (1.0 - 0.52 * cliff_shadow) + 238 * surf_band * (1.0 - land_mask), 0, 255)

    # Full opacity across central 70%, smooth fade only near outer 15% rim
    edge_d = np.maximum(np.abs(xx - S * 0.5) / (S * 0.5), np.abs(yy - S * 0.5) / (S * 0.5))
    fade = np.clip((1.0 - edge_d) / 0.16, 0.0, 1.0)
    alpha = (fade * 250.0).astype(np.uint8)
    abyss = np.stack([rgb_r.astype(np.uint8), rgb_g.astype(np.uint8), rgb_b.astype(np.uint8), alpha], axis=-1)
    Image.fromarray(abyss, "RGBA").save(ENTITY_TEX / "mirage_abyss.png")

    # Phyllodoce entity texture (128x128 segmented olive scales + leafy parapodia)
    E = 128
    p = Image.new("RGBA", (E, E), (52, 74, 42, 255))
    pd = ImageDraw.Draw(p)
    for row in range(0, E, 16):
        shade = 10 if (row // 16) % 2 == 0 else -10
        pd.rectangle([0, row, E, row + 15], fill=(56 + shade, 82 + shade, 44 + shade, 255))
        pd.line([(0, row + 15), (E, row + 15)], fill=(28, 42, 24, 255), width=2)
        for sx in range(8, E, 16):
            pd.ellipse([sx - 4, row + 3, sx + 4, row + 12], fill=(82 + shade, 114 + shade, 64 + shade, 255))
    p.save(ENTITY_ROOT / "phyllodoce.png")

    # Glow eyes / subtle bioluminescent scale rim when enraged
    g = Image.new("RGBA", (E, E), (0, 0, 0, 0))
    gd = ImageDraw.Draw(g)
    gd.ellipse([18, 12, 28, 22], fill=(144, 255, 96, 220))
    gd.ellipse([36, 12, 46, 22], fill=(144, 255, 96, 220))
    gd.line([(8, 60), (120, 60)], fill=(144, 255, 96, 90), width=3)
    g.save(ENTITY_ROOT / "phyllodoce_glow.png")


def main() -> None:
    ensure_dirs()
    build_architectural()
    build_lamps_and_props()
    build_item_icons()
    build_mirage_and_entity_textures()
    ensure_loot_stubs()
    print("Level 13_fd assets generated successfully.")


def ensure_loot_stubs() -> None:
    import re
    if not BLOCKS_JAVA.is_file():
        return
    LOOT_DIR.mkdir(parents=True, exist_ok=True)
    src = BLOCKS_JAVA.read_text(encoding="utf-8")
    for bid in re.findall(r'register\("(l13f_[a-z0-9_]+)"', src):
        p = LOOT_DIR / f"{bid}.json"
        if not p.exists():
            write_json(p, {
                "type": "minecraft:block",
                "pools": [{
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": f"{NS}:{bid}"}],
                    "conditions": [{"condition": "minecraft:survives_explosion"}],
                }],
            })


if __name__ == "__main__":
    main()
