"""Builds Entity 7 ("Jerry") sound effects into src/main/resources/assets/noclip_backrooms/sounds/monsters/jerry/*.ogg.

Downloads & caches verified CC0 1.0 Freesound.org preview recordings into tools/.cache/jerry_audio/,
trims/normalizes them to mono 44.1 kHz Ogg Vorbis with ffmpeg, and synthesizes a haunting procedural
psychic resonance layer for indoctrinate.ogg (with clean procedural fallbacks if any download fails).

Run: py -3 tools/make_jerry_audio.py
"""
import json
import math
import os
import random
import shutil
import struct
import subprocess
import urllib.request
import wave
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CACHE = ROOT / "tools/.cache/jerry_audio"
OUT = ROOT / "src/main/resources/assets/noclip_backrooms/sounds/monsters/jerry"

FFMPEG = shutil.which("ffmpeg") or r"C:\Users\dark\AppData\Local\Microsoft\WinGet\Packages\Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe\ffmpeg-9.0.2-full_build\bin\ffmpeg.exe"
FFPROBE = shutil.which("ffprobe") or str(Path(FFMPEG).with_name("ffprobe.exe"))

# Verified CC0 1.0 sources on Freesound.org (checked 2026-11-30)
SOURCES = {
    "879960": {
        "author": "TheKingOfGeeks360",
        "title": "Parrots - Blue-and-Gold Macaw, Squawk",
        "url": "https://freesound.org/people/TheKingOfGeeks360/sounds/879960/",
        "preview": "https://cdn.freesound.org/previews/879/879960_15895934-hq.mp3",
    },
    "241300": {
        "author": "mannhawks",
        "title": "parrot_talking.wav",
        "url": "https://freesound.org/people/mannhawks/sounds/241300/",
        "preview": "https://cdn.freesound.org/previews/241/241300_2028587-hq.mp3",
    },
    "655322": {
        "author": "21100495",
        "title": "bird wings flapping.wav",
        "url": "https://freesound.org/people/21100495/sounds/655322/",
        "preview": "https://cdn.freesound.org/previews/655/655322_13723333-hq.mp3",
    },
    "330967": {
        "author": "deleted_user_2104797",
        "title": "Bird Flap B 05.wav",
        "url": "https://freesound.org/people/deleted_user_2104797/sounds/330967/",
        "preview": "https://cdn.freesound.org/previews/330/330967_2104797-hq.mp3",
    },
    "875521": {
        "author": "loganzsound",
        "title": "Macaw Screech",
        "url": "https://freesound.org/people/loganzsound/sounds/875521/",
        "preview": "https://cdn.freesound.org/previews/875/875521_16682330-hq.mp3",
    },
    "128071": {
        "author": "Framefive",
        "title": "screeching_Parrot_1.wav",
        "url": "https://freesound.org/people/Framefive/sounds/128071/",
        "preview": "https://cdn.freesound.org/previews/128/128071_707115-hq.mp3",
    },
    "530148": {
        "author": "tbsounddesigns",
        "title": "Birds Chirping and Squawking",
        "url": "https://freesound.org/people/tbsounddesigns/sounds/530148/",
        "preview": "https://cdn.freesound.org/previews/530/530148_5387364-hq.mp3",
    },
    "504988": {
        "author": "felix.blume",
        "title": "Macaw Parrot screaming in a park",
        "url": "https://freesound.org/people/felix.blume/sounds/504988/",
        "preview": "https://cdn.freesound.org/previews/504/504988_1661766-hq.mp3",
    },
    "414671": {
        "author": "zouzmusic",
        "title": "short pigeon wing flap",
        "url": "https://freesound.org/people/zouzmusic/sounds/414671/",
        "preview": "https://cdn.freesound.org/previews/414/414671_6651484-hq.mp3",
    },
    "338900": {
        "author": "carmsie",
        "title": "Slightly strange.wav",
        "url": "https://freesound.org/people/carmsie/sounds/338900/",
        "preview": "https://cdn.freesound.org/previews/338/338900_2878551-hq.mp3",
    },
}


def download_cached(sid):
    CACHE.mkdir(parents=True, exist_ok=True)
    mp3 = CACHE / f"{sid}_raw.mp3"
    if mp3.exists() and mp3.stat().st_size > 1024:
        return mp3
    info = SOURCES[sid]
    req = urllib.request.Request(info["preview"], headers={"User-Agent": "Mozilla/5.0"})
    data = urllib.request.urlopen(req, timeout=20).read()
    mp3.write_bytes(data)
    meta = CACHE / f"{sid}.json"
    meta.write_text(json.dumps(info, indent=2), encoding="utf8")
    return mp3


def run_ffmpeg(args):
    proc = subprocess.run([FFMPEG, "-y", "-hide_banner", "-loglevel", "error", *args],
                          capture_output=True, text=True)
    if proc.returncode != 0:
        raise RuntimeError(f"ffmpeg failed: {proc.stderr}")


def probe_audio(path):
    proc = subprocess.run(
        [FFPROBE, "-v", "error", "-show_entries", "stream=codec_name,channels,sample_rate:format=duration",
         "-of", "json", str(path)],
        capture_output=True, text=True, check=True
    )
    info = json.loads(proc.stdout)
    stream = info["streams"][0]
    dur = float(info["format"]["duration"])
    # Check non-silent via volumedetect
    vproc = subprocess.run(
        [FFMPEG, "-i", str(path), "-af", "volumedetect", "-f", "null", "NUL" if os.name == "nt" else "/dev/null"],
        capture_output=True, text=True
    )
    mean_db = -91.0
    for line in vproc.stderr.splitlines():
        if "mean_volume:" in line:
            mean_db = float(line.split("mean_volume:")[1].split("dB")[0].strip())
    return {
        "codec": stream["codec_name"],
        "channels": int(stream["channels"]),
        "sample_rate": int(stream["sample_rate"]),
        "duration": round(dur, 3),
        "mean_db": mean_db,
        "size": path.stat().st_size,
    }


def write_wav(path, samples, sr=44100):
    path.parent.mkdir(parents=True, exist_ok=True)
    with wave.open(str(path), "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sr)
        frames = bytearray()
        for s in samples:
            val = max(-1.0, min(1.0, s))
            frames.extend(struct.pack("<h", int(val * 32767)))
        wf.writeframes(bytes(frames))


def synth_indoctrinate_layer(wav_path, dur=2.2, sr=44100):
    """Synthesizes an eerie psychic harmonic drone + avian overtone shimmer."""
    n = int(dur * sr)
    rng = random.Random(77)
    samples = []
    lp = 0.0
    for i in range(n):
        t = i / sr
        env = math.sin(math.pi * (t / dur)) ** 0.85
        # Sub-harmonic drone + unsettling minor-second/tritone beating shimmer
        f1 = 148.0 + 4.0 * math.sin(t * 2.4)
        f2 = 221.0 + 6.0 * math.sin(t * 3.1 + 1.0)
        f3 = 440.0 + 18.0 * math.sin(t * 7.5)
        f4 = 886.0 + 30.0 * math.cos(t * 11.0)
        tone = (
            0.35 * math.sin(math.tau * f1 * t)
            + 0.28 * math.sin(math.tau * f2 * t)
            + 0.18 * math.sin(math.tau * f3 * t) * (0.5 + 0.5 * math.sin(t * 14.0))
            + 0.10 * math.sin(math.tau * f4 * t) * (0.5 + 0.5 * math.cos(t * 9.0))
        )
        noise = rng.uniform(-1.0, 1.0)
        lp = lp * 0.92 + noise * 0.08
        samples.append(env * (tone * 0.72 + lp * 0.25))
    write_wav(wav_path, samples, sr)


def synth_fallback_parrot(wav_path, mode="squawk", sr=44100):
    """Clean procedural avian fallback if any Freesound download fails."""
    rng = random.Random(hash(mode) & 0xFFFF)
    if mode == "flap":
        dur = 0.75
        n = int(dur * sr)
        samples = []
        lp = 0.0
        for i in range(n):
            t = i / sr
            burst = (math.sin(math.pi * ((t % 0.24) / 0.24)) ** 2) * (1.0 - t / dur * 0.4)
            noise = rng.uniform(-1.0, 1.0)
            lp = lp * 0.84 + noise * 0.16
            samples.append(burst * (lp * 1.4 + 0.15 * math.sin(math.tau * 110 * t)))
        write_wav(wav_path, samples, sr)
        return
    dur = 1.0 if mode != "tame" else 0.85
    n = int(dur * sr)
    samples = []
    phase = 0.0
    for i in range(n):
        t = i / sr
        env = math.sin(math.pi * (t / dur)) ** 0.7
        base_f = 950.0 if mode == "tame" else 760.0
        freq = base_f + 320.0 * math.sin(t * (18.0 if mode == "tame" else 9.0))
        phase += math.tau * freq / sr
        raw = 0.55 * math.sin(phase) + 0.30 * math.sin(phase * 2.02) + 0.15 * math.sin(phase * 3.05)
        samples.append(env * raw * 0.7)
    write_wav(wav_path, samples, sr)


def transcode_trim(src, dst, ss, dur, extra_af=""):
    af = f"silenceremove=start_periods=1:start_silence=0.05:start_threshold=-45dB,aresample=44100"
    if extra_af:
        af += "," + extra_af
    af += f",afade=t=in:st=0:d=0.025,afade=t=out:st={max(0.05, dur - 0.12):.3f}:d=0.12,loudnorm=I=-16:TP=-1.5:LRA=9"
    run_ffmpeg(["-ss", str(ss), "-t", str(dur), "-i", str(src), "-ac", "1", "-ar", "44100", "-af", af, "-c:a", "libvorbis", "-q:a", "5", str(dst)])


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    report = []

    jobs = [
        ("ambient_1.ogg", "879960", 0.0, 1.5, "highpass=f=240"),
        ("ambient_2.ogg", "241300", 0.0, 1.4, "highpass=f=220"),
        ("flap_1.ogg", "655322", 0.0, 0.9, "highpass=f=120,lowpass=f=7500"),
        ("flap_2.ogg", "330967", 0.0, 0.85, "highpass=f=120,lowpass=f=7500"),
        ("screech.ogg", "875521", 0.0, 1.25, "highpass=f=300"),
        ("hurt.ogg", "128071", 0.0, 0.75, "highpass=f=320,asetrate=44100*1.12,aresample=44100"),
        ("tame.ogg", "530148", 0.0, 0.95, "highpass=f=350"),
    ]

    for filename, sid, ss, dur, af in jobs:
        dst = OUT / filename
        try:
            src = download_cached(sid)
            transcode_trim(src, dst, ss, dur, af)
            stats = probe_audio(dst)
            if stats["mean_db"] < -55.0 or stats["duration"] < 0.35:
                raise RuntimeError(f"trimmed clip too quiet/short: {stats}")
            report.append((filename, f"Freesound #{sid} ({SOURCES[sid]['author']} - {SOURCES[sid]['title']})", stats))
        except Exception as e:
            print(f"Fallback procedural synth for {filename}: {e}")
            wav_tmp = CACHE / f"{filename}.wav"
            mode = "flap" if "flap" in filename else ("tame" if "tame" in filename else "squawk")
            synth_fallback_parrot(wav_tmp, mode=mode)
            run_ffmpeg(["-i", str(wav_tmp), "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "5", str(dst)])
            stats = probe_audio(dst)
            report.append((filename, "Procedural synthesis (CC0 1.0)", stats))

    # death.ogg: blend 504988 descending pitch scream + 414671 wing flap
    death_dst = OUT / "death.ogg"
    try:
        s1 = download_cached("504988")
        s2 = download_cached("414671")
        run_ffmpeg([
            "-t", "1.4", "-i", str(s1),
            "-t", "1.0", "-i", str(s2),
            "-filter_complex",
            "[0:a]aformat=sample_rates=44100:channel_layouts=mono,highpass=f=240,asetrate=44100*0.85,aresample=44100,afade=t=out:st=0.7:d=0.65[a0];"
            "[1:a]aformat=sample_rates=44100:channel_layouts=mono,volume=0.8[a1];"
            "[a0][a1]amix=inputs=2:duration=longest,loudnorm=I=-16:TP=-1.5:LRA=9[out]",
            "-map", "[out]", "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "5", str(death_dst)
        ])
        stats = probe_audio(death_dst)
        report.append(("death.ogg", "Freesound #504988 (felix.blume) + #414671 (zouzmusic) CC0 mix", stats))
    except Exception as e:
        print(f"Fallback procedural synth for death.ogg: {e}")
        wav_tmp = CACHE / "death.wav"
        synth_fallback_parrot(wav_tmp, mode="squawk")
        run_ffmpeg(["-i", str(wav_tmp), "-ac", "1", "-ar", "44100", "-af", "asetrate=44100*0.75,aresample=44100", "-c:a", "libvorbis", "-q:a", "5", str(death_dst)])
        report.append(("death.ogg", "Procedural synthesis (CC0 1.0)", probe_audio(death_dst)))

    # indoctrinate.ogg: blend Freesound #338900 ("Slightly strange.wav") + procedural psychic harmonic shimmer
    ind_dst = OUT / "indoctrinate.ogg"
    ind_wav = CACHE / "indoctrinate_layer.wav"
    synth_indoctrinate_layer(ind_wav, dur=2.2)
    try:
        s_strange = download_cached("338900")
        run_ffmpeg([
            "-t", "2.2", "-i", str(s_strange),
            "-i", str(ind_wav),
            "-filter_complex",
            "[0:a]aformat=sample_rates=44100:channel_layouts=mono,volume=0.75,afade=t=in:st=0:d=0.1,afade=t=out:st=1.7:d=0.5[a0];"
            "[1:a]aformat=sample_rates=44100:channel_layouts=mono,volume=0.85[a1];"
            "[a0][a1]amix=inputs=2:duration=first,loudnorm=I=-15:TP=-1.5:LRA=9[out]",
            "-map", "[out]", "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "5", str(ind_dst)
        ])
        stats = probe_audio(ind_dst)
        report.append(("indoctrinate.ogg", "Freesound #338900 (carmsie, CC0) + procedural psychic shimmer (CC0 1.0)", stats))
    except Exception as e:
        print(f"Using pure procedural synth for indoctrinate.ogg: {e}")
        run_ffmpeg(["-i", str(ind_wav), "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "5", str(ind_dst)])
        report.append(("indoctrinate.ogg", "Procedural synthesis (CC0 1.0)", probe_audio(ind_dst)))

    print("=== Jerry Audio Verification Report ===")
    for fn, src, st in report:
        print(f"  {fn:18s} | dur={st['duration']}s | ch={st['channels']} | sr={st['sample_rate']} | mean={st['mean_db']:.1f}dB | {st['size']}B | {src}")


if __name__ == "__main__":
    main()
