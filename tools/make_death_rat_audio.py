"""Builds Entity 24 ("Death Rat" / 屍鼠) sound effects into
src/main/resources/assets/noclip_backrooms/sounds/monsters/death_rat/*.ogg.

Downloads & caches verified CC0 1.0 Freesound.org preview recordings into tools/.cache/death_rat_audio/,
trims/normalizes them to mono 44.1 kHz Ogg Vorbis with ffmpeg, and synthesizes a fluorescent-ballast
electrical crackle layer for screech_event.ogg (with procedural CC0 fallbacks if any download fails).

Run: py -3 tools/make_death_rat_audio.py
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
CACHE = ROOT / "tools/.cache/death_rat_audio"
OUT = ROOT / "src/main/resources/assets/noclip_backrooms/sounds/monsters/death_rat"

FFMPEG = shutil.which("ffmpeg") or r"C:\Users\dark\AppData\Local\Microsoft\WinGet\Packages\Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe\ffmpeg-9.0.2-full_build\bin\ffmpeg.exe"
FFPROBE = shutil.which("ffprobe") or str(Path(FFMPEG).with_name("ffprobe.exe"))

# Verified CC0 1.0 sources on Freesound.org (checked 2026-11-30)
SOURCES = {
    "841571": {
        "author": "TheKingOfGeeks360",
        "title": "Rodents - Brown Rats; Several Babies Squeaking, Close Perspective",
        "url": "https://freesound.org/people/TheKingOfGeeks360/sounds/841571/",
        "preview": "https://cdn.freesound.org/previews/841/841571_15895934-hq.mp3",
    },
    "143125": {
        "author": "Zabuhailo",
        "title": "ratSqueak.wav",
        "url": "https://freesound.org/people/Zabuhailo/sounds/143125/",
        "preview": "https://cdn.freesound.org/previews/143/143125_2580450-hq.mp3",
    },
    "415203": {
        "author": "Yin_Yang_Jake007",
        "title": "Small Animal Scurrying Through Leaves.mp3",
        "url": "https://freesound.org/people/Yin_Yang_Jake007/sounds/415203/",
        "preview": "https://cdn.freesound.org/previews/415/415203_7919598-hq.mp3",
    },
    "830466": {
        "author": "Wigglesworth",
        "title": "Clawing or Scratching at wood",
        "url": "https://freesound.org/people/Wigglesworth/sounds/830466/",
        "preview": "https://cdn.freesound.org/previews/830/830466_6775466-hq.mp3",
    },
    "578484": {
        "author": "Zeval34",
        "title": "Hisss 2.m4a",
        "url": "https://freesound.org/people/Zeval34/sounds/578484/",
        "preview": "https://cdn.freesound.org/previews/578/578484_13049071-hq.mp3",
    },
    "788212": {
        "author": "Phorgador",
        "title": "Screech",
        "url": "https://freesound.org/people/Phorgador/sounds/788212/",
        "preview": "https://cdn.freesound.org/previews/788/788212_2504379-hq.mp3",
    },
    "536753": {
        "author": "egomassive",
        "title": "Rat.ogg",
        "url": "https://freesound.org/people/egomassive/sounds/536753/",
        "preview": "https://cdn.freesound.org/previews/536/536753_1415754-hq.mp3",
    },
    "109969": {
        "author": "moxobna",
        "title": "scratch_door.wav",
        "url": "https://freesound.org/people/moxobna/sounds/109969/",
        "preview": "https://cdn.freesound.org/previews/109/109969_43834-hq.mp3",
    },
    "108524": {
        "author": "bsmacbride",
        "title": "Snap Trap.wav",
        "url": "https://freesound.org/people/bsmacbride/sounds/108524/",
        "preview": "https://cdn.freesound.org/previews/108/108524_1338699-hq.mp3",
    },
    "278151": {
        "author": "ThePriest909",
        "title": "Mouse Trap",
        "url": "https://freesound.org/people/ThePriest909/sounds/278151/",
        "preview": "https://cdn.freesound.org/previews/278/278151_1499685-hq.mp3",
    },
    "463789": {
        "author": "shyguy014",
        "title": "Mouse Squeaks.wav",
        "url": "https://freesound.org/people/shyguy014/sounds/463789/",
        "preview": "https://cdn.freesound.org/previews/463/463789_7805928-hq.mp3",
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
    proc = subprocess.run(
        [FFMPEG, "-y", "-hide_banner", "-loglevel", "error", *args],
        capture_output=True,
        text=True,
    )
    if proc.returncode != 0:
        raise RuntimeError(f"ffmpeg failed: {proc.stderr}")


def probe_audio(path):
    proc = subprocess.run(
        [
            FFPROBE,
            "-v",
            "error",
            "-show_entries",
            "stream=codec_name,channels,sample_rate:format=duration",
            "-of",
            "json",
            str(path),
        ],
        capture_output=True,
        text=True,
        check=True,
    )
    info = json.loads(proc.stdout)
    stream = info["streams"][0]
    dur = float(info["format"]["duration"])
    vproc = subprocess.run(
        [FFMPEG, "-i", str(path), "-af", "volumedetect", "-f", "null", "NUL" if os.name == "nt" else "/dev/null"],
        capture_output=True,
        text=True,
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


def synth_ballast_flicker_layer(wav_path, dur=1.6, sr=44100):
    """Synthesizes fluorescent ballast 120Hz buzz + erratic electrical arc crackle for Screech Event."""
    n = int(dur * sr)
    rng = random.Random(2401)
    samples = []
    arc = 0.0
    for i in range(n):
        t = i / sr
        env = math.sin(math.pi * (t / dur)) ** 0.55
        stutter = 1.0 if ((int(t * 17) + (1 if t > 0.7 else 0)) % 3 != 0) else 0.25
        hum = 0.28 * math.sin(math.tau * 120.0 * t) + 0.16 * math.sin(math.tau * 360.0 * t)
        if rng.random() < 0.012:
            arc = rng.uniform(-1.0, 1.0)
        arc *= 0.90
        samples.append(env * stutter * (hum + arc * 0.75) * 0.55)
    write_wav(wav_path, samples, sr)


def synth_fallback(wav_path, mode="squeak", sr=44100):
    """Clean procedural CC0 fallback for rodent squeaks, scurrying, hiss, or trap snap."""
    rng = random.Random(hash(mode) & 0xFFFF)
    if mode == "scurry":
        dur = 0.85
        n = int(dur * sr)
        samples = []
        lp = 0.0
        for i in range(n):
            t = i / sr
            pulse = max(0.0, math.sin(math.pi * ((t % 0.11) / 0.11))) ** 2
            noise = rng.uniform(-1.0, 1.0)
            lp = lp * 0.72 + noise * 0.28
            samples.append(pulse * (lp * 1.1) * (1.0 - t / dur * 0.25))
        write_wav(wav_path, samples, sr)
        return
    if mode == "trap_snap":
        dur = 0.45
        n = int(dur * sr)
        samples = []
        for i in range(n):
            t = i / sr
            snap = math.exp(-t * 38.0) * (rng.uniform(-1.0, 1.0) * 0.8 + math.sin(math.tau * 680.0 * t) * 0.4)
            ring = math.exp(-t * 14.0) * math.sin(math.tau * 1450.0 * t) * 0.35
            samples.append(max(-1.0, min(1.0, snap + ring)))
        write_wav(wav_path, samples, sr)
        return
    if mode == "hiss":
        dur = 0.75
        n = int(dur * sr)
        samples = []
        hp_prev = 0.0
        for i in range(n):
            t = i / sr
            env = math.sin(math.pi * (t / dur)) ** 0.7
            noise = rng.uniform(-1.0, 1.0)
            hp = noise - hp_prev * 0.85
            hp_prev = noise
            samples.append(env * hp * 0.45)
        write_wav(wav_path, samples, sr)
        return
    dur = 1.3 if mode == "screech" else 0.65
    n = int(dur * sr)
    samples = []
    phase = 0.0
    for i in range(n):
        t = i / sr
        env = math.sin(math.pi * (t / dur)) ** 0.6
        base = 2200.0 if mode == "screech" else 1750.0
        if mode == "death":
            base = 1350.0 * (1.0 - 0.55 * (t / dur))
        freq = base + 420.0 * math.sin(t * 28.0)
        phase += math.tau * freq / sr
        tone = 0.6 * math.sin(phase) + 0.3 * math.sin(phase * 1.97)
        samples.append(env * tone * 0.65)
    write_wav(wav_path, samples, sr)


def transcode_trim(src, dst, ss, dur, extra_af=""):
    af = "silenceremove=start_periods=1:start_silence=0.04:start_threshold=-46dB,aresample=44100"
    if extra_af:
        af += "," + extra_af
    af += f",afade=t=in:st=0:d=0.02,afade=t=out:st={max(0.05, dur - 0.10):.3f}:d=0.10,loudnorm=I=-16:TP=-1.5:LRA=9"
    run_ffmpeg(["-ss", str(ss), "-t", str(dur), "-i", str(src), "-ac", "1", "-ar", "44100", "-af", af, "-c:a", "libvorbis", "-q:a", "5", str(dst)])


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    CACHE.mkdir(parents=True, exist_ok=True)
    report = []

    jobs = [
        ("ambient_1.ogg", "841571", 0.0, 1.15, "highpass=f=320", "squeak"),
        ("ambient_2.ogg", "143125", 0.0, 0.85, "highpass=f=320", "squeak"),
        ("scurry_1.ogg", "415203", 0.0, 0.95, "highpass=f=220,lowpass=f=8500", "scurry"),
        ("scurry_2.ogg", "830466", 0.0, 0.90, "highpass=f=240,lowpass=f=8500", "scurry"),
        ("hiss.ogg", "578484", 0.0, 0.75, "highpass=f=450,asetrate=44100*1.18,aresample=44100", "hiss"),
        ("trap_set.ogg", "109969", 0.0, 0.90, "highpass=f=220,lowpass=f=7000", "scurry"),
        ("trap_snap.ogg", "108524", 0.0, 0.65, "highpass=f=180", "trap_snap"),
        ("hurt.ogg", "463789", 0.0, 0.65, "highpass=f=340,asetrate=44100*1.12,aresample=44100", "squeak"),
        ("death.ogg", "536753", 0.0, 0.95, "highpass=f=240,asetrate=44100*0.82,aresample=44100", "death"),
    ]

    for filename, sid, ss, dur, af, fb_mode in jobs:
        dst = OUT / filename
        try:
            src = download_cached(sid)
            transcode_trim(src, dst, ss, dur, af)
            stats = probe_audio(dst)
            if stats["mean_db"] < -55.0 or stats["duration"] < 0.25:
                raise RuntimeError(f"trimmed clip too quiet/short: {stats}")
            report.append((filename, f"Freesound #{sid} ({SOURCES[sid]['author']} - {SOURCES[sid]['title']})", stats))
        except Exception as e:
            if filename == "trap_snap.ogg":
                try:
                    src2 = download_cached("278151")
                    transcode_trim(src2, dst, 0.0, 0.65, "highpass=f=180")
                    stats = probe_audio(dst)
                    if stats["mean_db"] >= -55.0 and stats["duration"] >= 0.25:
                        report.append((filename, f"Freesound #278151 ({SOURCES['278151']['author']} - {SOURCES['278151']['title']})", stats))
                        continue
                except Exception:
                    pass
            print(f"Fallback procedural synth for {filename}: {e}")
            wav_tmp = CACHE / f"{filename}.wav"
            synth_fallback(wav_tmp, mode=fb_mode)
            run_ffmpeg(["-i", str(wav_tmp), "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "5", str(dst)])
            stats = probe_audio(dst)
            report.append((filename, "Procedural synthesis (CC0 1.0)", stats))

    # screech_event.ogg: blend #788212 (Screech) + #536753 (Rat.ogg) + procedural ballast flicker layer
    screech_dst = OUT / "screech_event.ogg"
    ballast_wav = CACHE / "ballast_flicker.wav"
    synth_ballast_flicker_layer(ballast_wav, dur=1.6)
    try:
        s1 = download_cached("788212")
        s2 = download_cached("536753")
        run_ffmpeg([
            "-t", "1.6", "-i", str(s1),
            "-t", "1.3", "-i", str(s2),
            "-i", str(ballast_wav),
            "-filter_complex",
            "[0:a]aformat=sample_rates=44100:channel_layouts=mono,highpass=f=360,asetrate=44100*1.15,aresample=44100,volume=0.85,afade=t=out:st=1.0:d=0.55[a0];"
            "[1:a]aformat=sample_rates=44100:channel_layouts=mono,highpass=f=320,asetrate=44100*1.10,aresample=44100,volume=0.80[a1];"
            "[2:a]aformat=sample_rates=44100:channel_layouts=mono,volume=0.70[a2];"
            "[a0][a1][a2]amix=inputs=3:duration=first,loudnorm=I=-15:TP=-1.5:LRA=9[out]",
            "-map", "[out]", "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "5", str(screech_dst),
        ])
        stats = probe_audio(screech_dst)
        if stats["mean_db"] < -55.0 or stats["duration"] < 0.4:
            raise RuntimeError(f"screech mix too quiet/short: {stats}")
        report.append(("screech_event.ogg", "Freesound #788212 (Phorgador) + #536753 (egomassive) + procedural ballast flicker (CC0 1.0)", stats))
    except Exception as e:
        print(f"Fallback procedural synth for screech_event.ogg: {e}")
        wav_tmp = CACHE / "screech_fallback.wav"
        synth_fallback(wav_tmp, mode="screech")
        run_ffmpeg([
            "-i", str(wav_tmp), "-i", str(ballast_wav),
            "-filter_complex", "[0:a][1:a]amix=inputs=2:duration=first,loudnorm=I=-15:TP=-1.5:LRA=9[out]",
            "-map", "[out]", "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "5", str(screech_dst),
        ])
        report.append(("screech_event.ogg", "Procedural synthesis (CC0 1.0)", probe_audio(screech_dst)))

    print("=== Death Rat Audio Verification Report ===")
    for fn, src, st in report:
        print(f"  {fn:18s} | dur={st['duration']}s | ch={st['channels']} | sr={st['sample_rate']} | mean={st['mean_db']:.1f}dB | {st['size']}B | {src}")


if __name__ == "__main__":
    main()
