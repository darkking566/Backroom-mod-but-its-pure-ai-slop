"""Builds Level 2 sound effects into
src/main/resources/assets/noclip_backrooms/sounds/level2/*.ogg.

Downloads & caches verified CC0 1.0 Freesound.org recordings into
tools/.cache/level2_audio/, trims/normalizes/blends them to mono 44.1 kHz
Ogg Vorbis with ffmpeg (with procedural CC0 fallbacks only if a download fails).

Run: py -3 tools/make_level2_audio.py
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
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CACHE = ROOT / "tools/.cache/level2_audio"
OUT = ROOT / "src/main/resources/assets/noclip_backrooms/sounds/level2"

FFMPEG = shutil.which("ffmpeg") or r"C:\Users\dark\AppData\Local\Microsoft\WinGet\Packages\Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe\ffmpeg-9.0.2-full_build\bin\ffmpeg.exe"
FFPROBE = shutil.which("ffprobe") or str(Path(FFMPEG).with_name("ffprobe.exe"))

# Verified CC0 1.0 Public Domain recordings on Freesound.org (checked 2026-11-30).
SOURCES = {
    "260815": {
        "author": "iccleste",
        "title": "Industrial Machine Cycle.wav",
        "url": "https://freesound.org/people/iccleste/sounds/260815/",
        "preview": "https://cdn.freesound.org/previews/260/260815_4858376-hq.mp3",
    },
    "824119": {
        "author": "derjuli",
        "title": "ElectricMotor.wav",
        "url": "https://freesound.org/people/derjuli/sounds/824119/",
        "preview": "https://cdn.freesound.org/previews/824/824119_2573247-hq.mp3",
    },
    "453462": {
        "author": "kyles",
        "title": "industrial steam pipes hiss hum.flac",
        "url": "https://freesound.org/people/kyles/sounds/453462/",
        "preview": "https://cdn.freesound.org/previews/453/453462_612689-hq.mp3",
    },
    "438640": {
        "author": "craigsmith",
        "title": "G39-23-Steam Hiss.wav",
        "url": "https://freesound.org/people/craigsmith/sounds/438640/",
        "preview": "https://cdn.freesound.org/previews/438/438640_2524442-hq.mp3",
    },
    "457294": {
        "author": "brunoboselli",
        "title": "Air (or steam) pressure release",
        "url": "https://freesound.org/people/brunoboselli/sounds/457294/",
        "preview": "https://cdn.freesound.org/previews/457/457294_300738-hq.mp3",
    },
    "90143": {
        "author": "pengo_au",
        "title": "steam_burst.wav",
        "url": "https://freesound.org/people/pengo_au/sounds/90143/",
        "preview": "https://cdn.freesound.org/previews/90/90143_793892-hq.mp3",
    },
    "675574": {
        "author": "craigsmith",
        "title": "S41-18 Large burst of steam.wav",
        "url": "https://freesound.org/people/craigsmith/sounds/675574/",
        "preview": "https://cdn.freesound.org/previews/675/675574_2524442-hq.mp3",
    },
    "615668": {
        "author": "henrikcederblad",
        "title": "FOL-gas-leak-01.wav",
        "url": "https://freesound.org/people/henrikcederblad/sounds/615668/",
        "preview": "https://cdn.freesound.org/previews/615/615668_1819746-hq.mp3",
    },
    "615667": {
        "author": "henrikcederblad",
        "title": "FOL-gas-leak-02.wav",
        "url": "https://freesound.org/people/henrikcederblad/sounds/615667/",
        "preview": "https://cdn.freesound.org/previews/615/615667_1819746-hq.mp3",
    },
    "135443": {
        "author": "mlsprovideos",
        "title": "WATER DRIP 2 ECHO LOW PITCH.wav",
        "url": "https://freesound.org/people/mlsprovideos/sounds/135443/",
        "preview": "https://cdn.freesound.org/previews/135/135443_2415245-hq.mp3",
    },
    "442480": {
        "author": "BonnyOrbit",
        "title": "Water dripping under bridge in small town.wav",
        "url": "https://freesound.org/people/BonnyOrbit/sounds/442480/",
        "preview": "https://cdn.freesound.org/previews/442/442480_5902878-hq.mp3",
    },
    "879225": {
        "author": "marissaeschappy",
        "title": "Shower water drip",
        "url": "https://freesound.org/people/marissaeschappy/sounds/879225/",
        "preview": "https://cdn.freesound.org/previews/879/879225_9984919-hq.mp3",
    },
    "487834": {
        "author": "BenDrain",
        "title": "Metal_Pipe_01.wav",
        "url": "https://freesound.org/people/BenDrain/sounds/487834/",
        "preview": "https://cdn.freesound.org/previews/487/487834_4763661-hq.mp3",
    },
    "487840": {
        "author": "BenDrain",
        "title": "Metal_Pipe_03.wav",
        "url": "https://freesound.org/people/BenDrain/sounds/487840/",
        "preview": "https://cdn.freesound.org/previews/487/487840_4763661-hq.mp3",
    },
    "865598": {
        "author": "jjamiee01",
        "title": "Pipe Clanging",
        "url": "https://freesound.org/people/jjamiee01/sounds/865598/",
        "preview": "https://cdn.freesound.org/previews/865/865598_13710739-hq.mp3",
    },
    "348249": {
        "author": "newagesoup",
        "title": "power-down-01.wav",
        "url": "https://freesound.org/people/newagesoup/sounds/348249/",
        "preview": "https://cdn.freesound.org/previews/348/348249_4067257-hq.mp3",
    },
    "880255": {
        "author": "nuvemsound",
        "title": "Circuit Breaker Box Opening Closing [01]",
        "url": "https://freesound.org/people/nuvemsound/sounds/880255/",
        "preview": "https://cdn.freesound.org/previews/880/880255_19538612-hq.mp3",
    },
    "321087": {
        "author": "BenjaminNelan",
        "title": "Door Locked",
        "url": "https://freesound.org/people/BenjaminNelan/sounds/321087/",
        "preview": "https://cdn.freesound.org/previews/321/321087_1196020-hq.mp3",
    },
    "667392": {
        "author": "MasterSuite",
        "title": "locked door",
        "url": "https://freesound.org/people/MasterSuite/sounds/667392/",
        "preview": "https://cdn.freesound.org/previews/667/667392_14357477-hq.mp3",
    },
    "830853": {
        "author": "MeanRaccoon",
        "title": "knocking on a glass door with knuckle and finger",
        "url": "https://freesound.org/people/MeanRaccoon/sounds/830853/",
        "preview": "https://cdn.freesound.org/previews/830/830853_10956972-hq.mp3",
    },
    "249932": {
        "author": "launemax",
        "title": "knocking on a window or glass",
        "url": "https://freesound.org/people/launemax/sounds/249932/",
        "preview": "https://cdn.freesound.org/previews/249/249932_389377-hq.mp3",
    },
    "406261": {
        "author": "Anthousai",
        "title": "hit - glass - window 01.wav",
        "url": "https://freesound.org/people/Anthousai/sounds/406261/",
        "preview": "https://cdn.freesound.org/previews/406/406261_5923045-hq.mp3",
    },
    "870708": {
        "author": "CHallSmith",
        "title": "Fluorescent Light Hum",
        "url": "https://freesound.org/people/CHallSmith/sounds/870708/",
        "preview": "https://cdn.freesound.org/previews/870/870708_18412227-hq.mp3",
    },
    "807417": {
        "author": "Lynxmoth",
        "title": "squeaky valve thing",
        "url": "https://freesound.org/people/Lynxmoth/sounds/807417/",
        "preview": "https://cdn.freesound.org/previews/807/807417_4567997-hq.mp3",
    },
    "534362": {
        "author": "Defaultv",
        "title": "Spring_metal_grind_squeak.mp3",
        "url": "https://freesound.org/people/Defaultv/sounds/534362/",
        "preview": "https://cdn.freesound.org/previews/534/534362_11867884-hq.mp3",
    },
    "547860": {
        "author": "gear_clinkz",
        "title": "Oil burner sequence.wav",
        "url": "https://freesound.org/people/gear_clinkz/sounds/547860/",
        "preview": "https://cdn.freesound.org/previews/547/547860_932556-hq.mp3",
    },
    "483306": {
        "author": "craigsmith",
        "title": "R09-60-Furnace Flame.wav",
        "url": "https://freesound.org/people/craigsmith/sounds/483306/",
        "preview": "https://cdn.freesound.org/previews/483/483306_2524442-hq.mp3",
    },
    "675772": {
        "author": "craigsmith",
        "title": "S31-09 Flare whoosh.wav",
        "url": "https://freesound.org/people/craigsmith/sounds/675772/",
        "preview": "https://cdn.freesound.org/previews/675/675772_2524442-hq.mp3",
    },
    "260555": {
        "author": "LookIMadeAThing",
        "title": "Basic Fire Whoosh 2",
        "url": "https://freesound.org/people/LookIMadeAThing/sounds/260555/",
        "preview": "https://cdn.freesound.org/previews/260/260555_3968707-hq.mp3",
    },
    "164746": {
        "author": "rucisko",
        "title": "boiler room",
        "url": "https://freesound.org/people/rucisko/sounds/164746/",
        "preview": "https://cdn.freesound.org/previews/164/164746_2978883-hq.mp3",
    },
    "529720": {
        "author": "iammokhtari",
        "title": "Metal Door Opening & Closing Horror Sound (2).wav",
        "url": "https://freesound.org/people/iammokhtari/sounds/529720/",
        "preview": "https://cdn.freesound.org/previews/529/529720_10387649-hq.mp3",
    },
    "319324": {
        "author": "forseti1121",
        "title": "open the iron door.wav",
        "url": "https://freesound.org/people/forseti1121/sounds/319324/",
        "preview": "https://cdn.freesound.org/previews/319/319324_5267599-hq.mp3",
    },
    "543760": {
        "author": "Audiofreak1978",
        "title": "Computer_Start_Beep.wav",
        "url": "https://freesound.org/people/Audiofreak1978/sounds/543760/",
        "preview": "https://cdn.freesound.org/previews/543/543760_5378175-hq.mp3",
    },
    "378085": {
        "author": "bigmonmulgrew",
        "title": "mechanical key hard.wav",
        "url": "https://freesound.org/people/bigmonmulgrew/sounds/378085/",
        "preview": "https://cdn.freesound.org/previews/378/378085_6260145-hq.mp3",
    },
    "353125": {
        "author": "BenjaminNelan",
        "title": "Paper Rustle",
        "url": "https://freesound.org/people/BenjaminNelan/sounds/353125/",
        "preview": "https://cdn.freesound.org/previews/353/353125_1196020-hq.mp3",
    },
    "360646": {
        "author": "Mafon2",
        "title": "Paper drawn with rustle",
        "url": "https://freesound.org/people/Mafon2/sounds/360646/",
        "preview": "https://cdn.freesound.org/previews/360/360646_1196472-hq.mp3",
    },
    "346637": {
        "author": "frosthardr",
        "title": "wooden box with hinge shake.aif",
        "url": "https://freesound.org/people/frosthardr/sounds/346637/",
        "preview": "https://cdn.freesound.org/previews/346/346637_2196245-hq.mp3",
    },
    "506665": {
        "author": "Rudmer_Rotteveel",
        "title": "Wood Creak Single V10",
        "url": "https://freesound.org/people/Rudmer_Rotteveel/sounds/506665/",
        "preview": "https://cdn.freesound.org/previews/506/506665_4921277-hq.mp3",
    },
    "710871": {
        "author": "NapierFreesound",
        "title": "Metal Gate Latch 02",
        "url": "https://freesound.org/people/NapierFreesound/sounds/710871/",
        "preview": "https://cdn.freesound.org/previews/710/710871_15363503-hq.mp3",
    },
    "455807": {
        "author": "kyles",
        "title": "metal latch window or door lock catcher flip back and forth2.flac",
        "url": "https://freesound.org/people/kyles/sounds/455807/",
        "preview": "https://cdn.freesound.org/previews/455/455807_612689-hq.mp3",
    },
    "550921": {
        "author": "Profispiesser",
        "title": "FXSaSc FOL Workshop Search Rummage Tool Box Tools Searching Wood Metal",
        "url": "https://freesound.org/people/Profispiesser/sounds/550921/",
        "preview": "https://cdn.freesound.org/previews/550/550921_6667441-hq.mp3",
    },
    "450873": {
        "author": "kyles",
        "title": "tools rummaging through tools ext metal debris.wav",
        "url": "https://freesound.org/people/kyles/sounds/450873/",
        "preview": "https://cdn.freesound.org/previews/450/450873_612689-hq.mp3",
    },
    "512471": {
        "author": "michael_grinnell",
        "title": "Electric zap.wav",
        "url": "https://freesound.org/people/michael_grinnell/sounds/512471/",
        "preview": "https://cdn.freesound.org/previews/512/512471_7372230-hq.mp3",
    },
    "398274": {
        "author": "FlashTrauma",
        "title": "Electricity",
        "url": "https://freesound.org/people/FlashTrauma/sounds/398274/",
        "preview": "https://cdn.freesound.org/previews/398/398274_2351866-hq.mp3",
    },
    "556776": {
        "author": "jashngooyen",
        "title": "Water Bottle Filling",
        "url": "https://freesound.org/people/jashngooyen/sounds/556776/",
        "preview": "https://cdn.freesound.org/previews/556/556776_1127216-hq.mp3",
    },
    "862995": {
        "author": "Valerie-Vivegnis",
        "title": "26.07.04- Creaky Playground Swing - Rope Friction 1",
        "url": "https://freesound.org/people/Valerie-Vivegnis/sounds/862995/",
        "preview": "https://cdn.freesound.org/previews/862/862995_15375955-hq.mp3",
    },
    "560215": {
        "author": "BaDoink",
        "title": "Shadow Warp 3.wav",
        "url": "https://freesound.org/people/BaDoink/sounds/560215/",
        "preview": "https://cdn.freesound.org/previews/560/560215_2019171-hq.mp3",
    },
    "877982": {
        "author": "Qvantor",
        "title": "Whoosh Sci-Fi Resonant",
        "url": "https://freesound.org/people/Qvantor/sounds/877982/",
        "preview": "https://cdn.freesound.org/previews/877/877982_19512113-hq.mp3",
    },
    "584232": {
        "author": "smokinghotdog",
        "title": "Bells Mystery Eerie",
        "url": "https://freesound.org/people/smokinghotdog/sounds/584232/",
        "preview": "https://cdn.freesound.org/previews/584/584232_3115103-hq.mp3",
    },
    "452304": {
        "author": "kyles",
        "title": "sewer drain pipe trickle water run drip stream2.flac",
        "url": "https://freesound.org/people/kyles/sounds/452304/",
        "preview": "https://cdn.freesound.org/previews/452/452304_612689-hq.mp3",
    },
}


def download_cached(sid):
    CACHE.mkdir(parents=True, exist_ok=True)
    mp3 = CACHE / f"{sid}_raw.mp3"
    if mp3.exists() and mp3.stat().st_size > 1024:
        return mp3
    info = SOURCES[sid]
    req = urllib.request.Request(info["preview"], headers={"User-Agent": "Mozilla/5.0"})
    data = urllib.request.urlopen(req, timeout=25).read()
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


def synth_fallback(wav_path, name, sr=44100):
    rng = random.Random(hash(name) & 0xFFFF)
    dur = 2.0 if ("hum" in name or "machine" in name or "roar" in name) else 1.1
    n = int(dur * sr)
    samples = []
    for i in range(n):
        t = i / sr
        env = math.sin(min(1.0, t / 0.08) * math.pi * 0.5) * math.sin(min(1.0, (dur - t) / 0.15) * math.pi * 0.5)
        val = env * (0.4 * math.sin(math.tau * 90.0 * t) + rng.uniform(-0.25, 0.25))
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


def trim_single(sid_path, out_path, max_dur, fade_in=0.05, fade_out=0.22, target_i=-15, extra=""):
    fade_out_start = max(0.1, max_dur - fade_out)
    ex = f",{extra}" if extra else ""
    fc = (
        f"[0:a]silenceremove=start_periods=1:start_duration=0.02:start_threshold=-42dB,"
        f"atrim=duration={max_dur},asetpts=PTS-STARTPTS{ex},"
        f"afade=t=in:st=0:d={fade_in},afade=t=out:st={fade_out_start:.3f}:d={fade_out},"
        f"loudnorm=I={target_i}:TP=-1.5[out]"
    )
    make_ogg_from_filter([sid_path], fc, out_path)


def build_all():
    OUT.mkdir(parents=True, exist_ok=True)
    CACHE.mkdir(parents=True, exist_ok=True)

    downloaded = {}
    fallbacks = []
    with ThreadPoolExecutor(max_workers=8) as pool:
        futures = {pool.submit(download_cached, sid): sid for sid in SOURCES}
        for fut in as_completed(futures):
            sid = futures[fut]
            try:
                downloaded[sid] = fut.result()
            except Exception as e:
                print(f"WARN: failed {sid}: {e}", flush=True)
    print(f"Downloads complete: {len(downloaded)}/{len(SOURCES)}", flush=True)

    def single(out_name, sid, max_dur, fade_in=0.04, fade_out=0.22, target_i=-15, extra=""):
        out = OUT / out_name
        if sid in downloaded:
            trim_single(downloaded[sid], out, max_dur, fade_in, fade_out, target_i, extra)
        else:
            fallbacks.append(out_name)
            fb = CACHE / f"fb_{out_name}.wav"
            synth_fallback(fb, out_name)
            make_ogg_from_filter([fb], f"[0:a]loudnorm=I={target_i}:TP=-1.5[out]", out)

    def blend(out_name, sid1, sid2, dur1, dur2, delay2_ms=0, w1=1.0, w2=0.9, fade_out=0.28, target_i=-14):
        out = OUT / out_name
        if sid1 in downloaded and sid2 in downloaded:
            max_dur = max(dur1, dur2 + delay2_ms / 1000.0)
            fade_start = max(0.1, max_dur - fade_out)
            delay_part = f",adelay={delay2_ms}|{delay2_ms}" if delay2_ms > 0 else ""
            fc = (
                f"[0:a]silenceremove=start_periods=1:start_duration=0.02:start_threshold=-42dB,"
                f"atrim=duration={dur1},asetpts=PTS-STARTPTS,volume={w1}[a0];"
                f"[1:a]silenceremove=start_periods=1:start_duration=0.02:start_threshold=-42dB,"
                f"atrim=duration={dur2},asetpts=PTS-STARTPTS{delay_part},volume={w2}[a1];"
                f"[a0][a1]amix=inputs=2:duration=longest:normalize=0,"
                f"afade=t=in:st=0:d=0.04,afade=t=out:st={fade_start:.3f}:d={fade_out},"
                f"loudnorm=I={target_i}:TP=-1.2[out]"
            )
            make_ogg_from_filter([downloaded[sid1], downloaded[sid2]], fc, out)
        else:
            fallbacks.append(out_name)
            fb = CACHE / f"fb_{out_name}.wav"
            synth_fallback(fb, out_name)
            make_ogg_from_filter([fb], f"[0:a]loudnorm=I={target_i}:TP=-1.2[out]", out)

    # 1. machine
    single("machine_1.ogg", "260815", 4.5, fade_in=0.18, fade_out=0.35, target_i=-17)
    single("machine_2.ogg", "824119", 4.0, fade_in=0.15, fade_out=0.35, target_i=-17)

    # 2. steam
    single("steam_1.ogg", "453462", 3.2, fade_in=0.12, fade_out=0.30, target_i=-16)
    single("steam_2.ogg", "438640", 2.8, fade_in=0.08, fade_out=0.25, target_i=-16)
    single("steam_3.ogg", "457294", 2.5, fade_in=0.06, fade_out=0.25, target_i=-16)

    # 3. steam_blast
    single("steam_blast_1.ogg", "90143", 2.2, fade_in=0.02, fade_out=0.25, target_i=-13)
    single("steam_blast_2.ogg", "675574", 2.4, fade_in=0.02, fade_out=0.25, target_i=-13)

    # 4. gas_leak
    single("gas_leak_1.ogg", "615668", 2.8, fade_in=0.10, fade_out=0.28, target_i=-16)
    single("gas_leak_2.ogg", "615667", 2.8, fade_in=0.10, fade_out=0.28, target_i=-16)

    # 5. drip
    single("drip_1.ogg", "135443", 1.6, fade_in=0.01, fade_out=0.20, target_i=-16)
    single("drip_2.ogg", "442480", 2.0, fade_in=0.02, fade_out=0.22, target_i=-16)
    single("drip_3.ogg", "879225", 1.8, fade_in=0.02, fade_out=0.22, target_i=-16)

    # 6. pipe_knock
    single("pipe_knock_1.ogg", "487834", 2.0, fade_in=0.01, fade_out=0.20, target_i=-14)
    single("pipe_knock_2.ogg", "487840", 1.8, fade_in=0.01, fade_out=0.20, target_i=-14)
    single("pipe_knock_3.ogg", "865598", 2.2, fade_in=0.01, fade_out=0.24, target_i=-14)

    # 7. circuit_down
    single("circuit_down_1.ogg", "348249", 2.2, fade_in=0.02, fade_out=0.25, target_i=-14)
    blend("circuit_down_2.ogg", "880255", "348249", 1.0, 2.0, delay2_ms=140, w1=1.0, w2=0.95, fade_out=0.25, target_i=-14)

    # 8. locked
    single("locked_1.ogg", "321087", 1.4, fade_in=0.01, fade_out=0.15, target_i=-14)
    single("locked_2.ogg", "667392", 1.4, fade_in=0.01, fade_out=0.15, target_i=-14)

    # 9. window
    single("window_1.ogg", "830853", 1.8, fade_in=0.01, fade_out=0.18, target_i=-14)
    single("window_2.ogg", "249932", 1.8, fade_in=0.01, fade_out=0.18, target_i=-14)

    # 10. window_grab
    single("window_grab.ogg", "406261", 1.6, fade_in=0.01, fade_out=0.22, target_i=-12, extra="bass=g=5:f=140:w=0.6")

    # 11. hum
    single("hum.ogg", "870708", 6.5, fade_in=0.25, fade_out=0.35, target_i=-19)

    # 12. valve_turn
    single("valve_turn_1.ogg", "807417", 1.6, fade_in=0.01, fade_out=0.18, target_i=-14)
    single("valve_turn_2.ogg", "534362", 1.6, fade_in=0.01, fade_out=0.18, target_i=-14)

    # 13. boiler_ignite
    blend("boiler_ignite.ogg", "547860", "483306", 3.4, 3.2, delay2_ms=350, w1=0.95, w2=1.0, fade_out=0.35, target_i=-13)

    # 14. boiler_step
    single("boiler_step_1.ogg", "675772", 1.8, fade_in=0.02, fade_out=0.22, target_i=-13)
    single("boiler_step_2.ogg", "260555", 1.8, fade_in=0.02, fade_out=0.22, target_i=-13)

    # 15. boiler_roar
    blend("boiler_roar.ogg", "164746", "483306", 4.5, 4.5, delay2_ms=0, w1=0.95, w2=0.80, fade_out=0.35, target_i=-15)

    # 16. boiler_door
    blend("boiler_door.ogg", "529720", "319324", 2.8, 2.4, delay2_ms=100, w1=0.95, w2=0.85, fade_out=0.28, target_i=-13)

    # 17. terminal
    single("terminal_1.ogg", "543760", 1.3, fade_in=0.01, fade_out=0.15, target_i=-15)
    blend("terminal_2.ogg", "378085", "543760", 0.5, 1.0, delay2_ms=90, w1=1.0, w2=0.85, fade_out=0.15, target_i=-15)

    # 18. paper
    single("paper_1.ogg", "353125", 1.2, fade_in=0.01, fade_out=0.14, target_i=-16)
    single("paper_2.ogg", "360646", 1.3, fade_in=0.01, fade_out=0.14, target_i=-16)

    # 19. crate_open
    single("crate_open_1.ogg", "346637", 1.4, fade_in=0.01, fade_out=0.18, target_i=-14)
    single("crate_open_2.ogg", "506665", 1.4, fade_in=0.01, fade_out=0.18, target_i=-14)

    # 20. metal_latch
    single("metal_latch_1.ogg", "710871", 1.2, fade_in=0.01, fade_out=0.15, target_i=-14)
    single("metal_latch_2.ogg", "455807", 1.2, fade_in=0.01, fade_out=0.15, target_i=-14)

    # 21. scrap_rummage
    single("scrap_rummage_1.ogg", "550921", 1.6, fade_in=0.02, fade_out=0.20, target_i=-15)
    single("scrap_rummage_2.ogg", "450873", 1.6, fade_in=0.02, fade_out=0.20, target_i=-15)

    # 22. electric_shock
    blend("electric_shock_1.ogg", "512471", "398274", 0.35, 0.70, delay2_ms=50, w1=1.1, w2=0.75, fade_out=0.18, target_i=-12)
    single("electric_shock_2.ogg", "398274", 1.4, fade_in=0.01, fade_out=0.18, target_i=-12)

    # 23. drum_fill
    single("drum_fill.ogg", "556776", 1.8, fade_in=0.04, fade_out=0.22, target_i=-15)

    # 24. rope_pull
    single("rope_pull.ogg", "862995", 1.8, fade_in=0.03, fade_out=0.22, target_i=-15)

    # 25. spatial_loop
    single("spatial_loop_1.ogg", "560215", 2.0, fade_in=0.02, fade_out=0.25, target_i=-14)
    single("spatial_loop_2.ogg", "877982", 1.8, fade_in=0.02, fade_out=0.25, target_i=-14)

    # 26. konami_chime
    single("konami_chime.ogg", "584232", 2.6, fade_in=0.02, fade_out=0.35, target_i=-14)

    # 27. restroom_exit
    single("restroom_exit.ogg", "452304", 2.4, fade_in=0.06, fade_out=0.28, target_i=-16)

    print(f"Downloaded CC0 sources: {len(downloaded)}/{len(SOURCES)}; fallbacks used: {len(fallbacks)}")
    if fallbacks:
        print(f"FALLBACK FILES: {fallbacks}")

    oggs = sorted(OUT.glob("*.ogg"))
    print(f"Probing {len(oggs)} generated Level 2 audio files:")
    issues = []
    for ogg in oggs:
        stats = probe_audio(ogg)
        print(f"  {ogg.name}: {stats}")
        if (
            stats["codec"] != "vorbis"
            or stats["channels"] != 1
            or stats["sample_rate"] != 44100
            or stats["size"] <= 2000
            or stats["duration"] < 0.35
            or stats["mean_db"] <= -38.0
        ):
            issues.append((ogg.name, stats))
    if issues:
        raise RuntimeError(f"Audio quality check failed for: {issues}")


if __name__ == "__main__":
    build_all()
