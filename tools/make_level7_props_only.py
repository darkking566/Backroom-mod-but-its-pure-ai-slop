"""Reruns chosen functions of make_level7_props.py and updates only their entries in l7_prop_shapes.json, so a
model fix does not rewrite every Level 7 prop. Run from repo root:
  ~/miniconda3/python tools/make_level7_props_only.py warning_buoy jawed_skull
Texture makers are run by name too (e.g. tex:l7_prop_buoy_white)."""
import json
import sys

import make_level7_props as m


def main(names: list[str]) -> None:
    m.PROP_SHAPES.clear()
    for name in names:
        if name.startswith("tex:"):
            next(t for t in m.TEXTURES if name[4:] in t.__code__.co_consts)()  # the lambda naming that texture
        else:
            getattr(m, name)()
    shapes = json.loads(m.SHAPES_JSON.read_text(encoding="utf-8"))
    shapes.update(m.PROP_SHAPES)
    m.SHAPES_JSON.write_text(json.dumps({k: shapes[k] for k in sorted(shapes)}, separators=(",", ":")) + "\n", encoding="utf-8")
    print("ran", names, "and updated", len(m.PROP_SHAPES), "part shapes")


if __name__ == "__main__":
    main(sys.argv[1:])
