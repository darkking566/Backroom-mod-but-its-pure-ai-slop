"""Builds rich multi-variant CC0 1.0 open-source sound effects for all 12 audible
new Level 9 entities into src/main/resources/assets/noclip_backrooms/sounds/monsters/<entity>/*.ogg
and updates src/main/resources/assets/noclip_backrooms/sounds.json.

All source recordings are verified Creative Commons 0 (CC0 1.0 Public Domain)
Freesound.org files cached locally under tools/.cache/. NightwoodCritter remains
canonically silent (setSilent(true)).

Run from repo root:
    python tools/make_level9_entities_audio.py
    python tools/make_level9_entities_audio.py --print-credits
"""
from concurrent.futures import ThreadPoolExecutor, as_completed
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parent.parent
CACHE_ROOT = ROOT / "tools/.cache"
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
OUT_BASE = ASSETS / "sounds/monsters"
SOUNDS_JSON = ASSETS / "sounds.json"
SR = 44100

FFMPEG = (
    shutil.which("ffmpeg")
    or r"C:\Users\dark\AppData\Local\Microsoft\WinGet\Packages\Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe\ffmpeg-9.0.2-full_build\bin\ffmpeg.exe"
)
FFPROBE = shutil.which("ffprobe") or str(Path(FFMPEG).with_name("ffprobe.exe"))

# Helper recipe builder:
# Each job: (event_key, rel_dir, out_name, dist, vol, specs)
# specs = list of (sid, ss, dur, filter_str) mixed together cleanly.

def _build_catalog():
    """Return list of sound event definitions:
    (event_key, entity_dir, attenuation_distance, volume, variants_dict)
    where variants_dict maps file_stem -> list of (sid, ss, dur, extra_af).
    """
    return [
        # --- Neighborhood Watch: Watcher ---
        ("watch_watcher.ambient", "watch_watcher", 24, 0.65, {
            "ambient_1": [("853573", 0.5, 2.2, "highpass=f=60,lowpass=f=1100,volume=1.0"), ("210994", 0.2, 2.2, "lowpass=f=900,volume=0.55")],
            "ambient_2": [("818513", 0.3, 2.0, "asetrate=44100*0.72,aresample=44100,lowpass=f=1400,volume=0.95"), ("484157", 0.2, 2.0, "bandpass=f=450:width_type=h:w=500,volume=0.55")],
            "ambient_3": [("637546", 0.6, 2.1, "lowpass=f=1200,asetrate=44100*0.80,aresample=44100,volume=0.9"), ("522690", 0.4, 2.1, "bandpass=f=900:w=700,volume=0.38")],
        }),
        ("watch_watcher.charge", "watch_watcher", 32, 1.10, {
            "charge_1": [("440147", 0.0, 1.45, "highpass=f=90,volume=1.1"), ("871766", 0.2, 1.45, "bandpass=f=1400:w=1200,volume=0.55")],
            "charge_2": [("853573", 0.8, 1.45, "asetrate=44100*1.25,aresample=44100,highpass=f=120,volume=0.95"), ("398274", 0.1, 1.45, "volume=0.65")],
            "charge_3": [("403253", 0.1, 1.40, "asetrate=44100*0.88,aresample=44100,volume=0.9"), ("522690", 1.0, 1.40, "highpass=f=300,volume=0.6")],
        }),
        ("watch_watcher.beam", "watch_watcher", 36, 1.00, {
            "beam_1": [("440147", 1.2, 1.25, "highpass=f=70,volume=1.15"), ("512471", 0.0, 1.25, "volume=0.8")],
            "beam_2": [("403253", 0.3, 1.20, "highpass=f=90,volume=1.05"), ("877982", 0.0, 1.20, "volume=0.75")],
            "beam_3": [("522690", 0.2, 1.20, "highpass=f=140,volume=1.0"), ("398274", 0.2, 1.20, "asetrate=44100*1.15,aresample=44100,volume=0.8")],
        }),

        # --- Neighborhood Watch: Strider ---
        ("watch_strider.ambient", "watch_strider", 26, 0.85, {
            "ambient_1": [("813054", 0.0, 1.15, "asetrate=44100*0.74,aresample=44100,lowpass=f=1600,volume=1.1"), ("774962", 0.2, 1.15, "lowpass=f=1800,volume=0.55")],
            "ambient_2": [("813055", 0.0, 1.15, "asetrate=44100*0.70,aresample=44100,lowpass=f=1500,volume=1.1"), ("547446", 0.1, 1.15, "lowpass=f=1400,volume=0.5")],
            "ambient_3": [("543385", 0.2, 1.20, "asetrate=44100*0.65,aresample=44100,lowpass=f=1200,volume=1.0"), ("800277", 0.3, 1.20, "lowpass=f=1300,volume=0.45")],
        }),
        ("watch_strider.grab", "watch_strider", 26, 1.00, {
            "grab_1": [("234236", 0.1, 0.95, "lowpass=f=3200,volume=1.05"), ("60013", 0.0, 0.95, "asetrate=44100*0.80,aresample=44100,volume=0.7")],
            "grab_2": [("530919", 0.0, 0.95, "volume=1.0"), ("467701", 0.0, 0.95, "asetrate=44100*0.85,aresample=44100,volume=0.75")],
            "grab_3": [("649982", 0.1, 0.95, "volume=0.95"), ("445987", 0.0, 0.95, "asetrate=44100*0.82,aresample=44100,volume=0.8")],
        }),
        ("watch_strider.stun", "watch_strider", 24, 0.95, {
            "stun_1": [("348251", 0.0, 1.35, "volume=1.0"), ("774962", 0.1, 1.35, "volume=0.75")],
            "stun_2": [("348249", 0.0, 1.35, "volume=1.0"), ("528962", 0.0, 1.35, "volume=0.7")],
            "stun_3": [("838728", 0.0, 1.35, "asetrate=44100*0.78,aresample=44100,volume=0.95"), ("816237", 0.0, 1.35, "volume=0.65")],
        }),
        ("watch_strider.hurt", "watch_strider", 24, 0.90, {
            "hurt_1": [("869056", 0.2, 0.95, "asetrate=44100*0.85,aresample=44100,volume=1.0"), ("411671", 0.0, 0.95, "volume=0.65")],
            "hurt_2": [("404920", 0.1, 0.95, "asetrate=44100*0.78,aresample=44100,volume=1.0"), ("88497", 0.0, 0.95, "volume=0.65")],
            "hurt_3": [("354182", 0.1, 0.95, "asetrate=44100*0.76,aresample=44100,volume=0.95"), ("649982", 0.2, 0.95, "volume=0.6")],
        }),
        ("watch_strider.death", "watch_strider", 28, 0.95, {
            "death_1": [("803952", 0.3, 1.85, "asetrate=44100*0.74,aresample=44100,volume=1.0"), ("348251", 0.2, 1.85, "volume=0.75")],
            "death_2": [("469123", 0.1, 1.85, "asetrate=44100*0.72,aresample=44100,volume=0.95"), ("543775", 0.2, 1.85, "volume=0.7")],
        }),

        # --- Neighborhood Watch: Swimmer ---
        ("watch_swimmer.ambient", "watch_swimmer", 22, 0.85, {
            "ambient_1": [("875512", 0.4, 1.9, "lowpass=f=1800,volume=1.0"), ("547446", 0.2, 1.9, "lowpass=f=1800,volume=0.55")],
            "ambient_2": [("336470", 0.5, 1.9, "lowpass=f=1600,volume=1.0"), ("543775", 0.3, 1.9, "volume=0.6")],
            "ambient_3": [("366159", 0.5, 1.9, "lowpass=f=2200,volume=0.9"), ("138073", 0.2, 1.9, "volume=0.55")],
        }),
        ("watch_swimmer.drag", "watch_swimmer", 28, 0.95, {
            "drag_1": [("450634", 0.5, 1.35, "highpass=f=80,lowpass=f=4500,volume=1.0"), ("124544", 0.0, 1.35, "volume=0.75")],
            "drag_2": [("546862", 0.4, 1.35, "lowpass=f=4000,volume=1.0"), ("620213", 0.4, 1.35, "volume=0.75")],
            "drag_3": [("847909", 0.3, 1.35, "lowpass=f=4200,volume=1.0"), ("556776", 0.2, 1.35, "volume=0.7")],
        }),
        ("watch_swimmer.hurt", "watch_swimmer", 22, 0.90, {
            "hurt_1": [("649982", 0.1, 0.9, "volume=1.0"), ("404920", 0.2, 0.9, "lowpass=f=1400,volume=0.65")],
            "hurt_2": [("411671", 0.0, 0.9, "volume=1.0"), ("195509", 0.3, 0.9, "volume=0.65")],
        }),
        ("watch_swimmer.death", "watch_swimmer", 24, 0.90, {
            "death_1": [("124544", 0.0, 1.65, "lowpass=f=1800,volume=1.0"), ("448460", 0.2, 1.65, "volume=0.7")],
            "death_2": [("867644", 0.5, 1.65, "lowpass=f=1400,volume=0.95"), ("547446", 0.2, 1.65, "volume=0.75")],
        }),

        # --- The Mangled ---
        ("entity.the_mangled.ambient", "the_mangled", 26, 0.90, {
            "ambient_1": [("345733", 0.2, 1.85, "asetrate=44100*0.66,aresample=44100,lowpass=f=1100,volume=1.0"), ("774962", 0.1, 1.85, "volume=0.55")],
            "ambient_2": [("222523", 0.2, 1.85, "asetrate=44100*0.64,aresample=44100,lowpass=f=1000,volume=1.0"), ("506665", 0.0, 1.85, "volume=0.5")],
            "ambient_3": [("529388", 0.8, 1.90, "lowpass=f=1100,volume=0.95"), ("445987", 0.1, 1.90, "lowpass=f=1400,volume=0.45")],
        }),
        ("entity.the_mangled.groan", "the_mangled", 32, 1.10, {
            "groan_1": [("563690", 0.3, 2.25, "asetrate=44100*0.62,aresample=44100,volume=1.05"), ("31574", 0.2, 2.25, "volume=0.6")],
            "groan_2": [("470167", 0.2, 2.20, "asetrate=44100*0.68,aresample=44100,lowpass=f=1400,volume=1.0"), ("113361", 0.1, 2.20, "volume=0.65")],
            "groan_3": [("267240", 0.2, 2.15, "asetrate=44100*0.60,aresample=44100,volume=1.0"), ("171945", 0.3, 2.15, "lowpass=f=1200,volume=0.6")],
        }),
        ("entity.the_mangled.snatch", "the_mangled", 28, 1.10, {
            "snatch_1": [("588724", 0.0, 1.05, "asetrate=44100*0.78,aresample=44100,volume=1.0"), ("234236", 0.1, 1.05, "volume=0.75")],
            "snatch_2": [("467701", 0.0, 1.05, "asetrate=44100*0.76,aresample=44100,volume=1.0"), ("530919", 0.1, 1.05, "volume=0.75")],
            "snatch_3": [("655707", 0.0, 1.05, "volume=1.0"), ("816237", 0.0, 1.05, "asetrate=44100*0.75,aresample=44100,volume=0.8")],
        }),
        ("entity.the_mangled.stomp", "the_mangled", 28, 1.10, {
            "stomp_1": [("813054", 0.0, 0.90, "asetrate=44100*0.60,aresample=44100,lowpass=f=900,volume=1.15")],
            "stomp_2": [("813055", 0.0, 0.90, "asetrate=44100*0.58,aresample=44100,lowpass=f=900,volume=1.15")],
            "stomp_3": [("543385", 0.3, 0.90, "asetrate=44100*0.55,aresample=44100,lowpass=f=950,volume=1.05"), ("813054", 0.0, 0.90, "asetrate=44100*0.50,aresample=44100,lowpass=f=450,volume=0.8")],
        }),

        # --- Lumen of Darkness ---
        ("entity.lumen_of_darkness.ambient", "lumen_of_darkness", 24, 0.75, {
            "ambient_1": [("856169", 0.2, 2.1, "lowpass=f=2400,volume=1.0"), ("685733", 0.4, 2.1, "lowpass=f=700,volume=0.55")],
            "ambient_2": [("656439", 0.3, 2.1, "asetrate=44100*0.80,aresample=44100,volume=0.95"), ("877982", 0.1, 2.1, "lowpass=f=1200,volume=0.5")],
            "ambient_3": [("515239", 0.2, 2.1, "asetrate=44100*0.82,aresample=44100,volume=0.95"), ("543005", 0.4, 2.1, "lowpass=f=800,volume=0.5")],
        }),
        ("entity.lumen_of_darkness.lure", "lumen_of_darkness", 28, 0.85, {
            "lure_1": [("584232", 0.3, 1.8, "asetrate=44100*0.76,aresample=44100,volume=1.0"), ("194628", 0.2, 1.8, "volume=0.55")],
            "lure_2": [("661617", 0.2, 1.8, "asetrate=44100*0.72,aresample=44100,volume=1.0"), ("234044", 0.1, 1.8, "volume=0.55")],
            "lure_3": [("274379", 0.4, 1.8, "asetrate=44100*0.74,aresample=44100,volume=0.95"), ("570343", 0.2, 1.8, "volume=0.55")],
        }),
        ("entity.lumen_of_darkness.pounce", "lumen_of_darkness", 26, 1.00, {
            "pounce_1": [("60013", 0.0, 0.90, "asetrate=44100*0.82,aresample=44100,volume=1.0"), ("467701", 0.0, 0.90, "volume=0.85")],
            "pounce_2": [("881743", 0.0, 0.90, "volume=0.95"), ("588724", 0.0, 0.90, "volume=0.85")],
            "pounce_3": [("802452", 0.0, 0.90, "volume=0.95"), ("354182", 0.1, 0.90, "asetrate=44100*0.85,aresample=44100,volume=0.75")],
        }),
        ("entity.lumen_of_darkness.reveal", "lumen_of_darkness", 28, 0.95, {
            "reveal_1": [("803952", 0.2, 1.25, "asetrate=44100*1.22,aresample=44100,volume=1.0"), ("838728", 0.0, 1.25, "volume=0.7")],
            "reveal_2": [("563690", 0.8, 1.25, "asetrate=44100*1.32,aresample=44100,volume=0.95"), ("856169", 0.1, 1.25, "volume=0.65")],
        }),

        # --- The Bystander ---
        ("entity.the_bystander.whisper", "the_bystander", 26, 0.65, {
            "whisper_1": [("193818", 0.3, 2.2, "highpass=f=220,volume=1.05")],
            "whisper_2": [("234044", 0.3, 2.1, "highpass=f=240,volume=0.95"), ("341841", 0.1, 2.1, "volume=0.7")],
            "whisper_3": [("194628", 0.2, 2.1, "highpass=f=200,volume=0.95"), ("570343", 0.4, 2.1, "volume=0.7")],
        }),
        ("entity.the_bystander.vanish", "the_bystander", 24, 0.65, {
            "vanish_1": [("856169", 0.1, 1.15, "volume=1.0")],
            "vanish_2": [("802452", 0.0, 1.10, "lowpass=f=2600,asetrate=44100*0.82,aresample=44100,volume=0.95")],
            "vanish_3": [("60013", 0.0, 1.05, "highpass=f=450,lowpass=f=3200,volume=0.85"), ("341841", 0.2, 1.05, "volume=0.75")],
        }),

        # --- Entity 13: Transporter ---
        ("entity.transporter.ambient", "transporter", 22, 0.70, {
            "ambient_1": [("818513", 0.2, 2.0, "asetrate=44100*0.68,aresample=44100,volume=0.9"), ("366082", 0.2, 2.0, "bandpass=f=900:w=700,volume=0.4")],
            "ambient_2": [("853573", 1.2, 2.0, "lowpass=f=1200,volume=0.9"), ("750728", 0.2, 2.0, "lowpass=f=1800,volume=0.45")],
            "ambient_3": [("871766", 0.5, 2.0, "bandpass=f=700:w=600,volume=0.85"), ("210994", 0.3, 2.0, "volume=0.55")],
        }),
        ("entity.transporter.lock", "transporter", 26, 0.85, {
            "lock_1": [("838728", 0.0, 1.10, "asetrate=44100*0.86,aresample=44100,volume=1.0"), ("543760", 0.0, 1.10, "asetrate=44100*0.72,aresample=44100,volume=0.65")],
            "lock_2": [("266165", 0.2, 1.10, "asetrate=44100*0.78,aresample=44100,volume=0.95"), ("881755", 0.1, 1.10, "volume=0.65")],
            "lock_3": [("568124", 0.0, 1.05, "asetrate=44100*0.82,aresample=44100,volume=0.95"), ("341291", 0.0, 1.05, "volume=0.6")],
        }),
        ("entity.transporter.clip", "transporter", 32, 1.15, {
            "clip_1": [("881743", 0.0, 1.20, "asetrate=44100*0.76,aresample=44100,volume=1.05"), ("881755", 0.0, 1.20, "volume=0.8")],
            "clip_2": [("877982", 0.0, 1.20, "asetrate=44100*0.74,aresample=44100,volume=1.0"), ("802452", 0.0, 1.20, "volume=0.85")],
            "clip_3": [("568124", 0.0, 1.20, "volume=0.95"), ("348251", 0.0, 1.20, "volume=0.9")],
        }),
        ("entity.transporter.hurt", "transporter", 22, 0.90, {
            "hurt_1": [("341291", 0.0, 0.85, "volume=1.0"), ("512471", 0.0, 0.85, "volume=0.75")],
            "hurt_2": [("750728", 0.2, 0.85, "volume=0.95"), ("398274", 0.0, 0.85, "volume=0.75")],
        }),

        # --- Entity 22: Warning Kite ---
        ("entity.warning_kite.cheer", "warning_kite", 36, 0.90, {
            "cheer_1": [("438421", 0.1, 1.85, "highpass=f=240,lowpass=f=3200,aecho=0.8:0.5:110:0.35,volume=1.0")],
            "cheer_2": [("438421", 1.8, 1.85, "asetrate=44100*1.06,aresample=44100,highpass=f=240,lowpass=f=3200,aecho=0.8:0.5:120:0.35,volume=1.0")],
            "cheer_3": [("342838", 0.2, 1.75, "highpass=f=260,lowpass=f=3400,aecho=0.8:0.45:100:0.30,volume=1.0")],
            "cheer_4": [("342838", 1.9, 1.80, "highpass=f=260,lowpass=f=3400,aecho=0.8:0.45:115:0.30,volume=0.9"), ("438421", 0.4, 1.80, "lowpass=f=2600,volume=0.45")],
        }),
        ("entity.warning_kite.flutter", "warning_kite", 20, 0.55, {
            "flutter_1": [("596541", 0.2, 1.15, "highpass=f=320,asetrate=44100*1.25,aresample=44100,volume=0.95"), ("353125", 0.1, 1.15, "highpass=f=600,volume=0.6")],
            "flutter_2": [("389633", 0.1, 1.10, "highpass=f=280,asetrate=44100*1.30,aresample=44100,volume=0.95"), ("360646", 0.2, 1.10, "highpass=f=600,volume=0.6")],
            "flutter_3": [("402781", 0.3, 1.15, "highpass=f=260,volume=0.95"), ("362405", 0.1, 1.15, "highpass=f=300,volume=0.65")],
        }),
        ("entity.warning_kite.pop", "warning_kite", 28, 0.95, {
            "pop_1": [("777714", 0.0, 0.85, "volume=1.0"), ("353125", 0.05, 0.85, "highpass=f=900,volume=0.6")],
            "pop_2": [("747278", 0.0, 0.80, "volume=1.05"), ("360646", 0.05, 0.80, "highpass=f=900,volume=0.6")],
            "pop_3": [("777714", 0.1, 0.85, "asetrate=44100*1.14,aresample=44100,volume=1.0"), ("747278", 0.0, 0.85, "volume=0.55")],
        }),

        # --- Predatory Door ---
        ("entity.predatory_door.creak", "predatory_door", 24, 0.95, {
            "creak_1": [("414493", 0.0, 1.35, "highpass=f=120,lowpass=f=4200,volume=1.05")],
            "creak_2": [("414493", 1.2, 1.35, "asetrate=44100*0.84,aresample=44100,highpass=f=100,volume=1.05")],
            "creak_3": [("778462", 0.0, 1.25, "asetrate=44100*0.92,aresample=44100,volume=1.05")],
            "creak_4": [("424160", 0.1, 1.30, "asetrate=44100*0.78,aresample=44100,volume=0.95"), ("506665", 0.0, 1.30, "volume=0.65")],
        }),
        ("entity.predatory_door.snap", "predatory_door", 28, 1.15, {
            "snap_1": [("445987", 0.0, 0.95, "volume=1.0"), ("528962", 0.0, 0.95, "volume=0.85")],
            "snap_2": [("424160", 0.8, 0.95, "volume=0.95"), ("467701", 0.0, 0.95, "volume=0.9")],
            "snap_3": [("816237", 0.0, 0.95, "volume=1.0"), ("346637", 0.1, 0.95, "volume=0.8")],
        }),
        ("entity.predatory_door.hurt", "predatory_door", 22, 0.95, {
            "hurt_1": [("852176", 0.1, 0.85, "asetrate=44100*0.82,aresample=44100,volume=1.05"), ("816237", 0.0, 0.85, "volume=0.6")],
            "hurt_2": [("852176", 0.3, 0.85, "volume=1.0"), ("528962", 0.0, 0.85, "volume=0.7")],
            "hurt_3": [("573654", 0.1, 0.85, "volume=0.95"), ("506665", 0.0, 0.85, "volume=0.75")],
        }),

        # --- Entity 39: Franken-Spider ---
        ("entity.franken_spider.ambient", "franken_spider", 22, 0.90, {
            "ambient_1": [("417299", 0.2, 1.5, "asetrate=44100*0.86,aresample=44100,volume=1.0"), ("811205", 0.1, 1.5, "volume=0.65")],
            "ambient_2": [("800277", 0.2, 1.5, "asetrate=44100*0.85,aresample=44100,volume=1.05")],
            "ambient_3": [("855325", 0.3, 1.5, "volume=0.95"), ("417299", 0.9, 1.5, "volume=0.65")],
        }),
        ("entity.franken_spider.bite", "franken_spider", 24, 1.00, {
            "bite_1": [("467701", 0.0, 0.85, "asetrate=44100*0.88,aresample=44100,volume=1.0"), ("528962", 0.0, 0.85, "volume=0.8")],
            "bite_2": [("655707", 0.0, 0.85, "volume=1.0"), ("800277", 0.0, 0.85, "volume=0.75")],
            "bite_3": [("588724", 0.0, 0.85, "volume=0.95"), ("816237", 0.0, 0.85, "volume=0.8")],
        }),
        ("entity.franken_spider.sizzle", "franken_spider", 26, 1.10, {
            "sizzle_1": [("438640", 0.1, 1.35, "volume=1.0"), ("592572", 0.0, 1.35, "volume=0.7")],
            "sizzle_2": [("90143", 0.0, 1.30, "volume=1.0"), ("615668", 0.1, 1.30, "volume=0.75")],
            "sizzle_3": [("457294", 0.0, 1.30, "volume=1.0"), ("675574", 0.1, 1.30, "volume=0.7")],
        }),
        ("entity.franken_spider.hurt", "franken_spider", 22, 0.95, {
            "hurt_1": [("800277", 0.1, 0.9, "asetrate=44100*1.15,aresample=44100,volume=1.0"), ("88497", 0.0, 0.9, "volume=0.65")],
            "hurt_2": [("811205", 0.0, 0.9, "volume=1.0"), ("411671", 0.0, 0.9, "volume=0.7")],
            "hurt_3": [("417299", 0.5, 0.9, "asetrate=44100*1.12,aresample=44100,volume=0.95"), ("649982", 0.1, 0.9, "volume=0.65")],
        }),

        # --- Jack-O-Lantern ---
        ("entity.jack_o_lantern.ambient", "jack_o_lantern", 22, 0.90, {
            "ambient_1": [("483306", 0.4, 2.0, "highpass=f=120,volume=1.0"), ("682193", 0.2, 2.0, "highpass=f=900,volume=0.75")],
            "ambient_2": [("592572", 0.3, 1.9, "lowpass=f=3200,volume=0.85"), ("483306", 1.8, 1.9, "volume=0.8")],
            "ambient_3": [("260555", 0.1, 1.9, "lowpass=f=2800,volume=0.9"), ("682193", 1.2, 1.9, "highpass=f=800,volume=0.75")],
        }),
        ("entity.jack_o_lantern.charge", "jack_o_lantern", 28, 1.00, {
            "charge_1": [("675772", 0.0, 1.4, "volume=1.0"), ("483306", 0.2, 1.4, "volume=0.7")],
            "charge_2": [("260555", 0.0, 1.4, "volume=1.0"), ("592572", 0.0, 1.4, "volume=0.75")],
            "charge_3": [("675772", 0.3, 1.4, "asetrate=44100*0.84,aresample=44100,volume=0.95"), ("404920", 0.1, 1.4, "lowpass=f=1200,volume=0.55")],
        }),
        ("entity.jack_o_lantern.burst", "jack_o_lantern", 30, 1.10, {
            "burst_1": [("592572", 0.0, 1.15, "volume=1.1"), ("675772", 0.1, 1.15, "volume=0.8")],
            "burst_2": [("260555", 0.0, 1.15, "asetrate=44100*1.12,aresample=44100,volume=1.05"), ("675574", 0.0, 1.15, "volume=0.75")],
            "burst_3": [("592572", 0.0, 1.20, "asetrate=44100*0.80,aresample=44100,volume=1.05"), ("483306", 0.3, 1.20, "volume=0.7")],
        }),
        ("entity.jack_o_lantern.hurt", "jack_o_lantern", 22, 0.90, {
            "hurt_1": [("573654", 0.1, 0.85, "asetrate=44100*0.76,aresample=44100,volume=1.0"), ("592572", 0.2, 0.85, "volume=0.55")],
            "hurt_2": [("573654", 0.0, 0.85, "asetrate=44100*0.86,aresample=44100,volume=1.0"), ("438640", 0.1, 0.85, "volume=0.55")],
            "hurt_3": [("852176", 0.1, 0.85, "asetrate=44100*0.78,aresample=44100,volume=0.95"), ("90143", 0.0, 0.85, "volume=0.55")],
        }),

        # --- Phenomenon 35-A: Jovial ---
        ("entity.jovial.giggle", "jovial", 28, 0.90, {
            "giggle_1": [("652992", 0.1, 1.65, "aecho=0.8:0.4:80:0.25,volume=1.05")],
            "giggle_2": [("238639", 0.1, 1.65, "aecho=0.8:0.4:75:0.22,volume=1.05")],
            "giggle_3": [("342838", 0.3, 1.70, "asetrate=44100*1.08,aresample=44100,aecho=0.8:0.4:90:0.25,volume=1.05")],
            "giggle_4": [("428987", 0.2, 1.65, "asetrate=44100*1.12,aresample=44100,volume=0.95"), ("584232", 0.2, 1.65, "volume=0.35")],
        }),
        ("entity.jovial.skip", "jovial", 22, 0.75, {
            "skip_1": [("584232", 0.1, 1.25, "asetrate=44100*1.28,aresample=44100,volume=0.95"), ("274379", 0.2, 1.25, "volume=0.65")],
            "skip_2": [("661617", 0.1, 1.25, "asetrate=44100*1.22,aresample=44100,volume=0.95"), ("342838", 0.1, 1.25, "volume=0.55")],
            "skip_3": [("274379", 0.5, 1.25, "asetrate=44100*1.32,aresample=44100,volume=0.95"), ("584232", 0.4, 1.25, "volume=0.6")],
        }),
        ("entity.jovial.strike", "jovial", 26, 0.95, {
            "strike_1": [("60013", 0.0, 0.90, "asetrate=44100*1.15,aresample=44100,volume=1.0"), ("777714", 0.0, 0.90, "volume=0.8"), ("238639", 0.1, 0.90, "volume=0.55")],
            "strike_2": [("802452", 0.0, 0.90, "volume=1.0"), ("747278", 0.0, 0.90, "volume=0.8"), ("584232", 0.0, 0.90, "volume=0.55")],
            "strike_3": [("60013", 0.0, 0.90, "asetrate=44100*1.25,aresample=44100,volume=1.0"), ("467701", 0.0, 0.90, "volume=0.75")],
        }),
        ("entity.jovial.hurt", "jovial", 24, 0.90, {
            "hurt_1": [("652992", 0.4, 0.95, "asetrate=44100*1.18,aresample=44100,volume=1.0"), ("702905", 0.0, 0.95, "volume=0.65")],
            "hurt_2": [("428987", 0.3, 0.95, "asetrate=44100*1.20,aresample=44100,volume=0.95"), ("661617", 0.0, 0.95, "volume=0.65")],
        }),
    ]


def index_cached_sources():
    """Find every cached CC0 Freesound MP3 and its metadata across tools/.cache and make_*_audio.py."""
    mp3s = {}
    meta = {}
    for mp3 in CACHE_ROOT.rglob("*.mp3"):
        sid = mp3.stem.replace("_raw", "")
        mp3s.setdefault(sid, mp3)
    for jp in CACHE_ROOT.rglob("*.json"):
        try:
            d = json.loads(jp.read_text(encoding="utf-8"))
        except Exception:
            continue
        if isinstance(d, dict) and d.get("url"):
            meta[jp.stem] = {
                "author": d.get("author", ""),
                "title": d.get("title", ""),
                "url": d.get("url", ""),
            }
    for py in (ROOT / "tools").glob("make_*_audio.py"):
        if py.name == "make_level9_entities_audio.py":
            continue
        txt = py.read_text(encoding="utf-8")
        for m in re.finditer(
            r'"(\d+)"\s*:\s*\{[^}]*"author"\s*:\s*"([^"]+)"[^}]*"title"\s*:\s*"([^"]+)"[^}]*"url"\s*:\s*"([^"]+)"',
            txt,
        ):
            meta.setdefault(m.group(1), {"author": m.group(2), "title": m.group(3), "url": m.group(4)})
        for m in re.finditer(r'\("([^"]+)",\s*"([^"]+)",\s*"(https://freesound\.org/[^"]+)"', txt):
            sid_m = re.search(r"/sounds/(\d+)/", m.group(3))
            if sid_m:
                meta.setdefault(sid_m.group(1), {"author": m.group(1), "title": m.group(2), "url": m.group(3)})
    return mp3s, meta


def probe_duration(path: Path) -> float:
    proc = subprocess.run(
        [FFPROBE, "-v", "error", "-show_entries", "format=duration", "-of", "default=nk=1:nw=1", str(path)],
        capture_output=True, text=True, check=True,
    )
    return float(proc.stdout.strip())


def build_variant(job):
    event_key, rel_dir, stem, specs, mp3s = job
    dst = OUT_BASE / rel_dir / f"{stem}.ogg"
    dst.parent.mkdir(parents=True, exist_ok=True)

    args = []
    chains = []
    labels = []
    min_dur = min(s[2] for s in specs)
    for idx, (sid, ss, dur, extra_af) in enumerate(specs):
        src = mp3s[sid]
        src_dur = probe_duration(src)
        safe_ss = min(ss, max(0.0, src_dur - min(dur, src_dur * 0.8)))
        args.extend(["-ss", f"{safe_ss:.3f}", "-t", f"{dur:.3f}", "-i", str(src)])
        af = f"[{idx}:a]aformat=sample_rates=44100:channel_layouts=mono"
        if extra_af:
            af += "," + extra_af
        fade_out_st = max(0.05, dur - 0.14)
        af += f",afade=t=in:st=0:d=0.025,afade=t=out:st={fade_out_st:.3f}:d=0.14[a{idx}]"
        chains.append(af)
        labels.append(f"[a{idx}]")

    mix = f"{''.join(labels)}amix=inputs={len(specs)}:duration=first:normalize=0," if len(specs) > 1 else f"{labels[0]}"
    fc = ";".join(chains) + ";" + mix + "loudnorm=I=-16:TP=-1.5:LRA=9[out]"

    proc = subprocess.run(
        [FFMPEG, "-y", "-hide_banner", "-loglevel", "error", *args,
         "-filter_complex", fc, "-map", "[out]", "-ac", "1", "-ar", str(SR),
         "-c:a", "libvorbis", "-q:a", "5", str(dst)],
        capture_output=True, text=True,
    )
    if proc.returncode != 0:
        raise RuntimeError(f"ffmpeg failed for {dst}: {proc.stderr}")

    info_p = subprocess.run(
        [FFPROBE, "-v", "error", "-show_entries", "stream=codec_name,channels,sample_rate:format=duration",
         "-of", "json", str(dst)],
        capture_output=True, text=True, check=True,
    )
    info = json.loads(info_p.stdout)
    stream = info["streams"][0]
    dur_out = float(info["format"]["duration"])
    v_p = subprocess.run(
        [FFMPEG, "-i", str(dst), "-af", "volumedetect", "-f", "null", "NUL" if os.name == "nt" else "/dev/null"],
        capture_output=True, text=True,
    )
    mean_db = -91.0
    for line in v_p.stderr.splitlines():
        if "mean_volume:" in line:
            mean_db = float(line.split("mean_volume:")[1].split("dB")[0].strip())
    size = dst.stat().st_size
    if stream["codec_name"] != "vorbis" or int(stream["channels"]) != 1 or int(stream["sample_rate"]) != SR:
        raise RuntimeError(f"Bad stream format for {dst}: {stream}")
    if size <= 2000 or dur_out < 0.30 or mean_db < -45.0:
        raise RuntimeError(f"Audio validation failed for {dst}: size={size}, dur={dur_out}, mean_db={mean_db}")
    return (event_key, rel_dir, stem, dur_out, mean_db, size, [s[0] for s in specs])


def main():
    catalog = _build_catalog()
    mp3s, meta = index_cached_sources()

    used_sids = sorted({s[0] for _, _, _, _, variants in catalog for specs in variants.values() for s in specs})
    missing_mp3 = [sid for sid in used_sids if sid not in mp3s]
    missing_meta = [sid for sid in used_sids if sid not in meta]
    if missing_mp3:
        raise RuntimeError(f"Missing cached MP3 for Freesound IDs: {missing_mp3}")
    if missing_meta:
        raise RuntimeError(f"Missing CC0 metadata for Freesound IDs: {missing_meta}")

    if "--print-credits" in sys.argv:
        # Print clean markdown lines for any newly added L9 IDs + full summary
        new_l9_cache = CACHE_ROOT / "level9_entities_audio"
        print("### Newly Added CC0 1.0 Freesound Recordings (Level 9 Entities)")
        for p in sorted(new_l9_cache.glob("*.json")):
            sid = p.stem
            if sid in used_sids:
                m = meta[sid]
                print(f"- Freesound #{sid}: *{m['title']}* by **{m['author']}** ({m['url']}, CC0 1.0)")
        print(f"\nTotal distinct CC0 1.0 Freesound recordings blended: {len(used_sids)}")
        return

    jobs = []
    for event_key, rel_dir, _, _, variants in catalog:
        for stem, specs in variants.items():
            jobs.append((event_key, rel_dir, stem, specs, mp3s))

    results = []
    with ThreadPoolExecutor(max_workers=8) as ex:
        futs = [ex.submit(build_variant, j) for j in jobs]
        for f in as_completed(futs):
            results.append(f.result())

    # Clean stale .ogg files in those 12 folders if any
    expected_paths = {OUT_BASE / rel_dir / f"{stem}.ogg" for _, rel_dir, _, _, variants in catalog for stem in variants}
    for _, rel_dir, _, _, _ in catalog:
        folder = OUT_BASE / rel_dir
        if folder.exists():
            for existing in folder.glob("*.ogg"):
                if existing not in expected_paths:
                    existing.unlink()

    sounds_data = json.loads(SOUNDS_JSON.read_text(encoding="utf-8"))
    for event_key, rel_dir, dist, vol, variants in catalog:
        existing_sub = sounds_data.get(event_key, {}).get("subtitle", f"subtitles.noclip_backrooms.{event_key}")
        sounds_data[event_key] = {
            "subtitle": existing_sub,
            "sounds": [
                {
                    "name": f"noclip_backrooms:monsters/{rel_dir}/{stem}",
                    "attenuation_distance": dist,
                    "volume": vol,
                }
                for stem in variants
            ],
        }
    SOUNDS_JSON.write_text(json.dumps(sounds_data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

    print(f"Generated & verified {len(results)} Level 9 monster .ogg files across {len(catalog)} sound events.")
    for row in sorted(results)[:15]:
        print(f"  {row[1]}/{row[2]}.ogg | {row[3]:.2f}s | {row[4]:.1f}dB | {row[5]}B | sids={row[6]}")
    print(f"  ... ({len(results) - 15} more verified variants)")


if __name__ == "__main__":
    main()
