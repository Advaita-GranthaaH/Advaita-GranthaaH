#!/usr/bin/env python3
"""Set the space around punctuation in a corpus JSON directory.

The rules themselves live in `scripts/corpus_text.py`, so the same ones are
applied when the database is built and when it is exported. This script applies
them to a directory of JSON in place.

    python3 scripts/tighten_punctuation.py android/app/src/main/assets/advaita_granthaah
    python3 scripts/tighten_punctuation.py --dry-run <dir>
"""
import argparse
import json
import pathlib
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import corpus_text  # noqa: E402


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("directory")
    parser.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()

    directory = pathlib.Path(args.directory)
    if not directory.is_dir():
        print(f"Not a directory: {directory}", file=sys.stderr)
        return 1

    changed = texts = 0
    for path in sorted(directory.glob("*.json")):
        if path.name == "catalog.json":
            continue
        before = path.read_text(encoding="utf-8")
        after = json.dumps(corpus_text.format_node(json.loads(before)), ensure_ascii=False, indent=2)
        texts += 1
        if after != before:
            changed += 1
            if not args.dry_run:
                path.write_text(after, encoding="utf-8")

    verb = "would change" if args.dry_run else "changed"
    print(f"{verb} {changed} of {texts} texts")
    for name, count in corpus_text.counts.items():
        print(f"  {name:36s} {count}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
