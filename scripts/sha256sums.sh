#!/usr/bin/env bash
# Generate SHA256SUMS.txt for release artifacts (sha256sum-compatible format).
#
# Usage:
#   scripts/sha256sums.sh dist/*.dmg dist/*.apk
#   scripts/sha256sums.sh --output dist/SHA256SUMS.txt dist/*
set -euo pipefail

OUTPUT="SHA256SUMS.txt"
if [[ "${1:-}" == "--output" ]]; then
  OUTPUT="${2:?--output needs a path}"
  shift 2
fi

if [[ $# -eq 0 ]]; then
  echo "Usage: $0 [--output FILE] FILE..." >&2
  exit 1
fi

mkdir -p "$(dirname "$OUTPUT")"
: > "$OUTPUT"

for file in "$@"; do
  [[ -f "$file" ]] || { echo "Not a file: $file" >&2; exit 1; }
  printf '%s  %s\n' "$(shasum -a 256 "$file" | awk '{print $1}')" "$(basename "$file")" >> "$OUTPUT"
done

echo "Wrote $OUTPUT:"
cat "$OUTPUT"
