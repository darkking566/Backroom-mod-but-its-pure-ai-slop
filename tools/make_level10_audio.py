"""Builds Level 10's own sounds (docs/5-樓層/017-Level10-豐裕麥田.md 二.2, 六): synthesized here, nothing downloaded,
so they are the mod's own work (CREDITS.md). Writes mono 44.1 kHz Ogg Vorbis to
src/main/resources/assets/noclip_backrooms/sounds/level10/ with ffmpeg and merges their entries into sounds.json
(entries of other sounds are left as they are). Rerunnable; a fixed seed gives the same files.

  wind_N     a gust rolling over the wheat: a swell of filtered noise with the dry rattle of stalks in it
  tractor_N  an old tractor far off: a slow two-stroke thump with its exhaust, swelling and fading (played moving)
  bark_N     a dog barking a long way off, across water: two or three barks, muffled by distance

Run from the repository root:  C:/Users/dark/miniconda3/python.exe -I tools/make_level10_audio.py
"""
import json
import shutil
import subprocess
import tempfile
import wave
from pathlib import Path

import numpy as np

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
OUT = ASSETS / "sounds/level10"
SOUNDS_JSON = ASSETS / "sounds.json"
SR = 44100
FFMPEG = shutil.which("ffmpeg") or str(Path.home() / "AppData/Local/Microsoft/WinGet/Packages/"
                                       "Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe/ffmpeg-9.0.2-full_build/bin/ffmpeg.exe")


def fast_lowpass(x, cutoff):
    """The same low-pass through the FFT (for long noise beds, where the loop is too slow)."""
    f = np.fft.rfftfreq(len(x), 1 / SR)
    return np.fft.irfft(np.fft.rfft(x) / (1 + (f / cutoff) ** 4), len(x))


def bandpass(x, lo, hi):
    f = np.fft.rfftfreq(len(x), 1 / SR)
    g = 1 / (1 + (lo / np.maximum(f, 1)) ** 4) / (1 + (f / hi) ** 4)
    return np.fft.irfft(np.fft.rfft(x) * g, len(x))


def norm(x, peak=0.8):
    x = x - np.mean(x)
    return x / (np.max(np.abs(x)) + 1e-9) * peak


def fade(x, ms=40):
    n = int(SR * ms / 1000)
    x[:n] *= np.linspace(0, 1, n)
    x[-n:] *= np.linspace(1, 0, n)
    return x


def wind(rng):
    """A gust: pink-ish noise swelling and dying over ~6 s, a whistle of air in it, and stalks rattling at the crest."""
    n = int(SR * (5.5 + rng.random() * 1.5))
    t = np.arange(n) / SR
    white = rng.standard_normal(n)
    bed = bandpass(white, 180, 1400 + rng.random() * 600)
    crest = 0.35 + 0.35 * rng.random()
    env = np.exp(-((t / t[-1] - crest) / 0.24) ** 2)
    env *= 0.75 + 0.25 * np.sin(2 * np.pi * (0.6 + rng.random() * 0.5) * t + rng.random() * 6)
    air = bed * env
    # the rattle: thousands of tiny dry clicks, thickest at the crest
    clicks = (rng.random(n) < 0.012 * env) * rng.standard_normal(n)
    rattle = bandpass(clicks, 2500, 7500) * 0.9
    return fade(norm(air + rattle, 0.7), 200)


def tractor(rng):
    """An old tractor somewhere past the hedges: a low thump at ~9 Hz firing, its harmonics, muffled; ~7 s."""
    n = int(SR * 7.0)
    t = np.arange(n) / SR
    rpm = 8.5 + rng.random() * 1.5 + 0.4 * np.sin(2 * np.pi * 0.23 * t)
    phase = 2 * np.pi * np.cumsum(rpm) / SR
    firing = np.maximum(0, np.sin(phase)) ** 6
    body = sum(np.sin(k * phase * 4.0 + rng.random()) / k for k in range(1, 7))
    exhaust = bandpass(rng.standard_normal(n), 60, 500) * firing * 1.4
    sig = firing * body * 0.6 + exhaust
    sig = fast_lowpass(sig, 420)  # far away: the top is gone
    env = np.sin(np.pi * t / t[-1]) ** 0.8
    return fade(norm(sig * env, 0.75), 300)


def bark(rng):
    """Two or three barks from a long way off, across water: harmonic bursts with a falling pitch, then a slap echo."""
    n = int(SR * 2.6)
    out = np.zeros(n)
    at = 0.15
    for _ in range(2 + int(rng.random() * 2)):
        d = 0.16 + rng.random() * 0.06
        m = int(SR * d)
        tt = np.arange(m) / SR
        f0 = (520 + rng.random() * 120) * np.exp(-tt / d * 0.7)
        ph = 2 * np.pi * np.cumsum(f0) / SR
        voice = sum(np.sin(k * ph) * (0.8 ** k) for k in range(1, 9))
        voice += bandpass(rng.standard_normal(m), 600, 3000) * 0.5
        env = (1 - np.exp(-tt / 0.008)) * np.exp(-tt / (d * 0.45))
        s = int(SR * at)
        out[s:s + m] += voice * env
        at += d + 0.22 + rng.random() * 0.18
    out = fast_lowpass(out, 1500)
    echo = np.zeros(n)
    lag = int(SR * 0.31)
    echo[lag:] = out[:-lag] * 0.28
    return fade(norm(out + echo, 0.7), 30)


SOUNDS = {
    # name: (maker, count, subtitle, attenuation distance, volume)
    "wind": (wind, 4, ["麥浪沙沙作響", "Wheat rustles in the wind"], 48, 0.9),
    "tractor": (tractor, 3, ["遠處有拖拉機的聲音", "A tractor, far off"], 96, 1.0),
    "bark": (bark, 3, ["遠處有狗在叫", "A dog barks, far off"], 128, 1.0),
}


def write_ogg(samples, path):
    with tempfile.TemporaryDirectory() as tmp:
        wav = Path(tmp) / "a.wav"
        with wave.open(str(wav), "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes((np.clip(samples, -1, 1) * 32767).astype("<i2").tobytes())
        subprocess.run([FFMPEG, "-y", "-loglevel", "error", "-i", str(wav), "-c:a", "libvorbis", "-q:a", "5", str(path)], check=True)
    if path.stat().st_size < 2000:
        raise RuntimeError(f"{path} came out too small")


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    data = json.loads(SOUNDS_JSON.read_text(encoding="utf-8"))
    for name, (maker, count, subtitle, dist, vol) in SOUNDS.items():
        rng = np.random.default_rng(sum(map(ord, name)) * 101)
        for i in range(1, count + 1):
            write_ogg(maker(rng), OUT / f"{name}_{i}.ogg")
        data[f"l10_{name}"] = {
            "subtitle": f"subtitles.noclip_backrooms.level10.{name}",
            "sounds": [{"name": f"noclip_backrooms:level10/{name}_{i}", "attenuation_distance": dist, "volume": vol}
                       for i in range(1, count + 1)],
        }
        print("made", name, count)
    SOUNDS_JSON.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    lang = json.loads((ROOT / "tools/level10_lang.json").read_text(encoding="utf-8"))
    for name, (_, _, subtitle, _, _) in SOUNDS.items():
        lang[f"subtitles.noclip_backrooms.level10.{name}"] = subtitle
    (ROOT / "tools/level10_lang.json").write_text(json.dumps(lang, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
