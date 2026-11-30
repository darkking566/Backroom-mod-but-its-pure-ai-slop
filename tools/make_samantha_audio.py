"""Builds Entity 26 ("Samantha" / 薩曼莎) sound effects into
src/main/resources/assets/noclip_backrooms/sounds/monsters/samantha/*.ogg.

Downloads & caches verified CC0 1.0 Freesound.org recordings into tools/.cache/samantha_audio/,
trims/filters/blends/normalizes them to mono 44.1 kHz Ogg Vorbis with ffmpeg
(with clean procedural fallbacks only if a download fails).

Run: py -3 tools/make_samantha_audio.py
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
CACHE = ROOT / "tools/.cache/samantha_audio"
OUT = ROOT / "src/main/resources/assets/noclip_backrooms/sounds/monsters/samantha"

FFMPEG = shutil.which("ffmpeg") or r"C:\Users\dark\AppData\Local\Microsoft\WinGet\Packages\Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe\ffmpeg-9.0.2-full_build\bin\ffmpeg.exe"
FFPROBE = shutil.which("ffprobe") or str(Path(FFMPEG).with_name("ffprobe.exe"))

# Verified CC0 1.0 Public Domain sources on Freesound.org (checked 2026-11-30)
SOURCES = {
    "260881": {
        "author": "Trautwein",
        "title": "Cat purr.wav",
        "url": "https://freesound.org/people/Trautwein/sounds/260881/",
        "preview": "https://cdn.freesound.org/previews/260/260881_525245-hq.mp3",
    },
    "234333": {
        "author": "mcroce",
        "title": "Cat Meow and Purr",
        "url": "https://freesound.org/people/mcroce/sounds/234333/",
        "preview": "https://cdn.freesound.org/previews/234/234333_3227813-hq.mp3",
    },
    "844503": {
        "author": "Sadiquecat",
        "title": "Pearl the cat cleaning herself",
        "url": "https://freesound.org/people/Sadiquecat/sounds/844503/",
        "preview": "https://cdn.freesound.org/previews/844/844503_5287430-hq.mp3",
    },
    "110011": {
        "author": "tuberatanka",
        "title": "cat meow",
        "url": "https://freesound.org/people/tuberatanka/sounds/110011/",
        "preview": "https://cdn.freesound.org/previews/110/110011_1537422-hq.mp3",
    },
    "508686": {
        "author": "megrez7274",
        "title": "SND_CatHighMeows.wav",
        "url": "https://freesound.org/people/megrez7274/sounds/508686/",
        "preview": "https://cdn.freesound.org/previews/508/508686_10953321-hq.mp3",
    },
    "455494": {
        "author": "Wrenasmir",
        "title": "Cat Growl.aif",
        "url": "https://freesound.org/people/Wrenasmir/sounds/455494/",
        "preview": "https://cdn.freesound.org/previews/455/455494_1138747-hq.mp3",
    },
    "485952": {
        "author": "aunrea",
        "title": "Cat Hissing",
        "url": "https://freesound.org/people/aunrea/sounds/485952/",
        "preview": "https://cdn.freesound.org/previews/485/485952_7932944-hq.mp3",
    },
    "146963": {
        "author": "Zabuhailo",
        "title": "catHisses1.wav",
        "url": "https://freesound.org/people/Zabuhailo/sounds/146963/",
        "preview": "https://cdn.freesound.org/previews/146/146963_2580450-hq.mp3",
    },
    "496273": {
        "author": "16GPanskaZlochova_Eliska",
        "title": "11_Cat, scratch.wav",
        "url": "https://freesound.org/people/16GPanskaZlochova_Eliska/sounds/496273/",
        "preview": "https://cdn.freesound.org/previews/496/496273_10774386-hq.mp3",
    },
    "471059": {
        "author": "Islabonita",
        "title": "Cat_growl.wav",
        "url": "https://freesound.org/people/Islabonita/sounds/471059/",
        "preview": "https://cdn.freesound.org/previews/471/471059_2200015-hq.mp3",
    },
    "66518": {
        "author": "freemaster2",
        "title": "meow9.wav",
        "url": "https://freesound.org/people/freemaster2/sounds/66518/",
        "preview": "https://cdn.freesound.org/previews/66/66518_334103-hq.mp3",
    },
    "234044": {
        "author": "RaspberryTickle",
        "title": "Creepy Whispering",
        "url": "https://freesound.org/people/RaspberryTickle/sounds/234044/",
        "preview": "https://cdn.freesound.org/previews/234/234044_3795287-hq.mp3",
    },
    "802452": {
        "author": "Sadiquecat",
        "title": "Stick - Whoosh 10 (Teleport)",
        "url": "https://freesound.org/people/Sadiquecat/sounds/802452/",
        "preview": "https://cdn.freesound.org/previews/802/802452_5287430-hq.mp3",
    },
    "881743": {
        "author": "Qvantor",
        "title": "Glitch Whoosh",
        "url": "https://freesound.org/people/Qvantor/sounds/881743/",
        "preview": "https://cdn.freesound.org/previews/881/881743_19512113-hq.mp3",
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


def synth_tail_thump_pulse(wav_path, dur=1.4, sr=44100):
    """Soft carpet tail-thump pulses at 0.35s and 0.95s to layer under impatient growl."""
    n = int(dur * sr)
    rng = random.Random(260)
    samples = []
    for i in range(n):
        t = i / sr
        pulse = 0.0
        for hit in (0.35, 0.95):
            dt = t - hit
            if 0.0 <= dt < 0.18:
                env = math.exp(-dt * 24.0)
                pulse += env * (0.65 * math.sin(math.tau * 78.0 * dt) + 0.35 * rng.uniform(-1.0, 1.0))
        samples.append(pulse * 0.7)
    write_wav(wav_path, samples, sr)


def synth_psychic_chime_layer(wav_path, dur=2.0, sr=44100):
    """Subtle uncanny clairvoyant chime harmonic shimmer for Psychic Reading ('讀靈')."""
    n = int(dur * sr)
    samples = []
    for i in range(n):
        t = i / sr
        env = math.sin(math.pi * (t / dur)) ** 0.75
        tone = (
            0.35 * math.sin(math.tau * 528.0 * t)
            + 0.28 * math.sin(math.tau * 792.0 * t + 0.4) * (0.5 + 0.5 * math.sin(t * 7.0))
            + 0.18 * math.sin(math.tau * 1058.0 * t) * math.exp(-t * 0.9)
        )
        samples.append(env * tone * 0.55)
    write_wav(wav_path, samples, sr)


def synth_fallback_cat(wav_path, mode="meow", sr=44100):
    """Procedural cat fallback used only if a Freesound download fails."""
    rng = random.Random(hash(mode) & 0xFFFF)
    dur = 1.1 if mode != "teleport" else 0.85
    n = int(dur * sr)
    samples = []
    phase = 0.0
    for i in range(n):
        t = i / sr
        env = math.sin(math.pi * (t / dur)) ** 0.8
        if mode in ("hiss", "scratch"):
            samples.append(env * rng.uniform(-0.7, 0.7))
        elif mode == "teleport":
            freq = 640.0 * math.exp(-t * 2.5) + 120.0
            phase += math.tau * freq / sr
            samples.append(env * (0.5 * math.sin(phase) + 0.35 * rng.uniform(-1.0, 1.0)))
        else:
            freq = 520.0 + 180.0 * math.sin(math.pi * t / dur)
            phase += math.tau * freq / sr
            samples.append(env * (0.6 * math.sin(phase) + 0.2 * math.sin(phase * 2.0)) * 0.6)
    write_wav(wav_path, samples, sr)


def transcode_trim(src, dst, ss, dur, extra_af=""):
    af = "silenceremove=start_periods=1:start_silence=0.04:start_threshold=-46dB,aresample=44100"
    if extra_af:
        af += "," + extra_af
    af += f",afade=t=in:st=0:d=0.025,afade=t=out:st={max(0.05, dur - 0.12):.3f}:d=0.12,loudnorm=I=-16:TP=-1.5:LRA=9"
    run_ffmpeg(["-ss", str(ss), "-t", str(dur), "-i", str(src), "-ac", "1", "-ar", "44100", "-af", af, "-c:a", "libvorbis", "-q:a", "5", str(dst)])


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    report = []

    simple_jobs = [
        ("purr_1.ogg", "260881", 0.5, 2.2, "highpass=f=60,lowpass=f=4500"),
        ("purr_2.ogg", "234333", 2.0, 2.0, "highpass=f=65,lowpass=f=5000"),
        ("groom.ogg", "844503", 0.3, 1.6, "highpass=f=120,lowpass=f=8000"),
        ("meow_1.ogg", "110011", 0.0, 1.1, "highpass=f=220"),
        ("meow_2.ogg", "508686", 0.0, 1.1, "highpass=f=240,asetrate=44100*1.06,aresample=44100"),
        ("hiss_1.ogg", "485952", 0.0, 1.1, "highpass=f=320"),
        ("hiss_2.ogg", "146963", 0.0, 1.0, "highpass=f=320"),
    ]

    for filename, sid, ss, dur, af in simple_jobs:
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
            mode = "hiss" if "hiss" in filename else "meow"
            synth_fallback_cat(wav_tmp, mode=mode)
            run_ffmpeg(["-i", str(wav_tmp), "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "5", str(dst)])
            report.append((filename, "Procedural synthesis (CC0 1.0)", probe_audio(dst)))

    # tail_warn.ogg: Freesound #455494 (Cat Growl) + subtle tail-thump pulse
    tw_dst = OUT / "tail_warn.ogg"
    thump_wav = CACHE / "tail_thump_pulse.wav"
    synth_tail_thump_pulse(thump_wav, dur=1.4)
    try:
        s_growl = download_cached("455494")
        run_ffmpeg([
            "-t", "1.4", "-i", str(s_growl),
            "-i", str(thump_wav),
            "-filter_complex",
            "[0:a]aformat=sample_rates=44100:channel_layouts=mono,silenceremove=start_periods=1:start_silence=0.04:start_threshold=-46dB,highpass=f=120,afade=t=in:st=0:d=0.03,afade=t=out:st=1.25:d=0.15[a0];"
            "[1:a]aformat=sample_rates=44100:channel_layouts=mono,volume=0.75[a1];"
            "[a0][a1]amix=inputs=2:duration=first,loudnorm=I=-16:TP=-1.5:LRA=9[out]",
            "-map", "[out]", "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "5", str(tw_dst)
        ])
        report.append(("tail_warn.ogg", "Freesound #455494 (Wrenasmir, CC0) + soft thump pulse", probe_audio(tw_dst)))
    except Exception as e:
        print(f"Fallback for tail_warn.ogg: {e}")
        run_ffmpeg(["-i", str(thump_wav), "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "5", str(tw_dst)])
        report.append(("tail_warn.ogg", "Procedural synthesis (CC0 1.0)", probe_audio(tw_dst)))

    # scratch.ogg: blend Freesound #496273 (cat scratch) + #471059 (Cat_growl)
    sc_dst = OUT / "scratch.ogg"
    try:
        s1 = download_cached("496273")
        s2 = download_cached("471059")
        run_ffmpeg([
            "-ss", "0.85", "-t", "0.95", "-i", str(s1),
            "-ss", "1.10", "-t", "0.95", "-i", str(s2),
            "-filter_complex",
            "[0:a]aformat=sample_rates=44100:channel_layouts=mono,highpass=f=220,volume=1.15[a0];"
            "[1:a]aformat=sample_rates=44100:channel_layouts=mono,highpass=f=180,volume=0.85[a1];"
            "[a0][a1]amix=inputs=2:duration=longest,afade=t=in:st=0:d=0.02,afade=t=out:st=0.82:d=0.13,loudnorm=I=-15:TP=-1.5:LRA=9[out]",
            "-map", "[out]", "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "5", str(sc_dst)
        ])
        report.append(("scratch.ogg", "Freesound #496273 (16GPanskaZlochova_Eliska) + #471059 (Islabonita) CC0 mix", probe_audio(sc_dst)))
    except Exception as e:
        print(f"Fallback for scratch.ogg: {e}")
        wav_tmp = CACHE / "scratch.wav"
        synth_fallback_cat(wav_tmp, mode="scratch")
        run_ffmpeg(["-i", str(wav_tmp), "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "5", str(sc_dst)])
        report.append(("scratch.ogg", "Procedural synthesis (CC0 1.0)", probe_audio(sc_dst)))

    # read_spirit.ogg: Freesound #66518 (meow9) + #234044 (Creepy Whispering) + psychic chime shimmer
    rs_dst = OUT / "read_spirit.ogg"
    chime_wav = CACHE / "psychic_chime.wav"
    synth_psychic_chime_layer(chime_wav, dur=2.0)
    try:
        s_meow = download_cached("66518")
        s_whisp = download_cached("234044")
        run_ffmpeg([
            "-t", "1.1", "-i", str(s_meow),
            "-t", "2.0", "-i", str(s_whisp),
            "-i", str(chime_wav),
            "-filter_complex",
            "[0:a]aformat=sample_rates=44100:channel_layouts=mono,silenceremove=start_periods=1:start_silence=0.04:start_threshold=-46dB,highpass=f=200,volume=0.8[a0];"
            "[1:a]aformat=sample_rates=44100:channel_layouts=mono,highpass=f=240,volume=0.75[a1];"
            "[2:a]aformat=sample_rates=44100:channel_layouts=mono,volume=0.65[a2];"
            "[a0][a1][a2]amix=inputs=3:duration=longest,afade=t=in:st=0:d=0.04,afade=t=out:st=1.75:d=0.25,loudnorm=I=-15:TP=-1.5:LRA=9[out]",
            "-map", "[out]", "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "5", str(rs_dst)
        ])
        report.append(("read_spirit.ogg", "Freesound #66518 (freemaster2) + #234044 (RaspberryTickle) + psychic shimmer CC0", probe_audio(rs_dst)))
    except Exception as e:
        print(f"Fallback for read_spirit.ogg: {e}")
        run_ffmpeg(["-i", str(chime_wav), "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "5", str(rs_dst)])
        report.append(("read_spirit.ogg", "Procedural synthesis (CC0 1.0)", probe_audio(rs_dst)))

    # teleport.ogg: Freesound #802452 (Teleport whoosh) + #881743 (Glitch Whoosh)
    tp_dst = OUT / "teleport.ogg"
    try:
        s1 = download_cached("802452")
        s2 = download_cached("881743")
        run_ffmpeg([
            "-t", "0.85", "-i", str(s1),
            "-t", "0.85", "-i", str(s2),
            "-filter_complex",
            "[0:a]aformat=sample_rates=44100:channel_layouts=mono,silenceremove=start_periods=1:start_silence=0.02:start_threshold=-46dB,volume=0.95[a0];"
            "[1:a]aformat=sample_rates=44100:channel_layouts=mono,silenceremove=start_periods=1:start_silence=0.02:start_threshold=-46dB,volume=0.75[a1];"
            "[a0][a1]amix=inputs=2:duration=longest,afade=t=in:st=0:d=0.02,afade=t=out:st=0.70:d=0.15,loudnorm=I=-15:TP=-1.5:LRA=9[out]",
            "-map", "[out]", "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "5", str(tp_dst)
        ])
        report.append(("teleport.ogg", "Freesound #802452 (Sadiquecat) + #881743 (Qvantor) CC0 mix", probe_audio(tp_dst)))
    except Exception as e:
        print(f"Fallback for teleport.ogg: {e}")
        wav_tmp = CACHE / "teleport.wav"
        synth_fallback_cat(wav_tmp, mode="teleport")
        run_ffmpeg(["-i", str(wav_tmp), "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "5", str(tp_dst)])
        report.append(("teleport.ogg", "Procedural synthesis (CC0 1.0)", probe_audio(tp_dst)))

    print("=== Samantha Audio Verification Report ===")
    for fn, src, st in report:
        print(f"  {fn:18s} | dur={st['duration']}s | ch={st['channels']} | sr={st['sample_rate']} | mean={st['mean_db']:.1f}dB | {st['size']}B | {src}")


if __name__ == "__main__":
    main()
