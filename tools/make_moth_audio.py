"""Sounds for the Entity 4 brood (larva, praetor, queen), from CC0 Freesound recordings.

Each source page is checked for the CC0 licence before its preview is downloaded into tools/.cache/moth_audio/.
Clips are cut and re-pitched with ffmpeg into sounds/monsters/<moth>/*.ogg (mono Vorbis), then added to
sounds.json and CREDITS.md. Run: py -3 tools/make_moth_audio.py
"""
import html
import json
import re
import shutil
import subprocess
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CACHE = ROOT / "tools/.cache/moth_audio"
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
AGENT = {"User-Agent": "asset-fetch/1.0"}

MOTH, FLUTTER, CHITTER, GROWLCHIT, HISS = 131340, 402781, 417299, 800277, 811205
SQUELCH, BLOOD, SQUISH, FLAP, BIGWINGS, DRAGON, GROWL, SPIT, FLAME, SQUEAK = (
    649982, 411671, 88497, 389633, 596541, 362405, 345733, 155900, 592572, 288941)

# event: (layers [(source, start s, pitch)], length s, loudness gain dB)
SOUNDS = {
    "moth_larva": {
        "ambient": ([(CHITTER, 0.2, 1.5)], 1.4, -8),
        "curl": ([(SQUELCH, 0.0, 1.1), (CHITTER, 1.6, 1.8)], 0.8, -4),
        "bite": ([(BLOOD, 0.0, 1.3)], 0.5, -2),
        "hurt": ([(SQUEAK, 0.0, 1.25)], 0.6, -4),
        "death": ([(SQUISH, 0.0, 0.85), (SQUEAK, 0.4, 0.8)], 1.6, -2),
    },
    "praetor_moth": {
        "ambient": ([(GROWLCHIT, 0.0, 0.85)], 1.8, -6),
        "warn": ([(HISS, 0.0, 0.9), (MOTH, 0.0, 0.7)], 1.6, 0),
        "strike": ([(FLAP, 0.0, 1.35), (BLOOD, 0.0, 0.8)], 0.7, -1),
        "spray": ([(SPIT, 0.0, 0.6), (SQUELCH, 0.0, 0.8)], 1.1, -1),
        "pheromone": ([(FLUTTER, 1.0, 0.65), (HISS, 3.0, 0.7)], 2.0, 0),
        "hurt": ([(CHITTER, 2.4, 0.75)], 0.7, -2),
        "death": ([(GROWLCHIT, 0.0, 0.55), (SQUELCH, 0.0, 0.6)], 2.4, 0),
    },
    "moth_queen": {
        "ambient": ([(GROWL, 0.0, 0.7), (CHITTER, 0.0, 0.5)], 2.8, -4),
        "wings": ([(BIGWINGS, 0.0, 0.8)], 1.4, 0),
        "spray": ([(SPIT, 0.0, 0.42), (SQUELCH, 0.0, 0.55), (HISS, 1.0, 0.6)], 1.5, 0),
        "charge": ([(DRAGON, 0.0, 0.75), (HISS, 5.0, 0.55)], 1.9, 0),
        "summon": ([(GROWLCHIT, 0.0, 0.4), (SQUELCH, 0.0, 0.45)], 2.4, 0),
        "heatwave": ([(FLAME, 0.0, 0.8), (DRAGON, 1.0, 0.65)], 2.2, 1),
        "hurt": ([(GROWL, 0.4, 1.0), (CHITTER, 1.0, 0.6)], 1.0, 0),
        "death": ([(GROWL, 0.0, 0.5), (HISS, 2.0, 0.45), (SQUISH, 0.2, 0.5)], 4.0, 1),
    },
}


def find_ffmpeg():
    return shutil.which("ffmpeg") or r"C:\Users\dark\AppData\Local\Microsoft\WinGet\Packages\Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe\ffmpeg-9.0.2-full_build\bin\ffmpeg.exe"


def get(url):
    return urllib.request.urlopen(urllib.request.Request(url, headers=AGENT), timeout=60)


def fetch(sid):
    """The preview file of a Freesound sound, refusing anything that is not CC0."""
    CACHE.mkdir(parents=True, exist_ok=True)
    audio, meta = CACHE / f"{sid}.mp3", CACHE / f"{sid}.json"
    if not (audio.is_file() and meta.is_file()):
        with get(f"https://freesound.org/s/{sid}/") as response:
            url, page = response.geturl(), response.read().decode("utf8", "replace")
        licences = set(re.findall(r"creativecommons\.org/(publicdomain/zero|licenses/[a-z-]+)/", page))
        assert licences == {"publicdomain/zero"}, f"{sid} is not plainly CC0: {licences}"
        preview = re.search(rf'https://cdn\.freesound\.org/previews/\d+/{sid}_\d+-[hl]q\.mp3', page).group(0)
        preview = preview.replace("-lq.mp3", "-hq.mp3")
        title = html.unescape(re.search(r"<title>(.*?)</title>", page, re.S).group(1).strip())
        name, author = re.match(r"Freesound - (.*) by (\S+)$", title).groups()
        with get(preview) as response:
            audio.write_bytes(response.read())
        meta.write_text(json.dumps({"title": name, "author": author, "url": url, "bytes": audio.stat().st_size}), encoding="utf8")
    return audio, json.loads(meta.read_text(encoding="utf8"))


def render(layers, length, gain, out):
    command = [find_ffmpeg(), "-y", "-v", "error"]
    chains = []
    for i, (sid, start, pitch) in enumerate(layers):
        command += ["-i", str(fetch(sid)[0])]
        chains.append(f"[{i}:a]aformat=sample_rates=44100:channel_layouts=mono,atrim=start={start},asetpts=PTS-STARTPTS,"
                      f"silenceremove=start_periods=1:start_threshold=-60dB,asetrate={int(44100 * pitch)},aresample=44100[l{i}]")
    mix = "".join(f"[l{i}]" for i in range(len(layers)))
    fade = min(0.25, length / 4)
    chains.append(f"{mix}amix=inputs={len(layers)}:duration=longest:normalize=0,atrim=duration={length},"
                  f"afade=t=in:d=0.01,afade=t=out:st={length - fade}:d={fade}[out]")
    out.parent.mkdir(parents=True, exist_ok=True)
    mixed = CACHE / "mix.wav"
    subprocess.run(command + ["-filter_complex", ";".join(chains), "-map", "[out]", "-c:a", "pcm_f32le", str(mixed)], check=True)
    # Even the loudness out: RMS toward -18 dB (shifted per event), never letting the peak past -1 dB.
    report = subprocess.run([find_ffmpeg(), "-i", str(mixed), "-af", "volumedetect", "-f", "null", "-"],
                            capture_output=True, text=True, errors="replace").stderr
    mean, peak = (float(re.search(rf"{key}_volume: (-?[0-9.]+) dB", report).group(1)) for key in ("mean", "max"))
    assert peak > -60, f"{out.name} is silent"
    boost = min(-18 + gain - mean, -1 - peak)
    subprocess.run([find_ffmpeg(), "-y", "-v", "error", "-i", str(mixed), "-af", f"volume={boost}dB", "-ac", "1",
                    "-ar", "44100", "-c:a", "libvorbis", "-q:a", "4", str(out)], check=True)
    assert out.stat().st_size > 3000, f"{out.name} came out empty"


def append_json(path, entries):
    """Adds keys at the end of a JSON object without reformatting what is already there."""
    text = path.read_bytes().decode("utf8")
    new = {k: v for k, v in entries.items() if k not in json.loads(text)}
    if not new:
        return
    nl = "\r\n" if "\r\n" in text else "\n"
    body = ("," + nl).join(f"  {json.dumps(k)}: {json.dumps(v)}" for k, v in new.items())
    text = text.rstrip()[:-1].rstrip() + "," + nl + body + nl + "}" + nl
    json.loads(text)
    path.write_bytes(text.encode("utf8"))


def credits(used):
    path = ROOT / "CREDITS.md"
    text = path.read_bytes().decode("utf8")
    if "Entity 4 brood" in text:
        return
    nl = "\r\n" if "\r\n" in text else "\n"
    lines = ["", "## Entity 4 brood: larva, praetor moth, scorching moth queen", "",
             "Creature concept: [Entity 4 死亡飛蛾](https://backrooms-wiki-cn.wikidot.com/entity-4), by DrAkimoto and Kekcroc,",
             "Chinese translation by KkKkK_1234, xislandelisand and EnderstrayKPC, CC BY-SA 3.0. Models, textures and behaviour",
             "are our own adaptation; no images from the page are used.", "",
             "All files in `sounds/monsters/moth_larva/`, `praetor_moth/` and `moth_queen/` are cut and re-pitched from these",
             "**CC0 1.0** recordings on Freesound.org (`tools/make_moth_audio.py`):", ""]
    for sid in sorted(used):
        meta = fetch(sid)[1]
        lines.append(f"- \"{meta['title']}\" by {meta['author']}: {meta['url']}")
    path.write_bytes((text.rstrip() + nl + nl.join(lines) + nl).encode("utf8"))


def main():
    entries, used = {}, set()
    for moth, events in SOUNDS.items():
        for event, (layers, length, gain) in events.items():
            render(layers, length, gain, ASSETS / f"sounds/monsters/{moth}/{event}.ogg")
            used |= {layer[0] for layer in layers}
            far = 40 if moth == "moth_queen" else 24 if moth == "praetor_moth" else 12
            entries[f"{moth}.{event}"] = {
                "subtitle": f"subtitles.noclip_backrooms.{moth}.{event}",
                "sounds": [{"name": f"noclip_backrooms:monsters/{moth}/{event}", "attenuation_distance": far}],
            }
    append_json(ASSETS / "sounds.json", entries)
    credits(used)
    total = sum(fetch(sid)[1]["bytes"] for sid in used)
    print(f"{len(entries)} sounds from {len(used)} CC0 sources ({total / 1e6:.1f} MB downloaded)")
    for sid in sorted(used):
        meta = fetch(sid)[1]
        print(f"  {sid} {meta['title']} / {meta['author']} / {meta['bytes'] // 1024} KB")


if __name__ == "__main__":
    main()
