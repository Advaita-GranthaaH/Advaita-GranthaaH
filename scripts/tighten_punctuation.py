#!/usr/bin/env python3
"""Set the space around punctuation in a corpus JSON directory.

Three rules, applied to string values only, so the diff is spacing and nothing
else:

1. a verse number is one unit: ``॥ १ ॥`` becomes ``॥१॥``;
2. no space at all before ``,`` ``;`` ``|``;
3. in bhashya and teeka only, a single newline becomes a space, so the text
   flows and the phone decides where a line ends; a blank line stays a
   paragraph, and moola keeps its pāda breaks;
4. one **non-breaking** space between a word and a following daṇḍa
   (``।`` / ``॥``). The space is kept — it is how the corpus is set — but it
   cannot be a line-break opportunity, so a line can never begin with a bare
   daṇḍa on a phone.

    python3 scripts/tighten_punctuation.py android/app/src/main/assets/advaita_granthaah
    python3 scripts/tighten_punctuation.py --dry-run <dir>
"""
import argparse
import json
import pathlib
import re
import sys

NBSP = "\u00A0"
VERSE_NUMBER = re.compile(r"॥[ \u00A0]*([०-९0-9](?:[\u200C\u200D]?[०-९0-9])*)[ \u00A0]*॥")
SPACE_AFTER_DANDA_NUMBER = re.compile(r"([।॥])[ \u00A0]+(?=[०-९0-9])")
SPACE_BEFORE_WESTERN = re.compile(r"[ \u00A0]+(?=[,;|])")
DANDA = "।॥"
PROSE = {"bhashya", "teeka"}

counts = {"verse numbers tightened": 0, "spaces removed after a daṇḍa before a number": 0, "spaces removed before , ; |": 0, "daṇḍa spaces made non-breaking": 0}


def join_prose(text: str) -> str:
    """Join a prose commentary into paragraphs; moola is never passed here."""
    paragraphs = re.split(r"\n[ \t\u00A0]*\n", text)
    joined = []
    for paragraph in paragraphs:
        joined_line = re.sub(r"[ \t\u00A0]*\n[ \t\u00A0]*", " ", paragraph)
        joined_line = re.sub(r" {2,}", " ", joined_line).strip()
        if joined_line:
            joined.append(joined_line)
    return "\n\n".join(joined)


def fix_text(text: str) -> str:
    text, counts["verse numbers tightened"] = VERSE_NUMBER.subn(r"॥\1॥", text)
    text, counts["spaces removed after a daṇḍa before a number"] = SPACE_AFTER_DANDA_NUMBER.subn(r"\1", text)
    text, counts["spaces removed before , ; |"] = SPACE_BEFORE_WESTERN.subn("", text)
    out = []
    made = 0
    for ch in text:
        if ch in DANDA:
            while out and out[-1] in (" ", NBSP):
                out.pop()
            prev = out[-1] if out else "\n"
            if prev not in "\n\r" and not prev.isspace() and not ("०" <= prev <= "९") and not prev.isdigit():
                out.append(NBSP)
                made += 1
        out.append(ch)
    counts["daṇḍa spaces made non-breaking"] += made
    return "".join(out)


def fix(node):
    if isinstance(node, str):
        return fix_text(node)
    if isinstance(node, list):
        return [fix(x) for x in node]
    if isinstance(node, dict):
        return {
            k: join_prose(v) if k in PROSE and isinstance(v, str) else fix(v)
            for k, v in node.items()
        }
    return node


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
        after = json.dumps(fix(json.loads(before)), ensure_ascii=False, indent=2)
        texts += 1
        if after != before:
            changed += 1
            if not args.dry_run:
                path.write_text(after, encoding="utf-8")

    verb = "would change" if args.dry_run else "changed"
    print(f"{verb} {changed} of {texts} texts")
    for name, count in counts.items():
        print(f"  {name:36s} {count}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
