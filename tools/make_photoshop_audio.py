"""Builds Entity 104 ("Photoshop") sound effects into
src/main/resources/assets/noclip_backrooms/sounds/monsters/photoshop/*.ogg.

Downloads & caches verified CC0 1.0 Freesound.org recordings into
tools/.cache/photoshop_audio/, processes/layers/normalizes them to mono 44.1 kHz
Ogg Vorbis with ffmpeg, and layers subtle procedural CC0 CRT/glitch synthesis
(with full procedural CC0 fallbacks if any download fails).

Run: py -3 tools/make_photoshop_audio.py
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
CACHE = ROOT / "tools/.cache/photoshop_audio"
OUT = ROOT / "src/main/resources/assets/noclip_backrooms/sounds/monsters/photoshop"

FFMPEG = shutil.which("ffmpeg") or r"C:\Users\dark\AppData\Local\Microsoft\WinGet\Packages\Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe\ffmpeg-9.0.2-full_build\bin\ffmpeg.exe"
FFPROBE = shutil.which("ffprobe") or str(Path(FFMPEG).with_name("ffprobe.exe"))

# Verified CC0 1.0 Public Domain recordings on Freesound.org (checked 2026-11-30).
SOURCES = {
    "818513": {
        "author": "X3SB",
        "title": "CRT TV Hum",
        "url": "https://freesound.org/people/X3SB/sounds/818513/",
        "preview": "https://cdn.freesound.org/previews/818/818513_3410027-hq.mp3",
    },
    "366082": {
        "author": "simone_ds",
        "title": "radio static.wav",
        "url": "https://freesound.org/people/simone_ds/sounds/366082/",
        "preview": "https://cdn.freesound.org/previews/366/366082_6040409-hq.mp3",
    },
    "568124": {
        "author": "danlucaz",
        "title": "Glitch #1",
        "url": "https://freesound.org/people/danlucaz/sounds/568124/",
        "preview": "https://cdn.freesound.org/previews/568/568124_9996727-hq.mp3",
    },
    "341291": {
        "author": "LookIMadeAThing",
        "title": "Glitch Noise 9.wav",
        "url": "https://freesound.org/people/LookIMadeAThing/sounds/341291/",
        "preview": "https://cdn.freesound.org/previews/341/341291_3968707-hq.mp3",
    },
    "881755": {
        "author": "Qvantor",
        "title": "Data Corruption Spreading",
        "url": "https://freesound.org/people/Qvantor/sounds/881755/",
        "preview": "https://cdn.freesound.org/previews/881/881755_19512113-hq.mp3",
    },
    "750728": {
        "author": "LukaCafuka",
        "title": "Digital mess",
        "url": "https://freesound.org/people/LukaCafuka/sounds/750728/",
        "preview": "https://cdn.freesound.org/previews/750/750728_16236894-hq.mp3",
    },
    "676375": {
        "author": "drewtait",
        "title": "Film Camera Click Shutter",
        "url": "https://freesound.org/people/drewtait/sounds/676375/",
        "preview": "https://cdn.freesound.org/previews/676/676375_14682229-hq.mp3",
    },
    "881012": {
        "author": "SignatureSoundsOrg",
        "title": "Retro_UI_Click_81",
        "url": "https://freesound.org/people/SignatureSoundsOrg/sounds/881012/",
        "preview": "https://cdn.freesound.org/previews/881/881012_19205925-hq.mp3",
    },
    "234236": {
        "author": "ProductionNow",
        "title": "Ripping Apart Carcass.wav",
        "url": "https://freesound.org/people/ProductionNow/sounds/234236/",
        "preview": "https://cdn.freesound.org/previews/234/234236_3646900-hq.mp3",
    },
    "530919": {
        "author": "magnuswaker",
        "title": "Gut Rip (Unbladed)",
        "url": "https://freesound.org/people/magnuswaker/sounds/530919/",
        "preview": "https://cdn.freesound.org/previews/530/530919_11537497-hq.mp3",
    },
    "350867": {
        "author": "cabled_mess",
        "title": "Blip_C_05",
        "url": "https://freesound.org/people/cabled_mess/sounds/350867/",
        "preview": "https://cdn.freesound.org/previews/350/350867_5450487-hq.mp3",
    },
    "266165": {
        "author": "plasterbrain",
        "title": "Computer Sounds",
        "url": "https://freesound.org/people/plasterbrain/sounds/266165/",
        "preview": "https://cdn.freesound.org/previews/266/266165_4284968-hq.mp3",
    },
    "823544": {
        "author": "qubodup",
        "title": "Malinois Dog Barking Growling in Play",
        "url": "https://freesound.org/people/qubodup/sounds/823544/",
        "preview": "https://cdn.freesound.org/previews/823/823544_71257-hq.mp3",
    },
    "418194": {
        "author": "deleted_user_3656686",
        "title": "Hard Glass Impact",
        "url": "https://freesound.org/people/deleted_user_3656686/sounds/418194/",
        "preview": "https://cdn.freesound.org/previews/418/418194_3656686-hq.mp3",
    },
    "838728": {
        "author": "Sanderboah",
        "title": "Computer CRT monitor turn on/off/degauss",
        "url": "https://freesound.org/people/Sanderboah/sounds/838728/",
        "preview": "https://cdn.freesound.org/previews/838/838728_13017680-hq.mp3",
    },
    "872647": {
        "author": "SignatureSoundsOrg",
        "title": "TV_Switch_Off",
        "url": "https://freesound.org/people/SignatureSoundsOrg/sounds/872647/",
        "preview": "https://cdn.freesound.org/previews/872/872647_19205925-hq.mp3",
    },
    "543775": {
        "author": "walthamstow_walker",
        "title": "walking through thick wet mud.wav",
        "url": "https://freesound.org/people/walthamstow_walker/sounds/543775/",
        "preview": "https://cdn.freesound.org/previews/543/543775_12143735-hq.mp3",
    },
    "543385": {
        "author": "alexo400",
        "title": "FOOT_STEPS_SNOW_HEAVY.wav",
        "url": "https://freesound.org/people/alexo400/sounds/543385/",
        "preview": "https://cdn.freesound.org/previews/543/543385_9067890-hq.mp3",
    },
    "404920": {
        "author": "coldvet",
        "title": "Dog Growl - Beast / Creature",
        "url": "https://freesound.org/people/coldvet/sounds/404920/",
        "preview": "https://cdn.freesound.org/previews/404/404920_5965692-hq.mp3",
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


def synth_crop_shrink_sweep(wav_path, dur=1.8, sr=44100):
    """Synthesizes a tense downward-tightening digital pitch sweep + 60Hz buzz for the shrinking crop box."""
    n = int(dur * sr)
    rng = random.Random(1041)
    samples = []
    phase = 0.0
    for i in range(n):
        t = i / sr
        u = t / dur
        freq = 210.0 + 540.0 * (u ** 1.6)
        phase += math.tau * freq / sr
        buzz = 0.45 * math.sin(phase) + 0.20 * math.sin(phase * 2.0)
        tick = 0.25 if int(t * 14.0) % 2 == 0 else 0.05
        noise = rng.uniform(-0.18, 0.18) * tick
        env = math.sin(min(1.0, t / 0.12) * math.pi * 0.5) * math.sin(min(1.0, (dur - t) / 0.18) * math.pi * 0.5)
        samples.append(env * (buzz * 0.65 + noise) * 0.72)
    write_wav(wav_path, samples, sr)


def synth_fallback(wav_path, mode, sr=44100):
    rng = random.Random(hash(mode) & 0xFFFF)
    dur = 2.4 if "hum" in mode else 0.9
    n = int(dur * sr)
    samples = []
    for i in range(n):
        t = i / sr
        if "hum" in mode:
            val = 0.4 * math.sin(math.tau * 60.0 * t) + 0.25 * math.sin(math.tau * 180.0 * t) + rng.uniform(-0.08, 0.08)
        elif "flatter" in mode:
            f = 660.0 if t < 0.25 else 880.0
            val = math.exp(-t * 4.5) * 0.6 * math.sin(math.tau * f * t)
        else:
            val = math.exp(-t * 4.5) * (0.45 * math.sin(math.tau * 140.0 * t) + rng.uniform(-0.35, 0.35))
        samples.append(val)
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

    sweep_wav = CACHE / "synth_crop_shrink.wav"
    synth_crop_shrink_sweep(sweep_wav)

    # 1-2. ambient_hum_1.ogg & ambient_hum_2.ogg: CRT TV hum + faint EM radio static
    for idx, (sid, start_s) in enumerate((("818513", 0.2), ("366082", 0.4)), 1):
        out = OUT / f"ambient_hum_{idx}.ogg"
        if sid in downloaded:
            make_ogg_from_filter(
                [downloaded[sid]],
                f"[0:a]atrim=start={start_s}:duration=3.2,asetpts=PTS-STARTPTS,lowpass=f=2800,"
                "afade=t=in:st=0:d=0.18,afade=t=out:st=2.9:d=0.3,loudnorm=I=-20:TP=-3[out]",
                out,
            )
        else:
            fb = CACHE / f"fb_hum_{idx}.wav"
            synth_fallback(fb, "hum")
            make_ogg_from_filter([fb], "[0:a]loudnorm=I=-20:TP=-3[out]", out)

    # 3-4. em_glitch_1.ogg & em_glitch_2.ogg: electronic interference bursts
    for idx, sid in ((1, "568124"), (2, "341291")):
        out = OUT / f"em_glitch_{idx}.ogg"
        if sid in downloaded:
            make_ogg_from_filter(
                [downloaded[sid]],
                "[0:a]atrim=start=0.0:duration=0.95,asetpts=PTS-STARTPTS,"
                "afade=t=out:st=0.75:d=0.2,loudnorm=I=-15:TP=-1.5[out]",
                out,
            )
        else:
            fb = CACHE / f"fb_em_{idx}.wav"
            synth_fallback(fb, "glitch")
            make_ogg_from_filter([fb], "[0:a]loudnorm=I=-15:TP=-1.5[out]", out)

    # 5. crop_deploy.ogg: sharp UI crop lock + digital corruption snap
    out = OUT / "crop_deploy.ogg"
    if "881012" in downloaded and "881755" in downloaded:
        make_ogg_from_filter(
            [downloaded["881012"], downloaded["881755"]],
            "[0:a]atrim=start=0.0:duration=0.45,asetpts=PTS-STARTPTS,volume=1.1[a0];"
            "[1:a]atrim=start=0.0:duration=1.1,asetpts=PTS-STARTPTS,volume=0.85[a1];"
            "[a0][a1]amix=inputs=2:duration=longest,afade=t=out:st=0.85:d=0.25,loudnorm=I=-13:TP=-1.2[out]",
            out,
        )
    else:
        make_ogg_from_filter([sweep_wav], "[0:a]atrim=duration=0.9,loudnorm=I=-13:TP=-1.2[out]", out)

    # 6. crop_shrink.ogg: tightening digital crop box + data distortion
    out = OUT / "crop_shrink.ogg"
    if "750728" in downloaded:
        make_ogg_from_filter(
            [downloaded["750728"], sweep_wav],
            "[0:a]atrim=start=0.0:duration=1.8,asetpts=PTS-STARTPTS,volume=0.75[a0];"
            "[1:a]volume=0.85[a1];"
            "[a0][a1]amix=inputs=2:duration=longest,afade=t=out:st=1.5:d=0.3,loudnorm=I=-14:TP=-1.5[out]",
            out,
        )
    else:
        make_ogg_from_filter([sweep_wav], "[0:a]loudnorm=I=-14:TP=-1.5[out]", out)

    # 7-8. crop_sever_1.ogg & crop_sever_2.ogg: brutal flesh/existence sever + shutter snap
    for idx, flesh_sid in ((1, "234236"), (2, "530919")):
        out = OUT / f"crop_sever_{idx}.ogg"
        if flesh_sid in downloaded and "676375" in downloaded:
            make_ogg_from_filter(
                [downloaded["676375"], downloaded[flesh_sid]],
                "[0:a]atrim=start=0.0:duration=0.4,asetpts=PTS-STARTPTS,volume=1.1[a0];"
                "[1:a]atrim=start=0.0:duration=1.15,asetpts=PTS-STARTPTS,adelay=60|60,volume=1.05[a1];"
                "[a0][a1]amix=inputs=2:duration=longest,afade=t=out:st=0.95:d=0.25,loudnorm=I=-12:TP=-1.0[out]",
                out,
            )
        else:
            fb = CACHE / f"fb_sev_{idx}.wav"
            synth_fallback(fb, "sever")
            make_ogg_from_filter([fb], "[0:a]loudnorm=I=-12:TP=-1.0[out]", out)

    # 9-10. camera_flatter_1.ogg & camera_flatter_2.ogg: retro pleased computer chime / UI blip + soft dog huff
    for idx, (sid1, sid2) in enumerate((("350867", "823544"), ("266165", "881012")), 1):
        out = OUT / f"camera_flatter_{idx}.ogg"
        if sid1 in downloaded and sid2 in downloaded:
            make_ogg_from_filter(
                [downloaded[sid1], downloaded[sid2]],
                "[0:a]atrim=start=0.0:duration=0.9,asetpts=PTS-STARTPTS,volume=1.0[a0];"
                "[1:a]atrim=start=0.0:duration=0.7,asetpts=PTS-STARTPTS,adelay=180|180,volume=0.65[a1];"
                "[a0][a1]amix=inputs=2:duration=longest,afade=t=out:st=0.75:d=0.25,loudnorm=I=-14:TP=-1.5[out]",
                out,
            )
        else:
            fb = CACHE / f"fb_flat_{idx}.wav"
            synth_fallback(fb, "flatter")
            make_ogg_from_filter([fb], "[0:a]loudnorm=I=-14:TP=-1.5[out]", out)

    # 11. arm_grab.ogg: CRT glass crack/degauss + bloody arm snatching item into screen
    out = OUT / "arm_grab.ogg"
    if "418194" in downloaded and "838728" in downloaded:
        make_ogg_from_filter(
            [downloaded["418194"], downloaded["838728"]],
            "[0:a]atrim=start=0.0:duration=0.9,asetpts=PTS-STARTPTS,volume=0.95[a0];"
            "[1:a]atrim=start=0.0:duration=1.6,asetpts=PTS-STARTPTS,adelay=120|120,volume=0.9[a1];"
            "[a0][a1]amix=inputs=2:duration=longest,afade=t=out:st=1.4:d=0.3,loudnorm=I=-13:TP=-1.2[out]",
            out,
        )
    else:
        fb = CACHE / "fb_grab.wav"
        synth_fallback(fb, "grab")
        make_ogg_from_filter([fb], "[0:a]loudnorm=I=-13:TP=-1.2[out]", out)

    # 12. legs_extrude.ogg: CRT degauss + wet flesh/material wrenching outward + bulldog growl
    out = OUT / "legs_extrude.ogg"
    if "838728" in downloaded and "234236" in downloaded and "404920" in downloaded:
        make_ogg_from_filter(
            [downloaded["838728"], downloaded["234236"], downloaded["404920"]],
            "[0:a]atrim=start=0.0:duration=1.4,asetpts=PTS-STARTPTS,volume=0.85[a0];"
            "[1:a]atrim=start=0.0:duration=1.2,asetpts=PTS-STARTPTS,adelay=200|200,volume=0.95[a1];"
            "[2:a]atrim=start=0.0:duration=1.4,asetpts=PTS-STARTPTS,adelay=350|350,volume=0.85[a2];"
            "[a0][a1][a2]amix=inputs=3:duration=longest,afade=t=out:st=1.45:d=0.35,loudnorm=I=-12:TP=-1.0[out]",
            out,
        )
    else:
        fb = CACHE / "fb_legs.wav"
        synth_fallback(fb, "legs")
        make_ogg_from_filter([fb], "[0:a]loudnorm=I=-12:TP=-1.0[out]", out)

    # 13-14. step_1.ogg & step_2.ogg: uncanny wet/heavy rendered-leg footsteps
    for idx, sid in ((1, "543775"), (2, "543385")):
        out = OUT / f"step_{idx}.ogg"
        if sid in downloaded:
            make_ogg_from_filter(
                [downloaded[sid]],
                "[0:a]atrim=start=0.0:duration=0.55,asetpts=PTS-STARTPTS,"
                "afade=t=out:st=0.38:d=0.17,loudnorm=I=-15:TP=-1.5[out]",
                out,
            )
        else:
            fb = CACHE / f"fb_step_{idx}.wav"
            synth_fallback(fb, "step")
            make_ogg_from_filter([fb], "[0:a]loudnorm=I=-15:TP=-1.5[out]", out)

    # 15. hurt.ogg: bulldog snarl + digital glitch hit
    out = OUT / "hurt.ogg"
    if "404920" in downloaded and "568124" in downloaded:
        make_ogg_from_filter(
            [downloaded["404920"], downloaded["568124"]],
            "[0:a]atrim=start=0.0:duration=0.75,asetpts=PTS-STARTPTS,volume=0.95[a0];"
            "[1:a]atrim=start=0.0:duration=0.55,asetpts=PTS-STARTPTS,volume=0.75[a1];"
            "[a0][a1]amix=inputs=2:duration=longest,afade=t=out:st=0.55:d=0.2,loudnorm=I=-13:TP=-1.2[out]",
            out,
        )
    else:
        fb = CACHE / "fb_hurt.wav"
        synth_fallback(fb, "hurt")
        make_ogg_from_filter([fb], "[0:a]loudnorm=I=-13:TP=-1.2[out]", out)

    # 16. death.ogg: CRT TV switch-off + glass crack collapse
    out = OUT / "death.ogg"
    if "872647" in downloaded and "418194" in downloaded:
        make_ogg_from_filter(
            [downloaded["872647"], downloaded["418194"]],
            "[0:a]atrim=start=0.0:duration=1.4,asetpts=PTS-STARTPTS,volume=1.0[a0];"
            "[1:a]atrim=start=0.0:duration=0.9,asetpts=PTS-STARTPTS,adelay=180|180,volume=0.85[a1];"
            "[a0][a1]amix=inputs=2:duration=longest,afade=t=out:st=1.1:d=0.3,loudnorm=I=-13:TP=-1.2[out]",
            out,
        )
    else:
        fb = CACHE / "fb_death.wav"
        synth_fallback(fb, "death")
        make_ogg_from_filter([fb], "[0:a]loudnorm=I=-13:TP=-1.2[out]", out)

    print("Probing generated Entity 104 audio files:")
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
