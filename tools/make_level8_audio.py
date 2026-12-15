"""Builds Level 8 ("Cave System") mono 44.1 kHz Ogg Vorbis soundscape from locally cached
CC0 1.0 Freesound.org recordings (NEVER downloads from network, NEVER uses synthetic audio).

Outputs:
  src/main/resources/assets/noclip_backrooms/sounds/level8/*.ogg (11 events)
Updates:
  src/main/resources/assets/noclip_backrooms/sounds.json (adds/updates l8_* keys)

Validates every output clip via ffprobe + FFmpeg volumedetect (fail-loud if silent or invalid).

Run from repo root:
  $env:USERPROFILE\\miniconda3\\python.exe tools/make_level8_audio.py
"""
import json
import re
import shutil
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CACHE = ROOT / "tools/.cache"
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
OUT = ASSETS / "sounds/level8"
SOUNDS_JSON = ASSETS / "sounds.json"
SR = 44100

FFMPEG = (
    shutil.which("ffmpeg")
    or r"C:\Users\dark\AppData\Local\Microsoft\WinGet\Packages\Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe\ffmpeg-9.0.2-full_build\bin\ffmpeg.exe"
)
FFPROBE = shutil.which("ffprobe") or str(Path(FFMPEG).with_name("ffprobe.exe"))


def src(rel: str) -> str:
    p = CACHE / rel
    if not p.exists():
        raise FileNotFoundError(f"Missing cached CC0 source: {p}")
    return str(p)


def build_clip(name: str, inputs: list[tuple[str, float, float]], filter_graph: str, out_label: str) -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    dst = OUT / f"{name}.ogg"
    cmd = [FFMPEG, "-y", "-hide_banner", "-loglevel", "error"]
    for rel, start, dur in inputs:
        cmd.extend(["-ss", f"{start:.3f}", "-t", f"{dur:.3f}", "-i", src(rel)])
    cmd.extend([
        "-filter_complex", filter_graph,
        "-map", out_label,
        "-ac", "1", "-ar", str(SR),
        "-c:a", "libvorbis", "-q:a", "5",
        str(dst),
    ])
    subprocess.run(cmd, check=True)
    probe = subprocess.run(
        [FFPROBE, "-v", "error", "-show_entries", "stream=channels,sample_rate:format=duration",
         "-of", "json", str(dst)],
        check=True, capture_output=True, text=True,
    )
    info = json.loads(probe.stdout)
    ch = info["streams"][0]["channels"]
    sr = int(info["streams"][0]["sample_rate"])
    dur_s = float(info["format"]["duration"])
    if ch != 1 or sr != SR or dur_s < 0.35:
        raise RuntimeError(f"Invalid audio stream for {dst}: ch={ch}, sr={sr}, dur={dur_s:.2f}")
    vol = subprocess.run(
        [FFMPEG, "-hide_banner", "-i", str(dst), "-af", "volumedetect", "-f", "null", "-"],
        check=True, capture_output=True, text=True,
    )
    m = re.search(r"mean_volume:\s*([-\d.]+)\s*dB", vol.stderr)
    mean_db = float(m.group(1)) if m else -99.0
    if mean_db < -42.0 or mean_db > -6.0:
        raise RuntimeError(f"Audio level out of range for {dst}: mean={mean_db:.1f} dB")
    print(f"  ok {name}.ogg ({dur_s:.2f}s, mean {mean_db:.1f} dB)")


SPECS = [
    (
        "ambient_upper",
        "subtitles.noclip_backrooms.l8_ambient_upper",
        28,
        [("level1_audio/177031_raw.mp3", 0.5, 5.5), ("level1_audio/166326_raw.mp3", 0.2, 5.5)],
        "[0:a]aresample=44100,lowpass=f=2400,aecho=0.8:0.75:65|140:0.45|0.35,volume=0.8[a];"
        "[1:a]aresample=44100,lowpass=f=2200,volume=0.75[b];"
        "[a][b]amix=inputs=2:duration=shortest,afade=t=in:st=0:d=0.4,afade=t=out:st=4.7:d=0.8,loudnorm=I=-22:TP=-3:LRA=9[out]",
        "[out]",
    ),
    (
        "ambient_cold",
        "subtitles.noclip_backrooms.l8_ambient_cold",
        28,
        [("level7_audio/685733_raw.mp3", 1.0, 6.0), ("level2_audio/135443_raw.mp3", 0.0, 6.0)],
        "[0:a]aresample=44100,highpass=f=120,lowpass=f=1600,volume=0.7[a];"
        "[1:a]aresample=44100,aecho=0.8:0.8:90:0.4,volume=0.8[b];"
        "[a][b]amix=inputs=2:duration=shortest,afade=t=in:st=0:d=0.5,afade=t=out:st=5.0:d=1.0,loudnorm=I=-22:TP=-3:LRA=9[out]",
        "[out]",
    ),
    (
        "ambient_deep",
        "subtitles.noclip_backrooms.l8_ambient_deep",
        30,
        [("level7_audio/393819_raw.mp3", 2.0, 6.0), ("level7_audio/336470_raw.mp3", 0.5, 6.0)],
        "[0:a]aresample=44100,lowpass=f=600,volume=0.75[a];"
        "[1:a]aresample=44100,lowpass=f=450,volume=0.85[b];"
        "[a][b]amix=inputs=2:duration=shortest,afade=t=in:st=0:d=0.6,afade=t=out:st=5.0:d=1.0,loudnorm=I=-21:TP=-3:LRA=9[out]",
        "[out]",
    ),
    (
        "cave_echo_scream",
        "subtitles.noclip_backrooms.l8_cave_echo_scream",
        48,
        [("level7_audio/563690_raw.mp3", 0.3, 4.2), ("level5_audio/193818.mp3", 0.2, 4.2)],
        "[0:a]aresample=44100,asetrate=44100*1.12,aresample=44100,highpass=f=220,lowpass=f=2600,aecho=0.8:0.85:110|240:0.5|0.35,volume=0.9[a];"
        "[1:a]aresample=44100,highpass=f=300,lowpass=f=2200,aecho=0.8:0.75:140:0.45,volume=0.65[b];"
        "[a][b]amix=inputs=2:duration=shortest,afade=t=in:st=0:d=0.3,afade=t=out:st=3.2:d=1.0,loudnorm=I=-18:TP=-2:LRA=10[out]",
        "[out]",
    ),
    (
        "snake_rumble",
        "subtitles.noclip_backrooms.l8_snake_rumble",
        48,
        [("level7_audio/345736_raw.mp3", 0.0, 3.6), ("level1_audio/767546_raw.mp3", 0.2, 3.6)],
        "[0:a]aresample=44100,lowpass=f=420,volume=0.85[a];"
        "[1:a]aresample=44100,lowpass=f=360,volume=0.9[b];"
        "[a][b]amix=inputs=2:duration=shortest,afade=t=in:st=0:d=0.25,afade=t=out:st=2.7:d=0.9,loudnorm=I=-17:TP=-2:LRA=8[out]",
        "[out]",
    ),
    (
        "giant_footstep",
        "subtitles.noclip_backrooms.l8_giant_footstep",
        36,
        [("level7_audio/679321_raw.mp3", 0.0, 1.4), ("level1_audio/767546_raw.mp3", 0.0, 1.4)],
        "[0:a]aresample=44100,lowpass=f=260,volume=1.1[a];"
        "[1:a]aresample=44100,lowpass=f=220,aecho=0.8:0.7:85:0.4,volume=0.7[b];"
        "[a][b]amix=inputs=2:duration=shortest,afade=t=in:st=0:d=0.03,afade=t=out:st=0.85:d=0.55,loudnorm=I=-17:TP=-2:LRA=8[out]",
        "[out]",
    ),
    (
        "flood_warning",
        "subtitles.noclip_backrooms.l8_flood_warning",
        40,
        [("level7_audio/859143_raw.mp3", 0.5, 4.0), ("level1_audio/419741_raw.mp3", 0.0, 4.0)],
        "[0:a]aresample=44100,lowpass=f=1400,volume=0.85[a];"
        "[1:a]aresample=44100,aecho=0.8:0.75:70|135:0.45|0.3,volume=0.7[b];"
        "[a][b]amix=inputs=2:duration=shortest,afade=t=in:st=0:d=0.4,afade=t=out:st=3.1:d=0.9,loudnorm=I=-19:TP=-2:LRA=8[out]",
        "[out]",
    ),
    (
        "sulfur_hiss",
        "subtitles.noclip_backrooms.l8_sulfur_hiss",
        22,
        [("level2_audio/615668_raw.mp3", 0.2, 2.8), ("level2_audio/453462_raw.mp3", 0.5, 2.8)],
        "[0:a]aresample=44100,highpass=f=900,lowpass=f=5200,volume=0.75[a];"
        "[1:a]aresample=44100,highpass=f=800,lowpass=f=4200,volume=0.55[b];"
        "[a][b]amix=inputs=2:duration=shortest,afade=t=in:st=0:d=0.25,afade=t=out:st=2.0:d=0.8,loudnorm=I=-23:TP=-3:LRA=7[out]",
        "[out]",
    ),
    (
        "chime_resonance",
        "subtitles.noclip_backrooms.l8_chime_resonance",
        44,
        [("level2_audio/584232_raw.mp3", 0.0, 4.5)],
        "[0:a]aresample=44100,aecho=0.85:0.88:120|260:0.55|0.40,afade=t=in:st=0:d=0.05,afade=t=out:st=3.2:d=1.3,loudnorm=I=-19:TP=-2:LRA=9[out]",
        "[out]",
    ),
    (
        "plank_snap",
        "subtitles.noclip_backrooms.l8_plank_snap",
        20,
        [("level2_audio/506665_raw.mp3", 0.0, 1.3), ("level7_audio/528962_raw.mp3", 0.0, 1.0)],
        "[0:a]aresample=44100,volume=0.9[a];"
        "[1:a]aresample=44100,highpass=f=350,adelay=180|180,volume=1.1[b];"
        "[a][b]amix=inputs=2:duration=longest,afade=t=in:st=0:d=0.02,afade=t=out:st=0.85:d=0.45,loudnorm=I=-18:TP=-2:LRA=8[out]",
        "[out]",
    ),
    (
        "waymark_repaint",
        "subtitles.noclip_backrooms.l8_waymark_repaint",
        18,
        [("level2_audio/360646_raw.mp3", 0.0, 1.0), ("level2_audio/457294_raw.mp3", 0.0, 1.0)],
        "[0:a]aresample=44100,highpass=f=600,volume=0.85[a];"
        "[1:a]aresample=44100,highpass=f=1200,lowpass=f=4800,volume=0.45[b];"
        "[a][b]amix=inputs=2:duration=shortest,afade=t=in:st=0:d=0.04,afade=t=out:st=0.65:d=0.35,loudnorm=I=-22:TP=-3:LRA=7[out]",
        "[out]",
    ),
]


def main():
    print("Building Level 8 CC0 cave soundscape...")
    data = json.loads(SOUNDS_JSON.read_text(encoding="utf-8"))
    for name, subtitle, dist, inputs, fgraph, label in SPECS:
        build_clip(name, inputs, fgraph, label)
        data[f"l8_{name}"] = {
            "subtitle": subtitle,
            "sounds": [{
                "name": f"noclip_backrooms:level8/{name}",
                "attenuation_distance": dist,
            }],
        }
    SOUNDS_JSON.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")
    print(f"Level 8 audio built ({len(SPECS)} events written to sounds/level8/ and sounds.json).")


if __name__ == "__main__":
    main()
