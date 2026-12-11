"""Adds Level 10's lang lines (tools/level10_lang.json: key -> [zh_tw, en_us]) to both lang files; rerunnable.

Keys already there are updated in place, new ones go at the end; nothing else in the files changes.
Run from the repository root:  py -I tools/add_level10_lang.py [zh_tw.json en_us.json]   (paths default to the mod's)
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LANG = ROOT / "src/main/resources/assets/noclip_backrooms/lang"


def merge(path, column, lines):
    data = json.loads(Path(path).read_text(encoding="utf-8"))
    for key, texts in lines.items():
        data[key] = texts[column]
    Path(path).write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def main(argv):
    lines = json.loads((ROOT / "tools/level10_lang.json").read_text(encoding="utf-8"))
    zh, en = (argv + [None, None])[:2]
    merge(zh or LANG / "zh_tw.json", 0, lines)
    merge(en or LANG / "en_us.json", 1, lines)
    print(len(lines), "lines")


if __name__ == "__main__":
    main(sys.argv[1:])
