#!/usr/bin/env python3
"""Download, normalize, validate, and register real CC0 1.0 audio for Level 13.

Zero procedural/synthetic audio fallback: every sound effect in ``sounds/level13/``
comes from an explicit CC0 1.0 (Public Domain Dedication) recording on
Freesound.org or Wikimedia Commons.

Usage:
    python tools/make_level13_audio.py
    python tools/make_level13_audio.py --print-credits
"""

from __future__ import annotations

import argparse
import json
import math
import os
import re
import shutil
import struct
import subprocess
import sys
import tempfile
import time
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOUNDS_DIR = ROOT / "src/main/resources/assets/noclip_backrooms/sounds/level13"
SOUNDS_JSON = ROOT / "src/main/resources/assets/noclip_backrooms/sounds.json"
ZH_TW_JSON = ROOT / "src/main/resources/assets/noclip_backrooms/lang/zh_tw.json"
EN_US_JSON = ROOT / "src/main/resources/assets/noclip_backrooms/lang/en_us.json"
CACHE_DIR = ROOT / "tools/.cache/level13_audio"

USER_AGENT = "NoClipBackrooms-AudioBuilder/1.0 (+https://github.com/noclip-backrooms; mailto:dev@example.invalid)"

if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(line_buffering=True)
if hasattr(sys.stderr, "reconfigure"):
    sys.stderr.reconfigure(line_buffering=True)


def _resolve_ffmpeg_tools() -> tuple[str, str]:
    ffmpeg = shutil.which("ffmpeg")
    ffprobe = shutil.which("ffprobe")
    if ffmpeg and ffprobe:
        return ffmpeg, ffprobe
    winget_root = Path.home() / "AppData/Local/Microsoft/WinGet/Packages"
    if winget_root.is_dir():
        for exe in winget_root.rglob("ffmpeg.exe"):
            probe = exe.with_name("ffprobe.exe")
            if probe.is_file():
                return str(exe), str(probe)
    raise FileNotFoundError("ffmpeg and ffprobe are required on PATH or WinGet Packages")


FFMPEG, FFPROBE = _resolve_ffmpeg_tools()

EVENT_SPECS = {
    "l13_corridor_hum": {
        "file_prefix": "corridor_hum",
        "subtitle_key": "subtitles.noclip_backrooms.level13.corridor_hum",
        "subtitle_zh": "走廊日光燈低鳴",
        "subtitle_en": "Corridor ballasts hum",
        "max_dur": 9.0,
        "target_db": -16.0,
        "strip": False,
        "fade": 0.35,
        "filter_chain": "highpass=f=60,lowpass=f=7000",
        "attenuation_distance": 16,
        "volume": 0.7,
    },
    "l13_apartment_ambience": {
        "file_prefix": "apartment_ambience",
        "subtitle_key": "subtitles.noclip_backrooms.level13.apartment_ambience",
        "subtitle_zh": "空蕩公寓室內低鳴",
        "subtitle_en": "Vacant apartment hums quietly",
        "max_dur": 9.0,
        "target_db": -17.0,
        "strip": False,
        "fade": 0.35,
        "filter_chain": "highpass=f=50,lowpass=f=7500",
        "attenuation_distance": 14,
        "volume": 0.65,
    },
    "l13_fridge_hum": {
        "file_prefix": "fridge_hum",
        "subtitle_key": "subtitles.noclip_backrooms.level13.fridge_hum",
        "subtitle_zh": "冰箱壓縮機啟動",
        "subtitle_en": "Refrigerator compressor hums",
        "max_dur": 7.5,
        "target_db": -15.0,
        "strip": True,
        "fade": 0.25,
        "filter_chain": "highpass=f=45,lowpass=f=5500",
        "attenuation_distance": 14,
        "volume": 0.75,
    },
    "l13_knock_muffled": {
        "file_prefix": "knock_muffled",
        "subtitle_key": "subtitles.noclip_backrooms.level13.knock_muffled",
        "subtitle_zh": "隔牆傳來悶響敲門",
        "subtitle_en": "Muffled knocking behind a wall",
        "max_dur": 3.5,
        "target_db": -14.0,
        "strip": True,
        "fade": 0.05,
        "filter_chain": "highpass=f=70,lowpass=f=1800",
        "attenuation_distance": 20,
        "volume": 0.85,
    },
    "l13_tv_static": {
        "file_prefix": "tv_static",
        "subtitle_key": "subtitles.noclip_backrooms.level13.tv_static",
        "subtitle_zh": "電視傳出雪花雜訊",
        "subtitle_en": "Static crackles from an old TV",
        "max_dur": 6.5,
        "target_db": -16.0,
        "strip": True,
        "fade": 0.20,
        "filter_chain": "highpass=f=200,lowpass=f=8500",
        "attenuation_distance": 16,
        "volume": 0.75,
    },
    "l13_elevator_bell": {
        "file_prefix": "elevator_bell",
        "subtitle_key": "subtitles.noclip_backrooms.level13.elevator_bell",
        "subtitle_zh": "空電梯門鈴響起",
        "subtitle_en": "An empty elevator dings",
        "max_dur": 4.0,
        "target_db": -14.0,
        "strip": True,
        "fade": 0.10,
        "filter_chain": "highpass=f=180,lowpass=f=11000",
        "attenuation_distance": 22,
        "volume": 0.8,
    },
    "l13_elevator_move": {
        "file_prefix": "elevator_move",
        "subtitle_key": "subtitles.noclip_backrooms.level13.elevator_move",
        "subtitle_zh": "電梯井鋼索與機械運轉聲",
        "subtitle_en": "Elevator cables and motor rumble",
        "max_dur": 6.5,
        "target_db": -15.0,
        "strip": True,
        "fade": 0.25,
        "filter_chain": "highpass=f=45,lowpass=f=7500",
        "attenuation_distance": 20,
        "volume": 0.8,
    },
    "l13_yellow_buzz": {
        "file_prefix": "yellow_buzz",
        "subtitle_key": "subtitles.noclip_backrooms.level13.yellow_buzz",
        "subtitle_zh": "黃牆滲出細微靜電聲",
        "subtitle_en": "Static buzzes from a yellow wall",
        "max_dur": 6.5,
        "target_db": -16.0,
        "strip": True,
        "fade": 0.20,
        "filter_chain": "highpass=f=100,lowpass=f=9000",
        "attenuation_distance": 12,
        "volume": 0.75,
    },
    "l13_groan": {
        "file_prefix": "groan",
        "subtitle_key": "subtitles.noclip_backrooms.level13.groan",
        "subtitle_zh": "樓板低沉呻吟",
        "subtitle_en": "Concrete slabs groan overhead",
        "max_dur": 7.0,
        "target_db": -14.0,
        "strip": True,
        "fade": 0.25,
        "filter_chain": "highpass=f=35,lowpass=f=4000",
        "attenuation_distance": 24,
        "volume": 0.8,
    },
    "l13_footsteps_above": {
        "file_prefix": "footsteps_above",
        "subtitle_key": "subtitles.noclip_backrooms.level13.footsteps_above",
        "subtitle_zh": "頭頂傳來上樓腳步聲",
        "subtitle_en": "Footsteps climb above the top floor",
        "max_dur": 6.0,
        "target_db": -14.0,
        "strip": True,
        "fade": 0.15,
        "filter_chain": "highpass=f=60,lowpass=f=2200",
        "attenuation_distance": 20,
        "volume": 0.75,
    },
}

SOURCES = {
    "l13_corridor_hum": [
        {
            "id": "fs_767055",
            "platform": "Freesound.org",
            "author": "ThabzMalik",
            "title": "Fluorescent lights turning on and off",
            "url": "https://freesound.org/people/ThabzMalik/sounds/767055/",
            "download_url": "https://cdn.freesound.org/previews/767/767055_15764451-hq.mp3",
            "license": "CC0 1.0",
            "duration": 8.43913
        },
        {
            "id": "fs_777053",
            "platform": "Freesound.org",
            "author": "kentspublicdomain",
            "title": "Flickering Fluorescent Light with Background Hum (Seamless Loop, 44100 Hz Mono)",
            "url": "https://freesound.org/people/kentspublicdomain/sounds/777053/",
            "download_url": "https://cdn.freesound.org/previews/777/777053_5583936-hq.mp3",
            "license": "CC0 1.0",
            "duration": 8.99508
        },
        {
            "id": "fs_531063",
            "platform": "Freesound.org",
            "author": "ImpendingOfficial",
            "title": "FluorescentLight.m4a",
            "url": "https://freesound.org/people/ImpendingOfficial/sounds/531063/",
            "download_url": "https://cdn.freesound.org/previews/531/531063_11418980-hq.mp3",
            "license": "CC0 1.0",
            "duration": 19.9459
        },
        {
            "id": "fs_451918",
            "platform": "Freesound.org",
            "author": "kyles",
            "title": "room tone depanneur corner store fluorescent light only hum Montreal, Canada.flac",
            "url": "https://freesound.org/people/kyles/sounds/451918/",
            "download_url": "https://cdn.freesound.org/previews/451/451918_612689-hq.mp3",
            "license": "CC0 1.0",
            "duration": 55.8224
        },
        {
            "id": "fs_637546",
            "platform": "Freesound.org",
            "author": "kyles",
            "title": "fluorescent light turn on hum buzz various.flac",
            "url": "https://freesound.org/people/kyles/sounds/637546/",
            "download_url": "https://cdn.freesound.org/previews/637/637546_612689-hq.mp3",
            "license": "CC0 1.0",
            "duration": 93.7099
        },
        {
            "id": "fs_454098",
            "platform": "Freesound.org",
            "author": "kyles",
            "title": "neon tube fluorescent light hum cu2.flac",
            "url": "https://freesound.org/people/kyles/sounds/454098/",
            "download_url": "https://cdn.freesound.org/previews/454/454098_612689-hq.mp3",
            "license": "CC0 1.0",
            "duration": 81.625
        },
        {
            "id": "fs_383657",
            "platform": "Freesound.org",
            "author": "deleted_user_7146007",
            "title": "Fluorescent Light Hum",
            "url": "https://freesound.org/people/deleted_user_7146007/sounds/383657/",
            "download_url": "https://cdn.freesound.org/previews/383/383657_7146007-hq.mp3",
            "license": "CC0 1.0",
            "duration": 19.1333
        },
        {
            "id": "fs_125064",
            "platform": "Freesound.org",
            "author": "EverydaySounds",
            "title": "Faulty Fluorescent Light Starter & Hum.wav",
            "url": "https://freesound.org/people/EverydaySounds/sounds/125064/",
            "download_url": "https://cdn.freesound.org/previews/125/125064_2273054-hq.mp3",
            "license": "CC0 1.0",
            "duration": 22.4919
        },
        {
            "id": "fs_119838",
            "platform": "Freesound.org",
            "author": "kbnevel",
            "title": "Flourescentlight_hum.aif",
            "url": "https://freesound.org/people/kbnevel/sounds/119838/",
            "download_url": "https://cdn.freesound.org/previews/119/119838_1990690-hq.mp3",
            "license": "CC0 1.0",
            "duration": 11.9014
        },
        {
            "id": "fs_676841",
            "platform": "Freesound.org",
            "author": "Brokkolix",
            "title": "Noisy old fluorescent light",
            "url": "https://freesound.org/people/Brokkolix/sounds/676841/",
            "download_url": "https://cdn.freesound.org/previews/676/676841_11690710-hq.mp3",
            "license": "CC0 1.0",
            "duration": 75.9046
        }
    ],
    "l13_apartment_ambience": [
        {
            "id": "fs_565536",
            "platform": "Freesound.org",
            "author": "visionear",
            "title": "Room tone Medium living room Apartment suburbia wood floor edlarez vsnr.wav",
            "url": "https://freesound.org/people/visionear/sounds/565536/",
            "download_url": "https://cdn.freesound.org/previews/565/565536_10869493-hq.mp3",
            "license": "CC0 1.0",
            "duration": 32.6886
        },
        {
            "id": "fs_450922",
            "platform": "Freesound.org",
            "author": "kyles",
            "title": "room tone fridge apartment kitchen1 closer",
            "url": "https://freesound.org/people/kyles/sounds/450922/",
            "download_url": "https://cdn.freesound.org/previews/450/450922_612689-hq.mp3",
            "license": "CC0 1.0",
            "duration": 97.7067
        },
        {
            "id": "fs_458871",
            "platform": "Freesound.org",
            "author": "qreiff",
            "title": "Room Tone - Large Interior with AC.wav",
            "url": "https://freesound.org/people/qreiff/sounds/458871/",
            "download_url": "https://cdn.freesound.org/previews/458/458871_3531195-hq.mp3",
            "license": "CC0 1.0",
            "duration": 81.568
        },
        {
            "id": "fs_637796",
            "platform": "Freesound.org",
            "author": "kyles",
            "title": "room tone apartment kitchen quiet +fridge, drips.flac",
            "url": "https://freesound.org/people/kyles/sounds/637796/",
            "download_url": "https://cdn.freesound.org/previews/637/637796_612689-hq.mp3",
            "license": "CC0 1.0",
            "duration": 25.6179
        },
        {
            "id": "fs_426767",
            "platform": "Freesound.org",
            "author": "cMilan",
            "title": "Apartment Room Tone.wav",
            "url": "https://freesound.org/people/cMilan/sounds/426767/",
            "download_url": "https://cdn.freesound.org/previews/426/426767_7905750-hq.mp3",
            "license": "CC0 1.0",
            "duration": 20.1057
        },
        {
            "id": "fs_329533",
            "platform": "Freesound.org",
            "author": "leonelmail",
            "title": "Room Tone In An Apartment Living Room 2",
            "url": "https://freesound.org/people/leonelmail/sounds/329533/",
            "download_url": "https://cdn.freesound.org/previews/329/329533_4437257-hq.mp3",
            "license": "CC0 1.0",
            "duration": 17.3072
        },
        {
            "id": "fs_329568",
            "platform": "Freesound.org",
            "author": "leonelmail",
            "title": "Room Tone Apartment Small Bachelor",
            "url": "https://freesound.org/people/leonelmail/sounds/329568/",
            "download_url": "https://cdn.freesound.org/previews/329/329568_4437257-hq.mp3",
            "license": "CC0 1.0",
            "duration": 46.068
        },
        {
            "id": "fs_427851",
            "platform": "Freesound.org",
            "author": "leonelmail",
            "title": "Empty Room Tone 4 - Large room background traffic",
            "url": "https://freesound.org/people/leonelmail/sounds/427851/",
            "download_url": "https://cdn.freesound.org/previews/427/427851_4437257-hq.mp3",
            "license": "CC0 1.0",
            "duration": 266.007
        }
    ],
    "l13_fridge_hum": [
        {
            "id": "fs_877268",
            "platform": "Freesound.org",
            "author": "adamdavidsmith",
            "title": "Refrigerator Hum",
            "url": "https://freesound.org/people/adamdavidsmith/sounds/877268/",
            "download_url": "https://cdn.freesound.org/previews/877/877268_1501590-hq.mp3",
            "license": "CC0 1.0",
            "duration": 61.0568
        },
        {
            "id": "fs_485953",
            "platform": "Freesound.org",
            "author": "aunrea",
            "title": "Refrigerator Hum",
            "url": "https://freesound.org/people/aunrea/sounds/485953/",
            "download_url": "https://cdn.freesound.org/previews/485/485953_7932944-hq.mp3",
            "license": "CC0 1.0",
            "duration": 28.1591
        },
        {
            "id": "fs_740110",
            "platform": "Freesound.org",
            "author": "FOSSarts",
            "title": "Large Refrigerator compressor hum 1",
            "url": "https://freesound.org/people/FOSSarts/sounds/740110/",
            "download_url": "https://cdn.freesound.org/previews/740/740110_14631530-hq.mp3",
            "license": "CC0 1.0",
            "duration": 11.8067
        },
        {
            "id": "fs_637570",
            "platform": "Freesound.org",
            "author": "kyles",
            "title": "fridge refrigerator compressor light hum not active with nice airy kitchen tone +small perspective shifts.flac",
            "url": "https://freesound.org/people/kyles/sounds/637570/",
            "download_url": "https://cdn.freesound.org/previews/637/637570_612689-hq.mp3",
            "license": "CC0 1.0",
            "duration": 40.7407
        },
        {
            "id": "fs_338115",
            "platform": "Freesound.org",
            "author": "SpliceSound",
            "title": "Residential kitchen roomtone, refrigerator fridge hum.wav",
            "url": "https://freesound.org/people/SpliceSound/sounds/338115/",
            "download_url": "https://cdn.freesound.org/previews/338/338115_1480854-hq.mp3",
            "license": "CC0 1.0",
            "duration": 51.165
        },
        {
            "id": "fs_651210",
            "platform": "Freesound.org",
            "author": "RCSound99",
            "title": "Refrigerator humming",
            "url": "https://freesound.org/people/RCSound99/sounds/651210/",
            "download_url": "https://cdn.freesound.org/previews/651/651210_14308672-hq.mp3",
            "license": "CC0 1.0",
            "duration": 31.1844
        },
        {
            "id": "fs_431209",
            "platform": "Freesound.org",
            "author": "buzzatsea",
            "title": "sounds kitchen refrigerator fridge open close rummaging jars plastic hum of motor kicks on at end - homemade.wav",
            "url": "https://freesound.org/people/buzzatsea/sounds/431209/",
            "download_url": "https://cdn.freesound.org/previews/431/431209_3298379-hq.mp3",
            "license": "CC0 1.0",
            "duration": 50.083
        },
        {
            "id": "fs_818086",
            "platform": "Freesound.org",
            "author": "quehablas",
            "title": "MACHAppl_Brazil-Machines, Appliances, Refrigerator, fridge, loud hum, light frequency, interior, Apartment, Rio de Janeiro, Zoom H6, contact mic_BF_mono",
            "url": "https://freesound.org/people/quehablas/sounds/818086/",
            "download_url": "https://cdn.freesound.org/previews/818/818086_12698134-hq.mp3",
            "license": "CC0 1.0",
            "duration": 179.896
        }
    ],
    "l13_knock_muffled": [
        {
            "id": "wm_34803865",
            "platform": "Wikimedia Commons",
            "author": "Mx. Granger",
            "title": "Door knocker audio",
            "url": "https://commons.wikimedia.org/wiki/File:Door_knocker_audio.ogg",
            "download_url": "https://upload.wikimedia.org/wikipedia/commons/7/7c/Door_knocker_audio.ogg?utm_source=commons.wikimedia.org&utm_campaign=imageinfo&utm_content=original",
            "license": "CC0 1.0",
            "duration": 4.0
        },
        {
            "id": "fs_573835",
            "platform": "Freesound.org",
            "author": "TRP",
            "title": "Door knocks wood close 77mel 191026.wav",
            "url": "https://freesound.org/people/TRP/sounds/573835/",
            "download_url": "https://cdn.freesound.org/previews/573/573835_97550-hq.mp3",
            "license": "CC0 1.0",
            "duration": 30.5958
        },
        {
            "id": "fs_865364",
            "platform": "Freesound.org",
            "author": "Valerie-Vivegnis",
            "title": "26.07.26- Knocking on Wooden Door 6",
            "url": "https://freesound.org/people/Valerie-Vivegnis/sounds/865364/",
            "download_url": "https://cdn.freesound.org/previews/865/865364_15375955-hq.mp3",
            "license": "CC0 1.0",
            "duration": 2.0
        },
        {
            "id": "fs_637644",
            "platform": "Freesound.org",
            "author": "kyles",
            "title": "knock on wood door kinda roomy bgsound.flac",
            "url": "https://freesound.org/people/kyles/sounds/637644/",
            "download_url": "https://cdn.freesound.org/previews/637/637644_612689-hq.mp3",
            "license": "CC0 1.0",
            "duration": 1.46815
        },
        {
            "id": "fs_446252",
            "platform": "Freesound.org",
            "author": "lukiacostello",
            "title": "Knocking Then Pounding on Wood Screen Door",
            "url": "https://freesound.org/people/lukiacostello/sounds/446252/",
            "download_url": "https://cdn.freesound.org/previews/446/446252_932203-hq.mp3",
            "license": "CC0 1.0",
            "duration": 30.625
        },
        {
            "id": "fs_553297",
            "platform": "Freesound.org",
            "author": "sukondi",
            "title": "Knock on Door/Wood | Knocking 3 Times on Wood.mp3",
            "url": "https://freesound.org/people/sukondi/sounds/553297/",
            "download_url": "https://cdn.freesound.org/previews/553/553297_12361046-hq.mp3",
            "license": "CC0 1.0",
            "duration": 1.6076
        },
        {
            "id": "fs_629987",
            "platform": "Freesound.org",
            "author": "Flem0527",
            "title": "Knocking on Wood Door (1)",
            "url": "https://freesound.org/people/Flem0527/sounds/629987/",
            "download_url": "https://cdn.freesound.org/previews/629/629987_12715066-hq.mp3",
            "license": "CC0 1.0",
            "duration": 0.704422
        },
        {
            "id": "fs_193873",
            "platform": "Freesound.org",
            "author": "Ligidium",
            "title": "Door Knock - 42.wav",
            "url": "https://freesound.org/people/Ligidium/sounds/193873/",
            "download_url": "https://cdn.freesound.org/previews/193/193873_3276562-hq.mp3",
            "license": "CC0 1.0",
            "duration": 2.99717
        },
        {
            "id": "fs_168101",
            "platform": "Freesound.org",
            "author": "unfa",
            "title": "Neighbour Hammer",
            "url": "https://freesound.org/people/unfa/sounds/168101/",
            "download_url": "https://cdn.freesound.org/previews/168/168101_1038806-hq.mp3",
            "license": "CC0 1.0",
            "duration": 144.832
        }
    ],
    "l13_tv_static": [
        {
            "id": "fs_869489",
            "platform": "Freesound.org",
            "author": "jasonlee3071",
            "title": "Radio_TV static",
            "url": "https://freesound.org/people/jasonlee3071/sounds/869489/",
            "download_url": "https://cdn.freesound.org/previews/869/869489_7413715-hq.mp3",
            "license": "CC0 1.0",
            "duration": 23.1456
        },
        {
            "id": "fs_766740",
            "platform": "Freesound.org",
            "author": "OMogadime",
            "title": "ELECBuzz_TV Static_ODIMog_OWISFX",
            "url": "https://freesound.org/people/OMogadime/sounds/766740/",
            "download_url": "https://cdn.freesound.org/previews/766/766740_16546279-hq.mp3",
            "license": "CC0 1.0",
            "duration": 12.0
        },
        {
            "id": "fs_721495",
            "platform": "Freesound.org",
            "author": "synth2",
            "title": "Static TV Sound",
            "url": "https://freesound.org/people/synth2/sounds/721495/",
            "download_url": "https://cdn.freesound.org/previews/721/721495_2381713-hq.mp3",
            "license": "CC0 1.0",
            "duration": 7.25333
        },
        {
            "id": "fs_542635",
            "platform": "Freesound.org",
            "author": "Warrick_Lendon",
            "title": "Tv static render.wav",
            "url": "https://freesound.org/people/Warrick_Lendon/sounds/542635/",
            "download_url": "https://cdn.freesound.org/previews/542/542635_10974698-hq.mp3",
            "license": "CC0 1.0",
            "duration": 12.5
        },
        {
            "id": "fs_765159",
            "platform": "Freesound.org",
            "author": "MieckevanHoek",
            "title": "TV static",
            "url": "https://freesound.org/people/MieckevanHoek/sounds/765159/",
            "download_url": "https://cdn.freesound.org/previews/765/765159_15764256-hq.mp3",
            "license": "CC0 1.0",
            "duration": 10.4258
        },
        {
            "id": "fs_840392",
            "platform": "Freesound.org",
            "author": "Ultra-Edward",
            "title": "TV Static",
            "url": "https://freesound.org/people/Ultra-Edward/sounds/840392/",
            "download_url": "https://cdn.freesound.org/previews/840/840392_16786392-hq.mp3",
            "license": "CC0 1.0",
            "duration": 29.5147
        },
        {
            "id": "fs_154674",
            "platform": "Freesound.org",
            "author": "crcavol",
            "title": "TV_Light_Static.aif",
            "url": "https://freesound.org/people/crcavol/sounds/154674/",
            "download_url": "https://cdn.freesound.org/previews/154/154674_2592500-hq.mp3",
            "license": "CC0 1.0",
            "duration": 4.79998
        },
        {
            "id": "fs_826949",
            "platform": "Freesound.org",
            "author": "HotSoundsGuy",
            "title": "Digital Static from TV",
            "url": "https://freesound.org/people/HotSoundsGuy/sounds/826949/",
            "download_url": "https://cdn.freesound.org/previews/826/826949_17516905-hq.mp3",
            "license": "CC0 1.0",
            "duration": 17.428
        }
    ],
    "l13_elevator_bell": [
        {
            "id": "fs_62611",
            "platform": "Freesound.org",
            "author": "bsumusictech",
            "title": "elevator_ding.wav",
            "url": "https://freesound.org/people/bsumusictech/sounds/62611/",
            "download_url": "https://cdn.freesound.org/previews/62/62611_791247-hq.mp3",
            "license": "CC0 1.0",
            "duration": 53.8456
        },
        {
            "id": "fs_879807",
            "platform": "Freesound.org",
            "author": "Qvantor",
            "title": "Elevator Ding",
            "url": "https://freesound.org/people/Qvantor/sounds/879807/",
            "download_url": "https://cdn.freesound.org/previews/879/879807_19512113-hq.mp3",
            "license": "CC0 1.0",
            "duration": 1.92465
        },
        {
            "id": "fs_788698",
            "platform": "Freesound.org",
            "author": "T.I.B",
            "title": "Elevator_Door_Ding",
            "url": "https://freesound.org/people/T.I.B/sounds/788698/",
            "download_url": "https://cdn.freesound.org/previews/788/788698_16827643-hq.mp3",
            "license": "CC0 1.0",
            "duration": 34.9
        },
        {
            "id": "fs_715669",
            "platform": "Freesound.org",
            "author": "TRP",
            "title": "130517 elevator door open ding talking hotel NYC",
            "url": "https://freesound.org/people/TRP/sounds/715669/",
            "download_url": "https://cdn.freesound.org/previews/715/715669_97550-hq.mp3",
            "license": "CC0 1.0",
            "duration": 9.728
        },
        {
            "id": "fs_576359",
            "platform": "Freesound.org",
            "author": "TRP",
            "title": "Elevator ding door open close, noisy, 10.mp3",
            "url": "https://freesound.org/people/TRP/sounds/576359/",
            "download_url": "https://cdn.freesound.org/previews/576/576359_97550-hq.mp3",
            "license": "CC0 1.0",
            "duration": 21.2557
        },
        {
            "id": "fs_476800",
            "platform": "Freesound.org",
            "author": "jamie7001",
            "title": "elevator door and ding",
            "url": "https://freesound.org/people/jamie7001/sounds/476800/",
            "download_url": "https://cdn.freesound.org/previews/476/476800_4425004-hq.mp3",
            "license": "CC0 1.0",
            "duration": 15.4137
        },
        {
            "id": "fs_467299",
            "platform": "Freesound.org",
            "author": "XfiXy8",
            "title": "Elevator Ding.wav",
            "url": "https://freesound.org/people/XfiXy8/sounds/467299/",
            "download_url": "https://cdn.freesound.org/previews/467/467299_9895957-hq.mp3",
            "license": "CC0 1.0",
            "duration": 4.0
        },
        {
            "id": "fs_588718",
            "platform": "Freesound.org",
            "author": "collierhs_colinlib",
            "title": "Elevator Ding",
            "url": "https://freesound.org/people/collierhs_colinlib/sounds/588718/",
            "download_url": "https://cdn.freesound.org/previews/588/588718_13288396-hq.mp3",
            "license": "CC0 1.0",
            "duration": 0.671927
        }
    ],
    "l13_elevator_move": [
        {
            "id": "fs_776157",
            "platform": "Freesound.org",
            "author": "soundandmelodies",
            "title": "SFX-Elevator,Door,Pull,Creeks",
            "url": "https://freesound.org/people/soundandmelodies/sounds/776157/",
            "download_url": "https://cdn.freesound.org/previews/776/776157_10924423-hq.mp3",
            "license": "CC0 1.0",
            "duration": 82.3627
        },
        {
            "id": "fs_153292",
            "platform": "Freesound.org",
            "author": "gerardcatala",
            "title": "Elevator door opening",
            "url": "https://freesound.org/people/gerardcatala/sounds/153292/",
            "download_url": "https://cdn.freesound.org/previews/153/153292_2358240-hq.mp3",
            "license": "CC0 1.0",
            "duration": 2.89367
        },
        {
            "id": "fs_364981",
            "platform": "Freesound.org",
            "author": "Gutek",
            "title": "elevator going up open closed door 20161025.wav",
            "url": "https://freesound.org/people/Gutek/sounds/364981/",
            "download_url": "https://cdn.freesound.org/previews/364/364981_121632-hq.mp3",
            "license": "CC0 1.0",
            "duration": 31.7565
        },
        {
            "id": "fs_634352",
            "platform": "Freesound.org",
            "author": "jchamusantana",
            "title": "Elevator Sounds - Door Opening.wav",
            "url": "https://freesound.org/people/jchamusantana/sounds/634352/",
            "download_url": "https://cdn.freesound.org/previews/634/634352_13787422-hq.mp3",
            "license": "CC0 1.0",
            "duration": 33.375
        },
        {
            "id": "fs_202604",
            "platform": "Freesound.org",
            "author": "Rshai",
            "title": "Opening an elevator door sample.wav",
            "url": "https://freesound.org/people/Rshai/sounds/202604/",
            "download_url": "https://cdn.freesound.org/previews/202/202604_3057376-hq.mp3",
            "license": "CC0 1.0",
            "duration": 2.5
        },
        {
            "id": "fs_475232",
            "platform": "Freesound.org",
            "author": "Sheyvan",
            "title": "Elevator Ride 5",
            "url": "https://freesound.org/people/Sheyvan/sounds/475232/",
            "download_url": "https://cdn.freesound.org/previews/475/475232_3248005-hq.mp3",
            "license": "CC0 1.0",
            "duration": 36.6018
        }
    ],
    "l13_yellow_buzz": [
        {
            "id": "fs_470975",
            "platform": "Freesound.org",
            "author": "jjboeke",
            "title": "Buzz and Murmurs",
            "url": "https://freesound.org/people/jjboeke/sounds/470975/",
            "download_url": "https://cdn.freesound.org/previews/470/470975_9978056-hq.mp3",
            "license": "CC0 1.0",
            "duration": 15.3235
        },
        {
            "id": "fs_572700",
            "platform": "Freesound.org",
            "author": "TRP",
            "title": "181109 Electric buzz hum light fluorescent drone Dance Studio TORONTO.flac",
            "url": "https://freesound.org/people/TRP/sounds/572700/",
            "download_url": "https://cdn.freesound.org/previews/572/572700_97550-hq.mp3",
            "license": "CC0 1.0",
            "duration": 39.696
        },
        {
            "id": "fs_848744",
            "platform": "Freesound.org",
            "author": "nicotep",
            "title": "Vent Ligne Haute Tension 1",
            "url": "https://freesound.org/people/nicotep/sounds/848744/",
            "download_url": "https://cdn.freesound.org/previews/848/848744_7529214-hq.mp3",
            "license": "CC0 1.0",
            "duration": 388.0
        },
        {
            "id": "fs_577279",
            "platform": "Freesound.org",
            "author": "TRP",
            "title": "Fan, buzz, electrical, Walmer Theatre, 2011.wav",
            "url": "https://freesound.org/people/TRP/sounds/577279/",
            "download_url": "https://cdn.freesound.org/previews/577/577279_97550-hq.mp3",
            "license": "CC0 1.0",
            "duration": 24.5714
        },
        {
            "id": "fs_776446",
            "platform": "Freesound.org",
            "author": "pryanic",
            "title": "ELECArc_Electric arc hum and buzz. A longer movement of electricity, a power station switching arc when decoupled. designed with synth_Anton Bushinskiy_AB FX",
            "url": "https://freesound.org/people/pryanic/sounds/776446/",
            "download_url": "https://cdn.freesound.org/previews/776/776446_11318300-hq.mp3",
            "license": "CC0 1.0",
            "duration": 194.934
        },
        {
            "id": "fs_157280",
            "platform": "Freesound.org",
            "author": "felix.blume",
            "title": "Wind howling in an electric transformer box on the High Atlas mountain (Morocco).",
            "url": "https://freesound.org/people/felix.blume/sounds/157280/",
            "download_url": "https://cdn.freesound.org/previews/157/157280_1661766-hq.mp3",
            "license": "CC0 1.0",
            "duration": 90.0186
        },
        {
            "id": "fs_869782",
            "platform": "Freesound.org",
            "author": "bassimat",
            "title": "Electromagnetic Glitches, Scratches and Delicate Electrical Buzzes",
            "url": "https://freesound.org/people/bassimat/sounds/869782/",
            "download_url": "https://cdn.freesound.org/previews/869/869782_15636277-hq.mp3",
            "license": "CC0 1.0",
            "duration": 65.6
        },
        {
            "id": "fs_710538",
            "platform": "Freesound.org",
            "author": "felix.blume",
            "title": "Back of army stock store with fan and low air conditioning and slight neon light buzz",
            "url": "https://freesound.org/people/felix.blume/sounds/710538/",
            "download_url": "https://cdn.freesound.org/previews/710/710538_1661766-hq.mp3",
            "license": "CC0 1.0",
            "duration": 132.836
        }
    ],
    "l13_groan": [
        {
            "id": "fs_238288",
            "platform": "Freesound.org",
            "author": "LoafDV",
            "title": "Quiet Creak",
            "url": "https://freesound.org/people/LoafDV/sounds/238288/",
            "download_url": "https://cdn.freesound.org/previews/238/238288_1554038-hq.mp3",
            "license": "CC0 1.0",
            "duration": 3.04181
        },
        {
            "id": "fs_164737",
            "platform": "Freesound.org",
            "author": "deleted_user_2104797",
            "title": "INT Farm building (abandoned) creaking with metal expanding in heat.wav",
            "url": "https://freesound.org/people/deleted_user_2104797/sounds/164737/",
            "download_url": "https://cdn.freesound.org/previews/164/164737_2104797-hq.mp3",
            "license": "CC0 1.0",
            "duration": 155.56
        },
        {
            "id": "fs_529809",
            "platform": "Freesound.org",
            "author": "jvmyka@gmail.com",
            "title": "Squeaky door and climbing stairs",
            "url": "https://freesound.org/people/jvmyka@gmail.com/sounds/529809/",
            "download_url": "https://cdn.freesound.org/previews/529/529809_7802703-hq.mp3",
            "license": "CC0 1.0",
            "duration": 22.4427
        },
        {
            "id": "fs_716927",
            "platform": "Freesound.org",
            "author": "vhschool2019",
            "title": "Door Closing",
            "url": "https://freesound.org/people/vhschool2019/sounds/716927/",
            "download_url": "https://cdn.freesound.org/previews/716/716927_9589340-hq.mp3",
            "license": "CC0 1.0",
            "duration": 7.35866
        },
        {
            "id": "fs_824249",
            "platform": "Freesound.org",
            "author": "Bakstad",
            "title": "Creaky Door — Dry Metal Hinges (Open & Close, Indoor)",
            "url": "https://freesound.org/people/Bakstad/sounds/824249/",
            "download_url": "https://cdn.freesound.org/previews/824/824249_4127625-hq.mp3",
            "license": "CC0 1.0",
            "duration": 13.0
        },
        {
            "id": "fs_456932",
            "platform": "Freesound.org",
            "author": "nathankwright",
            "title": "Closing_door_in_a_stairwell_2017-09-11.wav",
            "url": "https://freesound.org/people/nathankwright/sounds/456932/",
            "download_url": "https://cdn.freesound.org/previews/456/456932_5948823-hq.mp3",
            "license": "CC0 1.0",
            "duration": 37.7551
        },
        {
            "id": "fs_706057",
            "platform": "Freesound.org",
            "author": "lonerdroner",
            "title": "stairwell door.wav",
            "url": "https://freesound.org/people/lonerdroner/sounds/706057/",
            "download_url": "https://cdn.freesound.org/previews/706/706057_15314137-hq.mp3",
            "license": "CC0 1.0",
            "duration": 15.9899
        },
        {
            "id": "fs_855584",
            "platform": "Freesound.org",
            "author": "ApeinCave",
            "title": "Kitchen cupboard door creak open",
            "url": "https://freesound.org/people/ApeinCave/sounds/855584/",
            "download_url": "https://cdn.freesound.org/previews/855/855584_18789903-hq.mp3",
            "license": "CC0 1.0",
            "duration": 6.15819
        },
        {
            "id": "fs_709182",
            "platform": "Freesound.org",
            "author": "lonerdroner",
            "title": "1105_115530 stairwell door squeaking",
            "url": "https://freesound.org/people/lonerdroner/sounds/709182/",
            "download_url": "https://cdn.freesound.org/previews/709/709182_15314137-hq.mp3",
            "license": "CC0 1.0",
            "duration": 17.6989
        }
    ],
    "l13_footsteps_above": [
        {
            "id": "fs_108270",
            "platform": "Freesound.org",
            "author": "klakmart",
            "title": "FootstepsUpstairs.aif",
            "url": "https://freesound.org/people/klakmart/sounds/108270/",
            "download_url": "https://cdn.freesound.org/previews/108/108270_179679-hq.mp3",
            "license": "CC0 1.0",
            "duration": 112.64
        },
        {
            "id": "fs_505836",
            "platform": "Freesound.org",
            "author": "jedg",
            "title": "footsteps wooden stairs barefoot.wav",
            "url": "https://freesound.org/people/jedg/sounds/505836/",
            "download_url": "https://cdn.freesound.org/previews/505/505836_4024739-hq.mp3",
            "license": "CC0 1.0",
            "duration": 11.0
        },
        {
            "id": "fs_874901",
            "platform": "Freesound.org",
            "author": "lreeve",
            "title": "There's someone upstairs",
            "url": "https://freesound.org/people/lreeve/sounds/874901/",
            "download_url": "https://cdn.freesound.org/previews/874/874901_17191970-hq.mp3",
            "license": "CC0 1.0",
            "duration": 192.75
        },
        {
            "id": "fs_475339",
            "platform": "Freesound.org",
            "author": "pkri",
            "title": "Footsteps_Upstairs.WAV",
            "url": "https://freesound.org/people/pkri/sounds/475339/",
            "download_url": "https://cdn.freesound.org/previews/475/475339_2798390-hq.mp3",
            "license": "CC0 1.0",
            "duration": 21.7933
        },
        {
            "id": "fs_232824",
            "platform": "Freesound.org",
            "author": "musicboy9000",
            "title": "sound 12 - walking upstairs.mp3",
            "url": "https://freesound.org/people/musicboy9000/sounds/232824/",
            "download_url": "https://cdn.freesound.org/previews/232/232824_4207899-hq.mp3",
            "license": "CC0 1.0",
            "duration": 3.78773
        },
        {
            "id": "fs_210592",
            "platform": "Freesound.org",
            "author": "Yuval",
            "title": "neighbour's footsteps",
            "url": "https://freesound.org/people/Yuval/sounds/210592/",
            "download_url": "https://cdn.freesound.org/previews/210/210592_770707-hq.mp3",
            "license": "CC0 1.0",
            "duration": 34.0597
        },
        {
            "id": "fs_451241",
            "platform": "Freesound.org",
            "author": "wlabarron",
            "title": "Thumping/fighting from upstairs",
            "url": "https://freesound.org/people/wlabarron/sounds/451241/",
            "download_url": "https://cdn.freesound.org/previews/451/451241_3782735-hq.mp3",
            "license": "CC0 1.0",
            "duration": 50.3548
        },
        {
            "id": "fs_516177",
            "platform": "Freesound.org",
            "author": "Mike_Leister",
            "title": "Stepsgoingup.m4a",
            "url": "https://freesound.org/people/Mike_Leister/sounds/516177/",
            "download_url": "https://cdn.freesound.org/previews/516/516177_10380491-hq.mp3",
            "license": "CC0 1.0",
            "duration": 12.2834
        },
        {
            "id": "fs_724071",
            "platform": "Freesound.org",
            "author": "Sadiquecat",
            "title": "Cracking floor walk - 15cm high",
            "url": "https://freesound.org/people/Sadiquecat/sounds/724071/",
            "download_url": "https://cdn.freesound.org/previews/724/724071_5287430-hq.mp3",
            "license": "CC0 1.0",
            "duration": 155.568
        }
    ]
}


def _extension_from_url(url: str) -> str:
    clean = url.split("?")[0].lower()
    for ext in (".wav", ".flac", ".ogg", ".oga", ".mp3", ".m4a", ".aac"):
        if clean.endswith(ext):
            return ext
    return ".bin"


def download_source(entry: dict) -> Path:
    CACHE_DIR.mkdir(parents=True, exist_ok=True)
    ext = _extension_from_url(entry["download_url"])
    target = CACHE_DIR / f"{entry['id']}{ext}"
    if target.exists() and target.stat().st_size > 1024:
        return target

    last_err: Exception | None = None
    for attempt in range(3):
        try:
            req = urllib.request.Request(
                entry["download_url"],
                headers={"User-Agent": USER_AGENT},
            )
            with urllib.request.urlopen(req, timeout=25) as resp:
                data = resp.read()
            if len(data) <= 1024:
                raise RuntimeError(f"Downloaded empty/tiny payload ({len(data)} bytes) for {entry['id']}")
            target.write_bytes(data)
            return target
        except Exception as exc:
            last_err = exc
            time.sleep(1.0 + attempt)
    raise RuntimeError(f"Download failed for {entry['id']}: {last_err}")


def probe_duration(path: Path) -> float:
    out = subprocess.check_output(
        [
            FFPROBE,
            "-v",
            "error",
            "-show_entries",
            "format=duration",
            "-of",
            "default=noprint_wrappers=1:nokey=1",
            str(path),
        ],
        text=True,
    ).strip()
    return float(out)


def find_active_start(src: Path, max_dur: float) -> float:
    """Scan up to 120s at 4 kHz mono PCM to pick the best active start offset."""
    dur = probe_duration(src)
    if dur <= max_dur + 0.5:
        return 0.0
    sr = 4000
    proc = subprocess.run(
        [
            FFMPEG,
            "-v",
            "error",
            "-t",
            "120",
            "-i",
            str(src),
            "-ac",
            "1",
            "-ar",
            str(sr),
            "-f",
            "s16le",
            "-",
        ],
        capture_output=True,
        check=True,
    )
    raw = proc.stdout
    total_samples = len(raw) // 2
    if total_samples < sr:
        return 0.0
    samples = struct.unpack(f"<{total_samples}h", raw[: total_samples * 2])
    win_samples = max(sr, int(min(max_dur, dur) * sr))
    step = sr // 4
    best_offset = 0
    best_score = -1.0

    # Prefix squares for O(1) RMS per candidate window
    prefix = [0] * (total_samples + 1)
    acc = 0
    for i, s in enumerate(samples):
        acc += s * s
        prefix[i + 1] = acc

    limit = max(1, total_samples - win_samples + 1)
    for start in range(0, limit, step):
        end = start + win_samples
        rms = math.sqrt((prefix[end] - prefix[start]) / win_samples)
        if rms > best_score:
            best_score = rms
            best_offset = start
    return round(best_offset / sr, 2)


def measure_volume(path: Path, start: float, max_dur: float, filter_chain: str, strip: bool) -> tuple[float, float]:
    filters = []
    if strip:
        filters.append("silenceremove=start_periods=1:start_duration=0.04:start_threshold=-48dB")
    if filter_chain:
        filters.append(filter_chain)
    filters.append("acompressor=threshold=-20dB:ratio=4:attack=5:release=100")
    filters.append("volumedetect")
    cmd = [
        FFMPEG,
        "-hide_banner",
        "-ss",
        str(start),
        "-t",
        str(max_dur),
        "-i",
        str(path),
        "-ac",
        "1",
        "-ar",
        "44100",
        "-af",
        ",".join(filters),
        "-f",
        "null",
        os.devnull,
    ]
    res = subprocess.run(cmd, capture_output=True, text=True)
    mean_m = re.search(r"mean_volume:\s*(-?[0-9]+(?:\.[0-9]+)?)\s*dB", res.stderr)
    max_m = re.search(r"max_volume:\s*(-?[0-9]+(?:\.[0-9]+)?)\s*dB", res.stderr)
    if not mean_m or not max_m:
        raise RuntimeError(f"volumedetect failed on {path}: {res.stderr[-400:]}")
    return float(mean_m.group(1)), float(max_m.group(1))


def encode_ogg(src: Path, dst: Path, spec: dict) -> dict:
    start = find_active_start(src, spec["max_dur"])
    mean_in, _max_in = measure_volume(
        src, start, spec["max_dur"], spec["filter_chain"], spec["strip"]
    )
    gain_db = max(-25.0, min(32.0, spec["target_db"] - mean_in))

    filters = []
    if spec["strip"]:
        filters.append("silenceremove=start_periods=1:start_duration=0.04:start_threshold=-48dB")
    if spec["filter_chain"]:
        filters.append(spec["filter_chain"])
    filters.append("acompressor=threshold=-20dB:ratio=4:attack=5:release=100")
    filters.append(f"volume={gain_db:.2f}dB")
    filters.append("alimiter=limit=0.92:attack=5:release=50")

    dst.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmpdir:
        tmp_wav = Path(tmpdir) / "staged.wav"
        subprocess.run(
            [
                FFMPEG,
                "-y",
                "-v",
                "error",
                "-ss",
                str(start),
                "-t",
                str(spec["max_dur"]),
                "-i",
                str(src),
                "-ac",
                "1",
                "-ar",
                "44100",
                "-af",
                ",".join(filters),
                str(tmp_wav),
            ],
            check=True,
        )
        dur = probe_duration(tmp_wav)
        if dur < 0.45:
            raise RuntimeError(f"Clip too short after trimming ({dur:.2f}s) from {src.name}")
        fade = min(spec["fade"], max(0.03, dur * 0.15))
        fade_out_start = max(0.0, dur - fade)
        post_filters = f"afade=t=in:st=0:d={fade:.3f},afade=t=out:st={fade_out_start:.3f}:d={fade:.3f}"
        subprocess.run(
            [
                FFMPEG,
                "-y",
                "-v",
                "error",
                "-i",
                str(tmp_wav),
                "-af",
                post_filters,
                "-c:a",
                "libvorbis",
                "-q:a",
                "4",
                str(dst),
            ],
            check=True,
        )

    return validate_ogg(dst)


def validate_ogg(path: Path) -> dict:
    probe_raw = subprocess.check_output(
        [
            FFPROBE,
            "-v",
            "error",
            "-show_streams",
            "-show_format",
            "-of",
            "json",
            str(path),
        ],
        text=True,
    )
    info = json.loads(probe_raw)
    streams = info.get("streams", [])
    if not streams:
        raise RuntimeError(f"No audio streams in {path}")
    s0 = streams[0]
    if s0.get("codec_name") != "vorbis":
        raise RuntimeError(f"Expected vorbis codec in {path}, got {s0.get('codec_name')}")
    if int(s0.get("channels", 0)) != 1:
        raise RuntimeError(f"Expected mono audio in {path}, got {s0.get('channels')} ch")
    if int(s0.get("sample_rate", 0)) != 44100:
        raise RuntimeError(f"Expected 44100 Hz in {path}, got {s0.get('sample_rate')}")
    dur = float(info["format"]["duration"])
    if dur < 0.45:
        raise RuntimeError(f"Duration {dur:.2f}s < 0.45s in {path}")

    vol_res = subprocess.run(
        [
            FFMPEG,
            "-hide_banner",
            "-i",
            str(path),
            "-af",
            "volumedetect",
            "-f",
            "null",
            os.devnull,
        ],
        capture_output=True,
        text=True,
    )
    mean_m = re.search(r"mean_volume:\s*(-?[0-9]+(?:\.[0-9]+)?)\s*dB", vol_res.stderr)
    max_m = re.search(r"max_volume:\s*(-?[0-9]+(?:\.[0-9]+)?)\s*dB", vol_res.stderr)
    if not mean_m or not max_m:
        raise RuntimeError(f"Final volumedetect failed on {path}")
    mean_db = float(mean_m.group(1))
    max_db = float(max_m.group(1))
    if mean_db <= -40.0 or max_db <= -18.0:
        raise RuntimeError(f"Audio too quiet in {path}: mean={mean_db} dB, max={max_db} dB")
    return {"duration": dur, "mean_db": mean_db, "max_db": max_db}


def update_sounds_json(generated_files: dict[str, list[str]]) -> None:
    data = json.loads(SOUNDS_JSON.read_text(encoding="utf-8"))
    for event_id, rel_names in generated_files.items():
        spec = EVENT_SPECS[event_id]
        data[event_id] = {
            "subtitle": spec["subtitle_key"],
            "sounds": [
                {
                    "name": f"noclip_backrooms:{rel}",
                    "attenuation_distance": spec["attenuation_distance"],
                    "volume": spec["volume"],
                }
                for rel in rel_names
            ],
        }
    SOUNDS_JSON.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def _insert_lang_after(path: Path, anchor_key: str, new_items: dict[str, str]) -> None:
    data = json.loads(path.read_text(encoding="utf-8"))
    missing = {k: v for k, v in new_items.items() if data.get(k) != v}
    if not missing:
        return
    ordered: dict[str, str] = {}
    inserted = False
    for k, v in data.items():
        if k in new_items:
            continue
        ordered[k] = v
        if k == anchor_key:
            for nk, nv in new_items.items():
                ordered[nk] = nv
            inserted = True
    if not inserted:
        for nk, nv in new_items.items():
            ordered[nk] = nv
    path.write_text(json.dumps(ordered, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def update_lang_files() -> None:
    zh_new = {
        EVENT_SPECS[eid]["subtitle_key"]: EVENT_SPECS[eid]["subtitle_zh"]
        for eid in ("l13_apartment_ambience", "l13_elevator_move")
    }
    en_new = {
        EVENT_SPECS[eid]["subtitle_key"]: EVENT_SPECS[eid]["subtitle_en"]
        for eid in ("l13_apartment_ambience", "l13_elevator_move")
    }
    _insert_lang_after(ZH_TW_JSON, "subtitles.noclip_backrooms.level13.footsteps_above", zh_new)
    _insert_lang_after(EN_US_JSON, "subtitles.noclip_backrooms.level13.footsteps_above", en_new)


def print_credits() -> None:
    total = sum(len(v) for v in SOURCES.values())
    print(f"- Level 13's {len(SOURCES)} ambient and micro-event sound events (`sounds/level13/*.ogg`, {total} unique CC0 1.0 recordings, zero synthetic audio) use Public Domain Dedication recordings sourced from Freesound.org and Wikimedia Commons:")
    for event_id, entries in SOURCES.items():
        print(f"  - `{event_id}` ({len(entries)} variants):")
        for e in entries:
            print(f"    - [{e['title']}]({e['url']}) by {e['author']} ({e['platform']}, CC0 1.0)")


def build_all() -> None:
    # Verify license purity and uniqueness first
    seen_ids: set[str] = set()
    for event_id, entries in SOURCES.items():
        if event_id not in EVENT_SPECS:
            raise KeyError(f"Unknown event {event_id}")
        for e in entries:
            if e["license"] != "CC0 1.0":
                raise RuntimeError(f"Non-CC0 source {e['id']}: {e['license']}")
            if e["id"] in seen_ids:
                raise RuntimeError(f"Duplicate source ID across Level 13: {e['id']}")
            seen_ids.add(e["id"])

    # Delete obsolete synthetic or stale .ogg files cleanly
    if SOUNDS_DIR.is_dir():
        for old in SOUNDS_DIR.glob("*.ogg"):
            old.unlink()
    else:
        SOUNDS_DIR.mkdir(parents=True, exist_ok=True)

    generated: dict[str, list[str]] = {}
    failures: list[str] = []
    total = len(seen_ids)
    done = 0

    for event_id, entries in SOURCES.items():
        spec = EVENT_SPECS[event_id]
        rel_names: list[str] = []
        for idx, entry in enumerate(entries, start=1):
            done += 1
            stem = f"{spec['file_prefix']}_{idx}"
            dst = SOUNDS_DIR / f"{stem}.ogg"
            try:
                raw_path = download_source(entry)
                stats = encode_ogg(raw_path, dst, spec)
                rel_names.append(f"level13/{stem}")
                print(
                    f"[{done:02d}/{total:02d}] OK {event_id}/{stem}.ogg <- {entry['id']} "
                    f"({stats['duration']:.2f}s, mean={stats['mean_db']:.1f}dB, max={stats['max_db']:.1f}dB)"
                )
            except Exception as exc:
                msg = f"FAIL {event_id}/{stem}.ogg ({entry['id']} - {entry['title']}): {exc}"
                print(msg, file=sys.stderr)
                failures.append(msg)
        generated[event_id] = rel_names

    if failures:
        print(f"\nAborting before updating JSON/lang due to {len(failures)} failure(s):", file=sys.stderr)
        for f in failures:
            print(f"  - {f}", file=sys.stderr)
        sys.exit(1)

    update_sounds_json(generated)
    update_lang_files()
    print(f"\nSUCCESS: Built and validated {total} unique CC0 .ogg files across {len(SOURCES)} Level 13 sound events.")


def main() -> None:
    parser = argparse.ArgumentParser(description="Build Level 13 CC0 audio pack.")
    parser.add_argument("--print-credits", action="store_true", help="Print CREDITS.md entries and exit.")
    args = parser.parse_args()
    if args.print_credits:
        print_credits()
        return
    build_all()


if __name__ == "__main__":
    main()
