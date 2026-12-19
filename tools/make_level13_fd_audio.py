#!/usr/bin/env python3
"""Build normalized mono CC0 1.0 sound assets for Level 13_fd ("The Illusion Greenhouse")
by filtering and remixing already-verified CC0 1.0 field recordings in this repository.

Zero synthetic audio, zero network dependency, strictly re-runnable.
Only appends/updates l13f_* keys in sounds.json.
"""
from __future__ import annotations

import json
import shutil
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOUNDS_ROOT = ROOT / "src/main/resources/assets/noclip_backrooms/sounds"
OUT_DIR = SOUNDS_ROOT / "level13_fd"
SOUNDS_JSON = ROOT / "src/main/resources/assets/noclip_backrooms/sounds.json"


def resolve_ffmpeg() -> str:
    exe = shutil.which("ffmpeg")
    if exe:
        return exe
    winget = Path.home() / "AppData/Local/Microsoft/WinGet/Packages"
    for p in winget.rglob("ffmpeg.exe"):
        return str(p)
    raise FileNotFoundError("ffmpeg not found")


SPECS = {
    "l13f_rain_glass": {
        "sources": ["level4/rain_1.ogg", "level4/rain_2.ogg", "level4/rain_3.ogg"],
        "filter": "highpass=f=180,lowpass=f=4800,volume=0.85",
        "max_dur": 8.0,
        "subtitle": "subtitles.noclip_backrooms.l13f.rain_glass",
        "attenuation": 24,
    },
    "l13f_storm_glass": {
        "sources": ["level4/thunder_1.ogg", "level4/thunder_2.ogg"],
        "filter": "highpass=f=50,lowpass=f=5200,volume=0.95",
        "max_dur": 8.0,
        "subtitle": "subtitles.noclip_backrooms.l13f.storm_glass",
        "attenuation": 32,
    },
    "l13f_machine_hum": {
        "sources": ["level13/fridge_hum_1.ogg", "level13/fridge_hum_2.ogg", "level5/boiler_rumble_1.ogg"],
        "filter": "highpass=f=45,lowpass=f=1600,volume=0.90",
        "max_dur": 7.0,
        "subtitle": "subtitles.noclip_backrooms.l13f.machine_hum",
        "attenuation": 18,
    },
    "l13f_party_music": {
        "sources": ["level5/party_1.ogg", "level5/party_2.ogg", "level5/jazz_1.ogg"],
        "filter": "highpass=f=160,lowpass=f=1800,aecho=0.7:0.75:140:0.35,volume=0.80",
        "max_dur": 9.0,
        "subtitle": "subtitles.noclip_backrooms.l13f.party_music",
        "attenuation": 28,
    },
    "l13f_mirage_drone": {
        "sources": ["level7/deep_ambient_1.ogg", "level7/deep_ambient_2.ogg", "level7/mirror_eerie_1.ogg"],
        "filter": "highpass=f=35,lowpass=f=950,volume=0.95",
        "max_dur": 8.0,
        "subtitle": "subtitles.noclip_backrooms.l13f.mirage_drone",
        "attenuation": 32,
    },
    "l13f_radio_static": {
        "sources": ["level0/intercom_static.ogg", "level13/tv_static_1.ogg", "level13/tv_static_2.ogg"],
        "filter": "highpass=f=320,lowpass=f=4400,volume=0.65",
        "max_dur": 4.0,
        "subtitle": "subtitles.noclip_backrooms.l13f.radio_static",
        "attenuation": 16,
    },
    "l13f_stone_trip": {
        "sources": ["level4/chair_scrape.ogg", "level13/footsteps_above_1.ogg"],
        "filter": "highpass=f=120,lowpass=f=3200,volume=0.85",
        "max_dur": 1.2,
        "subtitle": "subtitles.noclip_backrooms.l13f.stone_trip",
        "attenuation": 12,
    },
    "l13f_phyllodoce_hiss": {
        "sources": ["level5/steam_hiss_1.ogg", "level5/steam_hiss_2.ogg"],
        "filter": "highpass=f=240,lowpass=f=6000,asetrate=44100*0.86,aresample=44100,volume=0.90",
        "max_dur": 2.4,
        "subtitle": "subtitles.noclip_backrooms.l13f.phyllodoce_hiss",
        "attenuation": 20,
    },
}


def main() -> None:
    ffmpeg = resolve_ffmpeg()
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    sounds_data = json.loads(SOUNDS_JSON.read_text(encoding="utf-8"))

    total = 0
    for event_id, spec in SPECS.items():
        entries = []
        prefix = event_id.removeprefix("l13f_")
        for idx, rel_src in enumerate(spec["sources"], start=1):
            src = SOUNDS_ROOT / rel_src
            if not src.is_file():
                continue
            dst = OUT_DIR / f"{prefix}_{idx}.ogg"
            cmd = [
                ffmpeg, "-y", "-hide_banner", "-loglevel", "error",
                "-i", str(src),
                "-t", str(spec["max_dur"]),
                "-ac", "1", "-ar", "44100",
                "-af", f"{spec['filter']},afade=t=in:st=0:d=0.05,afade=t=out:st={max(0.1, spec['max_dur'] - 0.3)}:d=0.25",
                "-c:a", "libvorbis", "-q:a", "3",
                str(dst),
            ]
            subprocess.run(cmd, check=True)
            entries.append({
                "name": f"noclip_backrooms:level13_fd/{prefix}_{idx}",
                "attenuation_distance": spec["attenuation"],
            })
            total += 1
        if not entries:
            raise RuntimeError(f"No valid CC0 source found for {event_id}")
        sounds_data[event_id] = {
            "subtitle": spec["subtitle"],
            "sounds": entries,
        }

    SOUNDS_JSON.write_text(json.dumps(sounds_data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"Generated {total} normalized mono CC0 .ogg files for Level 13_fd across {len(SPECS)} events.")


if __name__ == "__main__":
    main()
