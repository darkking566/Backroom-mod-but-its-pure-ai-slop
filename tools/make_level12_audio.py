"""Builds Level 12's own sounds (docs/5-樓層/019-Level12-矩陣.md 二.2, 四.6, 四.7): synthesized here, nothing
downloaded, so they are the mod's own work (CREDITS.md). Writes mono 44.1 kHz Ogg Vorbis with ffmpeg and merges their
entries into sounds.json (other entries are left as they are). Rerunnable; a fixed seed gives the same files.

  hum      the room's low mains hum, with no lamp to see (4 s, played over and over)
  ring     a faint ringing in the ears, out in the white (6 s)
  creak_N  wood taking a slow load: furniture going down into the floor
  breath_N a slow breath, or a draught, from the hole under the desk
  knock    two knocks on the room's door, from outside
  field/test_tone  a test card's 1 kHz tone: a shielded tape played anywhere else (core.field, any level that asks)

Run from the repository root:  C:/Users/dark/miniconda3/python.exe -I tools/make_level12_audio.py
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
SOUNDS_JSON = ASSETS / "sounds.json"
SR = 44100
FFMPEG = shutil.which("ffmpeg") or str(Path.home() / "AppData/Local/Microsoft/WinGet/Packages/"
                                       "Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe/ffmpeg-9.0.2-full_build/bin/ffmpeg.exe")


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


def hum(rng):
    """Mains hum: 60 Hz and its odd-heavy harmonics, a slow beat; whole cycles so it repeats without a click."""
    n = SR * 4
    t = np.arange(n) / SR
    sig = sum(a * np.sin(2 * np.pi * 60 * k * t + rng.random()) for k, a in ((1, 1.0), (2, 0.55), (3, 0.35), (4, 0.12), (5, 0.1)))
    sig *= 1 + 0.08 * np.sin(2 * np.pi * 0.5 * t)
    sig += bandpass(rng.standard_normal(n), 100, 900) * 0.04
    return fade(norm(sig, 0.6), 60)


def ring(rng):
    """A thin ringing high up, wavering a little: in and out over 6 s."""
    n = SR * 6
    t = np.arange(n) / SR
    f = 6800 + 40 * np.sin(2 * np.pi * 0.7 * t)
    sig = np.sin(2 * np.pi * np.cumsum(f) / SR) + 0.25 * np.sin(2 * np.pi * np.cumsum(f * 1.003) / SR)
    env = np.sin(np.pi * t / t[-1]) ** 1.5
    return fade(norm(sig * env, 0.5), 300)


def creak(rng):
    """Stick-slip: a train of tiny clicks whose rate drifts, rung through the wood's body; ~1.4 s."""
    n = int(SR * (1.1 + rng.random() * 0.6))
    t = np.arange(n) / SR
    rate = 35 + 30 * rng.random() + 25 * np.sin(2 * np.pi * (0.6 + rng.random()) * t)
    phase = np.cumsum(rate) / SR
    clicks = np.diff(np.floor(phase), prepend=0) * (0.6 + 0.4 * rng.random(n))
    body = bandpass(clicks, 250, 1800) + 0.5 * bandpass(clicks, 900, 3200)
    env = np.sin(np.pi * t / t[-1]) ** 0.6
    return fade(norm(body * env, 0.75), 30)


def breath(rng):
    """A slow breath in and out, or a draught: filtered noise swelling twice over ~3 s."""
    n = int(SR * 3.0)
    t = np.arange(n) / SR
    noise = bandpass(rng.standard_normal(n), 300 + rng.random() * 200, 1600)
    env = np.exp(-((t - 0.8) / 0.45) ** 2) + 0.8 * np.exp(-((t - 2.1) / 0.55) ** 2)
    return fade(norm(noise * env, 0.6), 80)


def knock(rng):
    """Two knuckles on a hollow door, a beat apart."""
    n = int(SR * 1.2)
    out = np.zeros(n)
    for at in (0.05, 0.42):
        m = int(SR * 0.25)
        tt = np.arange(m) / SR
        hit = (np.sin(2 * np.pi * 115 * tt) + 0.6 * np.sin(2 * np.pi * 240 * tt + 1)) * np.exp(-tt / 0.045)
        hit += bandpass(rng.standard_normal(m), 400, 3000) * np.exp(-tt / 0.006) * 0.8
        s = int(SR * at)
        out[s:s + m] += hit
    return fade(norm(out, 0.85), 10)


def test_tone(rng):
    """The tone under a test card: a plain 1 kHz sine, 8 s."""
    n = SR * 8
    t = np.arange(n) / SR
    return fade(np.sin(2 * np.pi * 1000 * t) * 0.35, 20)


SOUNDS = {
    # event: (folder/file, maker, count, subtitle, attenuation distance, volume)
    "l12_hum": ("level12/hum", hum, 1, ["低沉的嗡聲", "A low hum"], 16, 1.0),
    "l12_ring": ("level12/ring", ring, 1, ["耳鳴", "Ears ring"], 16, 1.0),
    "l12_creak": ("level12/creak", creak, 3, ["木頭被壓得吱嘎作響", "Wood creaks under a load"], 24, 1.0),
    "l12_breath": ("level12/breath", breath, 2, ["桌子底下有呼吸聲", "Breathing under the desk"], 8, 1.0),
    "l12_knock": ("level12/knock", knock, 1, ["有人敲門", "Someone knocks"], 24, 1.0),
    "field.test_tone": ("field/test_tone", test_tone, 1, ["測試音", "A test tone"], 16, 1.0),
}
SUBTITLE = {"l12_hum": "level12.hum", "l12_ring": "level12.ring", "l12_creak": "level12.creak", "l12_breath": "level12.breath",
            "l12_knock": "level12.knock", "field.test_tone": "field.test_tone"}


def write_ogg(samples, path):
    path.parent.mkdir(parents=True, exist_ok=True)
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
    data = json.loads(SOUNDS_JSON.read_text(encoding="utf-8"))
    for event, (file, maker, count, subtitle, dist, vol) in SOUNDS.items():
        rng = np.random.default_rng(sum(map(ord, event)) * 101)
        names = [file] if count == 1 else [f"{file}_{i}" for i in range(1, count + 1)]
        for name in names:
            write_ogg(maker(rng), ASSETS / "sounds" / f"{name}.ogg")
        data[event] = {
            "subtitle": f"subtitles.noclip_backrooms.{SUBTITLE[event]}",
            "sounds": [{"name": f"noclip_backrooms:{name}", "attenuation_distance": dist, "volume": vol} for name in names],
        }
        print("made", event, count)
    SOUNDS_JSON.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    for lang, i in (("zh_tw", 0), ("en_us", 1)):
        path = ASSETS / "lang" / f"{lang}.json"
        text = json.loads(path.read_text(encoding="utf-8"))
        for event, (_, _, _, subtitle, _, _) in SOUNDS.items():
            text[f"subtitles.noclip_backrooms.{SUBTITLE[event]}"] = subtitle[i]
        path.write_text(json.dumps(text, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
