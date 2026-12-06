#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
VERSION="$(tr -d '[:space:]' < "$ROOT_DIR/VERSION")"

UNIVERSAL=false
CREATE_DMG=false
INSTALL_APP=false

for arg in "$@"; do
  case "$arg" in
    --universal) UNIVERSAL=true ;;
    --dmg)       CREATE_DMG=true ;;
    --install)   INSTALL_APP=true ;;
    *)
      echo "Unknown option: $arg" >&2
      echo "Usage: $0 [--universal] [--dmg] [--install]" >&2
      exit 1
      ;;
  esac
done

echo "Building Advaita GranthaaH v$VERSION (universal=$UNIVERSAL)..."

if [ "$UNIVERSAL" = true ]; then
  swift build --package-path "$ROOT_DIR/macos-swift" -c release --arch arm64 --arch x86_64
  BIN_PATH="$ROOT_DIR/macos-swift/.build/apple/Products/Release/AdvaitaGranthaaH"
else
  swift build --package-path "$ROOT_DIR/macos-swift" -c release
  BIN_PATH="$ROOT_DIR/macos-swift/.build/release/AdvaitaGranthaaH"
fi

DIST_DIR="$ROOT_DIR/dist"
APP_DIR="$DIST_DIR/Advaita GranthaaH.app"

rm -rf "$APP_DIR"
mkdir -p "$APP_DIR/Contents/MacOS" "$APP_DIR/Contents/Resources"

cp "$BIN_PATH" "$APP_DIR/Contents/MacOS/Advaita GranthaaH"
cp "$ROOT_DIR/resources/corpus.sqlite" "$APP_DIR/Contents/Resources/corpus.sqlite"
cp "$ROOT_DIR/resources/AppIcon.icns" "$APP_DIR/Contents/Resources/AppIcon.icns"

cat > "$APP_DIR/Contents/Info.plist" << EOF
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>CFBundleName</key>
  <string>Advaita GranthaaH</string>
  <key>CFBundleDisplayName</key>
  <string>Advaita GranthaaH</string>
  <key>CFBundleIdentifier</key>
  <string>org.advaita.granthaah.desktop</string>
  <key>CFBundleExecutable</key>
  <string>Advaita GranthaaH</string>
  <key>CFBundleIconFile</key>
  <string>AppIcon</string>
  <key>CFBundlePackageType</key>
  <string>APPL</string>
  <key>CFBundleVersion</key>
  <string>$VERSION</string>
  <key>CFBundleShortVersionString</key>
  <string>$VERSION</string>
  <key>NSHighResolutionCapable</key>
  <true/>
</dict>
</plist>
EOF

codesign --force --deep --sign - "$APP_DIR"
echo "Packaged: $APP_DIR (v$VERSION)"

if [ "$INSTALL_APP" = true ]; then
  pkill -x "Advaita GranthaaH" 2>/dev/null || true
  rm -rf "/Applications/Advaita GranthaaH.app"
  cp -R "$APP_DIR" "/Applications/Advaita GranthaaH.app"
  echo "Installed: /Applications/Advaita GranthaaH.app (v$VERSION)"
fi

if [ "$CREATE_DMG" = true ]; then
  if [ "$UNIVERSAL" = true ]; then
    ARCH_LABEL="universal"
  else
    ARCH_LABEL="$(uname -m)"
  fi
  DMG_NAME="Advaita.GranthaaH_${VERSION}_${ARCH_LABEL}.dmg"
  DMG_PATH="$DIST_DIR/$DMG_NAME"
  DMG_STAGE="$DIST_DIR/dmg-staging"

  rm -rf "$DMG_STAGE" "$DMG_PATH"
  mkdir -p "$DMG_STAGE"
  cp -R "$APP_DIR" "$DMG_STAGE/"
  ln -s /Applications "$DMG_STAGE/Applications"

  hdiutil create -volname "Advaita GranthaaH" -srcfolder "$DMG_STAGE" -ov -format UDZO "$DMG_PATH"
  rm -rf "$DMG_STAGE"
  echo "Created DMG: $DMG_PATH"
fi
