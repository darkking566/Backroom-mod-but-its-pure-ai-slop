"""Builds Entity 36 ("人製品售貨機" / "Cannibal Cuisine") sound effects into
src/main/resources/assets/noclip_backrooms/sounds/monsters/cannibal_cuisine/*.ogg.

Downloads & caches verified CC0 1.0 Freesound.org preview recordings into
tools/.cache/cannibal_cuisine_audio/, processes/layers/normalizes them to mono 44.1 kHz
Ogg Vorbis with ffmpeg, and adds subtle procedural CC0 electrical/metallic synthesis layers
(with full procedural CC0 fallbacks if any download fails).

Run: py -3 tools/make_cannibal_cuisine_audio.py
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
CACHE = ROOT / "tools/.cache/cannibal_cuisine_audio"
OUT = ROOT / "src/main/resources/assets/noclip_backrooms/sounds/monsters/cannibal_cuisine"

FFMPEG = shutil.which("ffmpeg") or r"C:\Users\dark\AppData\Local\Microsoft\WinGet\Packages\Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe\ffmpeg-9.0.2-full_build\bin\ffmpeg.exe"
FFPROBE = shutil.which("ffprobe") or str(Path(FFMPEG).with_name("ffprobe.exe"))

# Every source below was verified directly on Freesound.org (2026-11-30) as CC0 1.0 Public Domain.
SOURCES = {
    "418793": {
        "author": "jbierfeldt",
        "title": "Spooky Vending Machine Hum",
        "url": "https://freesound.org/people/jbierfeldt/sounds/418793/",
        "preview": "https://cdn.freesound.org/previews/418/418793_8340798-hq.mp3",
    },
    "250194": {
        "author": "Emma7073",
        "title": "Vending machine",
        "url": "https://freesound.org/people/Emma7073/sounds/250194/",
        "preview": "https://cdn.freesound.org/previews/250/250194_4593301-hq.mp3",
    },
    "836849": {
        "author": "Artem_Zaitsev",
        "title": "Robot Skeleton SFX",
        "url": "https://freesound.org/people/Artem_Zaitsev/sounds/836849/",
        "preview": "https://cdn.freesound.org/previews/836/836849_15618458-hq.mp3",
    },
    "774962": {
        "author": "Sadiquecat",
        "title": "Cracking bone while sleeping",
        "url": "https://freesound.org/people/Sadiquecat/sounds/774962/",
        "preview": "https://cdn.freesound.org/previews/774/774962_5287430-hq.mp3",
    },
    "171102": {
        "author": "BFMGames",
        "title": "\"Ascend With Us\" creepy whisper",
        "url": "https://freesound.org/people/BFMGames/sounds/171102/",
        "preview": "https://cdn.freesound.org/previews/171/171102_2121190-hq.mp3",
    },
    "193818": {
        "author": "geoneo0",
        "title": "Four_Voices_Whispering_6_wEcho.wav",
        "url": "https://freesound.org/people/geoneo0/sounds/193818/",
        "preview": "https://cdn.freesound.org/previews/193/193818_2000738-hq.mp3",
    },
    "844113": {
        "author": "perspektywa_tn",
        "title": "scream_female_muffled",
        "url": "https://freesound.org/people/perspektywa_tn/sounds/844113/",
        "preview": "https://cdn.freesound.org/previews/844/844113_18419352-hq.mp3",
    },
    "718445": {
        "author": "Rudmer_Rotteveel",
        "title": "Metal_Hatch_Small_Open_03",
        "url": "https://freesound.org/people/Rudmer_Rotteveel/sounds/718445/",
        "preview": "https://cdn.freesound.org/previews/718/718445_4921277-hq.mp3",
    },
    "813055": {
        "author": "AudioPapkin",
        "title": "Big robot footstep 004",
        "url": "https://freesound.org/people/AudioPapkin/sounds/813055/",
        "preview": "https://cdn.freesound.org/previews/813/813055_8698658-hq.mp3",
    },
    "813054": {
        "author": "AudioPapkin",
        "title": "Big robot footstep 003",
        "url": "https://freesound.org/people/AudioPapkin/sounds/813054/",
        "preview": "https://cdn.freesound.org/previews/813/813054_8698658-hq.mp3",
    },
    "441666": {
        "author": "ethanchase7744",
        "title": "sword slash.wav",
        "url": "https://freesound.org/people/ethanchase7744/sounds/441666/",
        "preview": "https://cdn.freesound.org/previews/441/441666_3928631-hq.mp3",
    },
    "403253": {
        "author": "The_Chemical_Workshop",
        "title": "Taser/High Voltage discharge in glass tube",
        "url": "https://freesound.org/people/The_Chemical_Workshop/sounds/403253/",
        "preview": "https://cdn.freesound.org/previews/403/403253_7809148-hq.mp3",
    },
    "815762": {
        "author": "xkeril",
        "title": "Metal hits (high)",
        "url": "https://freesound.org/people/xkeril/sounds/815762/",
        "preview": "https://cdn.freesound.org/previews/815/815762_13504080-hq.mp3",
    },
    "348251": {
        "author": "newagesoup",
        "title": "power-down-02.wav",
        "url": "https://freesound.org/people/newagesoup/sounds/348251/",
        "preview": "https://cdn.freesound.org/previews/348/348251_4067257-hq.mp3",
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
    (CACHE / f"{sid}.json").write_text(json.dumps(info, indent=2), encoding="utf8")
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
            FFPROBE, "-v", "error",
            "-show_entries", "stream=codec_name,channels,sample_rate:format=duration",
            "-of", "json", str(path),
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


def synth_beep(wav_path, sr=44100):
    """Synthesizes a crisp dual-tone vending keypad beep + mechanical click."""
    dur = 0.24
    n = int(dur * sr)
    samples = []
    for i in range(n):
        t = i / sr
        env = math.exp(-t * 14.0) if t < 0.08 else math.exp(-(t - 0.08) * 18.0) * 0.85
        f = 1180.0 if t < 0.08 else 1540.0
        tone = 0.55 * math.sin(math.tau * f * t) + 0.18 * math.sin(math.tau * f * 2.0 * t)
        click = 0.35 * math.exp(-t * 140.0) * math.sin(math.tau * 320.0 * t)
        samples.append((tone * env + click) * 0.72)
    write_wav(wav_path, samples, sr)


def synth_arc_layer(wav_path, dur=1.4, sr=44100):
    """Synthesizes a harsh 120Hz electrical arc + short-circuit crackle layer."""
    n = int(dur * sr)
    rng = random.Random(3699)
    samples = []
    spark = 0.0
    for i in range(n):
        t = i / sr
        env = math.exp(-t * 1.4)
        buzz = 0.34 * math.sin(math.tau * 120.0 * t) + 0.22 * math.sin(math.tau * 240.0 * t)
        if rng.random() < 0.025:
            spark = rng.uniform(-1.0, 1.0)
        spark *= 0.88
        samples.append(env * (buzz + spark * 0.85) * 0.60)
    write_wav(wav_path, samples, sr)


def synth_fallback(wav_path, mode, sr=44100):
    """Procedural CC0 fallback if a Freesound preview cannot be reached."""
    rng = random.Random(hash(mode) & 0xFFFF)
    if mode == "hum":
        dur = 4.0
        samples = [
            0.4 * (math.sin(math.tau * 60.0 * (i / sr)) + 0.55 * math.sin(math.tau * 120.0 * (i / sr))
                   + 0.25 * math.sin(math.tau * 180.0 * (i / sr)) + rng.uniform(-0.08, 0.08))
            for i in range(int(dur * sr))
        ]
    elif mode == "button":
        synth_beep(wav_path, sr)
        return
    elif mode == "shock":
        synth_arc_layer(wav_path, 1.4, sr)
        return
    else:
        dur = 0.75
        n = int(dur * sr)
        samples = [
            math.exp(-(i / sr) * 6.0) * (0.5 * math.sin(math.tau * 180.0 * (i / sr)) + rng.uniform(-0.4, 0.4))
            for i in range(n)
        ]
    write_wav(wav_path, samples, sr)


def make_ogg_from_filter(inputs, filter_complex, out_path):
    args = []
    for inp in inputs:
        args.extend(["-i", str(inp)])
    args.extend([
        "-filter_complex", filter_complex,
        "-map", "[out]",
        "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "5",
        str(out_path),
    ])
    run_ffmpeg(args)


def build_all():
    OUT.mkdir(parents=True, exist_ok=True)
    CACHE.mkdir(parents=True, exist_ok=True)

    downloaded = {}
    for sid in SOURCES:
        try:
            downloaded[sid] = download_cached(sid)
        except Exception as e:
            print(f"WARN: failed {sid}: {e}")

    beep_wav = CACHE / "synth_beep.wav"
    arc_wav = CACHE / "synth_arc.wav"
    synth_beep(beep_wav)
    synth_arc_layer(arc_wav)

    # 1. hum.ogg: Spooky Vending Machine Hum (4.5s normalized ambient loop)
    hum_out = OUT / "hum.ogg"
    if "418793" in downloaded:
        make_ogg_from_filter(
            [downloaded["418793"]],
            "[0:a]atrim=start=0.5:duration=4.5,asetpts=PTS-STARTPTS,lowpass=f=2400,afade=t=in:st=0:d=0.18,afade=t=out:st=4.25:d=0.25,loudnorm=I=-20:TP=-3[out]",
            hum_out,
        )
    else:
        fb = CACHE / "fb_hum.wav"
        synth_fallback(fb, "hum")
        make_ogg_from_filter([fb], "[0:a]loudnorm=I=-20:TP=-3[out]", hum_out)

    # 2. button.ogg: keypad dual-beep layered onto vending mechanical click
    btn_out = OUT / "button.ogg"
    if "250194" in downloaded:
        make_ogg_from_filter(
            [downloaded["250194"], beep_wav],
            "[0:a]atrim=start=0.0:duration=0.45,asetpts=PTS-STARTPTS,volume=0.8[a0];[1:a]volume=0.85[a1];[a0][a1]amix=inputs=2:duration=longest,loudnorm=I=-15:TP=-1.5[out]",
            btn_out,
        )
    else:
        make_ogg_from_filter([beep_wav], "[0:a]loudnorm=I=-15:TP=-1.5[out]", btn_out)

    # 3. dispense.ogg: vending chute drop + bone crackle/clatter (severed white hand pushing product!)
    disp_out = OUT / "dispense.ogg"
    if "250194" in downloaded and "774962" in downloaded:
        make_ogg_from_filter(
            [downloaded["250194"], downloaded["774962"]],
            "[0:a]atrim=start=0.0:duration=1.3,asetpts=PTS-STARTPTS,volume=0.9[a0];"
            "[1:a]atrim=start=0.1:duration=1.1,asetpts=PTS-STARTPTS,highpass=f=300,volume=1.15[a1];"
            "[a0][a1]amix=inputs=2:duration=longest,afade=t=out:st=1.05:d=0.25,loudnorm=I=-14:TP=-1.5[out]",
            disp_out,
        )
    else:
        fb = CACHE / "fb_disp.wav"
        synth_fallback(fb, "disp")
        make_ogg_from_filter([fb], "[0:a]loudnorm=I=-14:TP=-1.5[out]", disp_out)

    # 4-5. whisper_1.ogg & whisper_2.ogg: eerie whispers muffled inside sheet-metal cabinet
    for idx, sid, start_s in ((1, "171102", 0.2), (2, "193818", 0.5)):
        w_out = OUT / f"whisper_{idx}.ogg"
        if sid in downloaded:
            make_ogg_from_filter(
                [downloaded[sid]],
                f"[0:a]atrim=start={start_s}:duration=2.4,asetpts=PTS-STARTPTS,bandpass=f=950:width_type=h:w=1100,"
                "afade=t=in:st=0:d=0.15,afade=t=out:st=2.05:d=0.35,loudnorm=I=-17:TP=-2[out]",
                w_out,
            )
        else:
            fb = CACHE / f"fb_w{idx}.wav"
            synth_fallback(fb, "whisper")
            make_ogg_from_filter([fb], "[0:a]loudnorm=I=-17:TP=-2[out]", w_out)

    # 6. scream.ogg: muffled trapped scream heard by addicted victims
    scr_out = OUT / "scream.ogg"
    if "844113" in downloaded:
        make_ogg_from_filter(
            [downloaded["844113"]],
            "[0:a]atrim=start=0.0:duration=2.2,asetpts=PTS-STARTPTS,bandpass=f=1050:width_type=h:w=1400,"
            "afade=t=in:st=0:d=0.08,afade=t=out:st=1.8:d=0.4,loudnorm=I=-15:TP=-1.5[out]",
            scr_out,
        )
    else:
        fb = CACHE / "fb_scr.wav"
        synth_fallback(fb, "scream")
        make_ogg_from_filter([fb], "[0:a]loudnorm=I=-15:TP=-1.5[out]", scr_out)

    # 7. hatch_open.ogg: metal hatch slam open + metallic skeleton unfold clack
    hatch_out = OUT / "hatch_open.ogg"
    if "718445" in downloaded and "836849" in downloaded:
        make_ogg_from_filter(
            [downloaded["718445"], downloaded["836849"]],
            "[0:a]atrim=start=0.0:duration=1.1,asetpts=PTS-STARTPTS,volume=1.1[a0];"
            "[1:a]atrim=start=0.0:duration=1.1,asetpts=PTS-STARTPTS,volume=0.85[a1];"
            "[a0][a1]amix=inputs=2:duration=longest,afade=t=out:st=0.85:d=0.25,loudnorm=I=-13:TP=-1.2[out]",
            hatch_out,
        )
    else:
        fb = CACHE / "fb_hatch.wav"
        synth_fallback(fb, "hatch")
        make_ogg_from_filter([fb], "[0:a]loudnorm=I=-13:TP=-1.2[out]", hatch_out)

    # 8-9. step_1.ogg & step_2.ogg: heavy metallic skeletal leg strides
    for idx, sid in ((1, "813055"), (2, "813054")):
        st_out = OUT / f"step_{idx}.ogg"
        if sid in downloaded:
            make_ogg_from_filter(
                [downloaded[sid]],
                "[0:a]atrim=start=0.0:duration=0.65,asetpts=PTS-STARTPTS,afade=t=out:st=0.48:d=0.17,loudnorm=I=-14:TP=-1.5[out]",
                st_out,
            )
        else:
            fb = CACHE / f"fb_step{idx}.wav"
            synth_fallback(fb, "step")
            make_ogg_from_filter([fb], "[0:a]loudnorm=I=-14:TP=-1.5[out]", st_out)

    # 10. slash.ogg: metallic skeletal blade cleave + bone snap
    slash_out = OUT / "slash.ogg"
    if "441666" in downloaded and "774962" in downloaded:
        make_ogg_from_filter(
            [downloaded["441666"], downloaded["774962"]],
            "[0:a]atrim=start=0.0:duration=0.75,asetpts=PTS-STARTPTS,volume=1.0[a0];"
            "[1:a]atrim=start=0.15:duration=0.55,asetpts=PTS-STARTPTS,volume=0.8[a1];"
            "[a0][a1]amix=inputs=2:duration=longest,afade=t=out:st=0.55:d=0.2,loudnorm=I=-13:TP=-1.2[out]",
            slash_out,
        )
    else:
        fb = CACHE / "fb_slash.wav"
        synth_fallback(fb, "slash")
        make_ogg_from_filter([fb], "[0:a]loudnorm=I=-13:TP=-1.2[out]", slash_out)

    # 11. shock.ogg: high-voltage taser discharge + 120Hz arc crackle
    shock_out = OUT / "shock.ogg"
    if "403253" in downloaded:
        make_ogg_from_filter(
            [downloaded["403253"], arc_wav],
            "[0:a]atrim=start=0.0:duration=1.4,asetpts=PTS-STARTPTS,volume=1.0[a0];"
            "[1:a]volume=0.75[a1];"
            "[a0][a1]amix=inputs=2:duration=longest,afade=t=out:st=1.1:d=0.3,loudnorm=I=-13:TP=-1.2[out]",
            shock_out,
        )
    else:
        make_ogg_from_filter([arc_wav], "[0:a]loudnorm=I=-13:TP=-1.2[out]", shock_out)

    # 12. hurt.ogg: heavy sheet-metal clang
    hurt_out = OUT / "hurt.ogg"
    if "815762" in downloaded:
        make_ogg_from_filter(
            [downloaded["815762"]],
            "[0:a]atrim=start=0.0:duration=0.75,asetpts=PTS-STARTPTS,asetrate=44100*0.76,aresample=44100,"
            "afade=t=out:st=0.55:d=0.2,loudnorm=I=-14:TP=-1.5[out]",
            hurt_out,
        )
    else:
        fb = CACHE / "fb_hurt.wav"
        synth_fallback(fb, "hurt")
        make_ogg_from_filter([fb], "[0:a]loudnorm=I=-14:TP=-1.5[out]", hurt_out)

    # 13. death.ogg: machine power-down + metal collapse
    death_out = OUT / "death.ogg"
    if "348251" in downloaded and "815762" in downloaded:
        make_ogg_from_filter(
            [downloaded["348251"], downloaded["815762"]],
            "[0:a]atrim=start=0.0:duration=1.8,asetpts=PTS-STARTPTS,volume=1.0[a0];"
            "[1:a]atrim=start=0.0:duration=0.9,asetpts=PTS-STARTPTS,adelay=450|450,asetrate=44100*0.68,aresample=44100,volume=0.85[a1];"
            "[a0][a1]amix=inputs=2:duration=longest,afade=t=out:st=1.45:d=0.35,loudnorm=I=-13:TP=-1.2[out]",
            death_out,
        )
    else:
        fb = CACHE / "fb_death.wav"
        synth_fallback(fb, "death")
        make_ogg_from_filter([fb], "[0:a]loudnorm=I=-13:TP=-1.2[out]", death_out)

    print("Probing generated Entity 36 audio files:")
    for ogg in sorted(OUT.glob("*.ogg")):
        stats = probe_audio(ogg)
        print(f"  {ogg.name}: {stats}")
        assert stats["codec"] == "vorbis"
        assert stats["channels"] == 1
        assert stats["sample_rate"] == 44100
        assert stats["size"] > 1000
        assert stats["mean_db"] > -45.0


if __name__ == "__main__":
    build_all()
