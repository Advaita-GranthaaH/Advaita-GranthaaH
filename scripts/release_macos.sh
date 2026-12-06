#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

UNIVERSAL_FLAG=""
ARCH_LABEL="$(uname -m)"
if [ "${1:-}" = "--universal" ]; then
  UNIVERSAL_FLAG="--universal"
  ARCH_LABEL="universal"
fi

VERSION="$(tr -d '[:space:]' < VERSION)"
TAG="v${VERSION}"
DMG_PATH="$ROOT_DIR/dist/Advaita.GranthaaH_${VERSION}_${ARCH_LABEL}.dmg"

echo "=== Building & Installing Advaita GranthaaH ${TAG} (${ARCH_LABEL}) ==="
if [ -n "$UNIVERSAL_FLAG" ]; then
  bash scripts/package_macos.sh --universal --dmg --install
else
  bash scripts/package_macos.sh --dmg --install
fi

if [ ! -f "$DMG_PATH" ]; then
  echo "Error: Expected DMG not found at $DMG_PATH" >&2
  exit 1
fi

git pull --rebase origin main
git push origin HEAD

if gh release view "$TAG" >/dev/null 2>&1; then
  echo "=== Uploading ${DMG_PATH##*/} to existing release ${TAG} ==="
  gh release upload "$TAG" "$DMG_PATH" --clobber
else
  git tag -f "$TAG"
  git push origin "refs/tags/${TAG}" --force
  echo "=== Creating release ${TAG} with ${DMG_PATH##*/} ==="
  PREV_TAG="$(git describe --tags --abbrev=0 --match 'v*' "${TAG}^" 2>/dev/null || true)"
  NOTES_FILE="$(mktemp)"
  python3 - "$PREV_TAG" "$TAG" "$NOTES_FILE" << 'PY'
import subprocess, sys

prev_tag, tag, out_path = sys.argv[1:4]
rng = f"{prev_tag}..HEAD" if prev_tag else "HEAD"
log_out = subprocess.check_output(
    ["git", "log", rng, "--no-merges", "--pretty=format:%H%x09%h%x09%s"],
    text=True,
).strip()

mac_items, win_items, shared_items, other_items = [], [], [], []
for line in log_out.splitlines():
    if not line.strip():
        continue
    sha, short_sha, subject = line.split("\t", 2)
    if subject.startswith("chore: bump version"):
        continue
    files = subprocess.check_output(
        ["git", "diff-tree", "--no-commit-id", "--name-only", "-r", sha],
        text=True,
    ).splitlines()
    has_mac = any(f.startswith("macos-swift/") for f in files)
    has_win = any(f.startswith("windows-native/") for f in files)
    has_shared = any(f.startswith(("resources/", "scripts/")) for f in files)

    bullet = f"- {subject} (`{short_sha}`)"
    if has_shared:
        shared_items.append(bullet)
    if has_mac:
        mac_items.append(bullet)
    if has_win:
        win_items.append(bullet)
    if not (has_mac or has_win or has_shared):
        other_items.append(bullet)

lines = [
    "अद्वैतग्रन्थाः — 100% ऑफ़्लाइन् संस्कृतग्रन्थाध्ययनम् (SQLite FTS5).",
    "",
    "## Changelog",
]
if mac_items:
    lines.append("\n### macOS (`macos-swift`)")
    lines.extend(mac_items)
if win_items:
    lines.append("\n### Windows (`windows-native`)")
    lines.extend(win_items)
if shared_items:
    lines.append("\n### Corpus & Scripts")
    lines.extend(shared_items)
if other_items:
    lines.append("\n### Other Changes")
    lines.extend(other_items)
if not (mac_items or win_items or shared_items or other_items):
    lines.append(f"\n- Release `{tag}`")

with open(out_path, "w", encoding="utf-8") as f:
    f.write("\n".join(lines) + "\n")
PY

  gh release create "$TAG" "$DMG_PATH" \
    --title "Advaita GranthaaH $TAG" \
    --notes-file "$NOTES_FILE"
  rm -f "$NOTES_FILE"
fi

echo "Done: https://github.com/param1903/Advaita-GranthaaH-Desktop/releases/tag/${TAG}"
