#!/usr/bin/env python3
"""Tighten the space before , ; । ॥ | in a corpus JSON directory.

Only string values are touched — ids, keys, numbers and the file layout stay
exactly as they were (the round trip is byte-identical when nothing matches),
so the diff is only the spacing.

    python3 scripts/tighten_punctuation.py android/app/src/main/assets/advaita_granthaah
    python3 scripts/tighten_punctuation.py --dry-run <dir>
"""
import argparse
import json
import pathlib
import re
import sys

MARKS = {",": "comma", ";": "semicolon", "।": "single daṇḍa", "॥": "double daṇḍa", "|": "pipe"}
SPACE_BEFORE = re.compile(r"[ \u00A0]+(?=[,;।॥|])")
SPACE_BEFORE_MARK = {m: re.compile(r"[ \u00A0]+" + re.escape(m)) for m in MARKS}

catalogue = {"texts": 0, "files": 0, "by mark": {name: 0 for name in MARKS.values()}}


def tighten(node):
    """Return the node with every string's spaces before punctuation removed."""
    if isinstance(node, str):
        for mark, rx in SPACE_BEFORE_MARK.items():
            catalogue["by mark"][MARKS[mark]] += len(rx.findall(node))
        return SPACE_BEFORE.sub("", node)
    if isinstance(node, list):
        return [tighten(x) for x in node]
    if isinstance(node, dict):
        return {k: tighten(v) for k, v in node.items()}
    return node


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("directory", nargs="?", default="corpus_dir")
    parser.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()

    directory = pathlib.Path(args.directory)
    if not directory.is_dir():
        print(f"Not a directory: {directory}", file=sys.stderr)
        return 1

    for path in sorted(directory.glob("*.json")):
        if path.name == "catalog.json":
            continue
        before = path.read_text(encoding="utf-8")
        data = json.loads(before)
        tightened = tighten(data)
        after = json.dumps(tightened, ensure_ascii=False, indent=2)
        catalogue["texts"] += 1
        if after != before:
            catalogue["files"] += 1
            if not args.dry_run:
                path.write_text(after, encoding="utf-8")

    verb = "would change" if args.dry_run else "changed"
    print(f"{verb} {catalogue['files']} of {catalogue['texts']} texts")
    for name, count in catalogue["by mark"].items():
        print(f"  {name:14s} {count}")
    print(f"  {'total':14s} {sum(catalogue['by mark'].values())}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
