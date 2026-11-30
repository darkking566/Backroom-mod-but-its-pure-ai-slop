"""Builds Level 5 ("Terror Hotel") sound effects into
src/main/resources/assets/noclip_backrooms/sounds/level5/*.ogg.

Downloads & caches verified CC0 1.0 Freesound.org recordings into
tools/.cache/level5_audio/, trims/filters/blends/normalizes them to mono
44.1 kHz Ogg Vorbis with ffmpeg (with procedural fallback only if download fails).

Run: python tools/make_level5_audio.py
"""
from concurrent.futures import ThreadPoolExecutor, as_completed
import json
import math
import os
from pathlib import Path
import random
import shutil
import struct
import subprocess
import urllib.request
import wave

ROOT = Path(__file__).resolve().parent.parent
CACHE = ROOT / "tools/.cache/level5_audio"
OUT = ROOT / "src/main/resources/assets/noclip_backrooms/sounds/level5"

FFMPEG = shutil.which("ffmpeg") or r"C:\Users\dark\AppData\Local\Microsoft\WinGet\Packages\Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe\ffmpeg-9.0.2-full_build\bin\ffmpeg.exe"
FFPROBE = shutil.which("ffprobe") or str(Path(FFMPEG).with_name("ffprobe.exe"))

# Verified CC0 1.0 Public Domain recordings on Freesound.org (checked 2026-11-30).
SOURCES = {
    "414195": {
        "author": "OSFX",
        "title": "Old vinyl piano song",
        "url": "https://freesound.org/people/OSFX/sounds/414195/",
        "preview": "https://cdn.freesound.org/previews/414/414195_7583126-hq.mp3",
    },
    "583527": {
        "author": "szegvari",
        "title": "Love in the Bar - Jazz Piano.wav",
        "url": "https://freesound.org/people/szegvari/sounds/583527/",
        "preview": "https://cdn.freesound.org/previews/583/583527_2282212-hq.mp3",
    },
    "520931": {
        "author": "code_box",
        "title": "Rogue Strings Rag",
        "url": "https://freesound.org/people/code_box/sounds/520931/",
        "preview": "https://cdn.freesound.org/previews/520/520931_10962806-hq.mp3",
    },
    "682193": {
        "author": "HenKonen",
        "title": "Vinyl Crackle Analogue 1.wav",
        "url": "https://freesound.org/people/HenKonen/sounds/682193/",
        "preview": "https://cdn.freesound.org/previews/682/682193_10938187-hq.mp3",
    },
    "610676": {
        "author": "LiftPizzas",
        "title": "Scratch 4x.wav",
        "url": "https://freesound.org/people/LiftPizzas/sounds/610676/",
        "preview": "https://cdn.freesound.org/previews/610/610676_8236910-hq.mp3",
    },
    "616831": {
        "author": "TRP",
        "title": "Gramophone, old record player, motor noise, surface static, start stop scratches, pops (2012).wav",
        "url": "https://freesound.org/people/TRP/sounds/616831/",
        "preview": "https://cdn.freesound.org/previews/616/616831_97550-hq.mp3",
    },
    "875485": {
        "author": "geoffvt",
        "title": "crowded restaurant background sound",
        "url": "https://freesound.org/people/geoffvt/sounds/875485/",
        "preview": "https://cdn.freesound.org/previews/875/875485_3081145-hq.mp3",
    },
    "450011": {
        "author": "GirlWithSoundRecorder",
        "title": "Restaurant in Mdina",
        "url": "https://freesound.org/people/GirlWithSoundRecorder/sounds/450011/",
        "preview": "https://cdn.freesound.org/previews/450/450011_7834424-hq.mp3",
    },
    "234044": {
        "author": "RaspberryTickle",
        "title": "Creepy Whispering",
        "url": "https://freesound.org/people/RaspberryTickle/sounds/234044/",
        "preview": "https://cdn.freesound.org/previews/234/234044_3795287-hq.mp3",
    },
    "193818": {
        "author": "geoneo0",
        "title": "Four_Voices_Whispering_6_wEcho.wav",
        "url": "https://freesound.org/people/geoneo0/sounds/193818/",
        "preview": "https://cdn.freesound.org/previews/193/193818_2000738-hq.mp3",
    },
    "570343": {
        "author": "Spamanator",
        "title": "Whispers 2021-05-02--11.18.51.wav",
        "url": "https://freesound.org/people/Spamanator/sounds/570343/",
        "preview": "https://cdn.freesound.org/previews/570/570343_12833977-hq.mp3",
    },
    "210994": {
        "author": "Yuval",
        "title": "lamp harmonic hum",
        "url": "https://freesound.org/people/Yuval/sounds/210994/",
        "preview": "https://cdn.freesound.org/previews/210/210994_770707-hq.mp3",
    },
    "164746": {
        "author": "rucisko",
        "title": "boiler room",
        "url": "https://freesound.org/people/rucisko/sounds/164746/",
        "preview": "https://cdn.freesound.org/previews/164/164746_2978883-hq.mp3",
    },
    "761211": {
        "author": "david@camera-etc.be",
        "title": "boiler",
        "url": "https://freesound.org/people/david@camera-etc.be/sounds/761211/",
        "preview": "https://cdn.freesound.org/previews/761/761211_8228081-hq.mp3",
    },
    "453462": {
        "author": "kyles",
        "title": "industrial steam pipes hiss hum.flac",
        "url": "https://freesound.org/people/kyles/sounds/453462/",
        "preview": "https://cdn.freesound.org/previews/453/453462_612689-hq.mp3",
    },
    "515914": {
        "author": "Wildersound",
        "title": "Hissing water distribution (wide + close perspective) 24 bit, 48 khz .wav",
        "url": "https://freesound.org/people/Wildersound/sounds/515914/",
        "preview": "https://cdn.freesound.org/previews/515/515914_1618218-hq.mp3",
    },
    "422873": {
        "author": "IPaddeh",
        "title": "Water_Dripping_Loop.wav",
        "url": "https://freesound.org/people/IPaddeh/sounds/422873/",
        "preview": "https://cdn.freesound.org/previews/422/422873_6613468-hq.mp3",
    },
    "419741": {
        "author": "eeriedescence",
        "title": "Water Echo.wav",
        "url": "https://freesound.org/people/eeriedescence/sounds/419741/",
        "preview": "https://cdn.freesound.org/previews/419/419741_8183523-hq.mp3",
    },
    "631455": {
        "author": "mbajsty",
        "title": "village furnace crackle firewood 1.WAV",
        "url": "https://freesound.org/people/mbajsty/sounds/631455/",
        "preview": "https://cdn.freesound.org/previews/631/631455_5886754-hq.mp3",
    },
    "402781": {
        "author": "FunWithSound",
        "title": "Butterfly Wings Fluttering 1.wav",
        "url": "https://freesound.org/people/FunWithSound/sounds/402781/",
        "preview": "https://cdn.freesound.org/previews/402/402781_6456158-hq.mp3",
    },
    "479233": {
        "author": "FunWithSound",
        "title": "Butterfly Wings Fluttering 2.mp3",
        "url": "https://freesound.org/people/FunWithSound/sounds/479233/",
        "preview": "https://cdn.freesound.org/previews/479/479233_6456158-hq.mp3",
    },
    "62611": {
        "author": "bsumusictech",
        "title": "elevator_ding.wav",
        "url": "https://freesound.org/people/bsumusictech/sounds/62611/",
        "preview": "https://cdn.freesound.org/previews/62/62611_791247-hq.mp3",
    },
    "709925": {
        "author": "Squidems",
        "title": "Service bell louder",
        "url": "https://freesound.org/people/Squidems/sounds/709925/",
        "preview": "https://cdn.freesound.org/previews/709/709925_3199363-hq.mp3",
    },
    "136537": {
        "author": "jmdh",
        "title": "InteriorDoorSlam.wav",
        "url": "https://freesound.org/people/jmdh/sounds/136537/",
        "preview": "https://cdn.freesound.org/previews/136/136537_2417094-hq.mp3",
    },
    "232931": {
        "author": "bmusic92",
        "title": "Slamming Door.mp3",
        "url": "https://freesound.org/people/bmusic92/sounds/232931/",
        "preview": "https://cdn.freesound.org/previews/232/232931_4211564-hq.mp3",
    },
}


def download_cached(sid: str) -> Path:
    info = SOURCES[sid]
    dst = CACHE / f"{sid}.mp3"
    if dst.exists() and dst.stat().st_size > 2000:
        return dst
    req = urllib.request.Request(info["preview"], headers={"User-Agent": "Mozilla/5.0"})
    data = urllib.request.urlopen(req, timeout=25).read()
    if len(data) < 2000:
        raise RuntimeError(f"Preview too small for {sid}: {len(data)} B")
    dst.write_bytes(data)
    return dst


def run_ffmpeg(args: list[str]) -> None:
    proc = subprocess.run(
        [FFMPEG, "-y", "-hide_banner", "-loglevel", "error", *args],
        capture_output=True,
        text=True,
    )
    if proc.returncode != 0:
        raise RuntimeError(f"ffmpeg failed: {proc.stderr}")


def make_ogg_from_filter(inputs: list[Path], filter_complex: str, out_path: Path) -> None:
    args: list[str] = []
    for inp in inputs:
        args.extend(["-i", str(inp)])
    args.extend([
        "-filter_complex", filter_complex,
        "-map", "[out]",
        "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "5",
        str(out_path),
    ])
    run_ffmpeg(args)


def write_wav(path: Path, samples: list[float], sr: int = 44100) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with wave.open(str(path), "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sr)
        frames = bytearray()
        for s in samples:
            frames.extend(struct.pack("<h", int(max(-1.0, min(1.0, s)) * 32767)))
        wf.writeframes(bytes(frames))


def synth_fallback(wav_path: Path, name: str, sr: int = 44100) -> None:
    rng = random.Random(hash(name) & 0xFFFF)
    dur = 2.0
    n = int(dur * sr)
    samples = []
    for i in range(n):
        t = i / sr
        env = math.sin(min(1.0, t / 0.08) * math.pi * 0.5) * math.sin(min(1.0, (dur - t) / 0.15) * math.pi * 0.5)
        samples.append(env * (0.35 * math.sin(math.tau * 110.0 * t) + rng.uniform(-0.2, 0.2)))
    write_wav(wav_path, samples, sr)


def probe_audio(path: Path) -> dict:
    proc = subprocess.run(
        [
            FFPROBE, "-v", "error",
            "-show_entries", "stream=codec_name,channels,sample_rate:format=duration",
            "-of", "json", str(path),
        ],
        capture_output=True, text=True, check=True,
    )
    info = json.loads(proc.stdout)
    stream = info["streams"][0]
    dur = float(info["format"]["duration"])
    vproc = subprocess.run(
        [FFMPEG, "-i", str(path), "-af", "volumedetect", "-f", "null", "NUL" if os.name == "nt" else "/dev/null"],
        capture_output=True, text=True,
    )
    mean_db = -91.0
    max_db = -91.0
    for line in vproc.stderr.splitlines():
        if "mean_volume:" in line:
            mean_db = float(line.split("mean_volume:")[1].split("dB")[0].strip())
        elif "max_volume:" in line:
            max_db = float(line.split("max_volume:")[1].split("dB")[0].strip())
    return {
        "codec": stream["codec_name"],
        "channels": int(stream["channels"]),
        "sample_rate": int(stream["sample_rate"]),
        "duration": round(dur, 3),
        "mean_db": mean_db,
        "max_db": max_db,
        "size": path.stat().st_size,
    }


def build_all() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    CACHE.mkdir(parents=True, exist_ok=True)

    downloaded: dict[str, Path] = {}
    fallbacks: list[str] = []
    with ThreadPoolExecutor(max_workers=6) as pool:
        futures = {pool.submit(download_cached, sid): sid for sid in SOURCES}
        for fut in as_completed(futures):
            sid = futures[fut]
            try:
                downloaded[sid] = fut.result()
            except Exception as e:
                print(f"WARN: failed {sid}: {e}", flush=True)
    print(f"Downloads complete: {len(downloaded)}/{len(SOURCES)}", flush=True)

    def single(
        out_name: str,
        sid: str,
        max_dur: float,
        start_s: float = 0.0,
        strip_silence: bool = True,
        fade_in: float = 0.04,
        fade_out: float = 0.25,
        target_i: int = -16,
        extra: str = "",
    ) -> None:
        out = OUT / out_name
        if sid not in downloaded:
            fallbacks.append(out_name)
            fb = CACHE / f"fb_{out_name}.wav"
            synth_fallback(fb, out_name)
            make_ogg_from_filter([fb], f"[0:a]loudnorm=I={target_i}:TP=-1.5[out]", out)
            return
        sil = "silenceremove=start_periods=1:start_duration=0.02:start_threshold=-55dB," if strip_silence else ""
        ex = f",{extra}" if extra else ""
        fc = (
            f"[0:a]atrim=start={start_s}:duration={max_dur + 8.0},asetpts=PTS-STARTPTS,"
            f"{sil}atrim=duration={max_dur},asetpts=PTS-STARTPTS{ex},"
            f"afade=t=in:st=0:d={fade_in},"
            f"areverse,afade=t=in:st=0:d={fade_out},areverse,"
            f"loudnorm=I={target_i}:TP=-1.5[out]"
        )
        make_ogg_from_filter([downloaded[sid]], fc, out)

    def blend(
        out_name: str,
        sid1: str,
        sid2: str,
        dur1: float,
        dur2: float,
        start1: float = 0.0,
        start2: float = 0.0,
        delay2_ms: int = 0,
        w1: float = 1.0,
        w2: float = 0.35,
        fade_in: float = 0.25,
        fade_out: float = 0.35,
        target_i: int = -16,
        extra1: str = "",
        extra2: str = "",
    ) -> None:
        out = OUT / out_name
        if sid1 not in downloaded or sid2 not in downloaded:
            fallbacks.append(out_name)
            fb = CACHE / f"fb_{out_name}.wav"
            synth_fallback(fb, out_name)
            make_ogg_from_filter([fb], f"[0:a]loudnorm=I={target_i}:TP=-1.5[out]", out)
            return
        ex1 = f",{extra1}" if extra1 else ""
        ex2 = f",{extra2}" if extra2 else ""
        fc = (
            f"[0:a]atrim=start={start1}:duration={dur1},asetpts=PTS-STARTPTS{ex1}[a0];"
            f"[1:a]atrim=start={start2}:duration={dur2},asetpts=PTS-STARTPTS{ex2},adelay={delay2_ms}|{delay2_ms}[a1];"
            f"[a0][a1]amix=inputs=2:duration=first:weights='{w1} {w2}':normalize=0,"
            f"afade=t=in:st=0:d={fade_in},"
            f"areverse,afade=t=in:st=0:d={fade_out},areverse,"
            f"loudnorm=I={target_i}:TP=-1.5[out]"
        )
        make_ogg_from_filter([downloaded[sid1], downloaded[sid2]], fc, out)

    # 1. Jazz records (gramophone bandpass + analog vinyl crackle overlay)
    gramophone_eq = "highpass=f=280,lowpass=f=3300"
    blend("jazz_1.ogg", "414195", "682193", 11.5, 11.5, start1=6.0, w1=1.0, w2=0.22,
          fade_in=0.35, fade_out=0.55, target_i=-17, extra1=gramophone_eq, extra2="aloop=loop=2:size=280000")
    blend("jazz_2.ogg", "583527", "682193", 11.5, 11.5, start1=4.0, w1=1.0, w2=0.22,
          fade_in=0.35, fade_out=0.55, target_i=-17, extra1=gramophone_eq, extra2="aloop=loop=2:size=280000")
    blend("jazz_3.ogg", "520931", "682193", 11.5, 11.5, start1=2.0, w1=1.0, w2=0.22,
          fade_in=0.35, fade_out=0.55, target_i=-17, extra1=gramophone_eq, extra2="aloop=loop=2:size=280000")

    # 2. Jazz record skip (vintage piano phrase abruptly cuts into needle scratch & gramophone stop)
    if "414195" in downloaded and "610676" in downloaded and "616831" in downloaded:
        fc_skip = (
            "[0:a]atrim=start=12.0:duration=1.15,asetpts=PTS-STARTPTS,"
            "highpass=f=280,lowpass=f=3300,afade=t=in:st=0:d=0.05[p];"
            "[1:a]silenceremove=start_periods=1:start_duration=0.02:start_threshold=-40dB,"
            "atrim=duration=0.85,asetpts=PTS-STARTPTS[s];"
            "[2:a]atrim=start=2.0:duration=0.85,asetpts=PTS-STARTPTS[g];"
            "[p][s][g]concat=n=3:v=0:a=1,areverse,afade=t=in:st=0:d=0.18,areverse,"
            "loudnorm=I=-15:TP=-1.5[out]"
        )
        make_ogg_from_filter([downloaded["414195"], downloaded["610676"], downloaded["616831"]], fc_skip, OUT / "jazz_skip.ogg")
    else:
        fallbacks.append("jazz_skip.ogg")

    # 3. Party chatter behind thick hotel walls (low-passed restaurant murmurs)
    single("party_1.ogg", "875485", 8.0, start_s=2.0, strip_silence=False, fade_in=0.45, fade_out=0.55,
           target_i=-19, extra="lowpass=f=540")
    single("party_2.ogg", "450011", 8.0, start_s=4.0, strip_silence=False, fade_in=0.45, fade_out=0.55,
           target_i=-19, extra="lowpass=f=540")

    # 4. Eerie solo whispers
    single("whisper_1.ogg", "234044", 3.4, start_s=0.0, strip_silence=True, fade_in=0.06, fade_out=0.25, target_i=-16)
    single("whisper_2.ogg", "193818", 3.6, start_s=0.5, strip_silence=True, fade_in=0.06, fade_out=0.28, target_i=-16)

    # 5. Sconce tungsten lamp hum
    single("sconce_hum.ogg", "210994", 6.0, start_s=1.5, strip_silence=True, fade_in=0.35, fade_out=0.40, target_i=-20)

    # 6. Boiler Room rumble & steam & water drip
    single("boiler_rumble_1.ogg", "164746", 7.0, start_s=1.0, strip_silence=False, fade_in=0.40, fade_out=0.45, target_i=-17)
    single("boiler_rumble_2.ogg", "761211", 7.0, start_s=1.0, strip_silence=False, fade_in=0.40, fade_out=0.45, target_i=-17)
    single("steam_hiss_1.ogg", "453462", 3.6, start_s=2.0, strip_silence=True, fade_in=0.10, fade_out=0.28, target_i=-15)
    single("steam_hiss_2.ogg", "515914", 3.2, start_s=3.0, strip_silence=True, fade_in=0.06, fade_out=0.25, target_i=-15)
    single("pipe_drip_1.ogg", "422873", 2.8, start_s=0.0, strip_silence=True, fade_in=0.02, fade_out=0.18, target_i=-16)
    single("pipe_drip_2.ogg", "419741", 3.2, start_s=0.5, strip_silence=True, fade_in=0.03, fade_out=0.22, target_i=-16)

    # 7. Whispering Furnace (fire crackle + quiet creepy whispers)
    blend("furnace_whisper.ogg", "631455", "570343", 5.5, 5.0, start1=2.0, start2=1.0,
          w1=0.85, w2=0.55, fade_in=0.30, fade_out=0.40, target_i=-17)

    # 8. Deathmoth wing flutter (quiet close-up recording; keep raw signal before loudnorm)
    single("moth_wings_1.ogg", "402781", 2.4, start_s=0.3, strip_silence=False, fade_in=0.05, fade_out=0.20, target_i=-15)
    single("moth_wings_2.ogg", "479233", 2.6, start_s=2.0, strip_silence=False, fade_in=0.05, fade_out=0.22, target_i=-15)

    # 9. Brass elevator bell, reception service bell, wooden door slam
    single("elevator_bell.ogg", "62611", 1.8, start_s=0.0, strip_silence=True, fade_in=0.01, fade_out=0.22, target_i=-14)
    single("service_bell.ogg", "709925", 1.6, start_s=0.0, strip_silence=True, fade_in=0.01, fade_out=0.22, target_i=-14)
    single("door_slam_1.ogg", "136537", 1.6, start_s=0.0, strip_silence=True, fade_in=0.005, fade_out=0.18, target_i=-13)
    single("door_slam_2.ogg", "232931", 1.9, start_s=0.0, strip_silence=True, fade_in=0.005, fade_out=0.18, target_i=-13)

    print(f"Downloaded CC0 sources: {len(downloaded)}/{len(SOURCES)}; fallbacks used: {len(fallbacks)}")
    if fallbacks:
        print(f"FALLBACK FILES: {fallbacks}")

    oggs = sorted(OUT.glob("*.ogg"))
    print(f"Probing {len(oggs)} generated Level 5 audio files:")
    issues = []
    for ogg in oggs:
        stats = probe_audio(ogg)
        print(f"  {ogg.name:20s}: {stats}")
        if (
            stats["codec"] != "vorbis"
            or stats["channels"] != 1
            or stats["sample_rate"] != 44100
            or stats["size"] <= 2000
            or stats["duration"] < 0.6
            or stats["mean_db"] <= -38.0
        ):
            issues.append((ogg.name, stats))
    if issues:
        raise RuntimeError(f"Audio quality check failed for: {issues}")
    if fallbacks:
        raise RuntimeError(f"Synthesized fallback was triggered for: {fallbacks}")


if __name__ == "__main__":
    build_all()
