#!/usr/bin/env python3
"""
Level 9 Phase 4: Generate 13 mono 44.1 kHz Ogg Vorbis audio files under
src/main/resources/assets/noclip_backrooms/sounds/level9/ across 7 sound events:
  - forest_call_1.ogg, forest_call_2.ogg
  - tv_static_1.ogg, tv_static_2.ogg
  - sodium_hum.ogg
  - lamp_snap_off_1.ogg, lamp_snap_off_2.ogg
  - suburb_wind_1.ogg, suburb_wind_2.ogg
  - house_creak_1.ogg, house_creak_2.ogg
  - dawn_party_muffled_1.ogg, dawn_party_muffled_2.ogg

Blends and shapes existing verified CC0 1.0 Public Domain Freesound recordings
already inside src/main/resources/assets/noclip_backrooms/sounds/ (zero downloads).
"""

import pathlib
import subprocess
import numpy as np

ROOT = pathlib.Path(__file__).resolve().parent.parent
SOUNDS = ROOT / "src" / "main" / "resources" / "assets" / "noclip_backrooms" / "sounds"
OUT = SOUNDS / "level9"
OUT.mkdir(parents=True, exist_ok=True)

FFMPEG = r"C:\Users\dark\AppData\Local\Microsoft\WinGet\Packages\Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe\ffmpeg-9.0.2-full_build\bin\ffmpeg.exe"
SR = 44100


def load_ogg(rel: str) -> np.ndarray:
    path = SOUNDS / rel
    if not path.is_file():
        raise FileNotFoundError(f"Missing CC0 source audio: {path}")
    proc = subprocess.run(
        [FFMPEG, "-v", "error", "-i", str(path), "-ac", "1", "-ar", str(SR), "-f", "s16le", "-"],
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        check=True,
    )
    arr = np.frombuffer(proc.stdout, dtype=np.int16).astype(np.float32) / 32768.0
    return arr


def save_ogg(name: str, samples: np.ndarray, peak: float = 0.85) -> None:
    arr = np.nan_to_num(samples.astype(np.float32), nan=0.0, posinf=0.0, neginf=0.0)
    mx = float(np.max(np.abs(arr))) if arr.size else 0.0
    if mx > 1e-6:
        arr = arr * (peak / mx)
    arr = np.clip(arr, -1.0, 1.0)
    pcm = (arr * 32767.0).astype(np.int16).tobytes()
    out_path = OUT / f"{name}.ogg"
    subprocess.run(
        [
            FFMPEG, "-v", "error", "-y",
            "-f", "s16le", "-ar", str(SR), "-ac", "1", "-i", "-",
            "-c:a", "libvorbis", "-q:a", "5", "-ac", "1", "-ar", str(SR),
            str(out_path),
        ],
        input=pcm,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        check=True,
    )
    print(f"  wrote {out_path.name} ({out_path.stat().st_size} bytes, {len(arr) / SR:.2f}s)")


def lowpass(x: np.ndarray, cutoff_hz: float) -> np.ndarray:
    rc = 1.0 / (2.0 * np.pi * cutoff_hz)
    dt = 1.0 / SR
    a = dt / (rc + dt)
    y = np.empty_like(x)
    acc = 0.0
    for i, s in enumerate(x):
        acc += a * (float(s) - acc)
        y[i] = acc
    return y


def highpass(x: np.ndarray, cutoff_hz: float) -> np.ndarray:
    return x - lowpass(x, cutoff_hz)


def fade(x: np.ndarray, fade_in_s: float = 0.04, fade_out_s: float = 0.12) -> np.ndarray:
    y = x.copy()
    fi = min(len(y) // 3, int(fade_in_s * SR))
    fo = min(len(y) // 2, int(fade_out_s * SR))
    if fi > 0:
        y[:fi] *= np.linspace(0.0, 1.0, fi, dtype=np.float32)
    if fo > 0:
        y[-fo:] *= np.linspace(1.0, 0.0, fo, dtype=np.float32)
    return y


def pitch_shift_resample(x: np.ndarray, rate: float) -> np.ndarray:
    n_out = max(64, int(len(x) / rate))
    xp = np.linspace(0.0, 1.0, len(x), endpoint=False)
    fp = np.linspace(0.0, 1.0, n_out, endpoint=False)
    return np.interp(fp, xp, x).astype(np.float32)


def add_forest_echo(x: np.ndarray, tap_ms=(190, 410, 690), gain=(0.42, 0.24, 0.12)) -> np.ndarray:
    max_d = int(max(tap_ms) * SR / 1000)
    y = np.pad(x, (0, max_d))
    for ms, g in zip(tap_ms, gain):
        d = int(ms * SR / 1000)
        muffled = lowpass(x, 750.0) * g
        y[d : d + len(x)] += muffled
    return y


def slice_or_loop(x: np.ndarray, seconds: float, offset_s: float = 0.0) -> np.ndarray:
    n = int(seconds * SR)
    off = int(offset_s * SR) % max(1, len(x))
    rolled = np.roll(x, -off)
    if len(rolled) >= n:
        return rolled[:n]
    reps = (n // len(rolled)) + 1
    return np.tile(rolled, reps)[:n]


def main() -> None:
    print("Loading CC0 source recordings...")
    whisper_l0 = load_ogg("level0/distant_whisper.ogg")
    whisper_l5 = load_ogg("level5/whisper_1.ogg")
    static_l0 = load_ogg("level0/intercom_static.ogg")
    lamp_hum = load_ogg("level1/lamp_hum.ogg")
    sconce_hum = load_ogg("level5/sconce_hum.ogg")
    power_off = load_ogg("level1/power_off.ogg")
    breaker = load_ogg("level4/breaker.ogg")
    wind_1 = load_ogg("level10/wind_1.ogg")
    wind_2 = load_ogg("level10/wind_2.ogg")
    chair_scrape = load_ogg("level4/chair_scrape.ogg")
    door_slam = load_ogg("level5/door_slam_1.ogg")
    party_1 = load_ogg("level5/party_1.ogg")
    party_2 = load_ogg("level5/party_2.ogg")

    rng = np.random.default_rng(90401)

    # 1. forest_call_1 / 2: muffled distant distorted call across foggy nightwood trees
    for idx, (src, rate, cut) in enumerate([(whisper_l0, 0.78, 900.0), (whisper_l5, 0.84, 820.0)], start=1):
        seg = slice_or_loop(src, 2.2, offset_s=0.15 * idx)
        seg = pitch_shift_resample(seg, rate)[: int(2.2 * SR)]
        seg = highpass(lowpass(seg, cut), 180.0)
        seg = add_forest_echo(seg)
        save_ogg(f"forest_call_{idx}", fade(seg, 0.10, 0.35), peak=0.80)

    # 2. tv_static_1 / 2: crisp CRT snow static burst + 15.6kHz/7.8kHz tube whine
    for idx in (1, 2):
        dur = 0.75 + 0.1 * idx
        base = slice_or_loop(static_l0, dur, offset_s=0.35 * idx)
        t = np.arange(len(base), dtype=np.float32) / SR
        hiss = rng.normal(0.0, 0.18, len(base)).astype(np.float32)
        crt = 0.06 * np.sin(2 * np.pi * (4200.0 + 350.0 * idx) * t)
        burst = highpass(base * 0.85 + hiss + crt, 600.0)
        env = np.where(t < 0.04, t / 0.04, np.exp(-2.2 * (t - 0.04)))
        save_ogg(f"tv_static_{idx}", fade(burst * env, 0.005, 0.08), peak=0.78)

    # 3. sodium_hum: 60 Hz high-pressure sodium ballast drone + gentle warm buzz
    hum_dur = 3.2
    a = slice_or_loop(sconce_hum, hum_dur)
    b = slice_or_loop(lamp_hum, hum_dur, offset_s=0.5)
    t = np.arange(int(hum_dur * SR), dtype=np.float32) / SR
    ballast = 0.22 * np.sin(2 * np.pi * 60.0 * t) + 0.15 * np.sin(2 * np.pi * 120.0 * t) + 0.07 * np.sin(2 * np.pi * 180.0 * t)
    sodium = lowpass(0.50 * a + 0.35 * b + ballast, 650.0)
    save_ogg("sodium_hum", fade(sodium, 0.15, 0.20), peak=0.72)

    # 4. lamp_snap_off_1 / 2: crisp heavy relay snap + brief descending electric die-off
    for idx, (snap_pitch, tail_gain) in enumerate([(1.0, 0.45), (0.91, 0.55)], start=1):
        click = pitch_shift_resample(breaker[: int(0.45 * SR)], snap_pitch)
        dieoff = slice_or_loop(power_off, 0.75, offset_s=0.1)
        out_len = max(len(click), len(dieoff) + int(0.05 * SR))
        mix = np.zeros(out_len, dtype=np.float32)
        mix[: len(click)] += click * 1.1
        mix[int(0.03 * SR) : int(0.03 * SR) + len(dieoff)] += lowpass(dieoff, 1400.0) * tail_gain
        save_ogg(f"lamp_snap_off_{idx}", fade(mix, 0.002, 0.12), peak=0.88)

    # 5. suburb_wind_1 / 2: damp night breeze over empty asphalt & dry oak leaves
    for idx, wsrc in enumerate((wind_1, wind_2), start=1):
        w = slice_or_loop(wsrc, 3.8, offset_s=0.8 * idx)
        w = lowpass(highpass(w, 120.0), 950.0)
        t = np.arange(len(w), dtype=np.float32) / SR
        swell = 0.65 + 0.35 * np.sin(2 * np.pi * (0.28 * t + 0.4 * idx))
        save_ogg(f"suburb_wind_{idx}", fade(w * swell, 0.35, 0.45), peak=0.65)

    # 6. house_creak_1 / 2: stretched dry wood joist groaning in unpowered suburbia
    for idx, (rate, off_s) in enumerate([(0.62, 0.05), (0.54, 0.22)], start=1):
        wood = pitch_shift_resample(slice_or_loop(chair_scrape, 0.85, offset_s=off_s), rate)
        wood = slice_or_loop(wood, 1.4)
        thump = lowpass(slice_or_loop(door_slam, 1.4, offset_s=0.08), 280.0) * 0.25
        save_ogg(f"house_creak_{idx}", fade(lowpass(wood, 1100.0) + thump, 0.06, 0.25), peak=0.76)

    # 7. dawn_party_muffled_1 / 2: Demon's Dawn revelry heavily low-passed behind stone walls
    for idx, psrc in enumerate((party_1, party_2), start=1):
        seg = slice_or_loop(psrc, 3.6, offset_s=0.4 * idx)
        wall = lowpass(seg, 320.0)
        # Double-pass one-pole lowpass softens high brass through thick masonry
        wall = lowpass(wall, 360.0)
        t = np.arange(len(wall), dtype=np.float32) / SR
        throb = 0.85 + 0.15 * np.sin(2 * np.pi * 2.1 * t)
        save_ogg(f"dawn_party_muffled_{idx}", fade(wall * throb, 0.20, 0.30), peak=0.78)

    print("All 13 Level 9 CC0 audio files ready.")


if __name__ == "__main__":
    main()
